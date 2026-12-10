package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsBike
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DirectionsBike
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.BikeCareRepository
import com.example.domain.Bike
import com.example.domain.BikeComponent
import com.example.domain.ComponentType
import com.example.domain.MaintenanceRecord
import com.example.notifications.BackgroundWorkScheduler
import com.example.notifications.BikeCareNotifier
import com.example.notifications.NotificationPreferencesStore
import com.example.strava.StravaOAuthManager
import com.example.strava.StravaTokenStore
import com.example.ui.components.BikeFormSheet
import com.example.ui.components.ComponentFormSheet
import com.example.ui.components.LaunchSplashOverlay
import com.example.ui.components.MaintenanceFormSheet
import com.example.ui.components.NotificationSettingsSheet
import com.example.ui.components.StravaSetupGuideSheet
import com.example.ui.components.StravaSyncAndLinkSheet
import com.example.ui.screens.BikeDetailScreen
import com.example.ui.screens.BikesScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Slate100
import com.example.ui.theme.Slate400
import com.example.ui.theme.Slate50
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private object Routes {
    const val HOME = "home"
    const val BIKES = "bikes"
    const val BIKE_DETAIL = "bike_detail/{bikeId}"
    const val MAINTENANCE = "maintenance"
    const val EXPENSES = "expenses"

    fun bikeDetail(bikeId: String) = "bike_detail/$bikeId"
}

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(Routes.HOME, "Início", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    BIKES(Routes.BIKES, "Bikes", Icons.Filled.DirectionsBike, Icons.Outlined.DirectionsBike, "nav_bikes"),
    MAINTENANCE(Routes.MAINTENANCE, "Manutenção", Icons.Filled.Build, Icons.Outlined.Build, "nav_maintenance"),
    EXPENSES(Routes.EXPENSES, "Gastos", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_expenses")
}

@Composable
fun BikeCareApp(
    targetBikeIdFromNotification: String? = null,
    onConsumedNotificationTarget: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authSessionNonce by rememberSaveable { mutableIntStateOf(0) }
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val nextUser = auth.currentUser
            if (currentUser != null && nextUser == null) {
                authSessionNonce += 1
            }
            currentUser = nextUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        if (user == null) {
            AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
        } else {
            key(user.uid, authSessionNonce) {
                AuthenticatedBikeCareShell(
                    currentUserId = user.uid,
                    sessionKey = "${user.uid}:$authSessionNonce",
                    targetBikeIdFromNotification = targetBikeIdFromNotification,
                    onConsumedNotificationTarget = onConsumedNotificationTarget
                )
            }
        }

        if (showLaunchSplash) {
            LaunchSplashOverlay(
                onFinished = { showLaunchSplash = false }
            )
        }
    }
}

