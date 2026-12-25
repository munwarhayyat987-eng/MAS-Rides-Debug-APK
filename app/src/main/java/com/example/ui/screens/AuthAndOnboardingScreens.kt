package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.ElectricRickshaw
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppSettings
import com.example.data.model.DriverProfile
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleCategory
import com.example.data.model.isValidPakistanPhone
import com.example.data.model.normalizePakistanPhone
import com.example.data.repository.onGoogleSignInClicked
import com.example.ui.components.MasBrandBadge
import com.example.ui.components.MasPrimaryButton
import com.example.ui.components.MasStatusPill
import com.example.ui.components.NoticeBanner
import com.example.ui.components.PhotoPickerTile
import com.example.ui.theme.MasBlack
import com.example.ui.theme.MasBorderGrey
import com.example.ui.theme.MasError
import com.example.ui.theme.MasGreen
import com.example.ui.theme.MasGreenSoft
import com.example.ui.theme.MasLightGrey
import com.example.ui.theme.MasTextMuted
import com.example.ui.theme.MasWhite
import com.example.ui.theme.MasYellow
import com.example.ui.theme.MasYellowSoft

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val heroPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_splash_hero)
    } else null

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MasBlack)
    ) {
        AsyncImage(
            model = R.drawable.img_splash_hero,
            contentDescription = "MAS Rides Pakistan City Routes",
            placeholder = heroPainter,
            error = heroPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Smooth vignette so text & CTA remain crisp and legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to MasBlack.copy(alpha = 0.55f),
                        0.45f to MasBlack.copy(alpha = 0.30f),
                        0.72f to MasBlack.copy(alpha = 0.90f),
                        1.0f to MasBlack
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MasBrandBadge(appName = "MAS Rides", darkSurface = true)
                MasStatusPill(
                    label = "PAKISTAN · PKR",
                    containerColor = MasGreen.copy(alpha = 0.2f),
                    contentColor = MasGreen
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .align(Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                MasStatusPill(
                    label = "BIKE · AUTO · FAIR NEGOTIATION",
                    containerColor = MasYellow.copy(alpha = 0.16f),
                    contentColor = MasYellow
                )
                Text(
                    text = "Your Ride,\nYour Way.",
                    style = MaterialTheme.typography.displayLarge,
                    color = MasWhite
                )
                Text(
                    text = "Offer your own fare, pick your driver across Lahore, Karachi & Islamabad, and track every ride live with transparent 15% commission.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFD0D0D6)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FeatureHighlightPill(Icons.Rounded.TwoWheeler, "Bike & Auto", Modifier.weight(1f))
                    FeatureHighlightPill(Icons.Rounded.VerifiedUser, "Verified KYC", Modifier.weight(1f))
                    FeatureHighlightPill(Icons.Rounded.AdminPanelSettings, "Owner Control", Modifier.weight(1f))
                }

                if (!errorMsg.isNullOrBlank()) {
                    NoticeBanner(text = errorMsg!!, isError = true)
                }

                Spacer(Modifier.height(4.dp))

                MasPrimaryButton(
                    text = "Sign in with Google",
                    onClick = {
                        errorMsg = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthCancelled = {
                                isLoading = false
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMsg = msg
                            }
                        )
                    },
                    isLoading = isLoading,
                    icon = Icons.Rounded.ArrowForward,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "google_sign_in_button"
                )

                Text(
                    text = "Secured by Google Sign-In & Firebase Firestore. Add SMS OTP in Firebase Console for phone-only login.",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF8E8E96)
                )
            }
        }
    }
}

