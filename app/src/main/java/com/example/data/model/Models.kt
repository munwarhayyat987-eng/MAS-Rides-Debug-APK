package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.roundToLong

const val SUPER_ADMIN_EMAIL = "munwarhayyat987@gmail.com"
const val DEFAULT_COMMISSION_PERCENT = 15.0

enum class UserRole { PASSENGER, DRIVER, ADMIN }
enum class AccountStatus { ACTIVE, SUSPENDED, BLOCKED }
enum class VehicleCategory(val label: String) {
    BIKE("Bike"),
    AUTO("Auto Rickshaw")
}
enum class DriverVerificationStatus {
    SUBMITTED,
    PENDING_VERIFICATION,
    UNDER_REVIEW,
    APPROVED,
    REJECTED,
    SUSPENDED,
    BLOCKED
}
enum class RideStatus {
    REQUESTED,
    DRIVER_ASSIGNED,
    DRIVER_ARRIVING,
    STARTED,
    COMPLETED,
    CANCELLED
}
enum class PaymentMethod { CASH, ONLINE }
enum class PaymentStatus { PENDING, VERIFIED, REFUNDED }
enum class OfferStatus { PENDING, ACCEPTED, REJECTED }
enum class SettlementMethod(val label: String) {
    CASH_SETTLEMENT("Cash Settlement"),
    ONLINE_TRANSFER("Online Transfer"),
    JAZZCASH("JazzCash"),
    EASYPAISA("EasyPaisa"),
    BANK("Bank Transfer")
}
enum class SettlementStatus { PENDING, VERIFIED, REJECTED }
enum class CommissionStatus { ACCRUED, PARTIALLY_PAID, PAID }

inline fun <reified T : Enum<T>> safeEnum(raw: String?, fallback: T): T =
    enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val role: String = UserRole.PASSENGER.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val preferredLanguage: String = "en",
    val photoUri: String = "",
    val ratingSum: Double = 5.0,
    val ratingCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val roleEnum: UserRole get() = safeEnum(role, UserRole.PASSENGER)
    val statusEnum: AccountStatus get() = safeEnum(accountStatus, AccountStatus.ACTIVE)
    val ratingAvg: Double get() = if (ratingCount > 0) ratingSum / ratingCount else 5.0
}

@Keep
@IgnoreExtraProperties
data class DriverProfile(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val cnicNumber: String = "",
    val cnicFrontUri: String = "",
    val cnicBackUri: String = "",
    val licenseNumber: String = "",
    val licenseFrontUri: String = "",
    val licenseBackUri: String = "",
    val licenseExpiry: String = "",
    val vehicleCategory: String = VehicleCategory.BIKE.name,
    val vehicleRegNumber: String = "",
    val vehicleModel: String = "",
    val vehicleColor: String = "",
    val vehicleDocUri: String = "",
    val vehicleFrontUri: String = "",
    val vehicleRearUri: String = "",
    val vehicleSideUri: String = "",
    val verificationStatus: String = DriverVerificationStatus.SUBMITTED.name,
    val rejectionReason: String = "",
    val online: Boolean = false,
    val currentLat: Double = 31.5204,
    val currentLng: Double = 74.3587,
    val totalRides: Long = 0L,
    val completedRides: Long = 0L,
    val cancelledRides: Long = 0L,
    val rejectedRequests: Long = 0L,
    val totalDistanceKm: Double = 0.0,
    val totalGrossFarePkr: Long = 0L,
    val totalEarningsPkr: Long = 0L,
    val totalCommissionPkr: Long = 0L,
    val paidCommissionPkr: Long = 0L,
    val remainingCommissionPkr: Long = 0L,
    val ratingSum: Double = 5.0,
    val ratingCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val verificationEnum: DriverVerificationStatus
        get() = safeEnum(verificationStatus, DriverVerificationStatus.SUBMITTED)
    val vehicleEnum: VehicleCategory
        get() = safeEnum(vehicleCategory, VehicleCategory.BIKE)
    val ratingAvg: Double get() = if (ratingCount > 0) ratingSum / ratingCount else 5.0
}

