package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalTaxi
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ActiveDriver
import com.example.data.model.AppSettings
import com.example.data.model.CommissionCalculator
import com.example.data.model.GeoPointInfo
import com.example.data.model.PaymentMethod
import com.example.data.model.Ride
import com.example.data.model.RideOffer
import com.example.data.model.RideStatus
import com.example.data.model.RouteInfo
import com.example.data.model.UserProfile
import com.example.data.model.VehicleCategory
import com.example.data.model.formatPkr
import com.example.ui.components.InteractivePinMap
import com.example.ui.components.MasPrimaryButton
import com.example.ui.components.MasStatusPill
import com.example.ui.components.NoticeBanner
import com.example.ui.strings.MasStrings
import com.example.ui.theme.MasBlack
import com.example.ui.theme.MasBorderGrey
import com.example.ui.theme.MasError
import com.example.ui.theme.MasGreen
import com.example.ui.theme.MasGreenDark
import com.example.ui.theme.MasGreenSoft
import com.example.ui.theme.MasInfo
import com.example.ui.theme.MasInfoSoft
import com.example.ui.theme.MasLightGrey
import com.example.ui.theme.MasTextMuted
import com.example.ui.theme.MasWhite
import com.example.ui.theme.MasYellow
import com.example.ui.theme.MasYellowSoft

private enum class BookingStep { PICKUP, DESTINATION, FARE }