@Composable
private fun FeatureHighlightPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MasWhite.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MasYellow, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MasWhite,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ProfileOnboardingScreen(
    defaultDisplayName: String,
    isAdmin: Boolean,
    settings: AppSettings,
    isBusy: Boolean,
    onSubmit: (fullName: String, phone: String, role: UserRole, language: String, photoUri: String) -> Unit
) {
    var fullName by remember { mutableStateOf(defaultDisplayName) }
    var phone by remember { mutableStateOf("+92 3") }
    var selectedRole by remember { mutableStateOf(if (isAdmin) UserRole.ADMIN else UserRole.PASSENGER) }
    var selectedLang by remember { mutableStateOf(settings.defaultLanguage.ifBlank { "en" }) }
    var photoUri by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MasLightGrey)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MasBlack,
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MasBrandBadge(appName = settings.appName, darkSurface = true, compact = true)
                Text(
                    text = "Complete Your Account",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MasWhite
                )
                Text(
                    text = "Enter your name, Pakistan mobile number (+92), and choose how you want to use MAS Rides.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB5B5BD)
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MasWhite,
            shape = RoundedCornerShape(22.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MasBlack)
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Pakistan Mobile (+92 3XX XXXXXXX)") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_phone_input"),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MasBlack)
                )

                Text("Language / زبان", style = MaterialTheme.typography.labelLarge, color = MasBlack)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LanguageChip("English", selectedLang == "en", { selectedLang = "en" }, Modifier.weight(1f))
                    LanguageChip("اردو (Urdu)", selectedLang == "ur", { selectedLang = "ur" }, Modifier.weight(1f))
                }

                Text("Account Role", style = MaterialTheme.typography.labelLarge, color = MasBlack)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoleSelectCard(
                        title = "Passenger",
                        subtitle = "Book rides",
                        icon = Icons.Rounded.Person,
                        selected = selectedRole == UserRole.PASSENGER,
                        onClick = { selectedRole = UserRole.PASSENGER },
                        modifier = Modifier.weight(1f)
                    )
                    RoleSelectCard(
                        title = "Driver",
                        subtitle = "Earn daily",
                        icon = Icons.Rounded.DirectionsBike,
                        selected = selectedRole == UserRole.DRIVER,
                        onClick = { selectedRole = UserRole.DRIVER },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (isAdmin) {
                    RoleSelectCard(
                        title = "Super Admin (Owner)",
                        subtitle = "Verified email access to Passenger, Driver & Full Admin Console",
                        icon = Icons.Rounded.Security,
                        selected = selectedRole == UserRole.ADMIN,
                        onClick = { selectedRole = UserRole.ADMIN },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                PhotoPickerTile(
                    label = "Optional Profile Picture",
                    selectedUri = photoUri,
                    onUriSelected = { photoUri = it },
                    testTag = "onboarding_photo_picker"
                )

                if (!validationError.isNullOrBlank()) {
                    Text(validationError!!, style = MaterialTheme.typography.bodyMedium, color = MasError)
                }

                MasPrimaryButton(
                    text = "Create MAS Rides Account",
                    isLoading = isBusy,
                    onClick = {
                        when {
                            fullName.trim().length < 2 -> validationError = "Please enter your full name."
                            !isValidPakistanPhone(phone) -> validationError = "Enter a valid Pakistan mobile number (e.g. +92 300 1234567 or 03001234567)."
                            selectedRole == UserRole.PASSENGER && !settings.passengerRegistrationEnabled ->
                                validationError = "Passenger registrations are temporarily paused by Admin."
                            selectedRole == UserRole.DRIVER && !settings.driverRegistrationEnabled ->
                                validationError = "Driver registrations are temporarily paused by Admin."
                            else -> {
                                validationError = null
                                onSubmit(fullName.trim(), normalizePakistanPhone(phone), selectedRole, selectedLang, photoUri)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "create_account_button"
                )
            }
        }
    }
}

@Composable
private fun LanguageChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, if (selected) MasBlack else MasBorderGrey, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        color = if (selected) MasYellowSoft else MasLightGrey
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MasBlack)
        }
    }
}

