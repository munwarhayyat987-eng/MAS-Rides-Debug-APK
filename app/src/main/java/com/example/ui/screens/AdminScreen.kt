package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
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
import com.example.data.model.AccountStatus
import com.example.data.model.AdminLog
import com.example.data.model.AppSettings
import com.example.data.model.DriverPayment
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.Ride
import com.example.data.model.RideStatus
import com.example.data.model.SettlementMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.UserProfile
import com.example.data.model.formatPkr
import com.example.ui.components.MasPrimaryButton
import com.example.ui.components.MasStatusPill
import com.example.ui.components.MetricCard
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

private enum class AdminSection(val label: String) {
    OVERVIEW("Overview"),
    DRIVERS("Drivers"),
    RIDES("Rides & Users"),
    PAYMENTS("Payments"),
    SETTINGS("Settings")
}

@Composable
fun AdminScreen(
    settings: AppSettings,
    users: List<UserProfile>,
    drivers: List<DriverProfile>,
    rides: List<Ride>,
    payments: List<DriverPayment>,
    logs: List<AdminLog>,
    isBusy: Boolean,
    onUpdateDriverStatus: (DriverProfile, DriverVerificationStatus, String) -> Unit,
    onUpdateUserStatus: (UserProfile, AccountStatus) -> Unit,
    onRecordPayment: (DriverProfile, Long, SettlementMethod, String, String) -> Unit,
    onVerifyPendingPayment: (DriverPayment, Boolean) -> Unit,
    onSaveSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    var section by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var rejectDriverDialog by remember { mutableStateOf<DriverProfile?>(null) }
    var recordPaymentDriver by remember { mutableStateOf<DriverProfile?>(null) }
    var inspectRide by remember { mutableStateOf<Ride?>(null) }
    var rideFilter by remember { mutableStateOf("ALL") }
    var searchQuery by remember { mutableStateOf("") }

    val completedRides = remember(rides) { rides.filter { it.statusEnum == RideStatus.COMPLETED } }
    val cancelledRides = remember(rides) { rides.filter { it.statusEnum == RideStatus.CANCELLED } }
    val totalGrossRevenue = remember(completedRides) { completedRides.sumOf { if (it.agreedFarePkr > 0) it.agreedFarePkr else it.proposedFarePkr } }
    val totalCommission = remember(completedRides) { completedRides.sumOf { it.commissionAmountPkr } }
    val paidCommission = remember(drivers) { drivers.sumOf { it.paidCommissionPkr } }
    val remainingCommission = (totalCommission - paidCommission).coerceAtLeast(0L)
    val pendingApprovals = remember(drivers) { drivers.count { it.verificationEnum in listOf(DriverVerificationStatus.SUBMITTED, DriverVerificationStatus.PENDING_VERIFICATION, DriverVerificationStatus.UNDER_REVIEW) } }
    val onlineDrivers = remember(drivers) { drivers.count { it.online && it.verificationEnum == DriverVerificationStatus.APPROVED } }

    val bannerPainter = if (LocalInspectionMode.current) painterResource(R.drawable.img_admin_banner) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Admin Hero Banner with generated futuristic route artwork
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MasBlack)
        ) {
            AsyncImage(
                model = R.drawable.img_admin_banner,
                contentDescription = "Super Admin Command Center",
                placeholder = bannerPainter,
                error = bannerPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to MasBlack.copy(alpha = 0.92f),
                            0.65f to MasBlack.copy(alpha = 0.55f),
                            1.0f to Color.Transparent
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MasStatusPill("SUPER ADMIN · OWNER", MasYellow, MasBlack, Icons.Rounded.Shield)
                Text("Command Center", style = MaterialTheme.typography.headlineMedium, color = MasWhite)
                Text(
                    "Commission ${settings.commissionPercent}% · ${if (settings.emergencyStop) "EMERGENCY STOP" else "Live"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (settings.emergencyStop) MasError else MasGreen
                )
            }
        }

        // Scrollable Admin Navigation Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AdminSection.entries.forEach { sec ->
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { section = sec }
                        .testTag("admin_tab_${sec.name.lowercase()}"),
                    color = if (section == sec) MasBlack else MasWhite
                ) {
                    Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = sec.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (section == sec) MasYellow else MasTextMuted
                        )
                    }
                }
            }
        }

        when (section) {
            AdminSection.OVERVIEW -> {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Total Revenue", formatPkr(totalGrossRevenue), Modifier.weight(1f), accentColor = MasGreen, dark = true)
                    MetricCard("Total Commission", formatPkr(totalCommission), Modifier.weight(1f), "${settings.commissionPercent}% default", accentColor = MasYellow, dark = true)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Paid Commission", formatPkr(paidCommission), Modifier.weight(1f), accentColor = MasGreen)
                    MetricCard("Outstanding", formatPkr(remainingCommission), Modifier.weight(1f), accentColor = MasError)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Passengers", "${users.count { it.role != "DRIVER" }}", Modifier.weight(1f), accentColor = MasBlack)
                    MetricCard("Drivers Online", "$onlineDrivers / ${drivers.size}", Modifier.weight(1f), "$pendingApprovals pending", accentColor = MasGreen)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard("Completed Rides", "${completedRides.size}", Modifier.weight(1f), "of ${rides.size} total", accentColor = MasGreen)
                    MetricCard("Cancelled Rides", "${cancelledRides.size}", Modifier.weight(1f), "0% fee applied", accentColor = MasWarning)
                }

                // Emergency Stop Quick Control
                Surface(modifier = Modifier.fillMaxWidth(), color = if (settings.emergencyStop) MasError.copy(alpha = 0.14f) else MasWhite, shape = RoundedCornerShape(18.dp)) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Emergency Booking Stop", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                            Text("Instantly pauses all new passenger ride requests platform-wide.", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                        }
                        Switch(
                            checked = settings.emergencyStop,
                            onCheckedChange = { stop -> onSaveSettings(settings.copy(emergencyStop = stop)) },
                            colors = SwitchDefaults.colors(checkedTrackColor = MasError, checkedThumbColor = MasWhite),
                            modifier = Modifier.testTag("admin_emergency_stop_switch")
                        )
                    }
                }

                // Share CSV Financial Summary
                OutlinedButton(
                    onClick = {
                        val csv = buildString {
                            appendLine("RideCode,Vehicle,Status,FarePKR,CommissionRate,CommissionPKR,DriverEarningPKR,PaymentMethod")
                            rides.forEach {
                                val fare = if (it.agreedFarePkr > 0) it.agreedFarePkr else it.proposedFarePkr
                                appendLine("${it.rideCode},${it.vehicleCategory},${it.status},$fare,${it.commissionRateSnapshot},${it.commissionAmountPkr},${it.driverEarningPkr},${it.paymentMethod}")
                            }
                        }
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "MAS Rides Financial Report")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(Intent.createChooser(share, "Export MAS Rides Report"))
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Export Rides & Commission CSV Report")
                }

                Text("Recent Audit Logs (${logs.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                logs.take(6).forEach { log ->
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(12.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(log.action, style = MaterialTheme.typography.labelLarge, color = MasBlack)
                            Text(log.details, style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                        }
                    }
                }
            }

            AdminSection.DRIVERS -> {
                Text("Driver KYC & Financials (${drivers.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                if (drivers.isEmpty()) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                        Text("No driver registrations yet. Switch to Driver mode to submit a KYC profile.", modifier = Modifier.padding(18.dp), color = MasTextMuted)
                    }
                } else {
                    drivers.forEach { driver ->
                        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${driver.fullName} · ${driver.vehicleCategory}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                        Text("${driver.vehicleModel} (${driver.vehicleRegNumber}) · ${driver.phoneNumber}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                                        Text("CNIC: ${driver.cnicNumber} · Lic: ${driver.licenseNumber}", style = MaterialTheme.typography.labelSmall, color = MasTextMuted)
                                    }
                                    MasStatusPill(
                                        label = driver.verificationEnum.name,
                                        containerColor = when (driver.verificationEnum) {
                                            DriverVerificationStatus.APPROVED -> MasGreenSoft
                                            DriverVerificationStatus.REJECTED, DriverVerificationStatus.BLOCKED, DriverVerificationStatus.SUSPENDED -> MasError.copy(alpha = 0.14f)
                                            else -> MasWarningSoft
                                        },
                                        contentColor = when (driver.verificationEnum) {
                                            DriverVerificationStatus.APPROVED -> MasGreenDark
                                            DriverVerificationStatus.REJECTED, DriverVerificationStatus.BLOCKED, DriverVerificationStatus.SUSPENDED -> MasError
                                            else -> MasWarning
                                        }
                                    )
                                }
                                HorizontalDivider(color = MasLightGrey)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Rides: ${driver.completedRides}/${driver.totalRides}", style = MaterialTheme.typography.labelMedium)
                                    Text("Comm: ${formatPkr(driver.totalCommissionPkr)}", style = MaterialTheme.typography.labelMedium)
                                    Text("Paid: ${formatPkr(driver.paidCommissionPkr)}", style = MaterialTheme.typography.labelMedium, color = MasGreenDark)
                                    Text("Due: ${formatPkr(driver.remainingCommissionPkr)}", style = MaterialTheme.typography.labelMedium, color = MasError)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (driver.verificationEnum != DriverVerificationStatus.APPROVED) {
                                        MasPrimaryButton(
                                            text = "Approve",
                                            onClick = { onUpdateDriverStatus(driver, DriverVerificationStatus.APPROVED, "") },
                                            containerColor = MasGreen,
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            testTag = "admin_approve_driver_button"
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = { onUpdateDriverStatus(driver, DriverVerificationStatus.SUSPENDED, "Suspended by Admin") },
                                            modifier = Modifier.weight(1f).height(48.dp),
                                            shape = RoundedCornerShape(12.dp)
                                        ) { Text("Suspend", color = MasError) }
                                    }
                                    OutlinedButton(
                                        onClick = { rejectDriverDialog = driver },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Reject", color = MasError) }
                                    OutlinedButton(
                                        onClick = { recordPaymentDriver = driver },
                                        modifier = Modifier.weight(1.2f).height(48.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) { Text("Record Pay", color = MasBlack, maxLines = 1) }
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.RIDES -> {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search ride code, passenger, driver...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("ALL", "REQUESTED", "STARTED", "COMPLETED", "CANCELLED").forEach { f ->
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { rideFilter = f },
                            color = if (rideFilter == f) MasYellow else MasWhite
                        ) {
                            Box(Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                                Text(f, style = MaterialTheme.typography.labelLarge, color = MasBlack)
                            }
                        }
                    }
                }

                val filteredRides = rides.filter { r ->
                    (rideFilter == "ALL" || r.status == rideFilter) &&
                        (searchQuery.isBlank() ||
                            r.rideCode.contains(searchQuery, true) ||
                            r.passengerName.contains(searchQuery, true) ||
                            r.driverName.contains(searchQuery, true))
                }
                Text("Rides (${filteredRides.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                filteredRides.forEach { ride ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { inspectRide = ride },
                        color = MasWhite
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ride.rideCode} · ${ride.vehicleCategory}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                Text(formatPkr(if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr), fontWeight = FontWeight.Bold)
                            }
                            Text("${ride.passengerName} → ${ride.driverName.ifBlank { "Awaiting driver" }}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                            Text("Status: ${ride.status} · Fee: ${formatPkr(ride.commissionAmountPkr)} (${ride.commissionRateSnapshot}%)", style = MaterialTheme.typography.labelSmall, color = MasGreenDark)
                        }
                    }
                }

                Text("Users (${users.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                users.forEach { u ->
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${u.fullName} (${u.role})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                Text("${u.phoneNumber} · ${u.accountStatus}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
                            }
                            OutlinedButton(
                                onClick = {
                                    val next = if (u.statusEnum == AccountStatus.ACTIVE) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
                                    onUpdateUserStatus(u, next)
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (u.statusEnum == AccountStatus.ACTIVE) "Suspend" else "Activate")
                            }
                        }
                    }
                }
            }

            AdminSection.PAYMENTS -> {
                Text("Driver Commission Payments (${payments.size})", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                if (payments.isEmpty()) {
                    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                        Text("No settlement records yet.", modifier = Modifier.padding(18.dp), color = MasTextMuted)
                    }
                } else {
                    payments.forEach { p ->
                        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("${p.driverName} · ${formatPkr(p.amountPkr)}", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                                        Text("${p.methodEnum.label} · Ref: ${p.reference}", style = MaterialTheme.typography.bodyMedium, color = MasTextMuted)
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
                                if (p.statusEnum == SettlementStatus.PENDING) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = { onVerifyPendingPayment(p, false) },
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) { Text("Reject", color = MasError) }
                                        MasPrimaryButton(
                                            text = "Verify & Credit",
                                            onClick = { onVerifyPendingPayment(p, true) },
                                            containerColor = MasGreen,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.SETTINGS -> {
                DynamicAppSettingsEditor(
                    initial = settings,
                    isBusy = isBusy,
                    onSave = onSaveSettings
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    rejectDriverDialog?.let { driver ->
        var reason by remember { mutableStateOf("CNIC or vehicle document unclear. Please re-upload.") }
        AlertDialog(
            onDismissRequest = { rejectDriverDialog = null },
            title = { Text("Reject ${driver.fullName}") },
            text = {
                OutlinedTextField(reason, { reason = it }, label = { Text("Rejection reason") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateDriverStatus(driver, DriverVerificationStatus.REJECTED, reason)
                    rejectDriverDialog = null
                }) { Text("Reject Driver", color = MasError, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { rejectDriverDialog = null }) { Text("Cancel") } }
        )
    }

    recordPaymentDriver?.let { driver ->
        var amtText by remember { mutableStateOf(driver.remainingCommissionPkr.coerceAtLeast(100L).toString()) }
        var refText by remember { mutableStateOf("CASH-${System.currentTimeMillis() % 100000}") }
        var method by remember { mutableStateOf(SettlementMethod.CASH_SETTLEMENT) }
        AlertDialog(
            onDismissRequest = { recordPaymentDriver = null },
            title = { Text("Record Verified Payment · ${driver.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remaining commission: ${formatPkr(driver.remainingCommissionPkr)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(amtText, { amtText = it.filter(Char::isDigit) }, label = { Text("Amount (PKR)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(refText, { refText = it }, label = { Text("Receipt / Reference") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val amt = amtText.toLongOrNull() ?: 0L
                    if (amt > 0) onRecordPayment(driver, amt, method, refText, "Verified by Super Admin")
                    recordPaymentDriver = null
                }) { Text("Verify & Mark Paid", fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { recordPaymentDriver = null }) { Text("Cancel") } }
        )
    }

    inspectRide?.let { RideDetailDialog(it) { inspectRide = null } }
}

@Composable
private fun DynamicAppSettingsEditor(
    initial: AppSettings,
    isBusy: Boolean,
    onSave: (AppSettings) -> Unit
) {
    var draft by remember(initial) { mutableStateOf(initial) }
    var commissionText by remember(initial) { mutableStateOf(initial.commissionPercent.toString()) }
    var minFareText by remember(initial) { mutableStateOf(initial.minFarePkr.toString()) }
    var maxFareText by remember(initial) { mutableStateOf(initial.maxFarePkr.toString()) }
    var bikeKmText by remember(initial) { mutableStateOf(initial.bikePerKmPkr.toString()) }
    var autoKmText by remember(initial) { mutableStateOf(initial.autoPerKmPkr.toString()) }

    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Branding & Announcements", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            OutlinedTextField(draft.appName, { draft = draft.copy(appName = it) }, label = { Text("App Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(draft.tagline, { draft = draft.copy(tagline = it) }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(draft.announcementText, { draft = draft.copy(announcementText = it) }, label = { Text("Live Announcement Banner") }, modifier = Modifier.fillMaxWidth())
            SettingSwitchRow("Show Announcement Banner", draft.bannerVisible) { draft = draft.copy(bannerVisible = it) }
        }
    }

    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Commission & Fare Rules", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            OutlinedTextField(
                commissionText,
                { commissionText = it },
                label = { Text("Default Commission % (applies to new rides only)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("settings_commission_input"),
                singleLine = true
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(minFareText, { minFareText = it.filter(Char::isDigit) }, label = { Text("Min Fare PKR") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(maxFareText, { maxFareText = it.filter(Char::isDigit) }, label = { Text("Max Fare PKR") }, modifier = Modifier.weight(1f), singleLine = true)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(bikeKmText, { bikeKmText = it.filter(Char::isDigit) }, label = { Text("Bike Rs/km") }, modifier = Modifier.weight(1f), singleLine = true)
                OutlinedTextField(autoKmText, { autoKmText = it.filter(Char::isDigit) }, label = { Text("Auto Rs/km") }, modifier = Modifier.weight(1f), singleLine = true)
            }
        }
    }

    Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Platform Operations & Controls", style = MaterialTheme.typography.titleMedium, color = MasBlack)
            SettingSwitchRow("New Ride Bookings Enabled", draft.bookingsEnabled) { draft = draft.copy(bookingsEnabled = it) }
            SettingSwitchRow("Bike Category Enabled", draft.bikeEnabled) { draft = draft.copy(bikeEnabled = it) }
            SettingSwitchRow("Auto Rickshaw Enabled", draft.autoEnabled) { draft = draft.copy(autoEnabled = it) }
            SettingSwitchRow("Passenger Registration", draft.passengerRegistrationEnabled) { draft = draft.copy(passengerRegistrationEnabled = it) }
            SettingSwitchRow("Driver Registration", draft.driverRegistrationEnabled) { draft = draft.copy(driverRegistrationEnabled = it) }
            SettingSwitchRow("Maintenance Mode", draft.maintenanceMode) { draft = draft.copy(maintenanceMode = it) }
            SettingSwitchRow("Emergency Stop", draft.emergencyStop) { draft = draft.copy(emergencyStop = it) }
            OutlinedTextField(draft.serviceCities, { draft = draft.copy(serviceCities = it) }, label = { Text("Active Service Cities") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(draft.operatingHours, { draft = draft.copy(operatingHours = it) }, label = { Text("Operating Hours") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
    }

    MasPrimaryButton(
        text = "Publish Dynamic Settings Live",
        icon = Icons.Rounded.Save,
        isLoading = isBusy,
        containerColor = MasGreen,
        onClick = {
            onSave(
                draft.copy(
                    commissionPercent = (commissionText.toDoubleOrNull() ?: 15.0).coerceIn(0.0, 60.0),
                    minFarePkr = (minFareText.toLongOrNull() ?: 100L).coerceAtLeast(10L),
                    maxFarePkr = (maxFareText.toLongOrNull() ?: 15000L).coerceAtLeast(minFareText.toLongOrNull() ?: 100L),
                    bikePerKmPkr = (bikeKmText.toLongOrNull() ?: 25L).coerceAtLeast(1L),
                    autoPerKmPkr = (autoKmText.toLongOrNull() ?: 45L).coerceAtLeast(1L)
                )
            )
        },
        modifier = Modifier.fillMaxWidth(),
        testTag = "save_admin_settings_button"
    )
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MasBlack, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MasBlack, checkedTrackColor = MasGreen)
        )
    }
}
