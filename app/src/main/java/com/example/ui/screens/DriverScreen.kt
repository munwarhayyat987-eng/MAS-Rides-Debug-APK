package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.CommissionCalculator
import com.example.data.model.CommissionTransaction
import com.example.data.model.DriverPayment
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.SettlementMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.UserProfile
import com.example.data.model.VehicleCategory
import com.example.data.model.formatPkr
import com.example.ui.components.CommissionBreakdownCard
import com.example.ui.components.MasPrimaryButton
import com.example.ui.components.MasStatusPill
import com.example.ui.components.MetricCard
import com.example.ui.components.NoticeBanner
import com.example.ui.strings.MasStrings
import com.example.ui.theme.MasBlack
import com.example.ui.theme.MasError
import com.example.ui.theme.MasGreen
import com.example.ui.theme.MasGreenDark
import com.example.ui.theme.MasGreenSoft
import com.example.ui.theme.MasLightGrey
import com.example.ui.theme.MasTextMuted
import com.example.ui.theme.MasWarning
import com.example.ui.theme.MasWarningSoft
import com.example.ui.theme.MasWhite
import com.example.ui.theme.MasYellow

private enum class DriverTab { DISPATCH, LEDGER }

@Composable
fun DriverScreen(
    strings: MasStrings,
    userProfile: UserProfile,
    driverProfile: DriverProfile?,
    settings: AppSettings,
    openRequests: List<Ride>,
    driverRides: List<Ride>,
    commissions: List<CommissionTransaction>,
    payments: List<DriverPayment>,
    rejectedRideIds: Set<String>,
    isBusy: Boolean,
    onRegisterDriver: (
        fullName: String, phone: String, cnicNumber: String, cnicFront: String, cnicBack: String,
        licenseNumber: String, licenseFront: String, licenseBack: String, licenseExpiry: String,
        category: VehicleCategory, regNumber: String, model: String, color: String,
        vehicleDoc: String, front: String, rear: String, side: String
    ) -> Unit,
    onToggleOnline: (DriverProfile, Boolean) -> Unit,
    onAcceptRide: (Ride, DriverProfile) -> Unit,
    onCounterOffer: (Ride, DriverProfile, Long) -> Unit,
    onRejectRequest: (String) -> Unit,
    onAdvanceRideStatus: (Ride, RideStatus, Double, Double) -> Unit,
    onCompleteRide: (Ride, DriverProfile, Long) -> Unit,
    onCancelRide: (Ride, String) -> Unit,
    onSubmitPaymentProof: (DriverProfile, Long, SettlementMethod, String, String) -> Unit
) {
    // Not registered yet or rejected -> show KYC form
    if (driverProfile == null || driverProfile.verificationEnum == DriverVerificationStatus.REJECTED) {
        DriverRegistrationForm(
            userProfile = userProfile,
            existingDriver = driverProfile,
            isBusy = isBusy,
            onSubmit = onRegisterDriver
        )
        return
    }

    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(DriverTab.DISPATCH) }
    var counterOfferRide by remember { mutableStateOf<Ride?>(null) }
    var showPaymentDialog by remember { mutableStateOf(false) }

    val activeRide = remember(driverRides) {
        driverRides.firstOrNull {
            it.statusEnum in listOf(RideStatus.DRIVER_ASSIGNED, RideStatus.DRIVER_ARRIVING, RideStatus.STARTED)
        }
    }
    val matchingRequests = remember(openRequests, rejectedRideIds, driverProfile.vehicleCategory) {
        openRequests.filter { it.id !in rejectedRideIds && it.vehicleCategory == driverProfile.vehicleCategory }
    }
    val isApproved = driverProfile.verificationEnum == DriverVerificationStatus.APPROVED

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Driver Header & Online Toggle
        Surface(modifier = Modifier.fillMaxWidth(), color = MasBlack, shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(driverProfile.fullName, style = MaterialTheme.typography.titleLarge, color = MasWhite)
                        Text(
                            "${driverProfile.vehicleModel} · ${driverProfile.vehicleRegNumber}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFB5B5BD)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (driverProfile.online) strings.goOnline else strings.offline,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (driverProfile.online) MasGreen else Color(0xFFA0A0A8)
                        )
                        Switch(
                            checked = driverProfile.online,
                            enabled = isApproved && !isBusy,
                            onCheckedChange = { onToggleOnline(driverProfile, it) },
                            modifier = Modifier.testTag("driver_online_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MasBlack,
                                checkedTrackColor = MasGreen
                            )
                        )
                    }
                }

                // Verification status badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MasStatusPill(
                        label = driverProfile.verificationEnum.name.replace('_', ' '),
                        containerColor = when (driverProfile.verificationEnum) {
                            DriverVerificationStatus.APPROVED -> MasGreen
                            DriverVerificationStatus.SUSPENDED, DriverVerificationStatus.BLOCKED -> MasError
                            else -> MasYellow
                        },
                        contentColor = if (driverProfile.verificationEnum in listOf(DriverVerificationStatus.SUSPENDED, DriverVerificationStatus.BLOCKED)) MasWhite else MasBlack,
                        icon = if (isApproved) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassTop
                    )
                    Text(
                        text = "Commission: ${settings.commissionPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MasYellow
                    )
                }
            }
        }

        if (!isApproved) {
            NoticeBanner(
                text = "Your account status is ${driverProfile.verificationEnum.name.replace('_', ' ')}. Only Admin-approved drivers can go online and accept rides.",
                isWarning = driverProfile.verificationEnum !in listOf(DriverVerificationStatus.SUSPENDED, DriverVerificationStatus.BLOCKED),
                isError = driverProfile.verificationEnum in listOf(DriverVerificationStatus.SUSPENDED, DriverVerificationStatus.BLOCKED)
            )
        }

        // KPI Grid
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(strings.todayEarnings, formatPkr(driverProfile.totalEarningsPkr), Modifier.weight(1f), accentColor = MasGreen)
            MetricCard(strings.pendingCommission, formatPkr(driverProfile.remainingCommissionPkr), Modifier.weight(1f), accentColor = MasYellow)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricCard(strings.totalRides, "${driverProfile.totalRides}", Modifier.weight(1f), accentColor = MasBlack)
            MetricCard(strings.completedRides, "${driverProfile.completedRides}", Modifier.weight(1f), accentColor = MasGreen)
        }

        // Sub-tabs
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DriverTabChip("Dispatch", activeTab == DriverTab.DISPATCH, { activeTab = DriverTab.DISPATCH }, Modifier.weight(1f))
            DriverTabChip("Financial Ledger", activeTab == DriverTab.LEDGER, { activeTab = DriverTab.LEDGER }, Modifier.weight(1f))
        }

        if (activeTab == DriverTab.DISPATCH) {
            if (activeRide != null) {
                ActiveDriverRideCard(
                    ride = activeRide,
                    driver = driverProfile,
                    isBusy = isBusy,
                    strings = strings,
                    onNavigate = { lat, lng ->
                        val navUri = Uri.parse("google.navigation:q=$lat,$lng")
                        val intent = Intent(Intent.ACTION_VIEW, navUri).setPackage("com.google.android.apps.maps")
                        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
                    },
                    onAdvance = { next ->
                        val lat = if (next == RideStatus.STARTED) activeRide.pickupLat else driverProfile.currentLat
                        val lng = if (next == RideStatus.STARTED) activeRide.pickupLng else driverProfile.currentLng
                        onAdvanceRideStatus(activeRide, next, lat, lng)
                    },
                    onComplete = {
                        onCompleteRide(activeRide, driverProfile, activeRide.estimatedMinutes.coerceAtLeast(10L))
                    },
                    onCancel = { onCancelRide(activeRide, "Driver cancelled before pickup") }
                )
            } else {
                Text(
                    text = "Incoming ${driverProfile.vehicleCategory} Requests (${matchingRequests.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MasBlack
                )
                if (!driverProfile.online) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                        Text(
                            text = if (isApproved) "Toggle Online above to start receiving ride requests." else "Waiting for Admin KYC verification.",
                            modifier = Modifier.padding(18.dp),
                            color = MasTextMuted
                        )
                    }
                } else if (matchingRequests.isEmpty()) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                        Text("You're online! New ride requests will appear here live.", modifier = Modifier.padding(18.dp), color = MasTextMuted)
                    }
                } else {
                    matchingRequests.forEach { ride ->
                        val split = CommissionCalculator.split(ride.proposedFarePkr, settings.commissionPercent)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MasWhite,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 2.dp
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${ride.passengerName} · ${ride.rideCode}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                    Text(formatPkr(ride.proposedFarePkr), style = MaterialTheme.typography.headlineMedium, color = MasGreenDark)
                                }
                                Text("Pickup: ${ride.pickupAddress}", style = MaterialTheme.typography.bodyMedium, color = MasBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Drop: ${ride.destinationAddress}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "You earn ${formatPkr(split.driverEarningPkr)} · MAS Fee ${formatPkr(split.commissionPkr)} (${settings.commissionPercent}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MasTextMuted
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { onRejectRequest(ride.id) },
                                        modifier = Modifier.weight(0.8f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(strings.reject, color = MasError, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        onClick = { counterOfferRide = ride },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Counter", color = MasBlack, maxLines = 1)
                                    }
                                    MasPrimaryButton(
                                        text = strings.accept,
                                        onClick = { onAcceptRide(ride, driverProfile) },
                                        isLoading = isBusy,
                                        containerColor = MasGreen,
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        testTag = "driver_accept_ride_button"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Financial Ledger Tab
            CommissionBreakdownCard(
                grossFarePkr = driverProfile.totalGrossFarePkr,
                commissionPercent = settings.commissionPercent,
                commissionPkr = driverProfile.totalCommissionPkr,
                driverEarningPkr = driverProfile.totalEarningsPkr
            )

            Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Commission Settlement Summary", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total Commission", color = MasTextMuted)
                        Text(formatPkr(driverProfile.totalCommissionPkr), fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Paid Commission", color = MasTextMuted)
                        Text(formatPkr(driverProfile.paidCommissionPkr), fontWeight = FontWeight.Bold, color = MasGreenDark)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining Due", color = MasTextMuted)
                        Text(formatPkr(driverProfile.remainingCommissionPkr), fontWeight = FontWeight.Bold, color = MasError)
                    }
                    Spacer(Modifier.height(4.dp))
                    MasPrimaryButton(
                        text = "Submit Commission Payment Proof",
                        icon = Icons.Rounded.Payments,
                        onClick = { showPaymentDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "driver_submit_payment_button"
                    )
                }
            }

            Text("Ride Commission Records (${commissions.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            if (commissions.isEmpty()) {
                Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(14.dp)) {
                    Text("Completed rides automatically log an immutable commission snapshot here.", modifier = Modifier.padding(16.dp), color = MasTextMuted)
                }
            } else {
                commissions.forEach { tx ->
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(tx.rideCode, style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                Text("Fare ${formatPkr(tx.grossFarePkr)} · Rate ${tx.commissionRateSnapshot}%", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Fee ${formatPkr(tx.commissionAmountPkr)}", style = MaterialTheme.typography.labelLarge, color = MasError)
                                Text("Net ${formatPkr(tx.driverEarningPkr)}", style = MaterialTheme.typography.labelSmall, color = MasGreenDark)
                            }
                        }
                    }
                }
            }

            Text("Payment History (${payments.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            payments.forEach { p ->
                Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${formatPkr(p.amountPkr)} · ${p.methodEnum.label}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                            Text("Ref: ${p.reference}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                        }
                        MasStatusPill(
                            label = p.statusEnum.name,
                            containerColor = when (p.statusEnum) {
                                SettlementStatus.VERIFIED -> MasGreenSoft
                                SettlementStatus.REJECTED -> MasError.copy(alpha = 0.14f)
                                SettlementStatus.PENDING -> MasWarningSoft
                            },
                            contentColor = when (p.statusEnum) {
                                SettlementStatus.VERIFIED -> MasGreenDark
                                SettlementStatus.REJECTED -> MasError
                                SettlementStatus.PENDING -> MasWarning
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    counterOfferRide?.let { r ->
        var offerText by remember { mutableStateOf((r.proposedFarePkr + 50L).toString()) }
        AlertDialog(
            onDismissRequest = { counterOfferRide = null },
            title = { Text("Send Counter-Offer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Passenger proposed ${formatPkr(r.proposedFarePkr)}. Enter your fare in PKR:")
                    OutlinedTextField(
                        value = offerText,
                        onValueChange = { offerText = it.filter(Char::isDigit) },
                        label = { Text("Your Offer (PKR)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val fare = offerText.toLongOrNull() ?: r.proposedFarePkr
                    onCounterOffer(r, driverProfile, fare)
                    counterOfferRide = null
                }) { Text("Send Offer", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { counterOfferRide = null }) { Text("Cancel") }
            }
        )
    }

    if (showPaymentDialog) {
        var amtText by remember { mutableStateOf(driverProfile.remainingCommissionPkr.coerceAtLeast(100L).toString()) }
        var refText by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(SettlementMethod.JAZZCASH) }
        AlertDialog(
            onDismissRequest = { showPaymentDialog = false },
            title = { Text("Submit Commission Settlement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Admin must verify before your balance decreases.", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                    OutlinedTextField(amtText, { amtText = it.filter(Char::isDigit) }, label = { Text("Amount (PKR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(refText, { refText = it }, label = { Text("Transaction Ref / Receipt ID") }, singleLine = true)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SettlementMethod.CASH_SETTLEMENT, SettlementMethod.JAZZCASH, SettlementMethod.EASYPAISA).forEach { m ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { method = m },
                                color = if (method == m) MasYellow else MasLightGrey
                            ) {
                                Box(Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(m.label.substringBefore(" "), style = MaterialTheme.typography.labelSmall, color = MasBlack)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = amtText.toLongOrNull() ?: 0L
                    if (amt > 0) onSubmitPaymentProof(driverProfile, amt, method, refText, "Submitted by driver")
                    showPaymentDialog = false
                }) { Text("Submit Proof", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showPaymentDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ActiveDriverRideCard(
    ride: Ride,
    driver: DriverProfile,
    isBusy: Boolean,
    strings: MasStrings,
    onNavigate: (Double, Double) -> Unit,
    onAdvance: (RideStatus) -> Unit,
    onComplete: () -> Unit,
    onCancel: () -> Unit
) {
    val fare = if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr
    val split = CommissionCalculator.split(fare, ride.commissionRateSnapshot)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CommissionBreakdownCard(fare, split.ratePercent, split.commissionPkr, split.driverEarningPkr)
        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${ride.rideCode} · ${ride.passengerName}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                    MasStatusPill(ride.statusEnum.name.replace('_', ' '), MasYellow, MasBlack)
                }
                Text("Pickup: ${ride.pickupAddress}", style = MaterialTheme.typography.bodyMedium, color = MasBlack)
                Text("Drop-off: ${ride.destinationAddress}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)

                val navLat = if (ride.statusEnum == RideStatus.STARTED) ride.destinationLat else ride.pickupLat
                val navLng = if (ride.statusEnum == RideStatus.STARTED) ride.destinationLng else ride.pickupLng
                OutlinedButton(
                    onClick = { onNavigate(navLat, navLng) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Navigation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (ride.statusEnum == RideStatus.STARTED) "Navigate to Destination" else "Navigate to Pickup")
                }

                when (ride.statusEnum) {
                    RideStatus.DRIVER_ASSIGNED -> {
                        MasPrimaryButton(
                            text = strings.arrivedPickup,
                            onClick = { onAdvance(RideStatus.DRIVER_ARRIVING) },
                            isLoading = isBusy,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    RideStatus.DRIVER_ARRIVING -> {
                        MasPrimaryButton(
                            text = strings.startRide,
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onAdvance(RideStatus.STARTED) },
                            isLoading = isBusy,
                            containerColor = MasGreen,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "driver_start_ride_button"
                        )
                    }
                    RideStatus.STARTED -> {
                        MasPrimaryButton(
                            text = strings.completeRide,
                            icon = Icons.Rounded.CheckCircle,
                            onClick = onComplete,
                            isLoading = isBusy,
                            containerColor = MasGreen,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "driver_complete_ride_button"
                        )
                    }
                    else -> Unit
                }

                if (ride.statusEnum != RideStatus.STARTED) {
                    TextButton(onClick = onCancel, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(strings.cancelRide, color = MasError)
                    }
                }
            }
        }
    }
}

@Composable
private fun DriverTabChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) MasBlack else MasWhite
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) MasYellow else MasTextMuted)
        }
    }
}
