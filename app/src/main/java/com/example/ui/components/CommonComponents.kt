package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.maps.MapsService
import com.example.data.model.ActiveDriver
import com.example.data.model.GeoPointInfo
import com.example.data.model.RouteInfo
import com.example.data.model.formatPkr
import com.example.ui.theme.MasBlack
import com.example.ui.theme.MasBorderGrey
import com.example.ui.theme.MasCharcoal
import com.example.ui.theme.MasError
import com.example.ui.theme.MasGreen
import com.example.ui.theme.MasGreenDark
import com.example.ui.theme.MasGreenSoft
import com.example.ui.theme.MasLightGrey
import com.example.ui.theme.MasSurfaceDark
import com.example.ui.theme.MasTextMuted
import com.example.ui.theme.MasWarning
import com.example.ui.theme.MasWarningSoft
import com.example.ui.theme.MasWhite
import com.example.ui.theme.MasYellow
import com.example.ui.theme.MasYellowSoft
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import java.util.Locale

@Composable
fun MasBrandBadge(
    appName: String = "MAS Rides",
    darkSurface: Boolean = true,
    compact: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 34.dp else 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MasYellow),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.ElectricBolt,
                contentDescription = appName,
                tint = MasBlack,
                modifier = Modifier.size(if (compact) 20.dp else 26.dp)
            )
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = appName.substringBefore(" ").ifBlank { "MAS" },
                    style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = if (darkSurface) MasYellow else MasBlack,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = appName.substringAfter(" ", "Rides"),
                    style = if (compact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    color = if (darkSurface) MasWhite else MasGreenDark,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!compact) {
                Text(
                    text = "Your Ride, Your Way.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (darkSurface) MasGreen else MasTextMuted
                )
            }
        }
    }
}

@Composable
fun MasPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    icon: ImageVector? = null,
    containerColor: Color = MasYellow,
    contentColor: Color = MasBlack,
    testTag: String = "primary_button"
) {
    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        modifier = modifier
            .height(54.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MasBorderGrey,
            disabledContentColor = MasTextMuted
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = contentColor,
                strokeWidth = 2.5.dp
            )
        } else {
            if (icon != null) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun MasStatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(50),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(13.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    accentColor: Color = MasYellow,
    dark: Boolean = false
) {
    val bg = if (dark) MasCharcoal else MasWhite
    val titleColor = if (dark) Color(0xFFB0B0B8) else MasTextMuted
    val valColor = if (dark) MasWhite else MasBlack

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        shadowElevation = if (dark) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = valColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CommissionBreakdownCard(
    grossFarePkr: Long,
    commissionPercent: Double,
    commissionPkr: Long,
    driverEarningPkr: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MasBlack
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Fare & Commission Breakdown",
                    style = MaterialTheme.typography.labelLarge,
                    color = MasWhite
                )
                MasStatusPill(
                    label = "${commissionPercent}% FEE",
                    containerColor = MasYellow,
                    contentColor = MasBlack
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Fare", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A0A8))
                    Text(formatPkr(grossFarePkr), style = MaterialTheme.typography.titleLarge, color = MasWhite)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("MAS Fee", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A0A8))
                    Text(formatPkr(commissionPkr), style = MaterialTheme.typography.titleLarge, color = MasYellow)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Driver Net", style = MaterialTheme.typography.labelSmall, color = Color(0xFFA0A0A8))
                    Text(formatPkr(driverEarningPkr), style = MaterialTheme.typography.titleLarge, color = MasGreen)
                }
            }
        }
    }
}

@Composable
fun PhotoPickerTile(
    label: String,
    selectedUri: String,
    onUriSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "photo_picker_tile"
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUriSelected(uri.toString())
    }
    val hasImage = selectedUri.isNotBlank()
    val borderColor by animateColorAsState(if (hasImage) MasGreen else MasBorderGrey, label = "border")

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable {
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            .testTag(testTag),
        color = if (hasImage) MasGreenSoft else MasLightGrey
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (hasImage) MasGreen else MasWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasImage) Icons.Rounded.CheckCircle else Icons.Rounded.AddAPhoto,
                    contentDescription = label,
                    tint = if (hasImage) MasBlack else MasTextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MasBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (hasImage) "Photo selected via Picker" else "Tap to attach image",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasImage) MasGreenDark else MasTextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * InDrive-style Interactive Map with fixed central pin.
 * - Uses real Google Maps Compose SDK when `MAPS_API_KEY` is configured via AI Studio Secrets.
 * - Uses a clearly labeled interactive coordinate canvas pin picker when key is not yet set,
 *   so users can pan the map under the fixed center pin seamlessly without a blank screen.
 */
