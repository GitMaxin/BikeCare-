package com.example.strava

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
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
            serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply {
                soTimeout = CALLBACK_TIMEOUT_MS
            }
            val port = serverSocket.localPort
            val redirectUri = "http://localhost:$port/strava-callback"

            val authUri = Uri.parse("https://www.strava.com/oauth/mobile/authorize")
                .buildUpon()
                .appendQueryParameter("client_id", BuildConfig.STRAVA_CLIENT_ID.trim())
                .appendQueryParameter("redirect_uri", redirectUri)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("approval_prompt", "auto")
                .appendQueryParameter("scope", "read,profile:read_all")
                .appendQueryParameter("state", expectedState)
                .build()

            withContext(Dispatchers.Main) {
                val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                launchBrowser(intent)
            }

            // Wait for Strava loopback redirect
            val params = awaitLoopbackCallback(serverSocket)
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
        } catch (e: Exception) {
            Log.w(TAG, "Strava OAuth error: ${e.javaClass.simpleName}")
            Result.failure(e)
        } finally {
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

    private fun awaitLoopbackCallback(serverSocket: ServerSocket): Map<String, String> {
        serverSocket.accept().use { client ->
            val reader = BufferedReader(InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))
            val requestLine = reader.readLine().orEmpty()
            // Drain headers safely
            var line: String? = reader.readLine()
            while (!line.isNullOrEmpty()) {
                line = reader.readLine()
            }

            // Static HTML response (never echoes untrusted query params)
            val html = """
                <!DOCTYPE html>
                <html lang="pt-BR">
                <head>
                  <meta charset="utf-8"/>
                  <meta name="viewport" content="width=device-width,initial-scale=1"/>
                  <title>BikeCare &amp; Strava</title>
                  <style>
                    body{font-family:sans-serif;background:#F8FAFC;color:#0F172A;display:flex;align-items:center;justify-content:center;min-height:100vh;margin:0;padding:24px;text-align:center;}
                    .card{background:#fff;border-radius:20px;padding:32px;max-width:360px;box-shadow:0 4px 20px rgba(15,23,42,.08);}
                    h1{color:#059669;font-size:22px;margin:0 0 8px;}
                    p{color:#64748B;font-size:15px;margin:0;}
                  </style>
                </head>
                <body>
                  <div class="card">
                    <h1>Strava conectado!</h1>
                    <p>Pode fechar esta aba e voltar ao aplicativo BikeCare.</p>
                  </div>
                </body>
                </html>
            """.trimIndent()
            val bodyBytes = html.toByteArray(StandardCharsets.UTF_8)
            val writer = OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8)
            writer.write("HTTP/1.1 200 OK\r\n")
            writer.write("Content-Type: text/html; charset=UTF-8\r\n")
            writer.write("Content-Length: ${bodyBytes.size}\r\n")
            writer.write("Connection: close\r\n\r\n")
            writer.write(html)
            writer.flush()

            // Parse request target query string: "GET /strava-callback?code=... HTTP/1.1"
            val parts = requestLine.split(" ")
            val target = parts.getOrNull(1).orEmpty()
            val query = target.substringAfter("?", "")
            if (query.isEmpty()) return emptyMap()
            return query.split("&").mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) null
                else {
                    val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                    val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                    k to v
                }
            }.toMap()
        }
    }

    private companion object {
        const val TAG = "StravaOAuth"
        const val CALLBACK_TIMEOUT_MS = 120_000
        const val PLACEHOLDER_CLIENT_ID = "YOUR_STRAVA_CLIENT_ID"
        const val PLACEHOLDER_CLIENT_SECRET = "YOUR_STRAVA_CLIENT_SECRET"
    }
}
