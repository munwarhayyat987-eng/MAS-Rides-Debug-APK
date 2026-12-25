package com.example.data.maps

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.example.BuildConfig
import com.example.data.model.GeoPointInfo
import com.example.data.model.PakistanPlaces
import com.example.data.model.RouteInfo
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

object MapsService {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    val isMapsApiKeyConfigured: Boolean
        get() {
            val key = BuildConfig.MAPS_API_KEY.trim()
            return key.isNotEmpty() &&
                !key.equals("MY_GOOGLE_MAPS_API_KEY", ignoreCase = true) &&
                !key.equals("null", ignoreCase = true)
        }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): GeoPointInfo? = withContext(Dispatchers.IO) {
        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val loc = fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token).await()
                ?: fused.lastLocation.await()
            if (loc != null) {
                val address = reverseGeocode(context, loc.latitude, loc.longitude)
                GeoPointInfo(loc.latitude, loc.longitude, address)
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): String =
        withContext(Dispatchers.IO) {
            // 1. Try Google Geocoding API when configured
            if (isMapsApiKeyConfigured) {
                try {
                    val url = "https://maps.googleapis.com/maps/api/geocode/json" +
                        "?latlng=$lat,$lng&key=${BuildConfig.MAPS_API_KEY}"
                    val resp = httpClient.newCall(Request.Builder().url(url).build()).execute()
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val json = JSONObject(body)
                        val results = json.optJSONArray("results")
                        if (results != null && results.length() > 0) {
                            val formatted = results.getJSONObject(0).optString("formatted_address")
                            if (formatted.isNotBlank()) return@withContext formatted
                        }
                    }
                } catch (_: Exception) {
                    // Fallback to Android Geocoder below
                }
            }

            // 2. Try platform Android Geocoder
            try {
                val geocoder = Geocoder(context, Locale.getDefault())
                val addrLine = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(lat, lng, 1) { list ->
                            cont.resume(list.firstOrNull()?.getAddressLine(0))
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()?.getAddressLine(0)
                }
                if (!addrLine.isNullOrBlank()) return@withContext addrLine
            } catch (_: Exception) {
                // Fallback to nearest Pakistan reference or exact coords
            }

            "%.5f, %.5f (Pakistan)".format(Locale.US, lat, lng)
        }

    suspend fun searchPlaces(context: Context, query: String): List<GeoPointInfo> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext PakistanPlaces.presets

            val results = mutableListOf<GeoPointInfo>()

            // 1. Try Google Geocoding / Places text search restricted to Pakistan (pk)
            if (isMapsApiKeyConfigured) {
                try {
                    val encoded = URLEncoder.encode("$trimmed, Pakistan", "UTF-8")
                    val url = "https://maps.googleapis.com/maps/api/geocode/json" +
                        "?address=$encoded&region=pk&key=${BuildConfig.MAPS_API_KEY}"
                    val resp = httpClient.newCall(Request.Builder().url(url).build()).execute()
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful && body.isNotBlank()) {
                        val json = JSONObject(body)
                        val arr = json.optJSONArray("results")
                        if (arr != null) {
                            for (i in 0 until minOf(arr.length(), 6)) {
                                val obj = arr.getJSONObject(i)
                                val loc = obj.getJSONObject("geometry").getJSONObject("location")
                                results.add(
                                    GeoPointInfo(
                                        lat = loc.getDouble("lat"),
                                        lng = loc.getDouble("lng"),
                                        address = obj.optString("formatted_address", trimmed)
                                    )
                                )
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Fallback below
                }
            }

            // 2. Android Geocoder fallback
            if (results.isEmpty()) {
                try {
                    val geocoder = Geocoder(context, Locale.getDefault())
                    val found = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        suspendCancellableCoroutine { cont ->
                            geocoder.getFromLocationName("$trimmed, Pakistan", 5) { list ->
                                cont.resume(list)
                            }
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocationName("$trimmed, Pakistan", 5).orEmpty()
                    }
                    found.forEach { a ->
                        val line = a.getAddressLine(0) ?: listOfNotNull(a.featureName, a.locality, a.countryName).joinToString(", ")
                        if (line.isNotBlank()) {
                            results.add(GeoPointInfo(a.latitude, a.longitude, line))
                        }
                    }
                } catch (_: Exception) {
                    // Preset matching fallback below
                }
            }

            // 3. Always include matching known Pakistan landmarks
            val presetMatches = PakistanPlaces.presets.filter {
                it.address.contains(trimmed, ignoreCase = true)
            }
            (results + presetMatches).distinctBy { it.address }.ifEmpty { PakistanPlaces.presets }
        }

    /**
     * Fetches real road route distance, duration, and encoded polyline via Google Directions API.
     * Per specification, NEVER substitutes straight-line GPS distance as road distance.
     */
    suspend fun fetchRoadRoute(pickup: GeoPointInfo, destination: GeoPointInfo): RouteInfo =
        withContext(Dispatchers.IO) {
            if (!isMapsApiKeyConfigured) {
                return@withContext RouteInfo(
                    distanceKm = 0.0,
                    durationMinutes = 0L,
                    encodedPolyline = "",
                    points = listOf(pickup.lat to pickup.lng, destination.lat to destination.lng),
                    isLiveGoogleRoute = false
                )
            }

            try {
                val url = "https://maps.googleapis.com/maps/api/directions/json" +
                    "?origin=${pickup.lat},${pickup.lng}" +
                    "&destination=${destination.lat},${destination.lng}" +
                    "&mode=driving&region=pk&key=${BuildConfig.MAPS_API_KEY}"
                val resp = httpClient.newCall(Request.Builder().url(url).build()).execute()
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful && body.isNotBlank()) {
                    val json = JSONObject(body)
                    val routes = json.optJSONArray("routes")
                    if (routes != null && routes.length() > 0) {
                        val route = routes.getJSONObject(0)
                        val leg = route.getJSONArray("legs").getJSONObject(0)
                        val distanceMeters = leg.getJSONObject("distance").getDouble("value")
                        val durationSeconds = leg.getJSONObject("duration").getDouble("value")
                        val polyline = route.getJSONObject("overview_polyline").optString("points", "")
                        val decoded = decodePolyline(polyline)
                        return@withContext RouteInfo(
                            distanceKm = (distanceMeters / 1000.0).let { Math.round(it * 10.0) / 10.0 },
                            durationMinutes = Math.max(1L, Math.round(durationSeconds / 60.0)),
                            encodedPolyline = polyline,
                            points = decoded.ifEmpty {
                                listOf(pickup.lat to pickup.lng, destination.lat to destination.lng)
                            },
                            isLiveGoogleRoute = true
                        )
                    }
                }
            } catch (_: Exception) {
                // Return unverified route state rather than faking straight-line distance
            }

            RouteInfo(
                distanceKm = 0.0,
                durationMinutes = 0L,
                encodedPolyline = "",
                points = listOf(pickup.lat to pickup.lng, destination.lat to destination.lng),
                isLiveGoogleRoute = false
            )
        }

    fun decodePolyline(encoded: String): List<Pair<Double, Double>> {
        if (encoded.isBlank()) return emptyList()
        val poly = ArrayList<Pair<Double, Double>>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0

        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20 && index < len)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            shift = 0
            result = 0
            do {
                if (index >= len) break
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20 && index < len)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            poly.add((lat / 1E5) to (lng / 1E5))
        }
        return poly
    }
}