@Composable
fun InteractivePinMap(
    selectedPoint: GeoPointInfo,
    isPickupPin: Boolean,
    nearbyDrivers: List<ActiveDriver>,
    onCoordinateChanged: (lat: Double, lng: Double) -> Unit,
    modifier: Modifier = Modifier,
    otherPoint: GeoPointInfo? = null,
    routeInfo: RouteInfo? = null,
    onGpsClick: (() -> Unit)? = null
) {
    val hasMapsKey = MapsService.isMapsApiKeyConfigured
    val pinColor = if (isPickupPin) MasGreen else MasYellow

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(MasBlack)
    ) {
        if (hasMapsKey) {
            val targetLatLng = LatLng(selectedPoint.lat, selectedPoint.lng)
            val cameraState = rememberCameraPositionState {
                position = CameraPosition.fromLatLngZoom(targetLatLng, 14.5f)
            }

            LaunchedEffect(selectedPoint.lat, selectedPoint.lng) {
                cameraState.animate(
                    CameraUpdateFactory.newLatLngZoom(targetLatLng, cameraState.position.zoom.coerceAtLeast(13.5f))
                )
            }

            LaunchedEffect(cameraState.isMoving) {
                if (!cameraState.isMoving) {
                    val center = cameraState.position.target
                    if (kotlin.math.abs(center.latitude - selectedPoint.lat) > 0.0002 ||
                        kotlin.math.abs(center.longitude - selectedPoint.lng) > 0.0002
                    ) {
                        onCoordinateChanged(center.latitude, center.longitude)
                    }
                }
            }

            LaunchedEffect(routeInfo) {
                if (routeInfo != null && routeInfo.points.size >= 2 && otherPoint != null) {
                    val bounds = LatLngBounds.builder()
                    routeInfo.points.forEach { bounds.include(LatLng(it.first, it.second)) }
                    try {
                        cameraState.animate(CameraUpdateFactory.newLatLngBounds(bounds.build(), 120))
                    } catch (_: Exception) {
                    }
                }
            }

            GoogleMap(
                modifier = Modifier.fillMaxSize(),
                cameraPositionState = cameraState,
                properties = MapProperties(isMyLocationEnabled = false),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false,
                    compassEnabled = true
                )
            ) {
                nearbyDrivers.forEach { driver ->
                    Marker(
                        state = MarkerState(position = LatLng(driver.lat, driver.lng)),
                        title = "${driver.displayName} (${driver.vehicleCategory})",
                        snippet = driver.vehicleRegNumber,
                        icon = BitmapDescriptorFactory.defaultMarker(
                            if (driver.vehicleCategory == "BIKE") BitmapDescriptorFactory.HUE_GREEN
                            else BitmapDescriptorFactory.HUE_YELLOW
                        )
                    )
                }
                if (otherPoint != null) {
                    Marker(
                        state = MarkerState(position = LatLng(otherPoint.lat, otherPoint.lng)),
                        title = if (isPickupPin) "Destination" else "Pickup",
                        snippet = otherPoint.address,
                        icon = BitmapDescriptorFactory.defaultMarker(
                            if (isPickupPin) BitmapDescriptorFactory.HUE_YELLOW
                            else BitmapDescriptorFactory.HUE_GREEN
                        )
                    )
                }
                if (routeInfo != null && routeInfo.points.size >= 2) {
                    Polyline(
                        points = routeInfo.points.map { LatLng(it.first, it.second) },
                        color = if (routeInfo.isLiveGoogleRoute) MasGreen else MasYellow,
                        width = 12f
                    )
                }
            }
        } else {
            // Clearly labeled interactive coordinate canvas when MAPS_API_KEY is not configured yet
            var centerLat by remember(selectedPoint.lat) { mutableDoubleStateOf(selectedPoint.lat) }
            var centerLng by remember(selectedPoint.lng) { mutableDoubleStateOf(selectedPoint.lng) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1E2220), MasBlack)
                        )
                    )
                    .pointerInput(selectedPoint) {
                        detectDragGestures(
                            onDrag = { change, dragAmount ->
                                change.consume()
                                centerLat += dragAmount.y * 0.00018
                                centerLng -= dragAmount.x * 0.00018
                            },
                            onDragEnd = {
                                onCoordinateChanged(centerLat, centerLng)
                            }
                        )
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 42.dp.toPx()
                    val offsetX = ((centerLng * 4000.0) % step.toDouble()).toFloat()
                    val offsetY = ((-centerLat * 4000.0) % step.toDouble()).toFloat()

                    // Clean city street grid lines
                    var x = offsetX
                    while (x < size.width) {
                        drawLine(
                            color = Color(0xFF282D2A),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1.5f
                        )
                        x += step
                    }
                    var y = offsetY
                    while (y < size.height) {
                        drawLine(
                            color = Color(0xFF282D2A),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 1.5f
                        )
                        y += step
                    }

                    // Stylized arterial avenues
                    drawLine(
                        color = Color(0xFF333935),
                        start = Offset(0f, size.height * 0.35f + offsetY * 0.5f),
                        end = Offset(size.width, size.height * 0.62f + offsetY * 0.5f),
                        strokeWidth = 10f
                    )
                    drawLine(
                        color = Color(0xFF333935),
                        start = Offset(size.width * 0.25f + offsetX * 0.5f, 0f),
                        end = Offset(size.width * 0.72f + offsetX * 0.5f, size.height),
                        strokeWidth = 8f
                    )

                    // Nearby active drivers plotted relative to center
                    nearbyDrivers.forEach { d ->
                        val dx = ((d.lng - centerLng) * 2600.0).toFloat()
                        val dy = (-(d.lat - centerLat) * 2600.0).toFloat()
                        val px = size.width / 2f + dx.coerceIn(-size.width / 2.2f, size.width / 2.2f)
                        val py = size.height / 2f + dy.coerceIn(-size.height / 2.2f, size.height / 2.2f)
                        drawCircle(
                            color = if (d.vehicleCategory == "BIKE") MasGreen else MasYellow,
                            radius = 9.dp.toPx(),
                            center = Offset(px, py)
                        )
                        drawCircle(
                            color = MasBlack,
                            radius = 4.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }

                    // Preview dashed curve to other pin if both selected
                    if (otherPoint != null) {
                        val odx = ((otherPoint.lng - centerLng) * 2200.0).toFloat()
                        val ody = (-(otherPoint.lat - centerLat) * 2200.0).toFloat()
                        val ox = (size.width / 2f + odx).coerceIn(28.dp.toPx(), size.width - 28.dp.toPx())
                        val oy = (size.height / 2f + ody).coerceIn(48.dp.toPx(), size.height - 48.dp.toPx())

                        val path = Path().apply {
                            moveTo(size.width / 2f, size.height / 2f)
                            quadraticTo(
                                (size.width / 2f + ox) / 2f,
                                minOf(size.height / 2f, oy) - 36.dp.toPx(),
                                ox, oy
                            )
                        }
                        drawPath(
                            path = path,
                            color = MasYellow.copy(alpha = 0.85f),
                            style = Stroke(
                                width = 4.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                            )
                        )
                        drawCircle(
                            color = if (isPickupPin) MasYellow else MasGreen,
                            radius = 8.dp.toPx(),
                            center = Offset(ox, oy)
                        )
                        drawCircle(
                            color = MasBlack,
                            radius = 3.dp.toPx(),
                            center = Offset(ox, oy)
                        )
                    }
                }

                // Clear transparent setup chip
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    color = MasBlack.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Map,
                            contentDescription = null,
                            tint = MasYellow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Drag pin · Add MAPS_API_KEY for live tiles",
                            style = MaterialTheme.typography.labelSmall,
                            color = MasWhite
                        )
                    }
                }

                // Live coordinate readout bottom-left
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp),
                    color = MasBlack.copy(alpha = 0.82f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.5f, %.5f", centerLat, centerLng),
                        style = MaterialTheme.typography.labelSmall,
                        color = MasGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Fixed Central Pin (inDrive-style)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = MasBlack,
                shape = RoundedCornerShape(50),
                shadowElevation = 4.dp
            ) {
                Text(
                    text = if (isPickupPin) "PICKUP" else "DROP-OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = pinColor,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = if (isPickupPin) "Pickup Pin" else "Destination Pin",
                tint = pinColor,
                modifier = Modifier.size(44.dp)
            )
            // Pin shadow dot
            Box(
                modifier = Modifier
                    .size(width = 14.dp, height = 5.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            )
        }

        // GPS Detect button
        if (onGpsClick != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onGpsClick)
                    .testTag("gps_locate_button"),
                color = MasWhite,
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = "Detect Current GPS Location",
                        tint = MasBlack,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun NoticeBanner(
    text: String,
    isError: Boolean = false,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = when {
        isError -> MasError.copy(alpha = 0.14f)
        isWarning -> MasWarningSoft
        else -> MasYellowSoft
    }
    val fg = when {
        isError -> MasError
        isWarning -> MasWarning
        else -> MasBlack
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = bg,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError || isWarning) Icons.Rounded.Warning else Icons.Rounded.GpsFixed,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MasBlack,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
