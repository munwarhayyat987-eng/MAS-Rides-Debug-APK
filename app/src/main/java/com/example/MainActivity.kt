package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AppSettings
import com.example.data.repository.MasRidesRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.performSignOut
import com.example.ui.components.MasBrandBadge
import com.example.ui.components.NoticeBanner
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DriverScreen
import com.example.ui.screens.PassengerScreen
import com.example.ui.screens.ProfileOnboardingScreen
import com.example.ui.strings.stringsFor
import com.example.ui.theme.MasBlack
import com.example.ui.theme.MasGreen
import com.example.ui.theme.MasLightGrey
import com.example.ui.theme.MasRidesTheme
import com.example.ui.theme.MasWhite
import com.example.ui.theme.MasYellow
import com.example.ui.viewmodel.AppMode
import com.example.ui.viewmodel.MasRidesViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MasRidesTheme {
                MasRidesRoot()
            }
        }
    }
}

@Composable
private fun MasRidesRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = { }
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedMasRidesApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                onSignOut = {
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedMasRidesApp(
    currentUserId: String,
    displayName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val vm: MasRidesViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MasRidesViewModel(MasRidesRepository(db), currentUserId)
            }
        }
    )

    val settingsState by vm.appSettings.collectAsStateWithLifecycle()
    val userProfileState by vm.userProfile.collectAsStateWithLifecycle()
    val driverProfileState by vm.driverProfile.collectAsStateWithLifecycle()
    val activeDriversState by vm.activeDrivers.collectAsStateWithLifecycle()
    val passengerRidesState by vm.passengerRides.collectAsStateWithLifecycle()
    val openRequestsState by vm.openRideRequests.collectAsStateWithLifecycle()
    val driverRidesState by vm.driverRides.collectAsStateWithLifecycle()
    val driverCommissionsState by vm.driverCommissions.collectAsStateWithLifecycle()
    val driverPaymentsState by vm.driverPayments.collectAsStateWithLifecycle()
    val offers by vm.currentRideOffers.collectAsStateWithLifecycle()
    val pickup by vm.pickup.collectAsStateWithLifecycle()
    val destination by vm.destination.collectAsStateWithLifecycle()
    val routeInfo by vm.routeInfo.collectAsStateWithLifecycle()
    val isFetchingRoute by vm.isFetchingRoute.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val rejectedRideIds by vm.rejectedOfferIds.collectAsStateWithLifecycle()
    val activeMode by vm.activeMode.collectAsStateWithLifecycle()
    val isAdmin by vm.isAdminVerified.collectAsStateWithLifecycle()
    val langOverride by vm.languageOverride.collectAsStateWithLifecycle()
    val toastMsg by vm.toastMessage.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    val adminUsers by vm.adminUsers.collectAsStateWithLifecycle()
    val adminDrivers by vm.adminDrivers.collectAsStateWithLifecycle()
    val adminRides by vm.adminRides.collectAsStateWithLifecycle()
    val adminPayments by vm.adminPayments.collectAsStateWithLifecycle()
    val adminLogs by vm.adminLogs.collectAsStateWithLifecycle()

    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()
    val profile = (userProfileState as? UiState.Success)?.data
    val langCode = langOverride ?: profile?.preferredLanguage ?: settings.defaultLanguage
    val strings = remember(langCode) { stringsFor(langCode) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMsg) {
        if (!toastMsg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toastMsg!!)
            vm.clearToast()
        }
    }

    when (userProfileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MasBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    MasBrandBadge(appName = settings.appName, darkSurface = true)
                    CircularProgressIndicator(color = MasYellow)
                }
            }
        }
        is UiState.Error -> {
            val err = (userProfileState as UiState.Error).message
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MasLightGrey)
                    .statusBarsPadding()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NoticeBanner(text = err, isError = true)
                Spacer(Modifier.size(16.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onSignOut),
                    color = MasBlack
                ) {
                    Text(
                        "Sign Out & Retry",
                        color = MasYellow,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
        is UiState.Success -> {
            if (profile == null) {
                ProfileOnboardingScreen(
                    defaultDisplayName = displayName,
                    isAdmin = isAdmin,
                    settings = settings,
                    isBusy = isBusy,
                    onSubmit = { name, phone, role, lang, photo ->
                        vm.saveUserProfile(name, phone, role, lang, photo)
                    }
                )
            } else {
                Scaffold(
                    containerColor = MasLightGrey,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Surface(color = MasBlack, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MasBrandBadge(appName = settings.appName, darkSurface = true, compact = true)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { vm.setLanguage(if (langCode == "ur") "en" else "ur") },
                                        modifier = Modifier.testTag("language_toggle_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Translate,
                                            contentDescription = "Switch Language English / Urdu",
                                            tint = if (langCode == "ur") MasGreen else MasYellow
                                        )
                                    }
                                    IconButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("sign_out_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Logout,
                                            contentDescription = strings.logout,
                                            tint = MasWhite
                                        )
                                    }
                                }
                            }
                        }
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MasBlack,
                            contentColor = MasWhite,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = activeMode == AppMode.PASSENGER,
                                onClick = { vm.switchMode(AppMode.PASSENGER) },
                                icon = { Icon(Icons.Rounded.Person, contentDescription = strings.passenger) },
                                label = { Text(strings.passenger) },
                                modifier = Modifier.testTag("nav_passenger"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MasBlack,
                                    selectedTextColor = MasYellow,
                                    indicatorColor = MasYellow,
                                    unselectedIconColor = Color(0xFFA0A0A8),
                                    unselectedTextColor = Color(0xFFA0A0A8)
                                )
                            )
                            NavigationBarItem(
                                selected = activeMode == AppMode.DRIVER,
                                onClick = { vm.switchMode(AppMode.DRIVER) },
                                icon = { Icon(Icons.Rounded.DirectionsBike, contentDescription = strings.driver) },
                                label = { Text(strings.driver) },
                                modifier = Modifier.testTag("nav_driver"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MasBlack,
                                    selectedTextColor = MasGreen,
                                    indicatorColor = MasGreen,
                                    unselectedIconColor = Color(0xFFA0A0A8),
                                    unselectedTextColor = Color(0xFFA0A0A8)
                                )
                            )
                            if (isAdmin) {
                                NavigationBarItem(
                                    selected = activeMode == AppMode.ADMIN,
                                    onClick = { vm.switchMode(AppMode.ADMIN) },
                                    icon = { Icon(Icons.Rounded.AdminPanelSettings, contentDescription = strings.admin) },
                                    label = { Text(strings.admin) },
                                    modifier = Modifier.testTag("nav_admin"),
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MasBlack,
                                        selectedTextColor = MasYellow,
                                        indicatorColor = MasYellow,
                                        unselectedIconColor = Color(0xFFA0A0A8),
                                        unselectedTextColor = Color(0xFFA0A0A8)
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (activeMode) {
                            AppMode.PASSENGER -> PassengerScreen(
                                strings = strings,
                                userProfile = profile,
                                settings = settings,
                                pickup = pickup,
                                destination = destination,
                                routeInfo = routeInfo,
                                isFetchingRoute = isFetchingRoute,
                                nearbyDrivers = (activeDriversState as? UiState.Success)?.data.orEmpty(),
                                rides = (passengerRidesState as? UiState.Success)?.data.orEmpty(),
                                offers = offers,
                                searchResults = searchResults,
                                isBusy = isBusy,
                                onDetectGps = { vm.detectCurrentGpsPickup(context) },
                                onCoordinateChanged = { lat, lng, isPickup ->
                                    vm.reverseGeocodeAndSet(context, lat, lng, isPickup)
                                },
                                onSearchQuery = { vm.searchPlaces(context, it) },
                                onSelectPlace = { point, isPickup ->
                                    if (isPickup) vm.setPickup(point) else vm.setDestination(point)
                                },
                                onCalculateRoute = { vm.calculateRoute() },
                                onRequestRide = { cat, fare, method ->
                                    vm.requestRide(profile, cat, fare, method, settings)
                                },
                                onObserveOffers = { vm.observeOffersForRide(it) },
                                onRespondOffer = { ride, offer, accept ->
                                    vm.respondToDriverOffer(ride, offer, accept, settings)
                                },
                                onCancelRide = { ride, reason -> vm.cancelRide(ride, reason) },
                                onRateRide = { ride, stars -> vm.rateRide(ride, stars) }
                            )
                            AppMode.DRIVER -> DriverScreen(
                                strings = strings,
                                userProfile = profile,
                                driverProfile = (driverProfileState as? UiState.Success)?.data,
                                settings = settings,
                                openRequests = (openRequestsState as? UiState.Success)?.data.orEmpty(),
                                driverRides = (driverRidesState as? UiState.Success)?.data.orEmpty(),
                                commissions = (driverCommissionsState as? UiState.Success)?.data.orEmpty(),
                                payments = (driverPaymentsState as? UiState.Success)?.data.orEmpty(),
                                rejectedRideIds = rejectedRideIds,
                                isBusy = isBusy,
                                onRegisterDriver = { name, phone, cnic, cf, cb, lic, lf, lb, exp, cat, reg, model, color, vdoc, vf, vr, vs ->
                                    vm.registerDriver(name, phone, cnic, cf, cb, lic, lf, lb, exp, cat, reg, model, color, vdoc, vf, vr, vs)
                                },
                                onToggleOnline = { d, on -> vm.toggleDriverOnline(d, on) },
                                onAcceptRide = { r, d -> vm.driverAcceptRide(r, d, settings) },
                                onCounterOffer = { r, d, fare -> vm.driverCounterOffer(r, d, fare) },
                                onRejectRequest = { vm.driverRejectRideRequest(it) },
                                onAdvanceRideStatus = { r, next, lat, lng -> vm.advanceRideStatus(r, next, lat, lng) },
                                onCompleteRide = { r, d, dur -> vm.completeRide(r, d, dur, d.currentLat, d.currentLng) },
                                onCancelRide = { r, reason -> vm.cancelRide(r, reason) },
                                onSubmitPaymentProof = { d, amt, method, ref, notes ->
                                    vm.submitDriverPaymentProof(d, amt, method, ref, notes)
                                }
                            )
                            AppMode.ADMIN -> {
                                if (isAdmin) {
                                    AdminScreen(
                                        settings = settings,
                                        users = adminUsers,
                                        drivers = adminDrivers,
                                        rides = adminRides,
                                        payments = adminPayments,
                                        logs = adminLogs,
                                        isBusy = isBusy,
                                        onUpdateDriverStatus = { d, s, r -> vm.adminUpdateDriverStatus(d, s, r) },
                                        onUpdateUserStatus = { u, s -> vm.adminUpdateUserStatus(u, s) },
                                        onRecordPayment = { d, amt, m, ref, n -> vm.adminRecordVerifiedPayment(d, amt, m, ref, n) },
                                        onVerifyPendingPayment = { p, ok -> vm.adminVerifyPendingPayment(p, ok) },
                                        onSaveSettings = { vm.adminSaveSettings(it) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