@Composable
private fun AuthenticatedBikeCareShell(
    currentUserId: String,
    sessionKey: String,
    targetBikeIdFromNotification: String?,
    onConsumedNotificationTarget: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: BikeCareViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                val tokenStore = StravaTokenStore(app)
                val stravaOAuth = StravaOAuthManager(app, tokenStore)
                BikeCareViewModel(
                    appContext = app,
                    repository = BikeCareRepository(db),
                    stravaOAuthManager = stravaOAuth,
                    stravaTokenStore = tokenStore,
                    notificationPrefsStore = NotificationPreferencesStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val bikesState by viewModel.bikesState.collectAsStateWithLifecycle()
    val componentsState by viewModel.componentsState.collectAsStateWithLifecycle()
    val maintenanceState by viewModel.maintenanceState.collectAsStateWithLifecycle()
    val selectedHomeBikeId by viewModel.selectedHomeBikeId.collectAsStateWithLifecycle()
    val maintenanceFilterBikeId by viewModel.maintenanceFilterBikeId.collectAsStateWithLifecycle()
    val stravaSession by viewModel.stravaSession.collectAsStateWithLifecycle()
    val stravaBikes by viewModel.stravaBikes.collectAsStateWithLifecycle()
    val isStravaBusy by viewModel.isStravaBusy.collectAsStateWithLifecycle()
    val showStravaSetupSheet by viewModel.showStravaSetupSheet.collectAsStateWithLifecycle()
    val showStravaLinkSheet by viewModel.showStravaLinkSheet.collectAsStateWithLifecycle()
    val aiEstimateState by viewModel.aiEstimateState.collectAsStateWithLifecycle()
    val notificationPreferences by viewModel.notificationPreferences.collectAsStateWithLifecycle()
    val bikeLubeStates by viewModel.bikeLubeStates.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { snackbarHostState.showSnackbar(it) }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var showBikeSheet by remember { mutableStateOf(false) }
    var editingBike by remember { mutableStateOf<Bike?>(null) }
    var showComponentSheet by remember { mutableStateOf(false) }
    var componentSheetBike by remember { mutableStateOf<Bike?>(null) }
    var editingComponent by remember { mutableStateOf<BikeComponent?>(null) }
    var showMaintenanceSheet by remember { mutableStateOf(false) }
    var editingMaintenance by remember { mutableStateOf<MaintenanceRecord?>(null) }
    var showNotificationSettingsSheet by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(BikeCareNotifier.hasSystemPermission(context))
    }

    val initialPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted && BikeCareNotifier.hasSystemPermission(context)
    }

    LaunchedEffect(currentUserId) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val prefsStore = NotificationPreferencesStore(context)
            if (!prefsStore.hasPromptedInitialPermissions()) {
                prefsStore.markInitialPermissionsPrompted()
                if (!BikeCareNotifier.hasSystemPermission(context)) {
                    initialPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = BikeCareNotifier.hasSystemPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(showNotificationSettingsSheet) {
        hasNotificationPermission = BikeCareNotifier.hasSystemPermission(context)
    }

    val bikesList = (bikesState as? UiState.Success)?.data ?: emptyList()
    val componentsList = (componentsState as? UiState.Success)?.data ?: emptyList()
    val sealantCount = componentsList.count { it.typeEnum == ComponentType.SEALANT }

    LaunchedEffect(targetBikeIdFromNotification, bikesState) {
        val targetId = targetBikeIdFromNotification ?: return@LaunchedEffect
        val successBikes = (bikesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (successBikes.any { it.id == targetId }) {
            viewModel.selectHomeBike(targetId)
            navController.navigate(Routes.bikeDetail(targetId)) {
                launchSingleTop = true
            }
        }
        onConsumedNotificationTarget()
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (showStravaSetupSheet) {
        StravaSetupGuideSheet(onDismiss = { viewModel.dismissStravaSetupSheet() })
    }

    if (showStravaLinkSheet) {
        StravaSyncAndLinkSheet(
            session = stravaSession,
            stravaBikes = stravaBikes,
            bikeCareBikes = bikesList,
            isBusy = isStravaBusy,
            onSyncNow = { viewModel.syncStravaBikes() },
            onDisconnect = { viewModel.disconnectStrava() },
            onLinkBike = { bikeId, gear -> viewModel.linkBikeToStravaGear(bikeId, gear) },
            onUnlinkBike = { bikeId -> viewModel.unlinkBikeFromStrava(bikeId) },
            onImportBike = { gear -> viewModel.importStravaBike(gear) },
            onDismiss = { viewModel.dismissStravaLinkSheet() }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Slate50,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (!useRail) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = Slate100, modifier = Modifier.align(Alignment.TopCenter))
                        NavigationBar(
                            containerColor = Color.White.copy(alpha = 0.95f),
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route ||
                                    (tab == BottomTab.BIKES && currentRoute == Routes.BIKE_DETAIL)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = Emerald600,
                                        selectedTextColor = Emerald600,
                                        unselectedIconColor = Slate400,
                                        unselectedTextColor = Slate400,
                                        indicatorColor = Emerald50
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(
                        containerColor = Color.White,
                        modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        BottomTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route ||
                                (tab == BottomTab.BIKES && currentRoute == Routes.BIKE_DETAIL)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = { Icon(if (selected) tab.selectedIcon else tab.unselectedIcon, tab.label) },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Emerald600,
                                    selectedTextColor = Emerald600,
                                    unselectedIconColor = Slate400,
                                    unselectedTextColor = Slate400,
                                    indicatorColor = Emerald50
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                    Box(modifier = Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                        NavHost(navController = navController, startDestination = Routes.HOME) {
                            composable(Routes.HOME) {
                                HomeScreen(
                                    bikesState = bikesState,
                                    componentsState = componentsState,
                                    bikeLubeStates = bikeLubeStates,
                                    lubeIntervalKm = notificationPreferences.lubeIntervalKm,
                                    selectedBikeId = selectedHomeBikeId,
                                    stravaSession = stravaSession,
                                    isStravaConfigured = viewModel.isStravaConfigured,
                                    isStravaBusy = isStravaBusy,
                                    hasNotificationPermission = hasNotificationPermission,
                                    onSelectBike = { viewModel.selectHomeBike(it) },
                                    onAddFirstBike = { editingBike = null; showBikeSheet = true },
                                    onManageBike = { navController.navigate(Routes.bikeDetail(it)) },
                                    onMarkBikeLubed = { viewModel.markBikeLubed(it) },
                                    onStravaClicked = {
                                        viewModel.onStravaCardClicked { intent ->
                                            try {
                                                context.startActivity(intent)
                                            } catch (_: Exception) {
                                                viewModel.showMessage("Nenhum navegador encontrado para abrir o Strava.")
                                            }
                                        }
                                    },
                                    onStravaQuickSyncClicked = { viewModel.syncStravaBikes() },
                                    onOpenNotificationSettings = { showNotificationSettingsSheet = true },
                                    onRetrySync = { viewModel.retryDataSync() },
                                    onSignOut = {
                                        BackgroundWorkScheduler.cancelAll(context)
                                        signOutUser(credentialManager, scope)
                                    }
                                )
                            }

                            composable(Routes.BIKES) {
                                BikesScreen(
                                    bikesState = bikesState,
                                    componentsState = componentsState,
                                    onBikeClick = { navController.navigate(Routes.bikeDetail(it)) },
                                    onAddBikeClick = { editingBike = null; showBikeSheet = true },
                                    onEditBikeClick = { editingBike = it; showBikeSheet = true },
                                    onDeleteBike = { viewModel.deleteBike(it.id) }
                                )
                            }

                            composable(
                                route = Routes.BIKE_DETAIL,
                                arguments = listOf(navArgument("bikeId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val bikeId = backStackEntry.arguments?.getString("bikeId").orEmpty()
                                BikeDetailScreen(
                                    bikeId = bikeId,
                                    bikesState = bikesState,
                                    componentsState = componentsState,
                                    lubeState = bikeLubeStates[bikeId],
                                    lubeIntervalKm = notificationPreferences.lubeIntervalKm,
                                    onBack = { navController.popBackStack() },
                                    onEditBike = { editingBike = it; showBikeSheet = true },
                                    onSaveMileage = { id, newKm -> viewModel.updateBikeMileage(id, newKm) },
                                    onMarkBikeLubed = { viewModel.markBikeLubed(it) },
                                    onTogglePostRainClean = { bike, needsClean ->
                                        viewModel.toggleBikePostRainClean(bike, needsClean)
                                    },
                                    onAddComponent = { bike ->
                                        viewModel.clearAiEstimate()
                                        componentSheetBike = bike; editingComponent = null; showComponentSheet = true
                                    },
                                    onEditComponent = { bike, comp ->
                                        viewModel.clearAiEstimate()
                                        componentSheetBike = bike; editingComponent = comp; showComponentSheet = true
                                    },
                                    onReplaceComponent = { bike, comp, calibratedKm ->
                                        viewModel.replaceComponent(comp, bike.totalKm, calibratedKm)
                                    },
                                    onDeleteComponent = { viewModel.deleteComponent(it.id) },
                                    onOpenMaintenanceHistory = { id ->
                                        viewModel.selectMaintenanceFilter(id)
                                        navigateToTab(Routes.MAINTENANCE)
                                    }
                                )
                            }

                            composable(Routes.MAINTENANCE) {
                                MaintenanceScreen(
                                    bikesState = bikesState,
                                    maintenanceState = maintenanceState,
                                    selectedFilterBikeId = maintenanceFilterBikeId,
                                    onSelectFilterBike = { viewModel.selectMaintenanceFilter(it) },
                                    onAddMaintenanceClick = {
                                        if (bikesList.isEmpty()) {
                                            viewModel.showMessage("Cadastre uma bicicleta primeiro.")
                                        } else {
                                            editingMaintenance = null
                                            showMaintenanceSheet = true
                                        }
                                    },
                                    onEditMaintenanceClick = { editingMaintenance = it; showMaintenanceSheet = true },
                                    onDeleteMaintenance = { viewModel.deleteMaintenanceRecord(it.id) }
                                )
                            }

                            composable(Routes.EXPENSES) {
                                ExpensesScreen(maintenanceState = maintenanceState)
                            }
                        }
                    }
                }
            }
        }
        }

        if (showBikeSheet) {
            BikeFormSheet(
                editingBike = editingBike,
                onDismiss = { showBikeSheet = false; editingBike = null },
                onSave = { name, brand, model, year, weight, type, photoUrl, totalKm ->
                    viewModel.saveBike(editingBike?.id, name, brand, model, year, weight, type, photoUrl, totalKm) { ok ->
                        if (ok) {
                            showBikeSheet = false
                            editingBike = null
                        }
                    }
                }
            )
        }

        if (showComponentSheet && componentSheetBike != null) {
            val targetBike = componentSheetBike!!
            ComponentFormSheet(
                bike = targetBike,
                editingComponent = editingComponent,
                savedRiderWeightKg = notificationPreferences.riderWeightKg,
                aiEstimateState = aiEstimateState,
                onEstimateWithAi = { type, modelName, profile, riderWeightKg ->
                    viewModel.estimateComponentLifespan(targetBike, type, modelName, profile, riderWeightKg)
                },
                onSaveRiderWeight = { weightKg -> viewModel.setRiderWeightKg(weightKg) },
                onClearAiEstimate = { viewModel.clearAiEstimate() },
                onDismiss = {
                    viewModel.clearAiEstimate()
                    showComponentSheet = false
                    componentSheetBike = null
                    editingComponent = null
                },
                onSave = { type, customName, installDate, kmAtInstall, recLife, customLife, notes ->
                    viewModel.saveComponent(
                        editingComponent?.id, targetBike.id, type, customName, installDate, kmAtInstall, recLife, customLife, notes
                    ) { ok ->
                        if (ok) {
                            showComponentSheet = false
                            componentSheetBike = null
                            editingComponent = null
                        }
                    }
                }
            )
        }

        if (showMaintenanceSheet) {
            MaintenanceFormSheet(
                bikes = bikesList,
                editingRecord = editingMaintenance,
                preselectedBikeId = maintenanceFilterBikeId,
                onDismiss = { showMaintenanceSheet = false; editingMaintenance = null },
                onSave = { bikeId, bikeName, date, desc, cost, workshop, invoiceUrl, notes ->
                    viewModel.saveMaintenanceRecord(
                        editingMaintenance?.id, bikeId, bikeName, date, desc, cost, workshop, invoiceUrl, notes
                    ) { ok ->
                        if (ok) {
                            showMaintenanceSheet = false
                            editingMaintenance = null
                        }
                    }
                }
            )
        }

        if (showNotificationSettingsSheet) {
            NotificationSettingsSheet(
                preferences = notificationPreferences,
                isStravaConnected = viewModel.isStravaConfigured && stravaSession.isConnected,
                sealantCount = sealantCount,
                onToggleWearAlerts = { viewModel.setWearAlertsEnabled(it) },
                onToggleStravaBackgroundSync = { viewModel.setStravaBackgroundSyncEnabled(it) },
                onToggleStravaSyncNotify = { viewModel.setStravaSyncNotificationsEnabled(it) },
                onToggleSealantReminder = { viewModel.setSealantReminderEnabled(it) },
                onSelectSealantIntervalDays = { viewModel.setSealantIntervalDays(it) },
                onToggleLubeReminders = { viewModel.setLubeRemindersEnabled(it) },
                onSelectLubeIntervalKm = { viewModel.setLubeIntervalKm(it) },
                onSaveRiderWeight = { viewModel.setRiderWeightKg(it) },
                onSendTestNotification = { viewModel.sendTestNotification() },
                onPermissionMessage = { msg -> viewModel.showMessage(msg) },
                onDismiss = {
                    hasNotificationPermission = BikeCareNotifier.hasSystemPermission(context)
                    showNotificationSettingsSheet = false
                }
            )
        }
    }
}