@Composable
fun PassengerScreen(
    strings: MasStrings,
    userProfile: UserProfile,
    settings: AppSettings,
    pickup: GeoPointInfo,
    destination: GeoPointInfo,
    routeInfo: RouteInfo?,
    isFetchingRoute: Boolean,
    nearbyDrivers: List<ActiveDriver>,
    rides: List<Ride>,
    offers: List<RideOffer>,
    searchResults: List<GeoPointInfo>,
    isBusy: Boolean,
    onDetectGps: () -> Unit,
    onCoordinateChanged: (lat: Double, lng: Double, isPickup: Boolean) -> Unit,
    onSearchQuery: (String) -> Unit,
    onSelectPlace: (GeoPointInfo, isPickup: Boolean) -> Unit,
    onCalculateRoute: () -> Unit,
    onRequestRide: (VehicleCategory, Long, PaymentMethod) -> Unit,
    onObserveOffers: (String?) -> Unit,
    onRespondOffer: (Ride, RideOffer, Boolean) -> Unit,
    onCancelRide: (Ride, String) -> Unit,
    onRateRide: (Ride, Int) -> Unit,
) {
    val context = LocalContext.current
    var showHistory by remember { mutableStateOf(false) }
    var bookingStep by remember { mutableStateOf(BookingStep.PICKUP) }
    var showSearchDialogForPickup by remember { mutableStateOf<Boolean?>(null) }
    var selectedCategory by remember(settings.bikeEnabled, settings.autoEnabled) {
        mutableStateOf(
            when {
                settings.bikeEnabled -> VehicleCategory.BIKE
                settings.autoEnabled -> VehicleCategory.AUTO
                else -> VehicleCategory.BIKE
            }
        )
    }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var proposedFareText by remember { mutableStateOf("250") }
    var cancelDialogRide by remember { mutableStateOf<Ride?>(null) }
    var inspectHistoryRide by remember { mutableStateOf<Ride?>(null) }

    val activeRide = remember(rides) {
        rides.firstOrNull {
            it.statusEnum in listOf(
                RideStatus.REQUESTED,
                RideStatus.DRIVER_ASSIGNED,
                RideStatus.DRIVER_ARRIVING,
                RideStatus.STARTED
            )
        }
    }
    val unratedCompletedRide = remember(rides) {
        rides.firstOrNull { it.statusEnum == RideStatus.COMPLETED && it.passengerRating == 0L }
    }

    LaunchedEffect(activeRide?.id, activeRide?.statusEnum) {
        if (activeRide != null && activeRide.statusEnum == RideStatus.REQUESTED) {
            onObserveOffers(activeRide.id)
        } else {
            onObserveOffers(null)
        }
    }

    LaunchedEffect(routeInfo, selectedCategory) {
        if (routeInfo != null && routeInfo.distanceKm > 0.0) {
            val suggested = CommissionCalculator.suggestedFare(routeInfo.distanceKm, selectedCategory, settings)
            proposedFareText = suggested.toString()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) onDetectGps()
    }

    if (showHistory) {
        BackHandler { showHistory = false }
        PassengerHistoryView(
            rides = rides,
            onBack = { showHistory = false },
            onInspectRide = { inspectHistoryRide = it }
        )
        inspectHistoryRide?.let { r ->
            RideDetailDialog(ride = r, onDismiss = { inspectHistoryRide = null })
        }
        return
    }

    if (bookingStep != BookingStep.PICKUP && activeRide == null) {
        BackHandler {
            bookingStep = if (bookingStep == BookingStep.FARE) BookingStep.DESTINATION else BookingStep.PICKUP
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Dynamic announcement / maintenance / emergency stop banners
        if (settings.emergencyStop) {
            NoticeBanner(strings.emergencyStopActive, isError = true)
        } else if (settings.maintenanceMode) {
            NoticeBanner(strings.maintenanceActive, isWarning = true)
        } else if (settings.bannerVisible && settings.announcementText.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MasBlack,
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Campaign, contentDescription = null, tint = MasYellow, modifier = Modifier.size(18.dp))
                    Text(
                        text = settings.announcementText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MasWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Top quick header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Assalam-o-Alaikum, ${userProfile.fullName.substringBefore(" ")}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MasBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${nearbyDrivers.size} approved drivers online nearby",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MasGreenDark,
                    fontWeight = FontWeight.Medium
                )
            }
            Surface(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showHistory = true }
                    .testTag("passenger_history_button"),
                color = MasWhite
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "Ride History", tint = MasBlack, modifier = Modifier.size(18.dp))
                    Text(strings.rideHistory, style = MaterialTheme.typography.labelLarge, color = MasBlack)
                }
            }
        }

        // Rate completed ride banner
        unratedCompletedRide?.let { completed ->
            RateDriverCard(
                ride = completed,
                onSubmitRating = { stars -> onRateRide(completed, stars) }
            )
        }

        // Active Ride view OR Booking Flow
        if (activeRide != null) {
            ActivePassengerRideView(
                ride = activeRide,
                offers = offers,
                nearbyDrivers = nearbyDrivers,
                isBusy = isBusy,
                strings = strings,
                onAcceptOffer = { offer -> onRespondOffer(activeRide, offer, true) },
                onRejectOffer = { offer -> onRespondOffer(activeRide, offer, false) },
                onCancel = { cancelDialogRide = activeRide }
            )
        } else {
            // Stepper Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StepChip("1. Pickup", bookingStep == BookingStep.PICKUP, { bookingStep = BookingStep.PICKUP }, Modifier.weight(1f))
                StepChip("2. Drop-off", bookingStep == BookingStep.DESTINATION, { bookingStep = BookingStep.DESTINATION }, Modifier.weight(1f))
                StepChip(
                    "3. Fare",
                    bookingStep == BookingStep.FARE,
                    {
                        onCalculateRoute()
                        bookingStep = BookingStep.FARE
                    },
                    Modifier.weight(1f)
                )
            }

            // Interactive Google / Pin Map
            val isPickupPin = bookingStep == BookingStep.PICKUP
            InteractivePinMap(
                selectedPoint = if (isPickupPin) pickup else destination,
                isPickupPin = isPickupPin,
                nearbyDrivers = nearbyDrivers,
                otherPoint = if (bookingStep == BookingStep.PICKUP) null else if (isPickupPin) destination else pickup,
                routeInfo = if (bookingStep == BookingStep.FARE) routeInfo else null,
                onCoordinateChanged = { lat, lng -> onCoordinateChanged(lat, lng, isPickupPin) },
                onGpsClick = {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                },
                modifier = Modifier.height(if (bookingStep == BookingStep.FARE) 210.dp else 290.dp)
            )

            // Address Picker Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MasWhite,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LocationRowButton(
                        label = strings.pickupPoint,
                        address = pickup.address,
                        dotColor = MasGreen,
                        active = bookingStep == BookingStep.PICKUP,
                        onClick = {
                            bookingStep = BookingStep.PICKUP
                            showSearchDialogForPickup = true
                        },
                        testTag = "pickup_search_button"
                    )
                    HorizontalDivider(color = MasBorderGrey)
                    LocationRowButton(
                        label = strings.destinationPoint,
                        address = destination.address,
                        dotColor = MasYellow,
                        active = bookingStep == BookingStep.DESTINATION,
                        onClick = {
                            bookingStep = BookingStep.DESTINATION
                            showSearchDialogForPickup = false
                        },
                        testTag = "destination_search_button"
                    )
                }
            }

            AnimatedVisibility(visible = bookingStep == BookingStep.PICKUP) {
                MasPrimaryButton(
                    text = strings.confirmPickup,
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { bookingStep = BookingStep.DESTINATION },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MasGreen,
                    contentColor = MasBlack,
                    testTag = "confirm_pickup_button"
                )
            }

            AnimatedVisibility(visible = bookingStep == BookingStep.DESTINATION) {
                MasPrimaryButton(
                    text = strings.confirmDestination,
                    icon = Icons.Rounded.Route,
                    onClick = {
                        onCalculateRoute()
                        bookingStep = BookingStep.FARE
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "confirm_destination_button"
                )
            }

            AnimatedVisibility(visible = bookingStep == BookingStep.FARE) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Route Info Card (Real Google Directions vs API Key Notice)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MasBlack,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            when {
                                isFetchingRoute -> Text("Calculating road route...", color = MasYellow, style = MaterialTheme.typography.bodyMedium)
                                routeInfo?.isLiveGoogleRoute == true -> {
                                    Column {
                                        Text("Road Distance", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A0A8))
                                        Text("${routeInfo.distanceKm} km", style = MaterialTheme.typography.titleLarge, color = MasGreen)
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("Est. Travel Time", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A0A8))
                                        Text("${routeInfo.durationMinutes} min", style = MaterialTheme.typography.titleLarge, color = MasYellow)
                                    }
                                }
                                else -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Route, contentDescription = null, tint = MasYellow, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "Exact pins saved. Add MAPS_API_KEY in Secrets for live Google road distance & ETA.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MasWhite
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Vehicle Category Cards with generated studio renders
                    Text(strings.chooseRide, style = MaterialTheme.typography.titleMedium, color = MasBlack)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (settings.bikeEnabled) {
                            VehicleChoiceCard(
                                title = strings.bike,
                                subtitle = "Fast · Rs. ${settings.bikePerKmPkr}/km",
                                drawableRes = R.drawable.img_vehicle_bike,
                                selected = selectedCategory == VehicleCategory.BIKE,
                                onClick = { selectedCategory = VehicleCategory.BIKE },
                                modifier = Modifier.weight(1f),
                                testTag = "vehicle_bike_card"
                            )
                        }
                        if (settings.autoEnabled) {
                            VehicleChoiceCard(
                                title = strings.autoRickshaw,
                                subtitle = "Comfort · Rs. ${settings.autoPerKmPkr}/km",
                                drawableRes = R.drawable.img_vehicle_auto,
                                selected = selectedCategory == VehicleCategory.AUTO,
                                onClick = { selectedCategory = VehicleCategory.AUTO },
                                modifier = Modifier.weight(1f),
                                testTag = "vehicle_auto_card"
                            )
                        }
                    }

                    // Proposed Fare & Payment Method
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MasWhite,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = proposedFareText,
                                onValueChange = { proposedFareText = it.filter(Char::isDigit) },
                                label = { Text("${strings.yourFarePkr} (Min ${settings.minFarePkr})") },
                                leadingIcon = {
                                    Text("Rs.", style = MaterialTheme.typography.titleMedium, color = MasBlack, fontWeight = FontWeight.Bold)
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("proposed_fare_input")
                            )

                            // Quick fare chips
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val base = proposedFareText.toLongOrNull() ?: settings.minFarePkr
                                listOf(-50L, 50L, 100L).forEach { delta ->
                                    val next = (base + delta).coerceIn(settings.minFarePkr, settings.maxFarePkr)
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { proposedFareText = next.toString() },
                                        color = if (delta > 0) MasGreenSoft else MasLightGrey
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 10.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (delta > 0) "+Rs. $delta" else "Rs. $delta",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (delta > 0) MasGreenDark else MasBlack
                                            )
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PaymentChip(
                                    label = strings.cash,
                                    icon = Icons.Rounded.Payments,
                                    selected = paymentMethod == PaymentMethod.CASH,
                                    onClick = { paymentMethod = PaymentMethod.CASH },
                                    modifier = Modifier.weight(1f)
                                )
                                PaymentChip(
                                    label = strings.onlinePayment,
                                    icon = Icons.Rounded.AccountBalanceWallet,
                                    selected = paymentMethod == PaymentMethod.ONLINE,
                                    onClick = { paymentMethod = PaymentMethod.ONLINE },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    val bookingsAllowed = settings.bookingsEnabled && !settings.maintenanceMode && !settings.emergencyStop &&
                        (settings.bikeEnabled || settings.autoEnabled)
                    MasPrimaryButton(
                        text = if (bookingsAllowed) "${strings.requestRide} · ${formatPkr(proposedFareText.toLongOrNull() ?: settings.minFarePkr)}" else "Bookings Paused",
                        icon = Icons.Rounded.LocalTaxi,
                        enabled = bookingsAllowed,
                        isLoading = isBusy,
                        onClick = {
                            val fare = (proposedFareText.toLongOrNull() ?: settings.minFarePkr)
                                .coerceIn(settings.minFarePkr, settings.maxFarePkr)
                            onRequestRide(selectedCategory, fare, paymentMethod)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "request_ride_button"
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    // Location search dialog
    showSearchDialogForPickup?.let { isPickup ->
        LocationSearchDialog(
            title = if (isPickup) strings.pickupPoint else strings.destinationPoint,
            results = searchResults,
            onQueryChanged = onSearchQuery,
            onSelect = { point ->
                onSelectPlace(point, isPickup)
                showSearchDialogForPickup = null
            },
            onDismiss = { showSearchDialogForPickup = null }
        )
    }

    cancelDialogRide?.let { r ->
        var reason by remember { mutableStateOf("Changed my plans") }
        AlertDialog(
            onDismissRequest = { cancelDialogRide = null },
            title = { Text("Cancel Ride ${r.rideCode}?") },
            text = {
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Cancellation reason") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onCancelRide(r, reason)
                    cancelDialogRide = null
                }) {
                    Text("Confirm Cancel", color = MasError, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelDialogRide = null }) { Text("Keep Ride") }
            }
        )
    }
}