@Keep
@IgnoreExtraProperties
data class ActiveDriver(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val displayName: String = "",
    val vehicleCategory: String = VehicleCategory.BIKE.name,
    val vehicleRegNumber: String = "",
    val ratingAvg: Double = 5.0,
    val lat: Double = 31.5204,
    val lng: Double = 74.3587,
    val online: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Ride(
    @DocumentId val id: String = "",
    val rideCode: String = "",
    val passengerId: String = "",
    val passengerName: String = "",
    val passengerPhone: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverVehicleReg: String = "",
    val vehicleCategory: String = VehicleCategory.BIKE.name,
    val pickupAddress: String = "",
    val pickupLat: Double = 31.5204,
    val pickupLng: Double = 74.3587,
    val destinationAddress: String = "",
    val destinationLat: Double = 31.4673,
    val destinationLng: Double = 74.3551,
    val routePolyline: String = "",
    val distanceKm: Double = 0.0,
    val estimatedMinutes: Long = 0L,
    val actualDurationMinutes: Long = 0L,
    val proposedFarePkr: Long = 0L,
    val agreedFarePkr: Long = 0L,
    val commissionRateSnapshot: Double = DEFAULT_COMMISSION_PERCENT,
    val commissionAmountPkr: Long = 0L,
    val driverEarningPkr: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val status: String = RideStatus.REQUESTED.name,
    val cancellationReason: String = "",
    val driverLat: Double = 0.0,
    val driverLng: Double = 0.0,
    val passengerRating: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: RideStatus get() = safeEnum(status, RideStatus.REQUESTED)
    val vehicleEnum: VehicleCategory get() = safeEnum(vehicleCategory, VehicleCategory.BIKE)
    val paymentEnum: PaymentMethod get() = safeEnum(paymentMethod, PaymentMethod.CASH)
}

@Keep
@IgnoreExtraProperties
data class RideOffer(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val passengerId: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val driverRating: Double = 5.0,
    val vehicleCategory: String = VehicleCategory.BIKE.name,
    val vehicleModel: String = "",
    val vehicleRegNumber: String = "",
    val etaMinutes: Long = 4L,
    val offeredFarePkr: Long = 0L,
    val status: String = OfferStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: OfferStatus get() = safeEnum(status, OfferStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class CommissionTransaction(
    @DocumentId val id: String = "",
    val rideId: String = "",
    val rideCode: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val grossFarePkr: Long = 0L,
    val commissionRateSnapshot: Double = DEFAULT_COMMISSION_PERCENT,
    val commissionAmountPkr: Long = 0L,
    val driverEarningPkr: Long = 0L,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val status: String = CommissionStatus.ACCRUED.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DriverPayment(
    @DocumentId val id: String = "",
    val driverId: String = "",
    val driverName: String = "",
    val amountPkr: Long = 0L,
    val method: String = SettlementMethod.CASH_SETTLEMENT.name,
    val reference: String = "",
    val notes: String = "",
    val status: String = SettlementStatus.PENDING.name,
    val recordedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: SettlementStatus get() = safeEnum(status, SettlementStatus.PENDING)
    val methodEnum: SettlementMethod get() = safeEnum(method, SettlementMethod.CASH_SETTLEMENT)
}

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "global",
    val appName: String = "MAS Rides",
    val tagline: String = "Your Ride, Your Way.",
    val announcementText: String = "Fast, fair fares across Pakistan. Default 15% commission.",
    val bannerVisible: Boolean = true,
    val commissionPercent: Double = DEFAULT_COMMISSION_PERCENT,
    val minFarePkr: Long = 100L,
    val maxFarePkr: Long = 15000L,
    val bikePerKmPkr: Long = 25L,
    val autoPerKmPkr: Long = 45L,
    val minBookingDistanceKm: Double = 0.5,
    val passengerRegistrationEnabled: Boolean = true,
    val driverRegistrationEnabled: Boolean = true,
    val driverApprovalRequired: Boolean = true,
    val bikeEnabled: Boolean = true,
    val autoEnabled: Boolean = true,
    val bookingsEnabled: Boolean = true,
    val maintenanceMode: Boolean = false,
    val emergencyStop: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val defaultLanguage: String = "en",
    val operatingHours: String = "00:00 - 23:59 PKT",
    val serviceCities: String = "Lahore, Karachi, Islamabad, Rawalpindi, Faisalabad, Multan",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = "",
    val targetPath: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class GeoPointInfo(
    val lat: Double,
    val lng: Double,
    val address: String
)

data class RouteInfo(
    val distanceKm: Double,
    val durationMinutes: Long,
    val encodedPolyline: String,
    val points: List<Pair<Double, Double>>,
    val isLiveGoogleRoute: Boolean
)

data class CommissionSplit(
    val grossFarePkr: Long,
    val ratePercent: Double,
    val commissionPkr: Long,
    val driverEarningPkr: Long
)

object CommissionCalculator {
    fun split(grossFarePkr: Long, commissionPercent: Double): CommissionSplit {
        val safeRate = commissionPercent.coerceIn(0.0, 60.0)
        val commission = ((grossFarePkr * safeRate) / 100.0).roundToLong().coerceIn(0L, grossFarePkr)
        val earning = (grossFarePkr - commission).coerceAtLeast(0L)
        return CommissionSplit(
            grossFarePkr = grossFarePkr,
            ratePercent = safeRate,
            commissionPkr = commission,
            driverEarningPkr = earning
        )
    }

    fun suggestedFare(distanceKm: Double, category: VehicleCategory, settings: AppSettings): Long {
        val perKm = if (category == VehicleCategory.BIKE) settings.bikePerKmPkr else settings.autoPerKmPkr
        val base = if (category == VehicleCategory.BIKE) 50L else 90L
        val raw = base + (distanceKm * perKm).roundToLong()
        return ((raw + 9) / 10 * 10).coerceIn(settings.minFarePkr, settings.maxFarePkr)
    }
}

object PakistanPlaces {
    val presets: List<GeoPointInfo> = listOf(
        GeoPointInfo(31.5117, 74.3422, "Liberty Market, Gulberg III, Lahore"),
        GeoPointInfo(31.4673, 74.3551, "Packages Mall, Walton Rd, Lahore"),
        GeoPointInfo(31.5497, 74.3436, "Mall Road, Lahore"),
        GeoPointInfo(31.5880, 74.3109, "Minar-e-Pakistan, Iqbal Park, Lahore"),
        GeoPointInfo(31.4757, 74.3425, "Model Town Link Rd, Lahore"),
        GeoPointInfo(31.4697, 74.2728, "Johar Town Emporium Mall, Lahore"),
        GeoPointInfo(33.7294, 73.0931, "Faisal Mosque, Islamabad"),
        GeoPointInfo(33.7077, 73.0498, "Blue Area, Jinnah Ave, Islamabad"),
        GeoPointInfo(33.6844, 73.0479, "Centaurus Mall, Islamabad"),
        GeoPointInfo(33.5973, 73.0479, "Saddar, Rawalpindi"),
        GeoPointInfo(24.8607, 67.0011, "I.I. Chundrigar Rd, Karachi"),
        GeoPointInfo(24.8138, 67.0299, "Clifton Block 4, Karachi"),
        GeoPointInfo(24.8719, 67.0672, "Tariq Road, PECHS, Karachi"),
        GeoPointInfo(31.4187, 73.0791, "Clock Tower, Faisalabad"),
        GeoPointInfo(30.1575, 71.5249, "Hussain Agahi, Multan")
    )
}

fun formatPkr(amount: Long): String = "Rs. %,d".format(amount)

fun isValidPakistanPhone(raw: String): Boolean {
    val digits = raw.replace(Regex("[^0-9+]"), "")
    return digits.matches(Regex("^\\+?923[0-9]{9}$")) || digits.matches(Regex("^03[0-9]{9}$"))
}

fun normalizePakistanPhone(raw: String): String {
    val clean = raw.replace(Regex("[^0-9+]"), "")
    return when {
        clean.startsWith("+92") -> clean
        clean.startsWith("92") && clean.length == 12 -> "+$clean"
        clean.startsWith("0") && clean.length == 11 -> "+92${clean.drop(1)}"
        else -> clean
    }
}
