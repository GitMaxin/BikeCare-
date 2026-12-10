package com.example.strava

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.HttpException
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom

class StravaOAuthManager(
    private val context: Context,
    private val tokenStore: StravaTokenStore,
    private val api: StravaApiService = StravaApiService.create()
) {
    private val appContext = context.applicationContext

    fun isConfigured(): Boolean {
        val id = BuildConfig.STRAVA_CLIENT_ID.trim()
        val secret = BuildConfig.STRAVA_CLIENT_SECRET.trim()
        return id.isNotEmpty() &&
            secret.isNotEmpty() &&
            id != PLACEHOLDER_CLIENT_ID &&
            secret != PLACEHOLDER_CLIENT_SECRET
    }

    suspend fun startOAuthAndFetchBikes(
        userId: String,
        launchBrowser: (Intent) -> Unit
    ): Result<StravaAthleteResponse> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext Result.failure(
                IllegalStateException("STRAVA_CLIENT_ID e STRAVA_CLIENT_SECRET não configurados no painel Secrets.")
            )
        }

        val stateBytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
        val expectedState = Base64.encodeToString(
            stateBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        var serverSocket: ServerSocket? = null
        try {
            // Keep process unfrozen on Samsung/Android 14+ while browser handles OAuth
            StravaAuthKeepAliveService.start(appContext)

            // Dual-stack wildcard socket so both IPv4 (127.0.0.1) and IPv6 (::1) localhost work
            serverSocket = ServerSocket(0, 32).apply {
                soTimeout = CALLBACK_TIMEOUT_MS
            }
            val port = serverSocket.localPort
            val redirectUri = "http://localhost:$port/strava-callback"

            val authUri = Uri.parse("https://www.strava.com/oauth/authorize")
                .buildUpon()
                .appendQueryParameter("client_id", BuildConfig.STRAVA_CLIENT_ID.trim())
                .appendQueryParameter("redirect_uri", redirectUri)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("approval_prompt", "auto")
                .appendQueryParameter("scope", "read,profile:read_all")
                .appendQueryParameter("state", expectedState)
                .build()

            withContext(Dispatchers.Main) {
                launchBrowser(buildAuthBrowserIntent(authUri))
            }

            // Wait for Strava loopback redirect
            val params = awaitLoopbackCallback(serverSocket)
                ?: return@withContext Result.failure(
                    IllegalStateException("Tempo esgotado aguardando autorização do Strava. Tente novamente.")
                )
            if (params["error"] != null) {
                return@withContext Result.failure(
                    IllegalStateException("Autorização no Strava recusada ou cancelada.")
                )
            }
            val returnedState = params["state"]
            if (returnedState != expectedState) {
                return@withContext Result.failure(
                    SecurityException("Falha na verificação de segurança (state) do Strava.")
                )
            }
            val code = params["code"]?.takeIf { it.isNotBlank() }
                ?: return@withContext Result.failure(
                    IllegalStateException("Código de autorização não recebido do Strava.")
                )

            val tokenResp = api.exchangeCodeForToken(
                clientId = BuildConfig.STRAVA_CLIENT_ID.trim(),
                clientSecret = BuildConfig.STRAVA_CLIENT_SECRET.trim(),
                code = code
            )

            val athleteName = listOfNotNull(
                tokenResp.athlete?.firstname?.takeIf { it.isNotBlank() },
                tokenResp.athlete?.lastname?.takeIf { it.isNotBlank() }
            ).joinToString(" ").ifBlank { "Atleta Strava" }

            tokenStore.saveSession(
                userId = userId,
                accessToken = tokenResp.accessToken,
                refreshToken = tokenResp.refreshToken,
                expiresAtEpochSec = tokenResp.expiresAt,
                athleteName = athleteName
            )

            val athlete = api.getAuthenticatedAthlete("Bearer ${tokenResp.accessToken}")
            tokenStore.markSynced(userId)
            Result.success(athlete)
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            Log.w(TAG, "Strava HTTP error: ${e.code()}")
            val msg = when (e.code()) {
                401, 403 -> "Strava recusou a conexão (HTTP ${e.code()}). Verifique o limite de atletas no painel do Strava."
                429 -> "Muitas solicitações ao Strava. Tente novamente em alguns minutos."
                else -> "Erro do Strava (HTTP ${e.code()}). Tente novamente."
            }
            Result.failure(IllegalStateException(msg, e))
        } catch (e: Exception) {
            Log.w(TAG, "Strava OAuth error: ${e.javaClass.simpleName}")
            Result.failure(e)
        } finally {
            StravaAuthKeepAliveService.stop(appContext)
            try {
                serverSocket?.close()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun fetchAthleteWithAutoRefresh(userId: String): Result<StravaAthleteResponse> =
        withContext(Dispatchers.IO) {
            if (!isConfigured()) {
                return@withContext Result.failure(
                    IllegalStateException("Credenciais do Strava não configuradas.")
                )
            }
            try {
                var session = tokenStore.getSession(userId)
                if (!session.isConnected) {
                    return@withContext Result.failure(
                        IllegalStateException("Conta do Strava não conectada.")
                    )
                }

                val nowSec = System.currentTimeMillis() / 1000L
                if (session.expiresAtEpochSec <= nowSec + 60L) {
                    val refreshed = api.refreshAccessToken(
                        clientId = BuildConfig.STRAVA_CLIENT_ID.trim(),
                        clientSecret = BuildConfig.STRAVA_CLIENT_SECRET.trim(),
                        refreshToken = session.refreshToken
                    )
                    tokenStore.saveSession(
                        userId = userId,
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken,
                        expiresAtEpochSec = refreshed.expiresAt,
                        athleteName = session.athleteName
                    )
                    session = session.copy(
                        accessToken = refreshed.accessToken,
                        refreshToken = refreshed.refreshToken,
                        expiresAtEpochSec = refreshed.expiresAt
                    )
                }

                val athlete = api.getAuthenticatedAthlete("Bearer ${session.accessToken}")
                tokenStore.markSynced(userId)
                Result.success(athlete)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Strava sync failed: ${e.javaClass.simpleName}")
                Result.failure(e)
            }
        }

    suspend fun disconnect(userId: String) {
        tokenStore.clearSession(userId)
    }

    private suspend fun awaitLoopbackCallback(serverSocket: ServerSocket): Map<String, String>? {
        return withTimeoutOrNull(CALLBACK_TIMEOUT_MS.toLong()) {
            coroutineScope {
                val callbackResult = CompletableDeferred<Map<String, String>>()
                val acceptJob = launch(Dispatchers.IO) {
                    while (!callbackResult.isCompleted && !serverSocket.isClosed) {
                        val client = try {
                            serverSocket.accept()
                        } catch (_: SocketException) {
                            break
                        } catch (_: Exception) {
                            continue
                        }
                        launch(Dispatchers.IO) {
                            handleLoopbackSocket(client, callbackResult)
                        }
                    }
                }
                try {
                    callbackResult.await()
                } finally {
                    acceptJob.cancel()
                    try {
                        serverSocket.close()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    private fun handleLoopbackSocket(
        client: Socket,
        callbackResult: CompletableDeferred<Map<String, String>>
    ) {
        client.use { socket ->
            try {
                if (!socket.inetAddress.isLoopbackAddress) {
                    return
                }
                // Short timeout prevents Chrome/Samsung speculative preconnect sockets from stalling
                socket.soTimeout = CLIENT_READ_TIMEOUT_MS
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                if (requestLine.isBlank()) {
                    return
                }
                var line: String? = reader.readLine()
                while (!line.isNullOrEmpty()) {
                    line = reader.readLine()
                }

                val target = requestLine.split(" ").getOrNull(1).orEmpty()
                val path = target.substringBefore("?")
                if (path != "/strava-callback") {
                    val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                    writer.write("HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n")
                    writer.flush()
                    return
                }

                val query = target.substringAfter("?", "")
                val params = if (query.isEmpty()) {
                    emptyMap()
                } else {
                    query.split("&").mapNotNull { pair ->
                        val idx = pair.indexOf('=')
                        if (idx <= 0) null
                        else {
                            val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                            val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                            k to v
                        }
                    }.toMap()
                }

                // Static HTML response (never echoes untrusted query params) + deep-link return to app
                val html = """
                    <!DOCTYPE html>
                    <html lang="pt-BR">
                    <head>
                      <meta charset="utf-8"/>
                      <meta name="viewport" content="width=device-width,initial-scale=1"/>
                      <meta http-equiv="refresh" content="0;url=bikecare://strava-done"/>
                      <title>BikeCare &amp; Strava</title>
                      <style>
                        body{font-family:sans-serif;background:#FAF0D4;color:#1D042E;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px;text-align:center;}
                        .card{background:#fff;border-radius:20px;padding:32px;max-width:360px;box-shadow:0 4px 20px rgba(74,8,112,.1);}
                        h1{color:#4A0870;font-size:22px;margin:0 0 8px;}
                        p{color:#5D506B;font-size:15px;margin:0 0 20px;}
                        .btn{display:inline-block;background:#4A0870;color:#fff;text-decoration:none;font-weight:600;padding:12px 24px;border-radius:12px;}
                      </style>
                    </head>
                    <body>
                      <div class="card">
                        <h1>Retornando ao BikeCare...</h1>
                        <p>Autorização recebida! Se o aplicativo não abrir automaticamente, toque no botão abaixo.</p>
                        <a class="btn" href="bikecare://strava-done">Voltar para o BikeCare</a>
                      </div>
                      <script>setTimeout(function(){window.location.href="bikecare://strava-done";},100);</script>
                    </body>
                    </html>
                """.trimIndent()
                val bodyBytes = html.toByteArray(StandardCharsets.UTF_8)
                val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
                writer.write("HTTP/1.1 200 OK\r\n")
                writer.write("Content-Type: text/html; charset=UTF-8\r\n")
                writer.write("Content-Length: ${bodyBytes.size}\r\n")
                writer.write("Connection: close\r\n\r\n")
                writer.write(html)
                writer.flush()
                callbackResult.complete(params)
            } catch (_: Exception) {
                // Ignore transient preconnect/timeout sockets
            }
        }
    }

    private fun buildAuthBrowserIntent(authUri: Uri): Intent {
        val customTabsPackage = CustomTabsClient.getPackageName(appContext, null)
        if (!customTabsPackage.isNullOrBlank()) {
            val colors = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(0xFFFAF0D4.toInt())
                .build()
            val customTabsIntent = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colors)
                .setShowTitle(true)
                .build()
            return customTabsIntent.intent.apply {
                setPackage(customTabsPackage)
                data = authUri
            }
        }
        return Intent(Intent.ACTION_VIEW, authUri)
    }

    private companion object {
        const val TAG = "StravaOAuth"
        // Must stay under Android's 3-minute shortService foreground service limit
        const val CALLBACK_TIMEOUT_MS = 150_000
        const val CLIENT_READ_TIMEOUT_MS = 5_000
        const val PLACEHOLDER_CLIENT_ID = "YOUR_STRAVA_CLIENT_ID"
        const val PLACEHOLDER_CLIENT_SECRET = "YOUR_STRAVA_CLIENT_SECRET"
    }
}