@Composable
private fun ActivePassengerRideView(
    ride: Ride,
    offers: List<RideOffer>,
    nearbyDrivers: List<ActiveDriver>,
    isBusy: Boolean,
    strings: MasStrings,
    onAcceptOffer: (RideOffer) -> Unit,
    onRejectOffer: (RideOffer) -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val pickupPoint = GeoPointInfo(ride.pickupLat, ride.pickupLng, ride.pickupAddress)
    val destPoint = GeoPointInfo(ride.destinationLat, ride.destinationLng, ride.destinationAddress)
    val driverLivePoint = if (ride.driverLat != 0.0 && ride.driverLng != 0.0) {
        GeoPointInfo(ride.driverLat, ride.driverLng, ride.driverName)
    } else pickupPoint

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        InteractivePinMap(
            selectedPoint = if (ride.statusEnum == RideStatus.REQUESTED) pickupPoint else driverLivePoint,
            isPickupPin = ride.statusEnum != RideStatus.STARTED,
            otherPoint = destPoint,
            nearbyDrivers = nearbyDrivers,
            onCoordinateChanged = { _, _ -> },
            modifier = Modifier.height(220.dp)
        )

        Surface(modifier = Modifier.fillMaxWidth(), color = MasBlack, shape = RoundedCornerShape(20.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ride ${ride.rideCode}", style = MaterialTheme.typography.titleMedium, color = MasWhite)
                    MasStatusPill(
                        label = ride.statusEnum.name.replace('_', ' '),
                        containerColor = if (ride.statusEnum == RideStatus.STARTED) MasGreen else MasYellow,
                        contentColor = MasBlack
                    )
                }
                Text("From: ${ride.pickupAddress}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD0D0D6), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("To: ${ride.destinationAddress}", style = MaterialTheme.typography.bodyMedium, color = Color(0xFFD0D0D6), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Fare: ${formatPkr(if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr)}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MasYellow
                    )
                    Text(
                        text = "${ride.vehicleCategory} · ${ride.paymentMethod}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MasGreen
                    )
                }
            }
        }

        if (ride.statusEnum == RideStatus.REQUESTED) {
            Text(
                text = "${strings.driverOffers} (${offers.count { it.status == "PENDING" }})",
                style = MaterialTheme.typography.titleMedium,
                color = MasBlack
            )
            val pendingOffers = offers.filter { it.status == "PENDING" }
            if (pendingOffers.isEmpty()) {
                Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Waiting for nearby approved drivers...", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                        Text(
                            "Drivers can accept ${formatPkr(ride.proposedFarePkr)} or send a counter-offer in real time.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MasTextMuted
                        )
                    }
                }
            } else {
                pendingOffers.forEach { offer ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MasWhite,
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 2.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(offer.driverName, style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                    Text(
                                        "${offer.vehicleModel} · ${offer.vehicleRegNumber} · ★ ${String.format("%.1f", offer.driverRating)} · ${offer.etaMinutes} min",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MasTextMuted
                                    )
                                }
                                Text(formatPkr(offer.offeredFarePkr), style = MaterialTheme.typography.headlineMedium, color = MasBlack)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onRejectOffer(offer) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(strings.reject, color = MasError)
                                }
                                MasPrimaryButton(
                                    text = strings.accept,
                                    onClick = { onAcceptOffer(offer) },
                                    isLoading = isBusy,
                                    containerColor = MasGreen,
                                    modifier = Modifier.weight(1f),
                                    testTag = "accept_offer_button"
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Assigned / Arriving / Started driver card
            Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MasGreenSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.LocalTaxi, contentDescription = null, tint = MasGreenDark)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ride.driverName.ifBlank { "Assigned Driver" }, style = MaterialTheme.typography.titleMedium, color = MasBlack)
                        Text("${ride.vehicleCategory} · ${ride.driverVehicleReg}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                    }
                    IconButton(onClick = {
                        val navUri = Uri.parse("google.navigation:q=${ride.destinationLat},${ride.destinationLng}")
                        val intent = Intent(Intent.ACTION_VIEW, navUri).setPackage("com.google.android.apps.maps")
                        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
                    }) {
                        Icon(Icons.Rounded.Navigation, contentDescription = "Open Route in Maps", tint = MasBlack)
                    }
                }
            }
        }

        if (ride.statusEnum != RideStatus.STARTED) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("cancel_ride_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = MasError, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.cancelRide, color = MasError, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RateDriverCard(ride: Ride, onSubmitRating: (Int) -> Unit) {
    var stars by remember { mutableIntStateOf(5) }
    Surface(modifier = Modifier.fillMaxWidth(), color = MasYellowSoft, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Rate ${ride.driverName} (${ride.rideCode})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    (1..5).forEach { i ->
                        IconButton(onClick = { stars = i }) {
                            Icon(
                                imageVector = if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Rate $i stars",
                                tint = MasBlack
                            )
                        }
                    }
                }
                MasPrimaryButton(
                    text = "Submit",
                    onClick = { onSubmitRating(stars) },
                    containerColor = MasBlack,
                    contentColor = MasYellow,
                    modifier = Modifier.height(48.dp)
                )
            }
        }
    }
}

