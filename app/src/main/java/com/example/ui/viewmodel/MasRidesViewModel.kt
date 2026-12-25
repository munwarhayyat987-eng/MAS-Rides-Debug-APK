package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.maps.MapsService
import com.example.data.model.AccountStatus
import com.example.data.model.ActiveDriver
import com.example.data.model.AdminLog
import com.example.data.model.AppSettings
import com.example.data.model.CommissionTransaction
import com.example.data.model.DriverPayment
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.GeoPointInfo
import com.example.data.model.PakistanPlaces
import com.example.data.model.PaymentMethod
import com.example.data.model.Ride
import com.example.data.model.RideOffer
import com.example.data.model.RideStatus
import com.example.data.model.RouteInfo
import com.example.data.model.SettlementMethod
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleCategory
import com.example.data.repository.MasRidesRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AppMode { PASSENGER, DRIVER, ADMIN }

class MasRidesViewModel(
    private val repository: MasRidesRepository,
    val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<T>.asUiState(tag: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error in $tag", root)
                emit(UiState.Error(root.message ?: "Unable to sync $tag"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val appSettings: StateFlow<UiState<AppSettings>> =
        repository.observeAppSettings().asUiState("appSettings")

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("userProfile")

    val driverProfile: StateFlow<UiState<DriverProfile?>> =
        repository.observeDriverProfile(currentUserId).asUiState("driverProfile")

    val activeDrivers: StateFlow<UiState<List<ActiveDriver>>> =
        repository.observeActiveDrivers().asUiState("activeDrivers")

    val passengerRides: StateFlow<UiState<List<Ride>>> =
        repository.observePassengerRides(currentUserId).asUiState("passengerRides")

    val openRideRequests: StateFlow<UiState<List<Ride>>> =
        repository.observeOpenRideRequests().asUiState("openRideRequests")

    val driverRides: StateFlow<UiState<List<Ride>>> =
        repository.observeDriverRides(currentUserId).asUiState("driverRides")

    val driverCommissions: StateFlow<UiState<List<CommissionTransaction>>> =
        repository.observeDriverCommissions(currentUserId).asUiState("driverCommissions")

    val driverPayments: StateFlow<UiState<List<DriverPayment>>> =
        repository.observeDriverPayments(currentUserId).asUiState("driverPayments")

    private val _isAdminVerified = MutableStateFlow(false)
    val isAdminVerified: StateFlow<Boolean> = _isAdminVerified.asStateFlow()

    private val _activeMode = MutableStateFlow(AppMode.PASSENGER)
    val activeMode: StateFlow<AppMode> = _activeMode.asStateFlow()

    private val _languageOverride = MutableStateFlow<String?>(null)
    val languageOverride: StateFlow<String?> = _languageOverride.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    // Admin streams (attached only after verifying admin privileges)
    private val _adminUsers = MutableStateFlow<List<UserProfile>>(emptyList())
    val adminUsers: StateFlow<List<UserProfile>> = _adminUsers.asStateFlow()

    private val _adminDrivers = MutableStateFlow<List<DriverProfile>>(emptyList())
    val adminDrivers: StateFlow<List<DriverProfile>> = _adminDrivers.asStateFlow()

    private val _adminRides = MutableStateFlow<List<Ride>>(emptyList())
    val adminRides: StateFlow<List<Ride>> = _adminRides.asStateFlow()

    private val _adminPayments = MutableStateFlow<List<DriverPayment>>(emptyList())
    val adminPayments: StateFlow<List<DriverPayment>> = _adminPayments.asStateFlow()

    private val _adminLogs = MutableStateFlow<List<AdminLog>>(emptyList())
    val adminLogs: StateFlow<List<AdminLog>> = _adminLogs.asStateFlow()

    // Active ride offers listener
    private val _currentRideOffers = MutableStateFlow<List<RideOffer>>(emptyList())
    val currentRideOffers: StateFlow<List<RideOffer>> = _currentRideOffers.asStateFlow()
    private var offersJob: Job? = null
    private var observedOfferRideId: String? = null

    // Passenger booking flow map state
    private val _pickup = MutableStateFlow(PakistanPlaces.presets[0])
    val pickup: StateFlow<GeoPointInfo> = _pickup.asStateFlow()

    private val _destination = MutableStateFlow(PakistanPlaces.presets[1])
    val destination: StateFlow<GeoPointInfo> = _destination.asStateFlow()

    private val _routeInfo = MutableStateFlow<RouteInfo?>(null)
    val routeInfo: StateFlow<RouteInfo?> = _routeInfo.asStateFlow()

    private val _isFetchingRoute = MutableStateFlow(false)
    val isFetchingRoute: StateFlow<Boolean> = _isFetchingRoute.asStateFlow()

    private val _searchResults = MutableStateFlow(PakistanPlaces.presets)
    val searchResults: StateFlow<List<GeoPointInfo>> = _searchResults.asStateFlow()

    private val _rejectedOfferIds = MutableStateFlow<Set<String>>(emptySet())
    val rejectedOfferIds: StateFlow<Set<String>> = _rejectedOfferIds.asStateFlow()

    init {
        viewModelScope.launch {
            val isAdmin = repository.checkIsAdmin(currentUserId)
            _isAdminVerified.value = isAdmin
            if (isAdmin) {
                attachAdminListeners()
            }
        }
    }

    private fun attachAdminListeners() {
        viewModelScope.launch {
            repository.observeAllUsers().catch { Log.w(TAG, "admin users", it) }
                .collect { _adminUsers.value = it }
        }
        viewModelScope.launch {
            repository.observeAllDrivers().catch { Log.w(TAG, "admin drivers", it) }
                .collect { _adminDrivers.value = it }
        }
        viewModelScope.launch {
            repository.observeAllRides().catch { Log.w(TAG, "admin rides", it) }
                .collect { _adminRides.value = it }
        }
        viewModelScope.launch {
            repository.observeAllPayments().catch { Log.w(TAG, "admin payments", it) }
                .collect { _adminPayments.value = it }
        }
        viewModelScope.launch {
            repository.observeAdminLogs().catch { Log.w(TAG, "admin logs", it) }
                .collect { _adminLogs.value = it }
        }
    }

    fun switchMode(mode: AppMode) {
        if (mode == AppMode.ADMIN && !_isAdminVerified.value) {
            _toastMessage.value = "Super Admin access is restricted to authorized administrators."
            return
        }
        _activeMode.value = mode
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun setLanguage(langCode: String) {
        _languageOverride.value = langCode
        viewModelScope.launch {
            repository.updatePreferredLanguage(langCode)
        }
    }

    fun saveUserProfile(
        fullName: String,
        phoneNumber: String,
        role: UserRole,
        preferredLanguage: String,
        photoUri: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createOrUpdateUserProfile(fullName, phoneNumber, role, preferredLanguage, photoUri)
            _isBusy.value = false
            res.onSuccess {
                _languageOverride.value = preferredLanguage
                _activeMode.value = when (role) {
                    UserRole.DRIVER -> AppMode.DRIVER
                    UserRole.ADMIN -> if (_isAdminVerified.value) AppMode.ADMIN else AppMode.PASSENGER
                    UserRole.PASSENGER -> AppMode.PASSENGER
                }
                _toastMessage.value = "Profile saved."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to save profile."
            }
        }
    }

    // --- Maps & GPS ---

    fun setPickup(point: GeoPointInfo) {
        _pickup.value = point
    }

    fun setDestination(point: GeoPointInfo) {
        _destination.value = point
    }

    fun detectCurrentGpsPickup(context: Context) {
        viewModelScope.launch {
            val loc = MapsService.getCurrentLocation(context)
            if (loc != null) {
                _pickup.value = loc
                _toastMessage.value = "GPS pickup detected."
            } else {
                _toastMessage.value = "Unable to detect GPS location. Drag the pin manually."
            }
        }
    }

    fun reverseGeocodeAndSet(context: Context, lat: Double, lng: Double, isPickup: Boolean) {
        viewModelScope.launch {
            val address = MapsService.reverseGeocode(context, lat, lng)
            val point = GeoPointInfo(lat, lng, address)
            if (isPickup) _pickup.value = point else _destination.value = point
        }
    }

    fun searchPlaces(context: Context, query: String) {
        viewModelScope.launch {
            _searchResults.value = MapsService.searchPlaces(context, query)
        }
    }

    fun calculateRoute() {
        viewModelScope.launch {
            _isFetchingRoute.value = true
            _routeInfo.value = MapsService.fetchRoadRoute(_pickup.value, _destination.value)
            _isFetchingRoute.value = false
        }
    }

    // --- Passenger Ride Lifecycle ---

    fun observeOffersForRide(rideId: String?) {
        if (rideId == observedOfferRideId) return
        observedOfferRideId = rideId
        offersJob?.cancel()
        if (rideId.isNullOrBlank()) {
            _currentRideOffers.value = emptyList()
            return
        }
        offersJob = viewModelScope.launch {
            repository.observeRideOffers(rideId, currentUserId)
                .catch { Log.w(TAG, "offer stream", it) }
                .collect { _currentRideOffers.value = it }
        }
    }

    fun requestRide(
        profile: UserProfile,
        category: VehicleCategory,
        proposedFarePkr: Long,
        paymentMethod: PaymentMethod,
        settings: AppSettings
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val route = _routeInfo.value ?: RouteInfo(
                distanceKm = 0.0,
                durationMinutes = 0L,
                encodedPolyline = "",
                points = listOf(_pickup.value.lat to _pickup.value.lng, _destination.value.lat to _destination.value.lng),
                isLiveGoogleRoute = false
            )
            val res = repository.createRideRequest(
                passengerProfile = profile,
                vehicleCategory = category,
                pickup = _pickup.value,
                destination = _destination.value,
                route = route,
                proposedFarePkr = proposedFarePkr,
                paymentMethod = paymentMethod,
                settings = settings
            )
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Ride request sent to nearby drivers."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to request ride."
            }
        }
    }

    fun respondToDriverOffer(ride: Ride, offer: RideOffer, accept: Boolean, settings: AppSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.respondToOffer(ride, offer, accept, settings)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = if (accept) "Driver confirmed! Tracking active." else "Offer rejected."
            }.onFailure {
                _toastMessage.value = it.message ?: "Could not respond to offer."
            }
        }
    }

    fun cancelRide(ride: Ride, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelRide(ride, reason)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Ride cancelled."
            }.onFailure {
                _toastMessage.value = it.message ?: "Could not cancel ride."
            }
        }
    }

    fun rateRide(ride: Ride, rating: Int) {
        viewModelScope.launch {
            val res = repository.rateCompletedRide(ride, rating)
            res.onSuccess {
                _toastMessage.value = "Thanks for rating your driver ($rating★)!"
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to submit rating."
            }
        }
    }

    // --- Driver Lifecycle ---

    fun registerDriver(
        fullName: String,
        phoneNumber: String,
        cnicNumber: String,
        cnicFrontUri: String,
        cnicBackUri: String,
        licenseNumber: String,
        licenseFrontUri: String,
        licenseBackUri: String,
        licenseExpiry: String,
        vehicleCategory: VehicleCategory,
        vehicleRegNumber: String,
        vehicleModel: String,
        vehicleColor: String,
        vehicleDocUri: String,
        vehicleFrontUri: String,
        vehicleRearUri: String,
        vehicleSideUri: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.registerDriver(
                fullName, phoneNumber, cnicNumber, cnicFrontUri, cnicBackUri,
                licenseNumber, licenseFrontUri, licenseBackUri, licenseExpiry,
                vehicleCategory, vehicleRegNumber, vehicleModel, vehicleColor,
                vehicleDocUri, vehicleFrontUri, vehicleRearUri, vehicleSideUri
            )
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Driver KYC submitted! Waiting for Admin approval."
            }.onFailure {
                _toastMessage.value = it.message ?: "Driver registration failed."
            }
        }
    }

    fun resubmitDriverDocuments(driver: DriverProfile) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.resubmitRejectedDriverDocuments(driver)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Documents resubmitted for review."
            }.onFailure {
                _toastMessage.value = it.message ?: "Resubmission failed."
            }
        }
    }

    fun toggleDriverOnline(driver: DriverProfile, goOnline: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.setDriverOnline(driver, goOnline, driver.currentLat, driver.currentLng)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = if (goOnline) "You are now Online." else "You are now Offline."
            }.onFailure {
                _toastMessage.value = it.message ?: "Cannot change online status."
            }
        }
    }

    fun driverAcceptRide(ride: Ride, driver: DriverProfile, settings: AppSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.driverAcceptRideDirectly(ride, driver, settings)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Ride accepted! Head to pickup."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to accept ride."
            }
        }
    }

    fun driverCounterOffer(ride: Ride, driver: DriverProfile, farePkr: Long, etaMin: Long = 5L) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitDriverOffer(ride, driver, farePkr, etaMin)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Counter-offer of Rs. $farePkr sent!"
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to send offer."
            }
        }
    }

    fun driverRejectRideRequest(rideId: String) {
        _rejectedOfferIds.value = _rejectedOfferIds.value + rideId
        viewModelScope.launch {
            repository.incrementDriverRejectedRequests()
        }
    }

    fun advanceRideStatus(ride: Ride, nextStatus: RideStatus, lat: Double, lng: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.advanceRideStatus(ride, nextStatus, lat, lng)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Status updated to ${nextStatus.name.replace('_', ' ')}."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to update status."
            }
        }
    }

    fun completeRide(ride: Ride, driver: DriverProfile, actualDurationMin: Long, lat: Double, lng: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.completeRide(ride, driver, actualDurationMin, lat, lng)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Ride completed! Commission logged at ${ride.commissionRateSnapshot}%."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to complete ride."
            }
        }
    }

    fun submitDriverPaymentProof(
        driver: DriverProfile,
        amountPkr: Long,
        method: SettlementMethod,
        reference: String,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.submitDriverPaymentProof(driver, amountPkr, method, reference, notes)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Settlement submitted for Admin verification."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to submit payment proof."
            }
        }
    }

    // --- Admin Actions ---

    fun adminUpdateDriverStatus(driver: DriverProfile, status: DriverVerificationStatus, reason: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminUpdateDriverStatus(driver, status, reason)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "${driver.fullName} updated to ${status.name}."
            }.onFailure {
                _toastMessage.value = it.message ?: "Admin action failed."
            }
        }
    }

    fun adminUpdateUserStatus(user: UserProfile, status: AccountStatus) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminUpdateUserStatus(user, status)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "${user.fullName} -> ${status.name}."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to update user."
            }
        }
    }

    fun adminRecordVerifiedPayment(
        driver: DriverProfile,
        amountPkr: Long,
        method: SettlementMethod,
        reference: String,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminRecordVerifiedPayment(driver, amountPkr, method, reference, notes)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Payment of Rs. $amountPkr verified for ${driver.fullName}."
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to record payment."
            }
        }
    }

    fun adminVerifyPendingPayment(payment: DriverPayment, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminVerifyPendingPayment(payment, approve)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = if (approve) "Payment verified." else "Payment rejected."
            }.onFailure {
                _toastMessage.value = it.message ?: "Action failed."
            }
        }
    }

    fun adminSaveSettings(settings: AppSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAppSettings(settings)
            _isBusy.value = false
            res.onSuccess {
                _toastMessage.value = "Dynamic app settings published live!"
            }.onFailure {
                _toastMessage.value = it.message ?: "Failed to save settings."
            }
        }
    }

    private companion object {
        const val TAG = "MasRidesVM"
    }
}
