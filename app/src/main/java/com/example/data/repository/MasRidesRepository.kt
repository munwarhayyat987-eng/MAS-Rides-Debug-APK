package com.example.data.repository

import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.example.data.model.AccountStatus
import com.example.data.model.ActiveDriver
import com.example.data.model.AdminLog
import com.example.data.model.AppSettings
import com.example.data.model.CommissionCalculator
import com.example.data.model.CommissionStatus
import com.example.data.model.CommissionTransaction
import com.example.data.model.DriverPayment
import com.example.data.model.DriverProfile
import com.example.data.model.DriverVerificationStatus
import com.example.data.model.GeoPointInfo
import com.example.data.model.OfferStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.Ride
import com.example.data.model.RideOffer
import com.example.data.model.RideStatus
import com.example.data.model.RouteInfo
import com.example.data.model.SUPER_ADMIN_EMAIL
import com.example.data.model.SettlementMethod
import com.example.data.model.SettlementStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.VehicleCategory
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class MasRidesRepository(private val db: FirebaseFirestore) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private fun isCurrentUserSuperAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logAndRethrow(op: OperationType, path: String, expectedUid: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(ex, op, path)
            }
            throw error
        }

    // --- App Settings (Dynamic Admin Control) ---

    fun observeAppSettings(): Flow<AppSettings> = flow {
        val uid = requireUserId()
        val path = "app_settings/global"
        emitAll(
            db.collection("app_settings").document("global")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?: AppSettings()
                    } else {
                        AppSettings()
                    }
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun saveAppSettings(settings: AppSettings): Result<Unit> = runCatchingMutation(
        op = OperationType.WRITE,
        path = "app_settings/global"
    ) {
        val payload = mapOf(
            "appName" to settings.appName.trim().ifBlank { "MAS Rides" }.take(60),
            "tagline" to settings.tagline.trim().ifBlank { "Your Ride, Your Way." }.take(120),
            "announcementText" to settings.announcementText.trim().take(300),
            "bannerVisible" to settings.bannerVisible,
            "commissionPercent" to settings.commissionPercent.coerceIn(0.0, 60.0),
            "minFarePkr" to settings.minFarePkr.coerceIn(10L, 100000L),
            "maxFarePkr" to settings.maxFarePkr.coerceAtLeast(settings.minFarePkr).coerceAtMost(1000000L),
            "bikePerKmPkr" to settings.bikePerKmPkr.coerceIn(1L, 5000L),
            "autoPerKmPkr" to settings.autoPerKmPkr.coerceIn(1L, 5000L),
            "minBookingDistanceKm" to settings.minBookingDistanceKm.coerceIn(0.0, 100.0),
            "passengerRegistrationEnabled" to settings.passengerRegistrationEnabled,
            "driverRegistrationEnabled" to settings.driverRegistrationEnabled,
            "driverApprovalRequired" to settings.driverApprovalRequired,
            "bikeEnabled" to settings.bikeEnabled,
            "autoEnabled" to settings.autoEnabled,
            "bookingsEnabled" to settings.bookingsEnabled,
            "maintenanceMode" to settings.maintenanceMode,
            "emergencyStop" to settings.emergencyStop,
            "notificationsEnabled" to settings.notificationsEnabled,
            "defaultLanguage" to if (settings.defaultLanguage == "ur") "ur" else "en",
            "operatingHours" to settings.operatingHours.trim().take(80),
            "serviceCities" to settings.serviceCities.trim().take(400),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("app_settings").document("global").set(payload).await()
        logAdminAction(
            action = "UPDATE_SETTINGS",
            targetPath = "app_settings/global",
            details = "Commission=${settings.commissionPercent}%, Maint=${settings.maintenanceMode}, Stop=${settings.emergencyStop}"
        )
    }

    // --- User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun checkIsAdmin(userId: String): Boolean {
        if (isCurrentUserSuperAdmin()) return true
        return try {
            val snap = db.collection("admins").document(userId).get().await()
            snap.exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun createOrUpdateUserProfile(
        fullName: String,
        phoneNumber: String,
        role: UserRole,
        preferredLanguage: String,
        photoUri: String = ""
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.WRITE,
        path = "users/${auth.currentUser?.uid ?: "unknown"}"
    ) {
        val uid = requireUserId()
        val safeRole = if (role == UserRole.ADMIN && !isCurrentUserSuperAdmin()) UserRole.PASSENGER else role
        val docRef = db.collection("users").document(uid)
        val existing = docRef.get().await()
        if (!existing.exists()) {
            val payload = mapOf(
                "userId" to uid,
                "fullName" to fullName.trim().take(100),
                "phoneNumber" to phoneNumber.trim().take(20),
                "role" to safeRole.name,
                "accountStatus" to AccountStatus.ACTIVE.name,
                "preferredLanguage" to if (preferredLanguage == "ur") "ur" else "en",
                "photoUri" to photoUri.take(600),
                "ratingSum" to 5.0,
                "ratingCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } else {
            val payload = mapOf(
                "fullName" to fullName.trim().take(100),
                "phoneNumber" to phoneNumber.trim().take(20),
                "role" to safeRole.name,
                "preferredLanguage" to if (preferredLanguage == "ur") "ur" else "en",
                "photoUri" to photoUri.take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
        }
    }

    suspend fun updatePreferredLanguage(langCode: String): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "users/${auth.currentUser?.uid ?: "unknown"}"
    ) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        if (docRef.get().await().exists()) {
            docRef.update(
                mapOf(
                    "preferredLanguage" to if (langCode == "ur") "ur" else "en",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    // --- Driver Profile & KYC ---

    fun observeDriverProfile(driverId: String): Flow<DriverProfile?> = flow {
        val uid = requireUserId()
        val path = "drivers/$driverId"
        emitAll(
            db.collection("drivers").document(driverId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    fun observeActiveDrivers(): Flow<List<ActiveDriver>> = flow {
        val uid = requireUserId()
        val path = "active_drivers"
        emitAll(
            db.collection("active_drivers")
                .whereEqualTo("online", true)
                .snapshots()
                .map { snap -> snap.toObjects(ActiveDriver::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun registerDriver(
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
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.CREATE,
        path = "drivers/${auth.currentUser?.uid ?: "unknown"}"
    ) {
        val uid = requireUserId()
        val docRef = db.collection("drivers").document(uid)
        val existing = docRef.get().await()
        if (!existing.exists()) {
            val payload = mapOf(
                "driverId" to uid,
                "fullName" to fullName.trim().take(100),
                "phoneNumber" to phoneNumber.trim().take(20),
                "cnicNumber" to cnicNumber.trim().take(18),
                "cnicFrontUri" to cnicFrontUri.take(600),
                "cnicBackUri" to cnicBackUri.take(600),
                "licenseNumber" to licenseNumber.trim().take(40),
                "licenseFrontUri" to licenseFrontUri.take(600),
                "licenseBackUri" to licenseBackUri.take(600),
                "licenseExpiry" to licenseExpiry.trim().take(20),
                "vehicleCategory" to vehicleCategory.name,
                "vehicleRegNumber" to vehicleRegNumber.trim().uppercase().take(25),
                "vehicleModel" to vehicleModel.trim().take(60),
                "vehicleColor" to vehicleColor.trim().take(30),
                "vehicleDocUri" to vehicleDocUri.take(600),
                "vehicleFrontUri" to vehicleFrontUri.take(600),
                "vehicleRearUri" to vehicleRearUri.take(600),
                "vehicleSideUri" to vehicleSideUri.take(600),
                "verificationStatus" to DriverVerificationStatus.SUBMITTED.name,
                "rejectionReason" to "",
                "online" to false,
                "currentLat" to 31.5204,
                "currentLng" to 74.3587,
                "totalRides" to 0L,
                "completedRides" to 0L,
                "cancelledRides" to 0L,
                "rejectedRequests" to 0L,
                "totalDistanceKm" to 0.0,
                "totalGrossFarePkr" to 0L,
                "totalEarningsPkr" to 0L,
                "totalCommissionPkr" to 0L,
                "paidCommissionPkr" to 0L,
                "remainingCommissionPkr" to 0L,
                "ratingSum" to 5.0,
                "ratingCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } else {
            val payload = mapOf(
                "fullName" to fullName.trim().take(100),
                "phoneNumber" to phoneNumber.trim().take(20),
                "cnicNumber" to cnicNumber.trim().take(18),
                "cnicFrontUri" to cnicFrontUri.take(600),
                "cnicBackUri" to cnicBackUri.take(600),
                "licenseNumber" to licenseNumber.trim().take(40),
                "licenseFrontUri" to licenseFrontUri.take(600),
                "licenseBackUri" to licenseBackUri.take(600),
                "licenseExpiry" to licenseExpiry.trim().take(20),
                "vehicleCategory" to vehicleCategory.name,
                "vehicleRegNumber" to vehicleRegNumber.trim().uppercase().take(25),
                "vehicleModel" to vehicleModel.trim().take(60),
                "vehicleColor" to vehicleColor.trim().take(30),
                "vehicleDocUri" to vehicleDocUri.take(600),
                "vehicleFrontUri" to vehicleFrontUri.take(600),
                "vehicleRearUri" to vehicleRearUri.take(600),
                "vehicleSideUri" to vehicleSideUri.take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
        }
    }

    suspend fun resubmitRejectedDriverDocuments(driver: DriverProfile): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "drivers/${auth.currentUser?.uid ?: "unknown"}"
    ) {
        val uid = requireUserId()
        db.collection("drivers").document(uid).update(
            mapOf(
                "verificationStatus" to DriverVerificationStatus.SUBMITTED.name,
                "rejectionReason" to "",
                "online" to false,
                "cnicFrontUri" to driver.cnicFrontUri.take(600),
                "cnicBackUri" to driver.cnicBackUri.take(600),
                "licenseFrontUri" to driver.licenseFrontUri.take(600),
                "licenseBackUri" to driver.licenseBackUri.take(600),
                "vehicleDocUri" to driver.vehicleDocUri.take(600),
                "vehicleFrontUri" to driver.vehicleFrontUri.take(600),
                "vehicleRearUri" to driver.vehicleRearUri.take(600),
                "vehicleSideUri" to driver.vehicleSideUri.take(600),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun setDriverOnline(driver: DriverProfile, goOnline: Boolean, lat: Double, lng: Double): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            path = "drivers/${driver.driverId}"
        ) {
            val uid = requireUserId()
            check(driver.verificationEnum == DriverVerificationStatus.APPROVED || !goOnline) {
                "Only Admin-approved drivers can go online."
            }
            db.collection("drivers").document(uid).update(
                mapOf(
                    "online" to goOnline,
                    "currentLat" to lat,
                    "currentLng" to lng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val activeRef = db.collection("active_drivers").document(uid)
            if (goOnline) {
                activeRef.set(
                    mapOf(
                        "driverId" to uid,
                        "displayName" to driver.fullName.take(80),
                        "vehicleCategory" to driver.vehicleCategory,
                        "vehicleRegNumber" to driver.vehicleRegNumber,
                        "ratingAvg" to driver.ratingAvg.coerceIn(0.0, 5.0),
                        "lat" to lat,
                        "lng" to lng,
                        "online" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                activeRef.delete().await()
            }
        }

    // --- Rides (Passenger + Driver + Admin) ---

    fun observePassengerRides(passengerId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("passengerId", passengerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeOpenRideRequests(): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("status", RideStatus.REQUESTED.name)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeDriverRides(driverId: String): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        val path = "rides"
        emitAll(
            db.collection("rides")
                .whereEqualTo("driverId", driverId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeRideOffers(rideId: String, passengerId: String): Flow<List<RideOffer>> = flow {
        val uid = requireUserId()
        val path = "rides/$rideId/offers"
        emitAll(
            db.collection("rides").document(rideId).collection("offers")
                .whereEqualTo("passengerId", passengerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RideOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun createRideRequest(
        passengerProfile: UserProfile,
        vehicleCategory: VehicleCategory,
        pickup: GeoPointInfo,
        destination: GeoPointInfo,
        route: RouteInfo,
        proposedFarePkr: Long,
        paymentMethod: PaymentMethod,
        settings: AppSettings
    ): Result<String> = runCatchingMutation(
        op = OperationType.CREATE,
        path = "rides"
    ) {
        val uid = requireUserId()
        check(settings.bookingsEnabled && !settings.maintenanceMode && !settings.emergencyStop) {
            "Ride bookings are temporarily paused by Admin."
        }
        val safeFare = proposedFarePkr.coerceIn(settings.minFarePkr, settings.maxFarePkr)
        val rideRef = db.collection("rides").document()
        val code = "MAS-${Random.nextInt(1000, 9999)}"
        val payload = mapOf(
            "rideCode" to code,
            "passengerId" to uid,
            "passengerName" to passengerProfile.fullName.ifBlank { "Passenger" }.take(100),
            "passengerPhone" to passengerProfile.phoneNumber.take(24),
            "driverId" to "",
            "driverName" to "",
            "driverVehicleReg" to "",
            "vehicleCategory" to vehicleCategory.name,
            "pickupAddress" to pickup.address.take(240),
            "pickupLat" to pickup.lat,
            "pickupLng" to pickup.lng,
            "destinationAddress" to destination.address.take(240),
            "destinationLat" to destination.lat,
            "destinationLng" to destination.lng,
            "routePolyline" to route.encodedPolyline.take(12000),
            "distanceKm" to route.distanceKm.coerceAtLeast(0.0),
            "estimatedMinutes" to route.durationMinutes.coerceAtLeast(0L),
            "actualDurationMinutes" to 0L,
            "proposedFarePkr" to safeFare,
            "agreedFarePkr" to 0L,
            "commissionRateSnapshot" to settings.commissionPercent,
            "commissionAmountPkr" to 0L,
            "driverEarningPkr" to 0L,
            "paymentMethod" to paymentMethod.name,
            "paymentStatus" to PaymentStatus.PENDING.name,
            "status" to RideStatus.REQUESTED.name,
            "cancellationReason" to "",
            "driverLat" to 0.0,
            "driverLng" to 0.0,
            "passengerRating" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        rideRef.set(payload).await()
        rideRef.id
    }

    suspend fun submitDriverOffer(
        ride: Ride,
        driver: DriverProfile,
        offeredFarePkr: Long,
        etaMinutes: Long = 4L
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.CREATE,
        path = "rides/${ride.id}/offers"
    ) {
        val uid = requireUserId()
        check(driver.verificationEnum == DriverVerificationStatus.APPROVED) {
            "Only approved drivers can send ride offers."
        }
        val offerRef = db.collection("rides").document(ride.id).collection("offers").document()
        offerRef.set(
            mapOf(
                "rideId" to ride.id,
                "passengerId" to ride.passengerId,
                "driverId" to uid,
                "driverName" to driver.fullName.take(100),
                "driverRating" to driver.ratingAvg.coerceIn(0.0, 5.0),
                "vehicleCategory" to driver.vehicleCategory,
                "vehicleModel" to driver.vehicleModel.take(60),
                "vehicleRegNumber" to driver.vehicleRegNumber.take(25),
                "etaMinutes" to etaMinutes.coerceIn(1L, 180L),
                "offeredFarePkr" to offeredFarePkr.coerceIn(1L, 1000000L),
                "status" to OfferStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun respondToOffer(ride: Ride, offer: RideOffer, accept: Boolean, settings: AppSettings): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            path = "rides/${ride.id}/offers/${offer.id}"
        ) {
            val offerRef = db.collection("rides").document(ride.id).collection("offers").document(offer.id)
            offerRef.update(
                mapOf(
                    "status" to if (accept) OfferStatus.ACCEPTED.name else OfferStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (accept) {
                val split = CommissionCalculator.split(offer.offeredFarePkr, settings.commissionPercent)
                db.collection("rides").document(ride.id).update(
                    mapOf(
                        "driverId" to offer.driverId,
                        "driverName" to offer.driverName,
                        "driverVehicleReg" to offer.vehicleRegNumber,
                        "agreedFarePkr" to offer.offeredFarePkr,
                        "commissionRateSnapshot" to split.ratePercent,
                        "commissionAmountPkr" to split.commissionPkr,
                        "driverEarningPkr" to split.driverEarningPkr,
                        "status" to RideStatus.DRIVER_ASSIGNED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }

    suspend fun driverAcceptRideDirectly(
        ride: Ride,
        driver: DriverProfile,
        settings: AppSettings
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "rides/${ride.id}"
    ) {
        val uid = requireUserId()
        check(driver.verificationEnum == DriverVerificationStatus.APPROVED) {
            "Only approved drivers can accept rides."
        }
        val split = CommissionCalculator.split(ride.proposedFarePkr, settings.commissionPercent)
        db.collection("rides").document(ride.id).update(
            mapOf(
                "driverId" to uid,
                "driverName" to driver.fullName,
                "driverVehicleReg" to driver.vehicleRegNumber,
                "agreedFarePkr" to ride.proposedFarePkr,
                "commissionRateSnapshot" to split.ratePercent,
                "commissionAmountPkr" to split.commissionPkr,
                "driverEarningPkr" to split.driverEarningPkr,
                "driverLat" to driver.currentLat,
                "driverLng" to driver.currentLng,
                "status" to RideStatus.DRIVER_ASSIGNED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun advanceRideStatus(ride: Ride, nextStatus: RideStatus, driverLat: Double, driverLng: Double): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            path = "rides/${ride.id}"
        ) {
            db.collection("rides").document(ride.id).update(
                mapOf(
                    "status" to nextStatus.name,
                    "driverLat" to driverLat,
                    "driverLng" to driverLng,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun completeRide(
        ride: Ride,
        driver: DriverProfile,
        actualDurationMinutes: Long,
        driverLat: Double,
        driverLng: Double
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "rides/${ride.id}"
    ) {
        val uid = requireUserId()
        check(ride.statusEnum == RideStatus.STARTED) {
            "Ride must be started before it can be completed."
        }
        val fare = if (ride.agreedFarePkr > 0) ride.agreedFarePkr else ride.proposedFarePkr
        // Historical commission uses the rate snapshot locked at booking/assignment time
        val split = CommissionCalculator.split(fare, ride.commissionRateSnapshot)

        val batch = db.batch()
        val rideRef = db.collection("rides").document(ride.id)
        batch.update(
            rideRef,
            mapOf(
                "status" to RideStatus.COMPLETED.name,
                "actualDurationMinutes" to actualDurationMinutes.coerceAtLeast(1L),
                "commissionRateSnapshot" to split.ratePercent,
                "commissionAmountPkr" to split.commissionPkr,
                "driverEarningPkr" to split.driverEarningPkr,
                "driverLat" to driverLat,
                "driverLng" to driverLng,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        val txRef = db.collection("commission_transactions").document(ride.id)
        batch.set(
            txRef,
            mapOf(
                "rideId" to ride.id,
                "rideCode" to ride.rideCode,
                "driverId" to uid,
                "driverName" to driver.fullName,
                "grossFarePkr" to split.grossFarePkr,
                "commissionRateSnapshot" to split.ratePercent,
                "commissionAmountPkr" to split.commissionPkr,
                "driverEarningPkr" to split.driverEarningPkr,
                "paymentMethod" to ride.paymentMethod,
                "status" to CommissionStatus.ACCRUED.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )

        val driverRef = db.collection("drivers").document(uid)
        batch.update(
            driverRef,
            mapOf(
                "totalRides" to FieldValue.increment(1),
                "completedRides" to FieldValue.increment(1),
                "totalDistanceKm" to FieldValue.increment(ride.distanceKm.coerceAtLeast(0.0)),
                "totalGrossFarePkr" to FieldValue.increment(split.grossFarePkr),
                "totalEarningsPkr" to FieldValue.increment(split.driverEarningPkr),
                "totalCommissionPkr" to FieldValue.increment(split.commissionPkr),
                "remainingCommissionPkr" to FieldValue.increment(split.commissionPkr),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        batch.commit().await()
    }

    suspend fun cancelRide(ride: Ride, reason: String): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "rides/${ride.id}"
    ) {
        db.collection("rides").document(ride.id).update(
            mapOf(
                "status" to RideStatus.CANCELLED.name,
                "cancellationReason" to reason.trim().ifBlank { "Cancelled by user" }.take(240),
                "commissionAmountPkr" to 0L,
                "driverEarningPkr" to 0L,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun rateCompletedRide(ride: Ride, rating: Int): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "rides/${ride.id}"
    ) {
        db.collection("rides").document(ride.id).update(
            mapOf(
                "passengerRating" to rating.coerceIn(1, 5).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun incrementDriverRejectedRequests(): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "drivers/${auth.currentUser?.uid ?: "unknown"}"
    ) {
        val uid = requireUserId()
        db.collection("drivers").document(uid).update(
            mapOf(
                "rejectedRequests" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Driver Commission Ledger & Payments ---

    fun observeDriverCommissions(driverId: String): Flow<List<CommissionTransaction>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("commission_transactions")
                .whereEqualTo("driverId", driverId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommissionTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, "commission_transactions", uid)
        )
    }

    fun observeDriverPayments(driverId: String): Flow<List<DriverPayment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("driver_payments")
                .whereEqualTo("driverId", driverId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DriverPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, "driver_payments", uid)
        )
    }

    suspend fun submitDriverPaymentProof(
        driver: DriverProfile,
        amountPkr: Long,
        method: SettlementMethod,
        reference: String,
        notes: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.CREATE,
        path = "driver_payments"
    ) {
        val uid = requireUserId()
        db.collection("driver_payments").document().set(
            mapOf(
                "driverId" to driver.driverId,
                "driverName" to driver.fullName,
                "amountPkr" to amountPkr.coerceIn(1L, 10000000L),
                "method" to method.name,
                "reference" to reference.trim().ifBlank { "TXN-${System.currentTimeMillis()}" }.take(80),
                "notes" to notes.trim().take(300),
                "status" to SettlementStatus.PENDING.name,
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    // --- Super Admin Streams & Actions ---

    fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, "users", uid)
        )
    }

    fun observeAllDrivers(): Flow<List<DriverProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("drivers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DriverProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, "drivers", uid)
        )
    }

    fun observeAllRides(): Flow<List<Ride>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("rides")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Ride::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(OperationType.LIST, "rides", uid)
        )
    }

    fun observeAllPayments(): Flow<List<DriverPayment>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("driver_payments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DriverPayment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logAndRethrow(OperationType.LIST, "driver_payments", uid)
        )
    }

    fun observeAdminLogs(): Flow<List<AdminLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admin_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logAndRethrow(OperationType.LIST, "admin_logs", uid)
        )
    }

    suspend fun adminUpdateDriverStatus(
        driver: DriverProfile,
        status: DriverVerificationStatus,
        reason: String = ""
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.UPDATE,
        path = "drivers/${driver.driverId}"
    ) {
        val updateMap = mutableMapOf<String, Any>(
            "verificationStatus" to status.name,
            "rejectionReason" to reason.trim().take(300),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (status != DriverVerificationStatus.APPROVED) {
            updateMap["online"] = false
            db.collection("active_drivers").document(driver.driverId).delete().await()
        }
        db.collection("drivers").document(driver.driverId).update(updateMap).await()
        logAdminAction(
            action = "DRIVER_${status.name}",
            targetPath = "drivers/${driver.driverId}",
            details = "${driver.fullName} (${driver.vehicleRegNumber}) -> ${status.name}. $reason".take(500)
        )
    }

    suspend fun adminUpdateUserStatus(user: UserProfile, status: AccountStatus): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            path = "users/${user.userId}"
        ) {
            db.collection("users").document(user.userId).update(
                mapOf(
                    "accountStatus" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAction(
                action = "USER_${status.name}",
                targetPath = "users/${user.userId}",
                details = "${user.fullName} -> ${status.name}"
            )
        }

    suspend fun adminRecordVerifiedPayment(
        driver: DriverProfile,
        amountPkr: Long,
        method: SettlementMethod,
        reference: String,
        notes: String
    ): Result<Unit> = runCatchingMutation(
        op = OperationType.CREATE,
        path = "driver_payments"
    ) {
        val uid = requireUserId()
        val batch = db.batch()
        val payRef = db.collection("driver_payments").document()
        batch.set(
            payRef,
            mapOf(
                "driverId" to driver.driverId,
                "driverName" to driver.fullName,
                "amountPkr" to amountPkr.coerceIn(1L, 10000000L),
                "method" to method.name,
                "reference" to reference.trim().ifBlank { "ADM-${System.currentTimeMillis()}" }.take(80),
                "notes" to notes.trim().take(300),
                "status" to SettlementStatus.VERIFIED.name,
                "recordedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val driverRef = db.collection("drivers").document(driver.driverId)
        batch.update(
            driverRef,
            mapOf(
                "paidCommissionPkr" to FieldValue.increment(amountPkr),
                "remainingCommissionPkr" to FieldValue.increment(-amountPkr),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
        logAdminAction(
            action = "RECORD_COMMISSION_PAYMENT",
            targetPath = "drivers/${driver.driverId}",
            details = "Verified Rs. $amountPkr via ${method.label} (Ref: $reference)"
        )
    }

    suspend fun adminVerifyPendingPayment(payment: DriverPayment, approve: Boolean): Result<Unit> =
        runCatchingMutation(
            op = OperationType.UPDATE,
            path = "driver_payments/${payment.id}"
        ) {
            val batch = db.batch()
            val payRef = db.collection("driver_payments").document(payment.id)
            batch.update(
                payRef,
                mapOf(
                    "status" to if (approve) SettlementStatus.VERIFIED.name else SettlementStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve && payment.statusEnum == SettlementStatus.PENDING) {
                val driverRef = db.collection("drivers").document(payment.driverId)
                batch.update(
                    driverRef,
                    mapOf(
                        "paidCommissionPkr" to FieldValue.increment(payment.amountPkr),
                        "remainingCommissionPkr" to FieldValue.increment(-payment.amountPkr),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            logAdminAction(
                action = if (approve) "VERIFY_PAYMENT" else "REJECT_PAYMENT",
                targetPath = "driver_payments/${payment.id}",
                details = "${payment.driverName}: Rs. ${payment.amountPkr} (${payment.reference})"
            )
        }

    private suspend fun logAdminAction(action: String, targetPath: String, details: String) {
        try {
            val uid = auth.currentUser?.uid ?: return
            db.collection("admin_logs").document().set(
                mapOf(
                    "adminUid" to uid,
                    "adminEmail" to currentEmail().ifBlank { SUPER_ADMIN_EMAIL }.take(160),
                    "action" to action.take(80),
                    "targetPath" to targetPath.take(200),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Do not fail primary mutation if secondary audit write fails
        }
    }

    private suspend fun <T> runCatchingMutation(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