@Composable
private fun StepChip(label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (active) MasBlack else MasWhite
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MasYellow else MasTextMuted
            )
        }
    }
}

@Composable
private fun LocationRowButton(
    label: String,
    address: String,
    dotColor: Color,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (active) MasLightGrey else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(2.dp, MasBlack, CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MasTextMuted)
            Text(address, style = MaterialTheme.typography.bodyLarge, color = MasBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.Search, contentDescription = "Search $label", tint = MasTextMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun VehicleChoiceCard(
    title: String,
    subtitle: String,
    drawableRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(if (selected) 2.5.dp else 1.dp, if (selected) MasBlack else MasBorderGrey, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) MasYellowSoft else MasWhite
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = drawableRes,
                contentDescription = title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = MasBlack, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MasTextMuted)
        }
    }
}

@Composable
private fun PaymentChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.5.dp, if (selected) MasBlack else MasBorderGrey, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) MasBlack else MasLightGrey
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) MasYellow else MasBlack, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) MasWhite else MasBlack)
        }
    }
}

@Composable
private fun LocationSearchDialog(
    title: String,
    results: List<GeoPointInfo>,
    onQueryChanged: (String) -> Unit,
    onSelect: (GeoPointInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search $title") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        onQueryChanged(it)
                    },
                    placeholder = { Text("Area, mall, road in Pakistan") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(results) { item ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(item) },
                            color = MasLightGrey
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Place, contentDescription = null, tint = MasGreenDark, modifier = Modifier.size(18.dp))
                                Text(item.address, style = MaterialTheme.typography.bodyMedium, color = MasBlack)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PassengerHistoryView(
    rides: List<Ride>,
    onBack: () -> Unit,
    onInspectRide: (Ride) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", tint = MasBlack)
            }
            Text("Ride History (${rides.size})", style = MaterialTheme.typography.headlineMedium, color = MasBlack)
        }
        if (rides.isEmpty()) {
            Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
                Text("No rides booked yet. Your confirmed trips and route history will appear here.", modifier = Modifier.padding(20.dp), color = MasTextMuted)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(rides, key = { it.id }) { ride ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onInspectRide(ride) },
                        color = MasWhite
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ride.rideCode} · ${ride.vehicleCategory}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                MasStatusPill(
                                    label = ride.statusEnum.name,
                                    containerColor = when (ride.statusEnum) {
                                        RideStatus.COMPLETED -> MasGreenSoft
                                        RideStatus.CANCELLED -> MasError.copy(alpha = 0.14f)
                                        else -> MasInfoSoft
                                    },
                                    contentColor = when (ride.statusEnum) {
                                        RideStatus.COMPLETED -> MasGreenDark
                                        RideStatus.CANCELLED -> MasError
                                        else -> MasInfo
                                    }
                                )
                            }
                            Text("Pickup: ${ride.pickupAddress}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Drop: ${ride.destinationAddress}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "Fare: ${formatPkr(if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr)} · ${ride.paymentMethod}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MasBlack
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RideDetailDialog(ride: Ride, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ride ${ride.rideCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status: ${ride.statusEnum.name}", fontWeight = FontWeight.Bold)
                Text("Passenger: ${ride.passengerName} (${ride.passengerPhone})")
                Text("Driver: ${ride.driverName.ifBlank { "Unassigned" }} ${ride.driverVehicleReg}")
                Text("Pickup: ${ride.pickupAddress}\n(${ride.pickupLat}, ${ride.pickupLng})")
                Text("Destination: ${ride.destinationAddress}\n(${ride.destinationLat}, ${ride.destinationLng})")
                Text("Distance: ${ride.distanceKm} km · Est: ${ride.estimatedMinutes} min")
                Text("Fare: ${formatPkr(if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr)}")
                Text("Commission (${ride.commissionRateSnapshot}%): ${formatPkr(ride.commissionAmountPkr)}")
                Text("Driver Earning: ${formatPkr(ride.driverEarningPkr)}")
                Text("Payment: ${ride.paymentMethod} (${ride.paymentStatus})")
                if (ride.cancellationReason.isNotBlank()) Text("Cancellation: ${ride.cancellationReason}", color = MasError)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