@Composable
private fun RoleSelectCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MasBlack else MasBorderGrey,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick),
        color = if (selected) MasYellow else MasLightGrey
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) MasBlack else MasWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) MasYellow else MasBlack, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MasBlack)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (selected) MasBlack.copy(alpha = 0.75f) else MasTextMuted)
            }
            if (selected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = MasBlack, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun DriverRegistrationForm(
    userProfile: UserProfile,
    existingDriver: DriverProfile?,
    isBusy: Boolean,
    onSubmit: (
        fullName: String, phone: String, cnicNumber: String, cnicFront: String, cnicBack: String,
        licenseNumber: String, licenseFront: String, licenseBack: String, licenseExpiry: String,
        category: VehicleCategory, regNumber: String, model: String, color: String,
        vehicleDoc: String, front: String, rear: String, side: String
    ) -> Unit
) {
    var fullName by remember(existingDriver) { mutableStateOf(existingDriver?.fullName ?: userProfile.fullName) }
    var phone by remember(existingDriver) { mutableStateOf(existingDriver?.phoneNumber ?: userProfile.phoneNumber) }
    var cnicNumber by remember(existingDriver) { mutableStateOf(existingDriver?.cnicNumber.orEmpty()) }
    var cnicFront by remember(existingDriver) { mutableStateOf(existingDriver?.cnicFrontUri.orEmpty()) }
    var cnicBack by remember(existingDriver) { mutableStateOf(existingDriver?.cnicBackUri.orEmpty()) }
    var licenseNumber by remember(existingDriver) { mutableStateOf(existingDriver?.licenseNumber.orEmpty()) }
    var licenseFront by remember(existingDriver) { mutableStateOf(existingDriver?.licenseFrontUri.orEmpty()) }
    var licenseBack by remember(existingDriver) { mutableStateOf(existingDriver?.licenseBackUri.orEmpty()) }
    var licenseExpiry by remember(existingDriver) { mutableStateOf(existingDriver?.licenseExpiry ?: "2029-12-31") }
    var vehicleCategory by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleEnum ?: VehicleCategory.BIKE) }
    var regNumber by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleRegNumber.orEmpty()) }
    var model by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleModel.orEmpty()) }
    var color by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleColor.orEmpty()) }
    var vehicleDoc by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleDocUri.orEmpty()) }
    var vFront by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleFrontUri.orEmpty()) }
    var vRear by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleRearUri.orEmpty()) }
    var vSide by remember(existingDriver) { mutableStateOf(existingDriver?.vehicleSideUri.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(modifier = Modifier.fillMaxWidth(), color = MasBlack, shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MasYellow),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Badge, contentDescription = null, tint = MasBlack)
                }
                Column {
                    Text(
                        text = if (existingDriver == null) "Driver KYC Registration" else "Update Rejected Documents",
                        style = MaterialTheme.typography.titleLarge,
                        color = MasWhite
                    )
                    Text(
                        text = "Only Admin-approved drivers can go online and accept rides.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB5B5BD)
                    )
                }
            }
        }

        if (!existingDriver?.rejectionReason.isNullOrBlank()) {
            NoticeBanner(text = "Rejection reason: ${existingDriver!!.rejectionReason}", isError = true)
        }

        // Section 1: Personal & CNIC
        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Personal Details & CNIC", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Mobile Number (+92)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(cnicNumber, { cnicNumber = it }, label = { Text("CNIC (e.g. 35202-1234567-1)") }, modifier = Modifier.fillMaxWidth().testTag("driver_cnic_input"), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoPickerTile("CNIC Front", cnicFront, { cnicFront = it }, Modifier.weight(1f), "cnic_front_picker")
                    PhotoPickerTile("CNIC Back", cnicBack, { cnicBack = it }, Modifier.weight(1f), "cnic_back_picker")
                }
            }
        }

        // Section 2: Driving Licence
        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("2. Driving Licence", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                OutlinedTextField(licenseNumber, { licenseNumber = it }, label = { Text("Licence Number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(licenseExpiry, { licenseExpiry = it }, label = { Text("Expiry Date (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoPickerTile("Licence Front", licenseFront, { licenseFront = it }, Modifier.weight(1f))
                    PhotoPickerTile("Licence Back", licenseBack, { licenseBack = it }, Modifier.weight(1f))
                }
            }
        }

        // Section 3: Vehicle Details & Photos
        Surface(modifier = Modifier.fillMaxWidth(), color = MasWhite, shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("3. Vehicle Registration & Photos", style = MaterialTheme.typography.titleMedium, color = MasBlack)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoleSelectCard("Bike", "2-wheeler", Icons.Rounded.TwoWheeler, vehicleCategory == VehicleCategory.BIKE, { vehicleCategory = VehicleCategory.BIKE }, Modifier.weight(1f))
                    RoleSelectCard("Auto", "Rickshaw", Icons.Rounded.ElectricRickshaw, vehicleCategory == VehicleCategory.AUTO, { vehicleCategory = VehicleCategory.AUTO }, Modifier.weight(1f))
                }
                OutlinedTextField(regNumber, { regNumber = it.uppercase() }, label = { Text("Registration Number (e.g. LEB-4421)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(model, { model = it }, label = { Text("Model") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(color, { color = it }, label = { Text("Colour") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                PhotoPickerTile("Registration Smart Card / Book", vehicleDoc, { vehicleDoc = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoPickerTile("Front View", vFront, { vFront = it }, Modifier.weight(1f))
                    PhotoPickerTile("Rear View", vRear, { vRear = it }, Modifier.weight(1f))
                }
                PhotoPickerTile("Side View", vSide, { vSide = it })
            }
        }

        NoticeBanner(
            text = "Photos are selected securely via Android Photo Picker. For full cloud document backups in production, enable Firebase Storage in the Firebase Console.",
            isWarning = true
        )

        if (!errorMsg.isNullOrBlank()) {
            NoticeBanner(text = errorMsg!!, isError = true)
        }

        MasPrimaryButton(
            text = if (existingDriver == null) "Submit Driver Application" else "Resubmit for Verification",
            isLoading = isBusy,
            icon = Icons.Rounded.CheckCircle,
            onClick = {
                when {
                    fullName.trim().length < 2 -> errorMsg = "Enter driver full name."
                    cnicNumber.trim().length < 13 -> errorMsg = "Enter a valid 13-digit CNIC number."
                    licenseNumber.trim().length < 3 -> errorMsg = "Enter driving licence number."
                    regNumber.trim().length < 2 -> errorMsg = "Enter vehicle registration number."
                    model.trim().length < 2 -> errorMsg = "Enter vehicle model (e.g. Honda CD 70)."
                    color.trim().length < 2 -> errorMsg = "Enter vehicle colour."
                    else -> {
                        errorMsg = null
                        onSubmit(
                            fullName, phone, cnicNumber, cnicFront, cnicBack,
                            licenseNumber, licenseFront, licenseBack, licenseExpiry,
                            vehicleCategory, regNumber, model, color,
                            vehicleDoc, vFront, vRear, vSide
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "submit_driver_kyc_button"
        )
        Spacer(Modifier.height(16.dp))
    }
}
