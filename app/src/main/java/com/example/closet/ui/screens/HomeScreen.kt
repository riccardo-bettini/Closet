@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.closet.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.closet.ui.updater.StartupUpdateDialog
import com.example.closet.ui.viewmodel.ClosetFolder
import com.example.closet.ui.viewmodel.ClosetViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// =========================================================================
// HELPER PER OTTIMIZZAZIONE IMMAGINI (COIL DOWNSAMPLING + GPU HARDWARE BITMAPS)
// =========================================================================

@Composable
fun rememberOptimizedPainter(
    uri: Uri?,
    targetSizeDp: Int = 120
): androidx.compose.ui.graphics.painter.Painter {
    val context = LocalContext.current
    val density = LocalDensity.current
    val px = with(density) { targetSizeDp.dp.roundToPx() }

    return rememberAsyncImagePainter(
        model = remember(uri, px) {
            ImageRequest.Builder(context)
                .data(uri)
                .size(px, px)
                .allowHardware(true)
                .crossfade(150)
                .build()
        }
    )
}

// =========================================================================
// HELPER TORCIA E SENSORI BUSSOLA
// =========================================================================

@Composable
fun rememberTorchState(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    val cameraManager = remember {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    var torchCameraId by remember { mutableStateOf<String?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }

    DisposableEffect(cameraManager) {
        if (cameraManager == null) return@DisposableEffect onDispose {}

        val foundId = try {
            cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
        torchCameraId = foundId

        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                if (cameraId == foundId) {
                    isTorchOn = enabled
                }
            }
        }

        try {
            cameraManager.registerTorchCallback(callback, null)
        } catch (_: Exception) {}

        onDispose {
            try {
                cameraManager.unregisterTorchCallback(callback)
            } catch (_: Exception) {}
        }
    }

    val toggleTorch = {
        val camId = torchCameraId
        if (cameraManager != null && camId != null) {
            try {
                cameraManager.setTorchMode(camId, !isTorchOn)
            } catch (_: Exception) {
                Toast.makeText(context, "Impossibile attivare la torcia", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Flash non disponibile su questo dispositivo", Toast.LENGTH_SHORT).show()
        }
    }

    return isTorchOn to toggleTorch
}

@Immutable
data class CompassReading(
    val azimuthDegrees: Float = 0f,
    val pitchDegrees: Float = 0f,
    val rollDegrees: Float = 0f
)

@Composable
fun rememberCompassReading(): CompassReading {
    val context = LocalContext.current
    var reading by remember { mutableStateOf(CompassReading()) }

    DisposableEffect(context) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) return@DisposableEffect onDispose {}

        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        val rotationMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasGeomagnetic = false
        var smoothedAzimuth = 0f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null) return
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        val rawAzimuth = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat() + 360f) % 360f)
                        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()

                        var delta = rawAzimuth - smoothedAzimuth
                        if (delta > 180f) delta -= 360f
                        if (delta < -180f) delta += 360f
                        smoothedAzimuth = (smoothedAzimuth + delta * 0.22f + 360f) % 360f

                        reading = CompassReading(
                            azimuthDegrees = smoothedAzimuth,
                            pitchDegrees = pitch,
                            rollDegrees = roll
                        )
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        gravity[0] = gravity[0] * 0.85f + event.values[0] * 0.15f
                        gravity[1] = gravity[1] * 0.85f + event.values[1] * 0.15f
                        gravity[2] = gravity[2] * 0.85f + event.values[2] * 0.15f
                        hasGravity = true
                        if (hasGeomagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.getOrientation(rotationMatrix, orientationAngles)
                            val rawAzimuth = ((Math.toDegrees(orientationAngles[0].toDouble()).toFloat() + 360f) % 360f)
                            val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                            val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()

                            var delta = rawAzimuth - smoothedAzimuth
                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f
                            smoothedAzimuth = (smoothedAzimuth + delta * 0.22f + 360f) % 360f

                            reading = CompassReading(
                                azimuthDegrees = smoothedAzimuth,
                                pitchDegrees = pitch,
                                rollDegrees = roll
                            )
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        geomagnetic[0] = geomagnetic[0] * 0.85f + event.values[0] * 0.15f
                        geomagnetic[1] = geomagnetic[1] * 0.85f + event.values[1] * 0.15f
                        geomagnetic[2] = geomagnetic[2] * 0.85f + event.values[2] * 0.15f
                        hasGeomagnetic = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            if (accelSensor != null) sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            if (magSensor != null) sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    return reading
}

fun getCardinalLabel(degrees: Float): Pair<String, String> {
    val norm = ((degrees % 360f) + 360f) % 360f
    return when {
        norm >= 337.5f || norm < 22.5f -> "N" to "Nord"
        norm < 67.5f -> "NE" to "Nord-Est"
        norm < 112.5f -> "E" to "Est"
        norm < 157.5f -> "SE" to "Sud-Est"
        norm < 202.5f -> "S" to "Sud"
        norm < 247.5f -> "SO" to "Sud-Ovest"
        norm < 292.5f -> "O" to "Ovest"
        else -> "NO" to "Nord-Ovest"
    }
}
// =========================================================================
// ISOLA SUPERIORE AZIONI (ONE UI TOP ACTION ISLAND)
// =========================================================================

private enum class TopIslandLeadingAction { NONE, SEARCH, SCHOOL }

@Composable
fun OneUITopActionIsland(
    showSearchButton: Boolean = false,
    isSearchActive: Boolean = false,
    onSearchClick: () -> Unit = {},
    showSchoolScheduleButton: Boolean = false,
    schoolAccent: Color = LocalOneUIColors.current.accent,
    onSchoolScheduleClick: () -> Unit = {},
    showTodayButton: Boolean = false,
    todayDayNumber: String = "",
    todayAccent: Color = LocalOneUIColors.current.accent,
    onTodayClick: () -> Unit = {},
    hasActiveReminders: Boolean = false,
    onReminderClick: () -> Unit = {},
    isMoreMenuOpen: Boolean = false,
    onMoreOptionsClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val moreRotation by animateFloatAsState(
        targetValue = if (isMoreMenuOpen) 90f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "moreIconRotation"
    )

    val currentLeadingAction = when {
        showSearchButton -> TopIslandLeadingAction.SEARCH
        showSchoolScheduleButton -> TopIslandLeadingAction.SCHOOL
        else -> TopIslandLeadingAction.NONE
    }
    var lastActiveLeadingAction by remember { mutableStateOf(TopIslandLeadingAction.SEARCH) }
    SideEffect {
        if (currentLeadingAction != TopIslandLeadingAction.NONE) {
            lastActiveLeadingAction = currentLeadingAction
        }
    }
    val shownLeadingAction = if (currentLeadingAction != TopIslandLeadingAction.NONE) {
        currentLeadingAction
    } else {
        lastActiveLeadingAction
    }

    val reminderBgColor by animateColorAsState(
        targetValue = if (hasActiveReminders) colors.accent else colors.surfaceSecondary,
        animationSpec = tween(200),
        label = "topIslandReminderBg"
    )
    val reminderTint by animateColorAsState(
        targetValue = if (hasActiveReminders) Color.White else colors.textSecondary,
        animationSpec = tween(200),
        label = "topIslandReminderTint"
    )
    val moreBgColor by animateColorAsState(
        targetValue = if (isMoreMenuOpen) colors.accentContainer else Color.Transparent,
        animationSpec = tween(180),
        label = "topIslandMoreBg"
    )
    val moreTint by animateColorAsState(
        targetValue = if (isMoreMenuOpen) colors.accent else colors.textPrimary,
        animationSpec = tween(180),
        label = "topIslandMoreTint"
    )

    Surface(
        shape = CircleShape,
        color = colors.islandBackground,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.height(44.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = showTodayButton,
                enter = fadeIn(tween(180)) + expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + scaleIn(
                    initialScale = 0.7f,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut(tween(130)) + shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + scaleOut(targetScale = 0.7f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(todayAccent.copy(alpha = if (colors.isDark) 0.22f else 0.14f))
                            .border(
                                width = 1.5.dp,
                                color = todayAccent,
                                shape = CircleShape
                            )
                            .clickable(onClick = onTodayClick),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = todayDayNumber,
                            color = todayAccent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Default,
                            style = ComposeTextStyle(platformStyle = PlatformTextStyle(includeFontPadding = false))
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = currentLeadingAction != TopIslandLeadingAction.NONE,
                enter = fadeIn(tween(200)) + expandHorizontally(
                    expandFrom = Alignment.End,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ) + scaleIn(
                    initialScale = 0.65f,
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut(tween(140)) + shrinkHorizontally(
                    shrinkTowards = Alignment.End,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ) + scaleOut(targetScale = 0.65f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(
                        targetState = shownLeadingAction,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.7f,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
                            )) togetherWith (fadeOut(tween(110)) + scaleOut(targetScale = 0.7f))
                        },
                        label = "topIslandLeadingActionMorph"
                    ) { action ->
                        when (action) {
                            TopIslandLeadingAction.SEARCH -> {
                                val searchBgColor by animateColorAsState(
                                    targetValue = if (isSearchActive) colors.accent else Color.Transparent,
                                    animationSpec = tween(180),
                                    label = "topIslandSearchBg"
                                )
                                val searchTint by animateColorAsState(
                                    targetValue = if (isSearchActive) Color.White else colors.textPrimary,
                                    animationSpec = tween(180),
                                    label = "topIslandSearchTint"
                                )
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(searchBgColor)
                                        .clickable(onClick = onSearchClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Cerca",
                                        tint = searchTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            TopIslandLeadingAction.SCHOOL -> {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceSecondary)
                                        .clickable(onClick = onSchoolScheduleClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.School,
                                        contentDescription = "Orario settimanale",
                                        tint = schoolAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            TopIslandLeadingAction.NONE -> {
                                Spacer(modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(reminderBgColor)
                    .clickable(onClick = onReminderClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasActiveReminders) Icons.Filled.Notifications else Icons.Outlined.Notifications,
                    contentDescription = "Promemoria",
                    tint = reminderTint,
                    modifier = Modifier.size(19.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(moreBgColor)
                    .clickable(onClick = onMoreOptionsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Opzioni",
                    tint = moreTint,
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = moreRotation }
                )
            }
        }
    }
}

@Composable
fun TopActionMenuItem(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    titleColor: Color = LocalOneUIColors.current.textPrimary,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.5.dp)
            )
            Text(
                text = title,
                color = titleColor,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.basicMarquee()
            )
        }
    }
}

// =========================================================================
// ISOLA INFERIORE FLOTTANTE DINAMICA (DA 2 A 5 SCHEDE - 120 FPS)
// =========================================================================

@Composable
private fun getIslandTabIcons(tab: IslandTabType): Pair<ImageVector, ImageVector> = when (tab) {
    IslandTabType.HOME -> Icons.Filled.Home to Icons.Outlined.Home
    IslandTabType.WARDROBE -> Icons.Filled.Checkroom to Icons.Outlined.Checkroom
    IslandTabType.FUNCTIONS -> Icons.Default.DashboardCustomize to Icons.Default.DashboardCustomize
    IslandTabType.CALENDAR -> Icons.Filled.CalendarMonth to Icons.Outlined.CalendarMonth
    IslandTabType.CLOSET_PHOTOS -> Icons.Filled.CameraAlt to Icons.Outlined.CameraAlt
    IslandTabType.MOVE -> Icons.Default.SyncAlt to Icons.Outlined.SyncAlt
    IslandTabType.LAUNDRY -> Icons.Filled.LocalLaundryService to Icons.Outlined.LocalLaundryService
    IslandTabType.TRIP -> Icons.Filled.Work to Icons.Outlined.Work
    IslandTabType.TRANSFERS_ACTIVITY -> Icons.Default.History to Icons.Outlined.History
    IslandTabType.TOOLS -> Icons.Filled.Construction to Icons.Outlined.Construction
}

fun calculateOneUIFloatingIslandWidth(tabCount: Int): Dp {
    val safeTabCount = tabCount.coerceIn(2, MAX_ISLAND_TABS)
    val collapsedWidthF = when {
        safeTabCount <= 3 -> 42f
        safeTabCount == 4 -> 38f
        else -> 34f
    }
    val expandedExtraWidthF = when {
        safeTabCount <= 3 -> 42f
        safeTabCount == 4 -> 38f
        else -> 36f
    }
    val spacingF = 4f
    val horizontalPadF = 5f
    return (
            horizontalPadF * 2f +
                    safeTabCount * collapsedWidthF +
                    expandedExtraWidthF +
                    (safeTabCount - 1) * spacingF
            ).dp
}

@Composable
fun OneUIFloatingIsland(
    tabs: List<IslandTabType>,
    currentPosition: Float,
    isDraggingCursor: Boolean,
    onTabSelected: (Int, IslandTabType) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val density = LocalDensity.current

    val tabCount = tabs.size.coerceIn(2, MAX_ISLAND_TABS)
    val collapsedWidthF = when {
        tabCount <= 3 -> 42f
        tabCount == 4 -> 38f
        else -> 34f
    }
    val expandedExtraWidthF = when {
        tabCount <= 3 -> 42f
        tabCount == 4 -> 38f
        else -> 36f
    }
    val spacingF = 4f
    val horizontalPadF = 5f
    val slotStepF = collapsedWidthF + spacingF
    val totalIslandWidthDp = calculateOneUIFloatingIslandWidth(tabCount)

    val slotStepPx = with(density) { slotStepF.dp.toPx() }
    var accumulatedDeltaX by remember { mutableFloatStateOf(0f) }

    val safePos = currentPosition.coerceIn(0f, (tabCount - 1).toFloat())
    val fraction = (safePos - safePos.toInt()).coerceIn(0f, 1f)
    val stretch = (sin(fraction * Math.PI.toFloat()) * 10f).coerceAtLeast(0f)
    val cursorWidth = (collapsedWidthF + expandedExtraWidthF + stretch).dp
    val cursorOffset = ((safePos * slotStepF) - (stretch / 2f)).dp

    val cursorColor = if (colors.isDark) Color(0xFF282D37) else Color(0xFFE5E8EF)

    val cursorScale by animateFloatAsState(
        targetValue = if (isDraggingCursor) 1.05f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cursorScaleAnim"
    )

    val cursorOffsetPx = with(density) { cursorOffset.toPx() }
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = Modifier
            .height(54.dp)
            .width(totalIslandWidthDp)
            .pointerInput(tabCount, slotStepPx) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        accumulatedDeltaX = 0f
                        currentOnDragStart()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDeltaX += dragAmount.x
                        val deltaPages = accumulatedDeltaX / slotStepPx
                        currentOnDragDelta(deltaPages)
                    },
                    onDragEnd = {
                        currentOnDragEnd()
                        accumulatedDeltaX = 0f
                    },
                    onDragCancel = {
                        currentOnDragCancel()
                        accumulatedDeltaX = 0f
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPadF.dp, vertical = 4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = cursorOffsetPx
                        scaleX = cursorScale
                        scaleY = cursorScale
                    }
                    .width(cursorWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(cursorColor)
                    .border(
                        width = if (isDraggingCursor) 1.dp else 0.5.dp,
                        color = if (isDraggingCursor) colors.accent else colors.cardBorder,
                        shape = CircleShape
                    )
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(spacingF.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selectionWeight = (1.0f - abs(safePos - index.toFloat())).coerceIn(0f, 1f)
                    val tabWidth = (collapsedWidthF + expandedExtraWidthF * selectionWeight).dp
                    val (selectedIcon, unselectedIcon) = getIslandTabIcons(tab)

                    FloatingIslandItem(
                        label = tab.label,
                        tabWidth = tabWidth,
                        selectionWeight = selectionWeight,
                        selectedIcon = selectedIcon,
                        unselectedIcon = unselectedIcon,
                        onClick = { onTabSelected(index, tab) }
                    )
                }
            }
        }
    }
}

@Composable
fun OneUIVerticalFloatingIsland(
    tabs: List<IslandTabType>,
    currentPosition: Float,
    isDraggingCursor: Boolean,
    onTabSelected: (Int, IslandTabType) -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val density = LocalDensity.current

    val tabCount = tabs.size.coerceIn(2, MAX_ISLAND_TABS)
    val collapsedHeightF = when {
        tabCount <= 3 -> 44f
        tabCount == 4 -> 40f
        else -> 36f
    }
    val expandedExtraHeightF = when {
        tabCount <= 3 -> 16f
        tabCount == 4 -> 14f
        else -> 12f
    }
    val spacingF = 4f
    val verticalPadF = 5f
    val slotStepF = collapsedHeightF + spacingF
    val totalIslandHeightDp = (
            (verticalPadF * 2) +
                    (tabCount * collapsedHeightF) +
                    expandedExtraHeightF +
                    ((tabCount - 1) * spacingF)
            ).dp

    val slotStepPx = with(density) { slotStepF.dp.toPx() }
    var accumulatedDeltaY by remember { mutableFloatStateOf(0f) }

    val safePos = currentPosition.coerceIn(0f, (tabCount - 1).toFloat())
    val fraction = (safePos - safePos.toInt()).coerceIn(0f, 1f)
    val stretch = (sin(fraction * Math.PI.toFloat()) * 8f).coerceAtLeast(0f)
    val cursorHeight = (collapsedHeightF + expandedExtraHeightF + stretch).dp
    val cursorOffset = ((safePos * slotStepF) - (stretch / 2f)).dp

    val cursorColor = if (colors.isDark) Color(0xFF282D37) else Color(0xFFE5E8EF)

    val cursorScale by animateFloatAsState(
        targetValue = if (isDraggingCursor) 1.05f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "verticalCursorScaleAnim"
    )

    val cursorOffsetPx = with(density) { cursorOffset.toPx() }
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = Modifier
            .width(54.dp)
            .height(totalIslandHeightDp)
            .pointerInput(tabCount, slotStepPx) {
                detectDragGesturesAfterLongPress(
                    onDragStart = {
                        accumulatedDeltaY = 0f
                        currentOnDragStart()
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDeltaY += dragAmount.y
                        val deltaPages = accumulatedDeltaY / slotStepPx
                        currentOnDragDelta(deltaPages)
                    },
                    onDragEnd = {
                        currentOnDragEnd()
                        accumulatedDeltaY = 0f
                    },
                    onDragCancel = {
                        currentOnDragCancel()
                        accumulatedDeltaY = 0f
                    }
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = verticalPadF.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationY = cursorOffsetPx
                        scaleX = cursorScale
                        scaleY = cursorScale
                    }
                    .height(cursorHeight)
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(cursorColor)
                    .border(
                        width = if (isDraggingCursor) 1.dp else 0.5.dp,
                        color = if (isDraggingCursor) colors.accent else colors.cardBorder,
                        shape = CircleShape
                    )
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(spacingF.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selectionWeight = (1.0f - abs(safePos - index.toFloat())).coerceIn(0f, 1f)
                    val tabHeight = (collapsedHeightF + expandedExtraHeightF * selectionWeight).dp
                    val (selectedIcon, unselectedIcon) = getIslandTabIcons(tab)
                    val interactionSource = remember { MutableInteractionSource() }
                    val iconColor = androidx.compose.ui.graphics.lerp(
                        colors.textSecondary,
                        colors.textPrimary,
                        selectionWeight
                    )

                    Box(
                        modifier = Modifier
                            .height(tabHeight)
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onTabSelected(index, tab) }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selectionWeight > 0.5f) selectedIcon else unselectedIcon,
                                contentDescription = tab.label,
                                tint = iconColor,
                                modifier = Modifier.size((18.5f + 1.5f * selectionWeight).dp)
                            )
                            if (selectionWeight > 0.25f) {
                                val textAlpha = ((selectionWeight - 0.25f) / 0.75f).coerceIn(0f, 1f)
                                Text(
                                    text = tab.label,
                                    color = colors.textPrimary.copy(alpha = textAlpha),
                                    fontSize = 8.5.sp,
                                    lineHeight = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier
                                        .padding(horizontal = 2.dp)
                                        .basicMarquee()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesFloatingButton(
    onClick: () -> Unit = {}
) {
    val colors = LocalOneUIColors.current
    Surface(
        shape = CircleShape,
        color = colors.islandBackground,
        border = BorderStroke(0.5.dp, colors.cardBorder),
        tonalElevation = 8.dp,
        shadowElevation = 16.dp,
        modifier = Modifier
            .size(54.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = "Preferiti",
                tint = colors.textPrimary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun FloatingIslandItem(
    label: String,
    tabWidth: Dp,
    selectionWeight: Float,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val interactionSource = remember { MutableInteractionSource() }

    val iconColor = androidx.compose.ui.graphics.lerp(
        colors.textSecondary,
        colors.textPrimary,
        selectionWeight
    )

    Box(
        modifier = Modifier
            .width(tabWidth)
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selectionWeight > 0.5f) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = iconColor,
            modifier = Modifier
                .size((18.5f + 1.5f * selectionWeight).dp)
                .offset(y = (-6.5f * selectionWeight).dp)
        )

        if (selectionWeight > 0.15f) {
            val textAlpha = ((selectionWeight - 0.15f) / 0.85f).coerceIn(0f, 1f)
            Text(
                text = label,
                color = colors.textPrimary.copy(alpha = textAlpha),
                fontSize = 9.5.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .offset(y = 11.dp)
                    .basicMarquee()
            )
        }
    }
}

// =========================================================================
// CARD EXTRA "ARMADIO" QUANDO L'ARMADIO NON È NELL'ISOLA INFERIORE
// =========================================================================

@Composable
private fun WardrobeFunctionBannerCard(
    itemsCount: Int,
    closetsCount: Int,
    useDistinctColors: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val wardrobeTint = if (useDistinctColors) Color(0xFF14B8A6) else colors.accent

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.cardBackground,
        border = BorderStroke(1.dp, wardrobeTint.copy(alpha = 0.45f)),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(wardrobeTint.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Checkroom,
                        contentDescription = "Armadio",
                        tint = wardrobeTint,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Armadio",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "$itemsCount capi in $closetsCount armadi • Tocca per aprire",
                        fontSize = 12.sp,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = wardrobeTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

// =========================================================================
// SCHERMATA PRINCIPALE (HOME SCREEN)
// =========================================================================

@Composable
fun HomeScreen(
    viewModel: ClosetViewModel,
    onAddItemClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val appVersionName = remember(context) {
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            "1.0.0"
        }
    }

    LaunchedEffect(Unit) {
        viewModel.checkForStartupUpdates(appVersionName)
        viewModel.checkReleaseNotes(appVersionName)
    }

    val coroutineScope = rememberCoroutineScope()
    val (isGlobalTorchOn, toggleGlobalTorch) = rememberTorchState()

    val islandTabs = viewModel.islandTabs
    val maxPageIndex = (islandTabs.size - 1).coerceAtLeast(1)
    val homePageIndex = islandTabs.indexOf(IslandTabType.HOME).takeIf { it != -1 } ?: 0

    val pagerState = rememberPagerState(
        initialPage = homePageIndex,
        pageCount = { islandTabs.size.coerceAtLeast(2) }
    )

    val currentTab = islandTabs.getOrNull(pagerState.currentPage) ?: IslandTabType.HOME
    var isShowingSettings by remember { mutableStateOf(false) }
    var isReminderPopupOpen by remember { mutableStateOf(false) }
    var openNewReminderDirectly by remember { mutableStateOf(false) }
    var showHomePageManagerDialog by remember { mutableStateOf(false) }
    var requestedHomePageJump by remember { mutableStateOf<Int?>(null) }

    // Stato per quando l'Armadio non è nell'isola ma viene aperto come funzione dentro "Funzioni"
    var isWardrobeOpenedAsSubFunction by remember { mutableStateOf(false) }

    val homeScrollState = rememberScrollState()
    var homeScrollToTopTrigger by remember { mutableIntStateOf(0) }
    var wardrobeScrollToTopTrigger by remember { mutableIntStateOf(0) }
    val calendarDockedController = remember { CalendarDockedController() }
    val moveDockedController = remember { MoveDockedController() }
    val laundryDockedController = remember { MoveDockedController() }
    val tripDockedController = remember { TripDockedController() }
    val transfersDockedController = remember { TransfersDockedController() }
    val toolsDockedController = remember { ToolsDockedController() }

    LaunchedEffect(currentTab) {
        if (currentTab != IslandTabType.CALENDAR && calendarDockedController.isDayEventsPanelExpanded) {
            calendarDockedController.isWeekViewOnly = false
            calendarDockedController.syncMonthOnCollapseTrigger++
            calendarDockedController.isDayEventsPanelExpanded = false
        }
        if (currentTab != IslandTabType.MOVE && moveDockedController.isSearchActive) {
            moveDockedController.isSearchActive = false
        }
        if (currentTab != IslandTabType.LAUNDRY && laundryDockedController.isSearchActive) {
            laundryDockedController.isSearchActive = false
        }
        if (currentTab != IslandTabType.TRIP && tripDockedController.isSearchActive) {
            tripDockedController.isSearchActive = false
        }
        if (currentTab != IslandTabType.TOOLS && toolsDockedController.isEditMode) {
            toolsDockedController.toggleEditModeTrigger++
        }
    }

    // Se riduci il numero di schede nell'isola, evita che il pager resti fuori range
    LaunchedEffect(islandTabs.size) {
        if (pagerState.currentPage >= islandTabs.size && islandTabs.isNotEmpty()) {
            pagerState.scrollToPage((islandTabs.size - 1).coerceAtLeast(0))
        }
        if (islandTabs.contains(IslandTabType.WARDROBE)) {
            isWardrobeOpenedAsSubFunction = false
        }
    }

    var isDraggingCursor by remember { mutableStateOf(false) }
    var dragStartPosition by remember { mutableFloatStateOf(homePageIndex.toFloat()) }
    var islandDragPosition by remember { mutableFloatStateOf(homePageIndex.toFloat()) }

    LaunchedEffect(islandDragPosition, isDraggingCursor, maxPageIndex) {
        if (isDraggingCursor) {
            val targetPage = islandDragPosition.roundToInt().coerceIn(0, maxPageIndex)
            val targetFraction = (islandDragPosition - targetPage).coerceIn(-0.5f, 0.5f)
            pagerState.scrollToPage(page = targetPage, pageOffsetFraction = targetFraction)
        }
    }

    val currentDisplayPosition by remember {
        derivedStateOf {
            val maxPos = (islandTabs.size - 1).coerceAtLeast(1).toFloat()
            if (isDraggingCursor) {
                islandDragPosition.coerceIn(0f, maxPos)
            } else {
                (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, maxPos)
            }
        }
    }

    val pageBackStack = remember { mutableStateListOf(homePageIndex) }
    var isBackScrolling by remember { mutableStateOf(false) }

    var isTopMenuOpen by remember { mutableStateOf(false) }
    var isFavoriteIslandOpen by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, homePageIndex) {
        val current = pagerState.currentPage
        isTopMenuOpen = false
        isFavoriteIslandOpen = false
        if (!isDraggingCursor) {
            islandDragPosition = current.toFloat()
            dragStartPosition = current.toFloat()
        }
        if (isBackScrolling) {
            isBackScrolling = false
        } else {
            if (current == homePageIndex) {
                pageBackStack.clear()
                pageBackStack.add(homePageIndex)
            } else {
                if (pageBackStack.isEmpty() || pageBackStack.last() != current) {
                    pageBackStack.add(current)
                }
            }
        }
    }

    val currentTheme = viewModel.currentTheme
    val systemInDark = isSystemInDarkTheme()
    val isDarkEffective = remember(currentTheme, systemInDark) {
        when (currentTheme) {
            AppTheme.SYSTEM -> systemInDark
            AppTheme.LIGHT -> false
            AppTheme.DARK, AppTheme.AMOLED -> true
        }
    }

    val customAccent = viewModel.customAccentColor
    val effectiveAccent = remember(customAccent, isDarkEffective) {
        customAccent ?: if (isDarkEffective) Color(0xFF53B5A2) else Color(0xFF1B8A74)
    }
    val effectiveAccentContainer = remember(customAccent, isDarkEffective) {
        if (customAccent != null) {
            customAccent.copy(alpha = if (isDarkEffective) 0.22f else 0.16f)
        } else {
            if (isDarkEffective) Color(0xFF1B2E2A) else Color(0xFFD4EFE8)
        }
    }

    val themeColors = remember(currentTheme, isDarkEffective, effectiveAccent, effectiveAccentContainer) {
        when {
            currentTheme == AppTheme.AMOLED -> AmoledOneUIColors.copy(
                accent = effectiveAccent,
                accentContainer = effectiveAccentContainer
            )
            isDarkEffective -> DarkOneUIColors.copy(
                accent = effectiveAccent,
                accentContainer = effectiveAccentContainer
            )
            else -> LightOneUIColors.copy(
                accent = effectiveAccent,
                accentContainer = effectiveAccentContainer
            )
        }
    }

    var isEditMode by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showHomeOptionsDialog by remember { mutableStateOf(false) }
    var currentHomePagerPage by remember { mutableIntStateOf(0) }

    val today = remember { LocalDate.now() }

    var isFunctionEditMode by remember { mutableStateOf(false) }
    var isFunctionOptionsMenuOpen by remember { mutableStateOf(false) }
    var isFunctionsSubScreenActive by remember { mutableStateOf(false) }
    var originalFunctionOrder by remember { mutableStateOf<List<String>>(emptyList()) }
    var targetFunctionSubScreen by remember { mutableStateOf<FunctionSubScreen?>(null) }

    var showAddClothingSheet by remember { mutableStateOf(false) }
    var showManageClosetsDialog by remember { mutableStateOf(false) }
    var showManageTagsDialog by remember { mutableStateOf(false) }
    var showIslandTabsEditorDialog by remember { mutableStateOf(false) }
    var showFavoriteEditorDialog by remember { mutableStateOf(false) }
    var isItemEditMode by remember { mutableStateOf(false) }
    var isItemEditAddMenuOpen by remember { mutableStateOf(false) }
    var showDeleteSelectedConfirmDialog by remember { mutableStateOf(false) }
    var isCameraActive by remember { mutableStateOf(false) }
    var isWardrobeSearchActive by remember { mutableStateOf(false) }
    var wardrobeSearchQuery by remember { mutableStateOf("") }
    var wardrobeFilterTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var targetWardrobeCloset by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isWardrobeOpenedAsSubFunction) {
        if (!isWardrobeOpenedAsSubFunction && currentTab != IslandTabType.WARDROBE) {
            isWardrobeSearchActive = false
            wardrobeSearchQuery = ""
            wardrobeFilterTags = emptySet()
        }
    }

    val selectedItemIds = remember { mutableStateListOf<String>() }
    val selectedItemQuantities = remember { mutableStateMapOf<String, Int>() }
    var onRequestCreateFolder by remember { mutableStateOf(false) }
    var onRequestMoveItems by remember { mutableStateOf(false) }

    var originalClothingState by remember { mutableStateOf<List<ClothingItem>>(emptyList()) }
    var originalFolderState by remember { mutableStateOf<List<ClosetFolder>>(emptyList()) }
    var originalWidgetsState by remember { mutableStateOf<List<PlacedWidget>>(emptyList()) }

    // Helper universale per navigare a qualsiasi scheda (se è nell'isola) o aprirla dentro "Funzioni" (se non è nell'isola)
    fun navigateToTabOrFunction(targetTab: IslandTabType) {
        val idxInIsland = islandTabs.indexOf(targetTab)
        if (idxInIsland != -1) {
            isWardrobeOpenedAsSubFunction = false
            targetFunctionSubScreen = null
            coroutineScope.launch { pagerState.animateScrollToPage(idxInIsland) }
        } else {
            val fnIdx = islandTabs.indexOf(IslandTabType.FUNCTIONS).coerceAtLeast(0)
            if (targetTab == IslandTabType.WARDROBE) {
                isWardrobeOpenedAsSubFunction = true
            } else {
                isWardrobeOpenedAsSubFunction = false
                targetFunctionSubScreen = targetTab.toFunctionSubScreenOrNull()
            }
            coroutineScope.launch { pagerState.animateScrollToPage(fnIdx) }
        }
    }

    LaunchedEffect(viewModel.pendingNavigationFunction) {
        val target = viewModel.pendingNavigationFunction ?: return@LaunchedEffect
        viewModel.pendingNavigationFunction = null
        when (target) {
            "SETTINGS" -> isShowingSettings = true
            "WARDROBE" -> navigateToTabOrFunction(IslandTabType.WARDROBE)
            "CALENDAR" -> navigateToTabOrFunction(IslandTabType.CALENDAR)
            "CLOSET_PHOTOS" -> navigateToTabOrFunction(IslandTabType.CLOSET_PHOTOS)
            "MOVE" -> navigateToTabOrFunction(IslandTabType.MOVE)
            "LAUNDRY" -> navigateToTabOrFunction(IslandTabType.LAUNDRY)
            "TRIP" -> navigateToTabOrFunction(IslandTabType.TRIP)
            "TRANSFERS_ACTIVITY" -> navigateToTabOrFunction(IslandTabType.TRANSFERS_ACTIVITY)
            "TOOLS" -> navigateToTabOrFunction(IslandTabType.TOOLS)
            else -> {}
        }
    }

    // Indica se in questo momento l'utente sta visualizzando l'Armadio (o come scheda dell'isola o come sotto-funzione)
    val isCurrentlyViewingWardrobe = (currentTab == IslandTabType.WARDROBE) ||
            (currentTab == IslandTabType.FUNCTIONS && isWardrobeOpenedAsSubFunction)

    LaunchedEffect(isFunctionEditMode) {
        if (isFunctionEditMode) {
            originalFunctionOrder = viewModel.functionOrder.toList()
        } else {
            isFunctionOptionsMenuOpen = false
        }
    }

    LaunchedEffect(isItemEditMode) {
        if (isItemEditMode) {
            originalClothingState = viewModel.clothingItems.toList()
            originalFolderState = viewModel.closetFolders.toList()
        } else {
            isItemEditAddMenuOpen = false
            if (isWardrobeSearchActive) {
                isWardrobeSearchActive = false
                wardrobeSearchQuery = ""
                wardrobeFilterTags = emptySet()
            }
        }
    }

    LaunchedEffect(isEditMode) {
        if (isEditMode) {
            originalWidgetsState = viewModel.homeWidgets.toList()
        }
    }

    var showDiscardConfirmDialog by remember { mutableStateOf(false) }

    val isAnyEditModeActive = isEditMode || isItemEditMode || isFunctionEditMode
    val homeWidgets = viewModel.homeWidgets.toList()

    val isInFunctionsGridSubScreen = (currentTab == IslandTabType.FUNCTIONS && isFunctionsSubScreenActive)
    val isViewingWardrobeAsSubFunction = currentTab == IslandTabType.FUNCTIONS &&
            isWardrobeOpenedAsSubFunction &&
            !islandTabs.contains(IslandTabType.WARDROBE)

    LaunchedEffect(isViewingWardrobeAsSubFunction) {
        if (isViewingWardrobeAsSubFunction) {
            isTopMenuOpen = false
        }
    }

    val shouldInterceptBack = !isInFunctionsGridSubScreen && (
            showHomeOptionsDialog ||
            isCameraActive ||
                    showDeleteSelectedConfirmDialog ||
                    isItemEditAddMenuOpen ||
                    isFunctionOptionsMenuOpen ||
                    isFavoriteIslandOpen ||
                    isTopMenuOpen ||
                    isItemEditMode ||
                    isFunctionEditMode ||
                    isEditMode ||
                    toolsDockedController.isEditMode ||
                    isShowingSettings ||
                    isWardrobeSearchActive ||
                    isWardrobeOpenedAsSubFunction ||
                    pagerState.currentPage != homePageIndex ||
                    pageBackStack.size > 1
            )

    BackHandler(enabled = shouldInterceptBack) {
        when {
            showHomeOptionsDialog -> showHomeOptionsDialog = false
            isCameraActive -> isCameraActive = false
            showDeleteSelectedConfirmDialog -> showDeleteSelectedConfirmDialog = false
            isItemEditAddMenuOpen -> isItemEditAddMenuOpen = false
            isFunctionOptionsMenuOpen -> isFunctionOptionsMenuOpen = false
            isFavoriteIslandOpen -> isFavoriteIslandOpen = false
            isTopMenuOpen -> isTopMenuOpen = false
            isWardrobeSearchActive -> {
                isWardrobeSearchActive = false
                wardrobeSearchQuery = ""
                wardrobeFilterTags = emptySet()
            }
            isItemEditMode -> {
                val hasChanges = viewModel.clothingItems.toList() != originalClothingState ||
                        viewModel.closetFolders.toList() != originalFolderState
                if (hasChanges) {
                    showDiscardConfirmDialog = true
                } else {
                    selectedItemIds.clear()
                    selectedItemQuantities.clear()
                    isItemEditMode = false
                    isItemEditAddMenuOpen = false
                }
            }
            isFunctionEditMode -> {
                val hasChanges = viewModel.functionOrder.toList() != originalFunctionOrder
                if (hasChanges) {
                    showDiscardConfirmDialog = true
                } else {
                    isFunctionEditMode = false
                    isFunctionOptionsMenuOpen = false
                }
            }
            isEditMode -> {
                val hasChanges = viewModel.homeWidgets.toList() != originalWidgetsState
                if (hasChanges) {
                    showDiscardConfirmDialog = true
                } else {
                    isEditMode = false
                }
            }
            toolsDockedController.isEditMode -> {
                toolsDockedController.toggleEditModeTrigger++
            }
            isShowingSettings -> isShowingSettings = false
            isWardrobeOpenedAsSubFunction -> {
                isWardrobeOpenedAsSubFunction = false
            }
            pageBackStack.size > 1 -> {
                pageBackStack.removeAt(pageBackStack.lastIndex)
                val prevPage = pageBackStack.last().coerceIn(0, maxPageIndex)
                isBackScrolling = true
                coroutineScope.launch { pagerState.animateScrollToPage(prevPage) }
            }
            pagerState.currentPage != homePageIndex -> {
                pageBackStack.clear()
                pageBackStack.add(homePageIndex)
                isBackScrolling = true
                coroutineScope.launch { pagerState.animateScrollToPage(homePageIndex) }
            }
        }
    }

    val adaptive = rememberAdaptiveLayoutInfo(
        landscapeEnabled = viewModel.landscapeViewEnabled,
        tabletEnabled = viewModel.tabletViewEnabled
    )

    CompositionLocalProvider(
        LocalOneUIColors provides themeColors,
        LocalWheelHapticsEnabled provides viewModel.wheelHapticsEnabled,
        LocalWheelHapticIntensity provides viewModel.wheelHapticIntensity,
        LocalAdaptiveLayoutInfo provides adaptive
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(themeColors.backgroundBrush)
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
            if (isItemEditMode && isItemEditAddMenuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(28f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isItemEditAddMenuOpen = false }
                )
            }

            if (isFunctionEditMode && isFunctionOptionsMenuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(28f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isFunctionOptionsMenuOpen = false }
                )
            }

            if (isFavoriteIslandOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(28f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isFavoriteIslandOpen = false }
                )
            }

            if (isTopMenuOpen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(24f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { isTopMenuOpen = false }
                )
            }

            AnimatedContent(
                targetState = isShowingSettings,
                transitionSpec = {
                    val easing = androidx.compose.animation.core.FastOutSlowInEasing
                    if (targetState) {
                        (slideInHorizontally(tween(300, easing = easing)) { width -> width / 4 } +
                                fadeIn(tween(280, easing = easing)) +
                                scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = tween(300, easing = easing)
                                ))
                            .togetherWith(
                                slideOutHorizontally(tween(240, easing = easing)) { width -> -width / 6 } +
                                        fadeOut(tween(200, easing = easing)) +
                                        scaleOut(
                                            targetScale = 0.96f,
                                            animationSpec = tween(240, easing = easing)
                                        )
                            )
                    } else {
                        (slideInHorizontally(tween(300, easing = easing)) { width -> -width / 6 } +
                                fadeIn(tween(260, easing = easing)) +
                                scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = tween(300, easing = easing)
                                ))
                            .togetherWith(
                                slideOutHorizontally(tween(260, easing = easing)) { width -> width / 3 } +
                                        fadeOut(tween(220, easing = easing)) +
                                        scaleOut(
                                            targetScale = 0.96f,
                                            animationSpec = tween(260, easing = easing)
                                        )
                            )
                    }
                },
                label = "SettingsScreenTransition",
                modifier = Modifier.fillMaxSize()
            ) { showingSettings ->
                if (showingSettings) {
                    SettingsScreen(
                        currentTheme = currentTheme,
                        onThemeChange = { newTheme -> viewModel.setTheme(newTheme) },
                        currentAccentColor = effectiveAccent,
                        isCustomAccent = (viewModel.customAccentColor != null),
                        onAccentColorChange = { newColor -> viewModel.setCustomAccentColor(newColor) },
                        onResetAccentColor = { viewModel.resetCustomAccentColor() },
                        useDistinctFunctionColors = viewModel.useDistinctFunctionColors,
                        onToggleDistinctFunctionColors = { viewModel.setDistinctFunctionColors(it) },
                        notificationsSoundEnabled = viewModel.notificationsSoundEnabled,
                        onToggleNotificationsSound = { viewModel.setNotificationsSound(it) },
                        notificationsVibrationEnabled = viewModel.notificationsVibrationEnabled,
                        onToggleNotificationsVibration = { viewModel.setNotificationsVibration(it) },
                        autoCheckUpdatesOnStartup = viewModel.autoCheckUpdatesOnStartup,
                        onToggleAutoCheckUpdates = { viewModel.updateAutoCheckUpdatesOnStartup(it) },
                        islandTabs = viewModel.islandTabs,
                        onSaveIslandTabs = { viewModel.updateIslandTabs(it) },
                        favoriteShortcuts = viewModel.favoriteShortcuts,
                        onSaveFavoriteShortcuts = { viewModel.updateFavoriteShortcuts(it) },
                        closetSwipeChangeEnabled = viewModel.isClosetSwipeChangeEnabled,
                        onToggleClosetSwipeChange = { viewModel.updateClosetSwipeChangeEnabled(it) },
                        closetSwipeDirection = viewModel.closetSwipeDirection,
                        onSelectClosetSwipeDirection = { viewModel.updateClosetSwipeDirection(it) },
                        wheelHapticsEnabled = viewModel.wheelHapticsEnabled,
                        onToggleWheelHaptics = { viewModel.updateWheelHapticsEnabled(it) },
                        wheelHapticIntensity = viewModel.wheelHapticIntensity,
                        onWheelHapticIntensityChange = { viewModel.updateWheelHapticIntensity(it) },
                        landscapeViewEnabled = viewModel.landscapeViewEnabled,
                        onToggleLandscapeView = { viewModel.updateLandscapeViewEnabled(it) },
                        tabletViewEnabled = viewModel.tabletViewEnabled,
                        onToggleTabletView = { viewModel.updateTabletViewEnabled(it) },
                        onExportBackup = { uri -> viewModel.exportBackup(uri, appVersionName) },
                        onInspectBackup = { uri -> viewModel.inspectBackup(uri) },
                        onRestoreBackup = { uri -> viewModel.restoreBackup(uri) },
                        onOpenReleaseNotes = { viewModel.openReleaseNotesManually() },
                        onClearAllData = { viewModel.clearAllData() },
                        onResetSettings = { viewModel.resetSettingsToDefault() },
                        onBack = { isShowingSettings = false }
                    )
                } else {
                    val pagerRightPadding = if (adaptive.isWideLayout && !isCameraActive && !isInFunctionsGridSubScreen) {
                        adaptive.rightIslandReservedPadding
                    } else {
                        0.dp
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = pagerRightPadding),
                        beyondViewportPageCount = 1,
                        userScrollEnabled = !isAnyEditModeActive &&
                                !isCameraActive &&
                                !isWardrobeSearchActive &&
                                !isInFunctionsGridSubScreen &&
                                !isWardrobeOpenedAsSubFunction &&
                                !isDraggingCursor
                    ) { page ->
                    val tabForPage = islandTabs.getOrNull(page) ?: IslandTabType.HOME

                    when (tabForPage) {
                        IslandTabType.FUNCTIONS -> {
                            val isWardrobeInIsland = islandTabs.contains(IslandTabType.WARDROBE)
                            val showWardrobeAsSub = isWardrobeOpenedAsSubFunction && !isWardrobeInIsland

                            AnimatedContent(
                                targetState = showWardrobeAsSub,
                                transitionSpec = {
                                    val easing = androidx.compose.animation.core.FastOutSlowInEasing
                                    if (targetState) {
                                        (slideInHorizontally(tween(300, easing = easing)) { width -> width / 4 } +
                                                fadeIn(tween(280, easing = easing)) +
                                                scaleIn(
                                                    initialScale = 0.96f,
                                                    animationSpec = tween(300, easing = easing)
                                                ))
                                            .togetherWith(
                                                slideOutHorizontally(tween(240, easing = easing)) { width -> -width / 6 } +
                                                        fadeOut(tween(200, easing = easing)) +
                                                        scaleOut(
                                                            targetScale = 0.96f,
                                                            animationSpec = tween(240, easing = easing)
                                                        )
                                            )
                                    } else {
                                        (slideInHorizontally(tween(300, easing = easing)) { width -> -width / 6 } +
                                                fadeIn(tween(260, easing = easing)) +
                                                scaleIn(
                                                    initialScale = 0.96f,
                                                    animationSpec = tween(300, easing = easing)
                                                ))
                                            .togetherWith(
                                                slideOutHorizontally(tween(260, easing = easing)) { width -> width / 3 } +
                                                        fadeOut(tween(220, easing = easing)) +
                                                        scaleOut(
                                                            targetScale = 0.96f,
                                                            animationSpec = tween(260, easing = easing)
                                                        )
                                            )
                                    }
                                },
                                label = "functionsWardrobeTransition",
                                modifier = Modifier.fillMaxSize()
                            ) { isWardrobeActive ->
                                if (isWardrobeActive) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        WardrobeScreen(
                                            viewModel = viewModel,
                                            showAddItemSheet = showAddClothingSheet,
                                            onDismissAddItemSheet = { showAddClothingSheet = false },
                                            showManageClosetsDialog = showManageClosetsDialog,
                                            onDismissManageClosets = { showManageClosetsDialog = false },
                                            onOpenManageClosets = { showManageClosetsDialog = true },
                                            showManageTagsDialog = showManageTagsDialog,
                                            onDismissManageTags = { showManageTagsDialog = false },
                                            isItemEditMode = isItemEditMode,
                                            onEnterItemEditMode = { isItemEditMode = true },
                                            onExitItemEditMode = {
                                                selectedItemIds.clear()
                                                selectedItemQuantities.clear()
                                                isItemEditMode = false
                                            },
                                            selectedItemIds = selectedItemIds,
                                            selectedItemQuantities = selectedItemQuantities,
                                            triggerCreateFolder = onRequestCreateFolder,
                                            onFolderDialogConsumed = { onRequestCreateFolder = false },
                                            triggerMoveItems = onRequestMoveItems,
                                            onMoveDialogConsumed = { onRequestMoveItems = false },
                                            onCameraActiveChange = { active: Boolean -> isCameraActive = active },
                                            isSearchActive = isWardrobeSearchActive,
                                            onSearchActiveChange = { isWardrobeSearchActive = it },
                                            targetWardrobeCloset = targetWardrobeCloset,
                                            onTargetWardrobeClosetConsumed = { targetWardrobeCloset = null },
                                            searchQuery = wardrobeSearchQuery,
                                            filterTags = wardrobeFilterTags,
                                            scrollToTopTrigger = wardrobeScrollToTopTrigger,
                                            onBack = { isWardrobeOpenedAsSubFunction = false }
                                        )

                                        val wardrobeFunctionAccent = if (viewModel.useDistinctFunctionColors) {
                                            Color(0xFF14B8A6)
                                        } else {
                                            themeColors.accent
                                        }
                                        val searchIconRotation by animateFloatAsState(
                                            targetValue = if (isWardrobeSearchActive) 90f else 0f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            ),
                                            label = "wardrobeSubFunctionSearchRotation"
                                        )

                                        AnimatedVisibility(
                                            visible = !isItemEditMode && !isCameraActive,
                                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
                                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(end = 20.dp, top = 20.dp)
                                                .zIndex(30f)
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = themeColors.surfaceSecondary,
                                                border = BorderStroke(0.5.dp, themeColors.cardBorder),
                                                tonalElevation = 4.dp,
                                                shadowElevation = 6.dp,
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        if (isWardrobeSearchActive) {
                                                            isWardrobeSearchActive = false
                                                            wardrobeSearchQuery = ""
                                                            wardrobeFilterTags = emptySet()
                                                        } else {
                                                            isWardrobeSearchActive = true
                                                        }
                                                    },
                                                    modifier = Modifier.fillMaxSize()
                                                ) {
                                                    AnimatedContent(
                                                        targetState = isWardrobeSearchActive,
                                                        transitionSpec = {
                                                            (fadeIn(tween(200, delayMillis = 40)) + scaleIn(
                                                                initialScale = 0.45f,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )) togetherWith (fadeOut(tween(130)) + scaleOut(targetScale = 0.45f))
                                                        },
                                                        label = "wardrobeSubFunctionSearchIconMorph"
                                                    ) { searchActive ->
                                                        Icon(
                                                            imageVector = if (searchActive) Icons.Default.Close else Icons.Default.Search,
                                                            contentDescription = if (searchActive) "Chiudi ricerca" else "Cerca",
                                                            tint = wardrobeFunctionAccent,
                                                            modifier = Modifier
                                                                .size(19.dp)
                                                                .graphicsLayer {
                                                                    rotationZ = if (searchActive) {
                                                                        searchIconRotation - 90f
                                                                    } else {
                                                                        searchIconRotation
                                                                    }
                                                                }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    FunctionsScreen(
                                        viewModel = viewModel,
                                        isFunctionEditMode = isFunctionEditMode,
                                        initialSubScreen = targetFunctionSubScreen,
                                        onSubScreenConsumed = { targetFunctionSubScreen = null },
                                        onEnterFunctionEditMode = { isFunctionEditMode = true },
                                        onSubScreenActiveChange = { isFunctionsSubScreenActive = it },
                                        onOpenWardrobeAsFunction = { isWardrobeOpenedAsSubFunction = true }
                                    )
                                }
                            }
                        }

                        IslandTabType.WARDROBE -> {
                            WardrobeScreen(
                                viewModel = viewModel,
                                showAddItemSheet = showAddClothingSheet,
                                onDismissAddItemSheet = { showAddClothingSheet = false },
                                showManageClosetsDialog = showManageClosetsDialog,
                                onDismissManageClosets = { showManageClosetsDialog = false },
                                onOpenManageClosets = { showManageClosetsDialog = true },
                                showManageTagsDialog = showManageTagsDialog,
                                onDismissManageTags = { showManageTagsDialog = false },
                                isItemEditMode = isItemEditMode,
                                onEnterItemEditMode = { isItemEditMode = true },
                                onExitItemEditMode = {
                                    selectedItemIds.clear()
                                    selectedItemQuantities.clear()
                                    isItemEditMode = false
                                },
                                selectedItemIds = selectedItemIds,
                                selectedItemQuantities = selectedItemQuantities,
                                triggerCreateFolder = onRequestCreateFolder,
                                onFolderDialogConsumed = { onRequestCreateFolder = false },
                                triggerMoveItems = onRequestMoveItems,
                                onMoveDialogConsumed = { onRequestMoveItems = false },
                                onCameraActiveChange = { active: Boolean -> isCameraActive = active },
                                isSearchActive = isWardrobeSearchActive,
                                onSearchActiveChange = { isWardrobeSearchActive = it },
                                targetWardrobeCloset = targetWardrobeCloset,
                                onTargetWardrobeClosetConsumed = { targetWardrobeCloset = null },
                                searchQuery = wardrobeSearchQuery,
                                filterTags = wardrobeFilterTags,
                                scrollToTopTrigger = wardrobeScrollToTopTrigger
                            )
                        }

                        IslandTabType.HOME -> {
                            HomeDashboardGrid(
                                viewModel = viewModel,
                                widgets = homeWidgets,
                                useDistinctColors = viewModel.useDistinctFunctionColors,
                                isEditMode = isEditMode,
                                onEnterEditMode = { isEditMode = true },
                                scrollState = homeScrollState,
                                scrollToTopTrigger = homeScrollToTopTrigger,
                                requestedPageJump = requestedHomePageJump,
                                onJumpToPageConsumed = { requestedHomePageJump = null },
                                onOpenPageManager = { showHomePageManagerDialog = true },
                                onPageChanged = { page -> currentHomePagerPage = page },
                                onRemoveWidget = { widgetId: String -> viewModel.removeWidget(widgetId) },
                                onMoveWidget = { fromIdx: Int, toIdx: Int -> viewModel.moveWidget(fromIdx, toIdx) },
                                onUpdateWidgetsLayout = { updatedList ->
                                    viewModel.updateWidgetsLayout(updatedList)
                                },
                                onNavigateFunction = { targetSubScreen ->
                                    navigateToTabOrFunction(targetSubScreen.toIslandTabType())
                                },
                                onWidgetClick = { widget ->
                                    if (!isEditMode) {
                                        when (widget.type) {
                                            WidgetType.CALENDAR_ADD_EVENT_1X1,
                                            WidgetType.CALENDAR_ADD_EVENT_1X2 -> {
                                                viewModel.pendingOpenNewCalendarEvent = true
                                                navigateToTabOrFunction(IslandTabType.CALENDAR)
                                            }
                                            WidgetType.CALENDAR_TODAY_1X1,
                                            WidgetType.CALENDAR_TODAY_2X1,
                                            WidgetType.CALENDAR_TODAY_2X2,
                                            WidgetType.CALENDAR_MONTH_2X2,
                                            WidgetType.CALENDAR_AGENDA_4X2,
                                            WidgetType.FUNCTION_CALENDAR_1X1 -> {
                                                navigateToTabOrFunction(IslandTabType.CALENDAR)
                                            }
                                            WidgetType.FUNCTION_TOOLS_1X1,
                                            WidgetType.CLOCK_DIGITAL_1X2,
                                            WidgetType.CLOCK_DIGITAL_2X2,
                                            WidgetType.CLOCK_DIGITAL_2X4,
                                            WidgetType.CLOCK_ANALOG_1X1,
                                            WidgetType.CLOCK_ANALOG_2X2,
                                            WidgetType.CLOCK_ANALOG_2X4 -> {
                                                navigateToTabOrFunction(IslandTabType.TOOLS)
                                            }
                                            WidgetType.WARDROBE_COUNT_1X1,
                                            WidgetType.WARDROBE_COUNT_1X2,
                                            WidgetType.WARDROBE_COUNT_2X2,
                                            WidgetType.WARDROBE_COUNT_2X4,
                                            WidgetType.WARDROBE_LIST_1X4,
                                            WidgetType.WARDROBE_LIST_2X2,
                                            WidgetType.WARDROBE_LIST_2X4 -> {
                                                if (widget.targetCloset != null) {
                                                    targetWardrobeCloset = widget.targetCloset
                                                }
                                                navigateToTabOrFunction(IslandTabType.WARDROBE)
                                            }
                                            WidgetType.WARDROBE_SEARCH_1X1,
                                            WidgetType.WARDROBE_SEARCH_1X2 -> {
                                                navigateToTabOrFunction(IslandTabType.WARDROBE)
                                                isWardrobeSearchActive = true
                                            }
                                            WidgetType.WARDROBE_ADD_ITEM_1X1,
                                            WidgetType.WARDROBE_ADD_ITEM_1X2,
                                            WidgetType.WARDROBE_ADD_ITEM_2X2 -> {
                                                navigateToTabOrFunction(IslandTabType.WARDROBE)
                                                showAddClothingSheet = true
                                            }
                                            WidgetType.FUNCTION_QUICK_ACTIONS_1X4,
                                            WidgetType.FUNCTION_QUICK_ACTIONS_2X2 -> {
                                                navigateToTabOrFunction(IslandTabType.FUNCTIONS)
                                            }
                                            WidgetType.FUNCTION_PHOTO_1X1,
                                            WidgetType.FUNCTION_PHOTO_2X2,
                                            WidgetType.FUNCTION_PHOTO_2X4 -> {
                                                navigateToTabOrFunction(IslandTabType.CLOSET_PHOTOS)
                                            }
                                            WidgetType.FUNCTION_MOVE_1X1,
                                            WidgetType.FUNCTION_MOVE_1X2,
                                            WidgetType.FUNCTION_MOVE_2X2 -> {
                                                navigateToTabOrFunction(IslandTabType.MOVE)
                                            }
                                            WidgetType.FUNCTION_LAUNDRY_1X1,
                                            WidgetType.FUNCTION_LAUNDRY_1X2,
                                            WidgetType.FUNCTION_LAUNDRY_2X2,
                                            WidgetType.FUNCTION_LAUNDRY_2X4 -> {
                                                navigateToTabOrFunction(IslandTabType.LAUNDRY)
                                            }
                                            WidgetType.FUNCTION_TRIP_1X1,
                                            WidgetType.FUNCTION_TRIP_1X2,
                                            WidgetType.FUNCTION_TRIP_2X2,
                                            WidgetType.FUNCTION_TRIP_2X4 -> {
                                                navigateToTabOrFunction(IslandTabType.TRIP)
                                            }
                                            WidgetType.FUNCTION_TRANSFERS_1X1,
                                            WidgetType.FUNCTION_TRANSFERS_1X2,
                                            WidgetType.FUNCTION_TRANSFERS_2X2 -> {
                                                navigateToTabOrFunction(IslandTabType.TRANSFERS_ACTIVITY)
                                            }
                                            WidgetType.UTILITY_TORCH_1X1,
                                            WidgetType.UTILITY_TORCH_1X2,
                                            WidgetType.UTILITY_TORCH_2X2,
                                            WidgetType.UTILITY_COMPASS_1X1,
                                            WidgetType.UTILITY_COMPASS_1X2,
                                            WidgetType.UTILITY_COMPASS_2X2,
                                            WidgetType.UTILITY_COMPASS_2X4,
                                            WidgetType.UTILITY_LEVEL_1X1,
                                            WidgetType.UTILITY_LEVEL_1X2,
                                            WidgetType.UTILITY_LEVEL_2X2,
                                            WidgetType.UTILITY_LEVEL_2X4 -> {
                                                // Gestiti direttamente dal widget stesso
                                            }
                                        }
                                    }
                                }
                            )
                        }

                        // Qualsiasi altra funzione posizionata direttamente come scheda nell'isola inferiore
                        else -> {
                            when (tabForPage) {
                                IslandTabType.CALENDAR -> CalendarScreen(
                                    viewModel = viewModel,
                                    onBack = null,
                                    dockedController = calendarDockedController
                                )
                                IslandTabType.CLOSET_PHOTOS -> ClosetPhotosScreen(viewModel = viewModel, onBack = null)
                                IslandTabType.MOVE -> MoveClothingScreen(
                                    viewModel = viewModel,
                                    isLaundryMode = false,
                                    onBack = null,
                                    dockedController = moveDockedController
                                )
                                IslandTabType.LAUNDRY -> MoveClothingScreen(
                                    viewModel = viewModel,
                                    isLaundryMode = true,
                                    onBack = null,
                                    dockedController = laundryDockedController
                                )
                                IslandTabType.TRIP -> TripScreen(
                                    viewModel = viewModel,
                                    onBack = null,
                                    dockedController = tripDockedController
                                )
                                IslandTabType.TRANSFERS_ACTIVITY -> TransfersActivityScreen(
                                    viewModel = viewModel,
                                    onBack = null,
                                    onNavigateToLaundry = { navigateToTabOrFunction(IslandTabType.LAUNDRY) },
                                    onNavigateToMove = { navigateToTabOrFunction(IslandTabType.MOVE) },
                                    onNavigateToTrip = { navigateToTabOrFunction(IslandTabType.TRIP) },
                                    dockedController = transfersDockedController
                                )
                                IslandTabType.TOOLS -> ToolsScreen(
                                    viewModel = viewModel,
                                    onBack = null,
                                    dockedController = toolsDockedController
                                )
                                else -> {}
                            }
                        }
                    }
                }
            }
            }

            // Top action island in alto a destra
            val showTopActionIsland = !isShowingSettings && !isCameraActive && !isInFunctionsGridSubScreen &&
                    !isViewingWardrobeAsSubFunction &&
                    !isItemEditMode && !isFunctionEditMode && !isEditMode &&
                    !(currentTab == IslandTabType.TOOLS && toolsDockedController.isEditMode) &&
                    !(isCurrentlyViewingWardrobe && isWardrobeSearchActive)

            AnimatedVisibility(
                visible = showTopActionIsland,
                enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                    initialScale = 0.88f,
                    transformOrigin = TransformOrigin(1f, 0f),
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                ),
                exit = fadeOut(animationSpec = tween(160)) + scaleOut(
                    targetScale = 0.88f,
                    transformOrigin = TransformOrigin(1f, 0f)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 20.dp, top = 16.dp)
                    .zIndex(25f)
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    OneUITopActionIsland(
                        showSearchButton = isCurrentlyViewingWardrobe,
                        isSearchActive = isWardrobeSearchActive,
                        onSearchClick = {
                            isWardrobeSearchActive = !isWardrobeSearchActive
                            if (!isWardrobeSearchActive) {
                                wardrobeSearchQuery = ""
                                wardrobeFilterTags = emptySet()
                            }
                        },
                        showSchoolScheduleButton = false,
                        schoolAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF388AF6) else themeColors.accent,
                        onSchoolScheduleClick = { calendarDockedController.requestOpenSchoolScheduleTrigger++ },
                        showTodayButton = (currentTab == IslandTabType.CALENDAR),
                        todayDayNumber = today.dayOfMonth.toString(),
                        todayAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF388AF6) else themeColors.accent,
                        onTodayClick = { calendarDockedController.requestGoToTodayTrigger++ },
                        hasActiveReminders = viewModel.reminders.any { it.isEnabled },
                        onReminderClick = { isReminderPopupOpen = true },
                        isMoreMenuOpen = isTopMenuOpen,
                        onMoreOptionsClick = { isTopMenuOpen = !isTopMenuOpen }
                    )

                    androidx.compose.animation.AnimatedVisibility(
                        visible = isTopMenuOpen,
                        enter = fadeIn(tween(180)) + scaleIn(
                            initialScale = 0.4f,
                            transformOrigin = TransformOrigin(1f, 0f),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) + slideInVertically(
                            initialOffsetY = { -it / 3 },
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                        ),
                        exit = fadeOut(tween(130)) + scaleOut(
                            targetScale = 0.4f,
                            transformOrigin = TransformOrigin(1f, 0f)
                        ) + slideOutVertically(targetOffsetY = { -it / 3 }),
                        modifier = Modifier
                            .padding(top = 48.dp)
                            .width(224.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(21.dp),
                            color = themeColors.dialogBackground,
                            border = BorderStroke(0.5.dp, themeColors.cardBorder),
                            tonalElevation = 8.dp,
                            shadowElevation = 16.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(6.dp)
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = 0.85f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                when {
                                    isCurrentlyViewingWardrobe -> {
                                        TopActionMenuItem(
                                            icon = Icons.Default.Add,
                                            iconTint = themeColors.accent,
                                            title = "Aggiungi capo",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showAddClothingSheet = true
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Default.Edit,
                                            iconTint = themeColors.textSecondary,
                                            title = "Gestione elementi",
                                            onClick = {
                                                isTopMenuOpen = false
                                                isItemEditMode = true
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Default.MeetingRoom,
                                            iconTint = themeColors.textSecondary,
                                            title = "Gestione armadi",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showManageClosetsDialog = true
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Default.Label,
                                            iconTint = themeColors.accent,
                                            title = "Gestione tag",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showManageTagsDialog = true
                                            }
                                        )
                                    }

                                    currentTab == IslandTabType.FUNCTIONS -> {
                                        TopActionMenuItem(
                                            icon = Icons.Default.DashboardCustomize,
                                            iconTint = themeColors.accent,
                                            title = "Gestione funzioni",
                                            onClick = {
                                                isTopMenuOpen = false
                                                isFunctionEditMode = true
                                            }
                                        )
                                    }

                                    currentTab == IslandTabType.HOME -> {
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Tune,
                                            iconTint = themeColors.accent,
                                            title = "Opzioni home",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showHomeOptionsDialog = true
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Default.DashboardCustomize,
                                            iconTint = themeColors.accent,
                                            title = if (isEditMode) "Termina modifica" else "Modifica home",
                                            onClick = {
                                                isTopMenuOpen = false
                                                isEditMode = !isEditMode
                                            }
                                        )
                                        if (viewModel.homeLayoutMode == HomeLayoutMode.PAGED) {
                                            TopActionMenuItem(
                                                icon = Icons.Outlined.Layers,
                                                iconTint = themeColors.accent,
                                                title = "Gestione pagine",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    showHomePageManagerDialog = true
                                                }
                                            )
                                        }
                                        HorizontalDivider(
                                            color = themeColors.cardBorder,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Default.Star,
                                            iconTint = themeColors.accent,
                                            title = "Gestione preferiti",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showFavoriteEditorDialog = true
                                            }
                                        )
                                    }

                                    currentTab == IslandTabType.CALENDAR -> {
                                        val calendarAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF388AF6) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Default.School,
                                            iconTint = calendarAccent,
                                            title = "Orario settimanale",
                                            onClick = {
                                                isTopMenuOpen = false
                                                calendarDockedController.requestOpenSchoolScheduleTrigger++
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Tune,
                                            iconTint = calendarAccent,
                                            title = "Opzioni calendario",
                                            onClick = {
                                                isTopMenuOpen = false
                                                calendarDockedController.requestOpenCalendarOptionsTrigger++
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Delete,
                                            iconTint = themeColors.textSecondary,
                                            title = "Cestino eventi",
                                            onClick = {
                                                isTopMenuOpen = false
                                                calendarDockedController.requestOpenTrashTrigger++
                                            }
                                        )
                                    }

                                    currentTab == IslandTabType.CLOSET_PHOTOS -> {
                                        val photosAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF53B5A2) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Default.MeetingRoom,
                                            iconTint = photosAccent,
                                            title = "Gestione armadi",
                                            onClick = {
                                                isTopMenuOpen = false
                                                showManageClosetsDialog = true
                                            }
                                        )
                                    }

                                    currentTab == IslandTabType.MOVE -> {
                                        val moveAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF10B981) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Tune,
                                            iconTint = moveAccent,
                                            title = "Opzioni spostamento",
                                            onClick = {
                                                isTopMenuOpen = false
                                                moveDockedController.openCustomizeTrigger++
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.History,
                                            iconTint = themeColors.textSecondary,
                                            title = "Cronologia",
                                            onClick = {
                                                isTopMenuOpen = false
                                                moveDockedController.openHistoryTrigger++
                                            }
                                        )
                                        if (moveDockedController.selectedCount > 0) {
                                            TopActionMenuItem(
                                                icon = Icons.Default.Close,
                                                iconTint = Color(0xFFE55353),
                                                title = "Deseleziona tutti",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    moveDockedController.clearSelectionTrigger++
                                                }
                                            )
                                        }
                                    }

                                    currentTab == IslandTabType.LAUNDRY -> {
                                        val laundryAccent = if (viewModel.useDistinctFunctionColors) Color(0xFFEF4444) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Tune,
                                            iconTint = laundryAccent,
                                            title = "Opzioni panni",
                                            onClick = {
                                                isTopMenuOpen = false
                                                laundryDockedController.openCustomizeTrigger++
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.History,
                                            iconTint = themeColors.textSecondary,
                                            title = "Cronologia",
                                            onClick = {
                                                isTopMenuOpen = false
                                                laundryDockedController.openHistoryTrigger++
                                            }
                                        )
                                        if (laundryDockedController.selectedCount > 0) {
                                            TopActionMenuItem(
                                                icon = Icons.Default.Close,
                                                iconTint = Color(0xFFE55353),
                                                title = "Deseleziona tutti",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    laundryDockedController.clearSelectionTrigger++
                                                }
                                            )
                                        }
                                    }

                                    currentTab == IslandTabType.TRIP -> {
                                        val tripAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF8B5CF6) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Tune,
                                            iconTint = tripAccent,
                                            title = "Opzioni viaggio",
                                            onClick = {
                                                isTopMenuOpen = false
                                                tripDockedController.openCustomizeTrigger++
                                            }
                                        )
                                        if (tripDockedController.hasActiveTrip) {
                                            TopActionMenuItem(
                                                icon = Icons.Default.Check,
                                                iconTint = tripAccent,
                                                title = "Termina viaggio",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    tripDockedController.finishActiveTripTrigger++
                                                }
                                            )
                                            TopActionMenuItem(
                                                icon = Icons.Default.Close,
                                                iconTint = Color(0xFFE55353),
                                                title = "Annulla viaggio",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    tripDockedController.cancelActiveTripTrigger++
                                                }
                                            )
                                        } else if (tripDockedController.selectedCount > 0) {
                                            TopActionMenuItem(
                                                icon = Icons.Default.Close,
                                                iconTint = Color(0xFFE55353),
                                                title = "Deseleziona tutti",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    tripDockedController.clearSelectionTrigger++
                                                }
                                            )
                                        }
                                    }

                                    currentTab == IslandTabType.TRANSFERS_ACTIVITY -> {
                                        val distinct = viewModel.useDistinctFunctionColors
                                        TopActionMenuItem(
                                            icon = Icons.Default.SwapHoriz,
                                            iconTint = if (distinct) Color(0xFF10B981) else themeColors.accent,
                                            title = "Nuovo spostamento",
                                            onClick = {
                                                isTopMenuOpen = false
                                                navigateToTabOrFunction(IslandTabType.MOVE)
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Filled.LocalLaundryService,
                                            iconTint = if (distinct) Color(0xFFEF4444) else themeColors.accent,
                                            title = "Nuovo bucato",
                                            onClick = {
                                                isTopMenuOpen = false
                                                navigateToTabOrFunction(IslandTabType.LAUNDRY)
                                            }
                                        )
                                        TopActionMenuItem(
                                            icon = Icons.Filled.Work,
                                            iconTint = if (distinct) Color(0xFF8B5CF6) else themeColors.accent,
                                            title = "Nuovo viaggio",
                                            onClick = {
                                                isTopMenuOpen = false
                                                navigateToTabOrFunction(IslandTabType.TRIP)
                                            }
                                        )
                                        if (viewModel.transferHistory.isNotEmpty()) {
                                            TopActionMenuItem(
                                                icon = Icons.Outlined.DeleteSweep,
                                                iconTint = Color(0xFFE55353),
                                                title = "Svuota cronologia",
                                                onClick = {
                                                    isTopMenuOpen = false
                                                    transfersDockedController.requestClearHistoryTrigger++
                                                }
                                            )
                                        }
                                    }

                                    currentTab == IslandTabType.TOOLS -> {
                                        val toolsAccent = if (viewModel.useDistinctFunctionColors) Color(0xFFEAB308) else themeColors.accent
                                        TopActionMenuItem(
                                            icon = Icons.Outlined.Edit,
                                            iconTint = toolsAccent,
                                            title = "Modifica ordine",
                                            onClick = {
                                                isTopMenuOpen = false
                                                toolsDockedController.toggleEditModeTrigger++
                                            }
                                        )
                                    }
                                }
                                TopActionMenuItem(
                                    icon = Icons.Default.ViewAgenda,
                                    iconTint = themeColors.accent,
                                    title = "Gestione schede",
                                    onClick = {
                                        isTopMenuOpen = false
                                        showIslandTabsEditorDialog = true
                                    }
                                )
                                HorizontalDivider(
                                    color = themeColors.cardBorder,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                TopActionMenuItem(
                                    icon = Icons.Default.Settings,
                                    iconTint = themeColors.textSecondary,
                                    title = "Impostazioni",
                                    onClick = {
                                        isTopMenuOpen = false
                                        isShowingSettings = true
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Isola di Navigazione inferiore flottante
            if (!isShowingSettings && !isCameraActive && !isInFunctionsGridSubScreen) {
                val isDockedFunctionSearchActive =
                    (currentTab == IslandTabType.MOVE && moveDockedController.isSearchActive) ||
                    (currentTab == IslandTabType.LAUNDRY && laundryDockedController.isSearchActive) ||
                    (currentTab == IslandTabType.TRIP && tripDockedController.isSearchActive)
                val showBottomIsland = !(isCurrentlyViewingWardrobe && isWardrobeSearchActive) &&
                        !isDockedFunctionSearchActive &&
                        !(isViewingWardrobeAsSubFunction && !isItemEditMode)
                val islandMode = when {
                    isItemEditMode -> BottomIslandMode.ITEM_EDIT
                    isFunctionEditMode -> BottomIslandMode.FUNCTION_EDIT
                    isEditMode -> BottomIslandMode.WIDGET_EDIT
                    else -> BottomIslandMode.NORMAL
                }

                val isCalendarDocked = islandMode == BottomIslandMode.NORMAL && currentTab == IslandTabType.CALENDAR
                val isMoveDocked = islandMode == BottomIslandMode.NORMAL && currentTab == IslandTabType.MOVE
                val isLaundryDocked = islandMode == BottomIslandMode.NORMAL && currentTab == IslandTabType.LAUNDRY
                val isTripDocked = islandMode == BottomIslandMode.NORMAL && currentTab == IslandTabType.TRIP
                val isCalendarExpandedDocked = !adaptive.isWideLayout && isCalendarDocked && calendarDockedController.isDayEventsPanelExpanded
                val showFusedCalendarHeader = !adaptive.isWideLayout && isCalendarDocked && !calendarDockedController.isDayEventsPanelExpanded
                val hasUpperExtension = showFusedCalendarHeader || isMoveDocked || isLaundryDocked || isTripDocked
                val exactMainIslandWidthDp = calculateOneUIFloatingIslandWidth(islandTabs.size)
                val todayDate = remember { LocalDate.now() }

                var activeUpperExtType by remember { mutableIntStateOf(0) }
                val currentUpperExtType = when {
                    showFusedCalendarHeader -> 1
                    isMoveDocked -> 2
                    isLaundryDocked -> 3
                    isTripDocked -> 4
                    else -> 0
                }
                SideEffect {
                    if (currentUpperExtType != 0) {
                        activeUpperExtType = currentUpperExtType
                    }
                }
                val shownExtType = if (currentUpperExtType != 0) currentUpperExtType else activeUpperExtType

                val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val islandBottomPadding = when {
                    navBarBottom == 0.dp -> 14.dp
                    navBarBottom <= 24.dp -> 6.dp
                    else -> 8.dp
                }
                val popupBottomPadding = islandBottomPadding + 54.dp + 6.dp

                val splitCalRef = if (calendarDockedController.isWeekViewOnly) 62.dp else 265.dp
                val targetCalendarSplitHeight = (
                        calendarDockedController.availableCalAreaHeight + 12.dp -
                                splitCalRef - 10.dp -
                                (islandBottomPadding + 54.dp + 10.dp)
                        ).coerceAtLeast(150.dp)
                val animatedCalendarSplitHeight by animateDpAsState(
                    targetValue = targetCalendarSplitHeight,
                    animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    label = "calendarSplitCardHeight"
                )

                // Pannello agenda giornaliera staccato sopra l'isola quando espanso in Calendario
                androidx.compose.animation.AnimatedVisibility(
                    visible = showBottomIsland && isCalendarExpandedDocked,
                    enter = fadeIn(tween(180)) + expandVertically(
                        expandFrom = Alignment.Bottom,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ) + scaleIn(
                        initialScale = 0.88f,
                        transformOrigin = TransformOrigin(0.38f, 1f),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ),
                    exit = fadeOut(tween(140)) + shrinkVertically(
                        shrinkTowards = Alignment.Bottom,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ) + scaleOut(
                        targetScale = 0.88f,
                        transformOrigin = TransformOrigin(0.38f, 1f),
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(
                            start = 20.dp,
                            end = 20.dp,
                            bottom = islandBottomPadding + 54.dp + 10.dp
                        )
                        .zIndex(29f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = themeColors.islandBackground,
                        border = BorderStroke(0.5.dp, themeColors.cardBorder),
                        tonalElevation = 8.dp,
                        shadowElevation = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(animatedCalendarSplitHeight)
                    ) {
                        CalendarDayAgendaPanelContent(
                            viewModel = viewModel,
                            selectedDate = calendarDockedController.selectedDate,
                            today = todayDate,
                            isWeekViewOnly = calendarDockedController.isWeekViewOnly,
                            fadeBackgroundColor = themeColors.islandBackground,
                            onDragCollapseOrToggleMonth = {
                                if (calendarDockedController.isWeekViewOnly) {
                                    calendarDockedController.isWeekViewOnly = false
                                } else {
                                    calendarDockedController.syncMonthOnCollapseTrigger++
                                    calendarDockedController.isDayEventsPanelExpanded = false
                                }
                            },
                            onDragExpandToWeekOnly = {
                                if (!calendarDockedController.isWeekViewOnly) {
                                    calendarDockedController.syncWeekOnExpandTrigger++
                                    calendarDockedController.isWeekViewOnly = true
                                }
                            },
                            onAddEventClick = {
                                calendarDockedController.requestAddEventTrigger++
                            },
                            onEditLessonClick = { lesson ->
                                calendarDockedController.requestEditLesson = lesson
                            },
                            onEditEventClick = { event ->
                                calendarDockedController.requestEditEvent = event
                            },
                            onReminderDetailsClick = { reminder ->
                                calendarDockedController.requestReminderDetails = reminder
                            },
                            onNativeEventClick = { nativeEv ->
                                calendarDockedController.requestNativeEventDetails = nativeEv
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Isola verticale sul lato destro in modalità schermo largo / landscape
                androidx.compose.animation.AnimatedVisibility(
                    visible = adaptive.isWideLayout && showBottomIsland && islandMode == BottomIslandMode.NORMAL,
                    enter = fadeIn(animationSpec = tween(260)) + slideInHorizontally(initialOffsetX = { it / 2 }),
                    exit = fadeOut(animationSpec = tween(220)) + slideOutHorizontally(targetOffsetX = { it / 2 }),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 10.dp)
                        .zIndex(30f)
                ) {
                    Box(contentAlignment = Alignment.CenterEnd) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = themeColors.islandBackground,
                                border = BorderStroke(0.5.dp, themeColors.cardBorder),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp
                            ) {
                                OneUIVerticalFloatingIsland(
                                    tabs = islandTabs,
                                    currentPosition = currentDisplayPosition,
                                    isDraggingCursor = isDraggingCursor,
                                    onTabSelected = { targetIndex, targetTab ->
                                        if (targetIndex != pagerState.currentPage) {
                                            islandDragPosition = targetIndex.toFloat()
                                            dragStartPosition = targetIndex.toFloat()
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(targetIndex)
                                            }
                                        } else {
                                            when (targetTab) {
                                                IslandTabType.HOME -> {
                                                    homeScrollToTopTrigger++
                                                    if (homeScrollState.value > 0) {
                                                        coroutineScope.launch {
                                                            homeScrollState.animateScrollTo(0)
                                                        }
                                                    }
                                                }
                                                IslandTabType.WARDROBE -> {
                                                    wardrobeScrollToTopTrigger++
                                                }
                                                IslandTabType.FUNCTIONS -> {
                                                    if (isWardrobeOpenedAsSubFunction) {
                                                        isWardrobeOpenedAsSubFunction = false
                                                    }
                                                }
                                                else -> {}
                                            }
                                        }
                                    },
                                    onDragStart = {
                                        isDraggingCursor = true
                                        dragStartPosition = currentDisplayPosition
                                        islandDragPosition = dragStartPosition
                                    },
                                    onDragDelta = { deltaPages ->
                                        islandDragPosition = (dragStartPosition + deltaPages)
                                            .coerceIn(0f, maxPageIndex.toFloat())
                                    },
                                    onDragEnd = {
                                        if (isDraggingCursor) {
                                            val targetPage = islandDragPosition.roundToInt().coerceIn(0, maxPageIndex)
                                            isDraggingCursor = false
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = targetPage,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        if (isDraggingCursor) {
                                            val targetPage = islandDragPosition.roundToInt().coerceIn(0, maxPageIndex)
                                            isDraggingCursor = false
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(
                                                    page = targetPage,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            }
                                        }
                                    }
                                )
                            }

                            val starRotation by animateFloatAsState(
                                targetValue = if (isFavoriteIslandOpen) 72f else 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "wideStarRotation"
                            )
                            Surface(
                                shape = CircleShape,
                                color = if (isFavoriteIslandOpen) themeColors.accentContainer else themeColors.islandBackground,
                                border = BorderStroke(
                                    0.5.dp,
                                    if (isFavoriteIslandOpen) themeColors.accent else themeColors.cardBorder
                                ),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clickable { isFavoriteIslandOpen = !isFavoriteIslandOpen }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Funzioni preferite",
                                        tint = if (isFavoriteIslandOpen) themeColors.accent else themeColors.textPrimary,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer { rotationZ = starRotation }
                                    )
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = isFavoriteIslandOpen,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.25f,
                                transformOrigin = TransformOrigin(1f, 0.85f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(
                                targetScale = 0.25f,
                                transformOrigin = TransformOrigin(1f, 0.85f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 64.dp)
                        ) {
                            FavoriteShortcutsIslandPopup(
                                shortcuts = viewModel.favoriteShortcuts,
                                useDistinctColors = viewModel.useDistinctFunctionColors,
                                isTorchOn = isGlobalTorchOn,
                                onShortcutClick = { action ->
                                    when (action) {
                                        FavoriteActionType.TORCH -> toggleGlobalTorch()
                                        FavoriteActionType.ADD_CLOTHING -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                            showAddClothingSheet = true
                                        }
                                        FavoriteActionType.SEARCH_WARDROBE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                            isWardrobeSearchActive = true
                                        }
                                        FavoriteActionType.WARDROBE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                        }
                                        FavoriteActionType.CALENDAR -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.CALENDAR)
                                        }
                                        FavoriteActionType.ADD_CALENDAR_EVENT -> {
                                            isFavoriteIslandOpen = false
                                            viewModel.pendingOpenNewCalendarEvent = true
                                            navigateToTabOrFunction(IslandTabType.CALENDAR)
                                        }
                                        FavoriteActionType.REMINDERS -> {
                                            isFavoriteIslandOpen = false
                                            openNewReminderDirectly = false
                                            isReminderPopupOpen = true
                                        }
                                        FavoriteActionType.ADD_REMINDER -> {
                                            isFavoriteIslandOpen = false
                                            openNewReminderDirectly = true
                                            isReminderPopupOpen = true
                                        }
                                        FavoriteActionType.MOVE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.MOVE)
                                        }
                                        FavoriteActionType.LAUNDRY -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.LAUNDRY)
                                        }
                                        FavoriteActionType.TRIP -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TRIP)
                                        }
                                        FavoriteActionType.TRANSFERS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TRANSFERS_ACTIVITY)
                                        }
                                        FavoriteActionType.CLOSET_PHOTOS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.CLOSET_PHOTOS)
                                        }
                                        FavoriteActionType.TOOLS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TOOLS)
                                        }
                                        FavoriteActionType.SETTINGS -> {
                                            isFavoriteIslandOpen = false
                                            isShowingSettings = true
                                        }
                                    }
                                },
                                onOpenEditorClick = {
                                    isFavoriteIslandOpen = false
                                    showFavoriteEditorDialog = true
                                }
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showBottomIsland && (!adaptive.isWideLayout || islandMode != BottomIslandMode.NORMAL || hasUpperExtension),
                    enter = fadeIn(animationSpec = tween(280)) + slideInVertically(initialOffsetY = { it / 2 }),
                    exit = fadeOut(animationSpec = tween(280)) + slideOutVertically(targetOffsetY = { it / 2 }),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            start = if (adaptive.isWideLayout) 12.dp else 0.dp,
                            end = if (adaptive.isWideLayout) adaptive.rightIslandReservedPadding else 0.dp,
                            bottom = islandBottomPadding
                        )
                        .zIndex(30f)
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(28.dp),
                                color = themeColors.islandBackground,
                                border = BorderStroke(0.5.dp, themeColors.cardBorder),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp,
                                modifier = Modifier
                                    .then(
                                        if (islandMode == BottomIslandMode.NORMAL) {
                                            Modifier.width(exactMainIslandWidthDp)
                                        } else {
                                            Modifier.wrapContentWidth()
                                        }
                                    )
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // Estensione superiore fusa nell'isola (stessa larghezza esatta dell'isola principale)
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hasUpperExtension,
                                        enter = fadeIn(tween(180)) + expandVertically(
                                            expandFrom = Alignment.Bottom,
                                            animationSpec = spring(
                                                dampingRatio = 0.85f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ),
                                        exit = fadeOut(tween(140)) + shrinkVertically(
                                            shrinkTowards = Alignment.Bottom,
                                            animationSpec = spring(
                                                dampingRatio = 0.85f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.width(exactMainIslandWidthDp)
                                        ) {
                                            AnimatedContent(
                                                targetState = shownExtType,
                                                transitionSpec = {
                                                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f, animationSpec = tween(180)))
                                                        .togetherWith(fadeOut(tween(120)))
                                                },
                                                label = "fusedExtensionContent"
                                            ) { extType ->
                                                when (extType) {
                                                    1 -> {
                                                        val selDate = calendarDockedController.selectedDate
                                                        val calendarAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF388AF6) else themeColors.accent
                                                        Box(
                                                            modifier = Modifier
                                                                .width(exactMainIslandWidthDp)
                                                                .height(46.dp)
                                                                .draggable(
                                                                    state = rememberDraggableState { delta ->
                                                                        if (delta < -8) {
                                                                            calendarDockedController.requestExpandPanelTrigger++
                                                                        }
                                                                    },
                                                                    orientation = Orientation.Vertical
                                                                )
                                                                .clickable {
                                                                    calendarDockedController.requestExpandPanelTrigger++
                                                                }
                                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                                        ) {
                                                            Column(
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.Center,
                                                                modifier = Modifier.align(Alignment.Center)
                                                            ) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(28.dp)
                                                                        .height(3.5.dp)
                                                                        .background(themeColors.textSecondary.copy(alpha = 0.45f), CircleShape)
                                                                )
                                                                Spacer(modifier = Modifier.height(3.dp))
                                                                Text(
                                                                    text = "${selDate.dayOfMonth} ${selDate.month.getDisplayName(TextStyle.SHORT, Locale.ITALIAN).replaceFirstChar { it.uppercase() }}",
                                                                    fontSize = 14.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = themeColors.textPrimary,
                                                                    maxLines = 1
                                                                )
                                                            }

                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.CenterEnd)
                                                                    .size(32.dp)
                                                                    .clip(CircleShape)
                                                                    .background(themeColors.surfaceSecondary)
                                                                    .border(0.5.dp, themeColors.cardBorder, CircleShape)
                                                                    .clickable {
                                                                        calendarDockedController.requestAddEventTrigger++
                                                                    },
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Add,
                                                                    contentDescription = "Nuovo evento",
                                                                    tint = calendarAccent,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    2 -> {
                                                        val moveAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF10B981) else themeColors.accent
                                                        FusedMoveOrLaundryBar(
                                                            controller = moveDockedController,
                                                            accentColor = moveAccent,
                                                            isLaundry = false,
                                                            exactMainIslandWidthDp = exactMainIslandWidthDp,
                                                            themeColors = themeColors
                                                        )
                                                    }

                                                    3 -> {
                                                        val laundryAccent = if (viewModel.useDistinctFunctionColors) Color(0xFFEF4444) else themeColors.accent
                                                        FusedMoveOrLaundryBar(
                                                            controller = laundryDockedController,
                                                            accentColor = laundryAccent,
                                                            isLaundry = true,
                                                            exactMainIslandWidthDp = exactMainIslandWidthDp,
                                                            themeColors = themeColors
                                                        )
                                                    }

                                                    4 -> {
                                                        val tripAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF8B5CF6) else themeColors.accent
                                                        FusedTripBar(
                                                            controller = tripDockedController,
                                                            accentColor = tripAccent,
                                                            exactMainIslandWidthDp = exactMainIslandWidthDp,
                                                            themeColors = themeColors
                                                        )
                                                    }

                                                    else -> {
                                                        Spacer(
                                                            modifier = Modifier
                                                                .width(exactMainIslandWidthDp)
                                                                .height(1.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            if (!(adaptive.isWideLayout && islandMode == BottomIslandMode.NORMAL)) {
                                                Box(
                                                    modifier = Modifier
                                                        .width((exactMainIslandWidthDp - 28.dp).coerceAtLeast(40.dp))
                                                        .height(0.5.dp)
                                                        .background(themeColors.cardBorder.copy(alpha = 0.7f))
                                                )
                                            }
                                        }
                                    }

                                    if (!(adaptive.isWideLayout && islandMode == BottomIslandMode.NORMAL)) {
                                        Box(
                                            modifier = Modifier
                                                .height(54.dp)
                                                .wrapContentWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                AnimatedContent(
                                    targetState = islandMode,
                                    contentAlignment = Alignment.Center,
                                    transitionSpec = {
                                        (fadeIn(animationSpec = tween(160, delayMillis = 40)) + scaleIn(initialScale = 0.94f))
                                            .togetherWith(fadeOut(animationSpec = tween(110)) + scaleOut(targetScale = 0.94f))
                                            .using(
                                                SizeTransform(
                                                    clip = false,
                                                    sizeAnimationSpec = { _, _ ->
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    }
                                                )
                                            )
                                    },
                                    label = "islandPillMorph"
                                ) { mode ->
                                    when (mode) {
                                        BottomIslandMode.ITEM_EDIT -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable {
                                                            val hasChanges = viewModel.clothingItems.toList() != originalClothingState ||
                                                                    viewModel.closetFolders.toList() != originalFolderState
                                                            if (hasChanges) {
                                                                showDiscardConfirmDialog = true
                                                            } else {
                                                                selectedItemIds.clear()
                                                                selectedItemQuantities.clear()
                                                                isItemEditMode = false
                                                                isItemEditAddMenuOpen = false
                                                            }
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = if (selectedItemIds.isEmpty()) 10.dp else 6.dp)
                                                    ) {
                                                        AnimatedContent(
                                                            targetState = selectedItemIds.isNotEmpty(),
                                                            transitionSpec = {
                                                                (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f)) togetherWith
                                                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f))
                                                            },
                                                            label = "annullaMorph"
                                                        ) { hasSelection ->
                                                            if (hasSelection) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Annulla",
                                                                    tint = Color(0xFFE55353),
                                                                    modifier = Modifier.size(20.dp)
                                                                )
                                                            } else {
                                                                Text(
                                                                    text = "Annulla",
                                                                    color = Color(0xFFE55353),
                                                                    fontSize = 13.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                androidx.compose.animation.AnimatedVisibility(
                                                    visible = selectedItemIds.isNotEmpty(),
                                                    enter = fadeIn(tween(200)) + expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)),
                                                    exit = fadeOut(tween(150)) + shrinkHorizontally(spring(stiffness = Spring.StiffnessMediumLow))
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        // Tasto Sposta (Solo icona)
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = themeColors.accentContainer,
                                                            border = BorderStroke(0.5.dp, themeColors.accent.copy(alpha = 0.4f)),
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clickable { onRequestMoveItems = true }
                                                        ) {
                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                                                                    contentDescription = "Sposta",
                                                                    tint = themeColors.accent,
                                                                    modifier = Modifier.size(19.dp)
                                                                )
                                                            }
                                                        }

                                                        // Tasto Elimina (Solo icona)
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = Color(0xFFE55353).copy(alpha = 0.15f),
                                                            border = BorderStroke(0.5.dp, Color(0xFFE55353).copy(alpha = 0.4f)),
                                                            modifier = Modifier
                                                                .size(38.dp)
                                                                .clickable { showDeleteSelectedConfirmDialog = true }
                                                        ) {
                                                            Box(
                                                                contentAlignment = Alignment.Center,
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Outlined.Delete,
                                                                    contentDescription = "Elimina selezionati",
                                                                    tint = Color(0xFFE55353),
                                                                    modifier = Modifier.size(19.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                // Tasto Cerca evidenziato solo icona (a destra del tasto Elimina quando ci sono elementi selezionati)
                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeColors.accent.copy(alpha = 0.14f),
                                                    border = BorderStroke(0.5.dp, themeColors.accent.copy(alpha = 0.35f)),
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clickable {
                                                            isItemEditAddMenuOpen = false
                                                            isWardrobeSearchActive = true
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Search,
                                                            contentDescription = "Cerca",
                                                            tint = themeColors.accent,
                                                            modifier = Modifier.size(19.dp)
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeColors.accent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable {
                                                            selectedItemIds.clear()
                                                            isItemEditMode = false
                                                            isItemEditAddMenuOpen = false
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = if (selectedItemIds.isEmpty()) 14.dp else 10.dp)
                                                    ) {
                                                        AnimatedContent(
                                                            targetState = selectedItemIds.isNotEmpty(),
                                                            transitionSpec = {
                                                                (fadeIn(tween(200)) + scaleIn(initialScale = 0.8f)) togetherWith
                                                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.8f))
                                                            },
                                                            label = "fineMorph"
                                                        ) { hasSelection ->
                                                            if (hasSelection) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Check,
                                                                    contentDescription = "Fine",
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(18.dp)
                                                                )
                                                            } else {
                                                                Text(
                                                                    text = "Fine",
                                                                    color = Color.White,
                                                                    fontSize = 13.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        BottomIslandMode.FUNCTION_EDIT -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable {
                                                            isFunctionOptionsMenuOpen = false
                                                            val hasChanges = viewModel.functionOrder.toList() != originalFunctionOrder
                                                            if (hasChanges) {
                                                                showDiscardConfirmDialog = true
                                                            } else {
                                                                isFunctionEditMode = false
                                                            }
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 14.dp)
                                                    ) {
                                                        Text(
                                                            text = "Annulla",
                                                            color = Color(0xFFE55353),
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeColors.accent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable {
                                                            isFunctionOptionsMenuOpen = false
                                                            isFunctionEditMode = false
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 18.dp)
                                                    ) {
                                                        Text(
                                                            text = "Fine",
                                                            color = Color.White,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        BottomIslandMode.WIDGET_EDIT -> {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = Color.Transparent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable {
                                                            val hasChanges = viewModel.homeWidgets.toList() != originalWidgetsState
                                                            if (hasChanges) {
                                                                showDiscardConfirmDialog = true
                                                            } else {
                                                                isEditMode = false
                                                            }
                                                        }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 14.dp)
                                                    ) {
                                                        Text(
                                                            text = "Annulla",
                                                            color = Color(0xFFE55353),
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeColors.surfaceSecondary,
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clickable { showHomeOptionsDialog = true }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Tune,
                                                            contentDescription = "Opzioni home",
                                                            tint = themeColors.textPrimary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }

                                                Surface(
                                                    shape = CircleShape,
                                                    color = themeColors.accent,
                                                    modifier = Modifier
                                                        .height(38.dp)
                                                        .clickable { isEditMode = false }
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 18.dp)
                                                    ) {
                                                        Text(
                                                            text = "Fine",
                                                            color = Color.White,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        BottomIslandMode.NORMAL -> {
                                            OneUIFloatingIsland(
                                                tabs = islandTabs,
                                                currentPosition = currentDisplayPosition,
                                                isDraggingCursor = isDraggingCursor,
                                                onTabSelected = { targetIndex, targetTab ->
                                                    if (targetIndex != pagerState.currentPage) {
                                                        islandDragPosition = targetIndex.toFloat()
                                                        dragStartPosition = targetIndex.toFloat()
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(targetIndex)
                                                        }
                                                    } else {
                                                        when (targetTab) {
                                                            IslandTabType.HOME -> {
                                                                homeScrollToTopTrigger++
                                                                if (homeScrollState.value > 0) {
                                                                    coroutineScope.launch {
                                                                        homeScrollState.animateScrollTo(0)
                                                                    }
                                                                }
                                                            }
                                                            IslandTabType.WARDROBE -> {
                                                                wardrobeScrollToTopTrigger++
                                                            }
                                                            IslandTabType.FUNCTIONS -> {
                                                                if (isWardrobeOpenedAsSubFunction) {
                                                                    isWardrobeOpenedAsSubFunction = false
                                                                }
                                                            }
                                                            else -> {}
                                                        }
                                                    }
                                                },
                                                onDragStart = {
                                                    isDraggingCursor = true
                                                    dragStartPosition = currentDisplayPosition
                                                    islandDragPosition = dragStartPosition
                                                },
                                                onDragDelta = { deltaPages ->
                                                    islandDragPosition = (dragStartPosition + deltaPages)
                                                        .coerceIn(0f, maxPageIndex.toFloat())
                                                },
                                                onDragEnd = {
                                                    if (isDraggingCursor) {
                                                        val targetPage = islandDragPosition.roundToInt().coerceIn(0, maxPageIndex)
                                                        isDraggingCursor = false
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(
                                                                page = targetPage,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                                    stiffness = Spring.StiffnessMediumLow
                                                                )
                                                            )
                                                        }
                                                    }
                                                },
                                                onDragCancel = {
                                                    if (isDraggingCursor) {
                                                        val targetPage = islandDragPosition.roundToInt().coerceIn(0, maxPageIndex)
                                                        isDraggingCursor = false
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(
                                                                page = targetPage,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                                    stiffness = Spring.StiffnessMediumLow
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                        }
                                    }
                                    }
                                }
                            }

                            // Modulo Destro circolare 54.dp (Stella Preferiti, +, Palette o + per i widget)
                            if (!(adaptive.isWideLayout && islandMode == BottomIslandMode.NORMAL)) {
                            val isRightButtonActive = (isItemEditMode && isItemEditAddMenuOpen) ||
                                    (isFunctionEditMode && isFunctionOptionsMenuOpen) ||
                                    (islandMode == BottomIslandMode.NORMAL && isFavoriteIslandOpen)

                            val plusRotation by animateFloatAsState(
                                targetValue = if (isItemEditMode && isItemEditAddMenuOpen) 45f else 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                label = "plusMorphRotation"
                            )

                            Surface(
                                shape = CircleShape,
                                color = if (isRightButtonActive) themeColors.accentContainer else themeColors.islandBackground,
                                border = BorderStroke(
                                    0.5.dp,
                                    if (isRightButtonActive) themeColors.accent else themeColors.cardBorder
                                ),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clickable {
                                        when (islandMode) {
                                            BottomIslandMode.ITEM_EDIT -> {
                                                isItemEditAddMenuOpen = !isItemEditAddMenuOpen
                                            }
                                            BottomIslandMode.FUNCTION_EDIT -> {
                                                isFunctionOptionsMenuOpen = !isFunctionOptionsMenuOpen
                                            }
                                            BottomIslandMode.WIDGET_EDIT -> {
                                                showWidgetPicker = true
                                            }
                                            BottomIslandMode.NORMAL -> {
                                                isFavoriteIslandOpen = !isFavoriteIslandOpen
                                            }
                                        }
                                    }
                            ) {
                                AnimatedContent(
                                    targetState = islandMode,
                                    contentAlignment = Alignment.Center,
                                    transitionSpec = {
                                        (fadeIn(tween(160, delayMillis = 40)) + scaleIn(initialScale = 0.75f)) togetherWith
                                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.75f))
                                    },
                                    label = "rightButtonMorph"
                                ) { mode ->
                                    when (mode) {
                                        BottomIslandMode.ITEM_EDIT -> {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Menu creazione",
                                                    tint = if (isItemEditAddMenuOpen) themeColors.accent else themeColors.textPrimary,
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .graphicsLayer { rotationZ = plusRotation }
                                                )
                                            }
                                        }
                                        BottomIslandMode.FUNCTION_EDIT -> {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Palette,
                                                    contentDescription = "Opzioni modalità",
                                                    tint = if (isFunctionOptionsMenuOpen) themeColors.accent else themeColors.textPrimary,
                                                    modifier = Modifier.size(21.dp)
                                                )
                                            }
                                        }
                                        BottomIslandMode.WIDGET_EDIT -> {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = "Aggiungi widget",
                                                    tint = themeColors.accent,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        BottomIslandMode.NORMAL -> {
                                            val starRotation by animateFloatAsState(
                                                targetValue = if (isFavoriteIslandOpen) 72f else 0f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                label = "starRotation"
                                            )
                                            val starScale by animateFloatAsState(
                                                targetValue = if (isFavoriteIslandOpen) 1.15f else 1f,
                                                animationSpec = spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                label = "starScale"
                                            )
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = "Funzioni preferite",
                                                    tint = if (isFavoriteIslandOpen) themeColors.accent else themeColors.textPrimary,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .graphicsLayer {
                                                            rotationZ = starRotation
                                                            scaleX = starScale
                                                            scaleY = starScale
                                                        }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            }
                        }

                        // ISOLA POPUP FUNZIONI PREFERITE (APERTA DAL TASTO STELLA)
                        val favoritePivotX = remember(viewModel.favoriteShortcuts) {
                            val compacted = compactFavoriteRows(viewModel.favoriteShortcuts)
                            if (compacted.isEmpty()) 0.88f
                            else {
                                val span = (compacted.maxOf { it.col } - compacted.minOf { it.col } + 1).coerceAtLeast(1)
                                (span.toFloat() - 0.5f) / span.toFloat()
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = !adaptive.isWideLayout && islandMode == BottomIslandMode.NORMAL && isFavoriteIslandOpen,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.2f,
                                transformOrigin = TransformOrigin(favoritePivotX, 1f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(
                                targetScale = 0.2f,
                                transformOrigin = TransformOrigin(favoritePivotX, 1f),
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = popupBottomPadding)
                        ) {
                            FavoriteShortcutsIslandPopup(
                                shortcuts = viewModel.favoriteShortcuts,
                                useDistinctColors = viewModel.useDistinctFunctionColors,
                                isTorchOn = isGlobalTorchOn,
                                onShortcutClick = { action ->
                                    when (action) {
                                        FavoriteActionType.TORCH -> {
                                            toggleGlobalTorch()
                                        }
                                        FavoriteActionType.ADD_CLOTHING -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                            showAddClothingSheet = true
                                        }
                                        FavoriteActionType.SEARCH_WARDROBE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                            isWardrobeSearchActive = true
                                        }
                                        FavoriteActionType.WARDROBE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.WARDROBE)
                                        }
                                        FavoriteActionType.CALENDAR -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.CALENDAR)
                                        }
                                        FavoriteActionType.ADD_CALENDAR_EVENT -> {
                                            isFavoriteIslandOpen = false
                                            viewModel.pendingOpenNewCalendarEvent = true
                                            navigateToTabOrFunction(IslandTabType.CALENDAR)
                                        }
                                        FavoriteActionType.REMINDERS -> {
                                            isFavoriteIslandOpen = false
                                            openNewReminderDirectly = false
                                            isReminderPopupOpen = true
                                        }
                                        FavoriteActionType.ADD_REMINDER -> {
                                            isFavoriteIslandOpen = false
                                            openNewReminderDirectly = true
                                            isReminderPopupOpen = true
                                        }
                                        FavoriteActionType.MOVE -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.MOVE)
                                        }
                                        FavoriteActionType.LAUNDRY -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.LAUNDRY)
                                        }
                                        FavoriteActionType.TRIP -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TRIP)
                                        }
                                        FavoriteActionType.TRANSFERS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TRANSFERS_ACTIVITY)
                                        }
                                        FavoriteActionType.CLOSET_PHOTOS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.CLOSET_PHOTOS)
                                        }
                                        FavoriteActionType.TOOLS -> {
                                            isFavoriteIslandOpen = false
                                            navigateToTabOrFunction(IslandTabType.TOOLS)
                                        }
                                        FavoriteActionType.SETTINGS -> {
                                            isFavoriteIslandOpen = false
                                            isShowingSettings = true
                                        }
                                    }
                                },
                                onOpenEditorClick = {
                                    isFavoriteIslandOpen = false
                                    showFavoriteEditorDialog = true
                                }
                            )
                        }

                        // Menu opzioni funzioni (toggle Colori distinti) ancorato sopra al tasto circolare
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isFunctionEditMode && isFunctionOptionsMenuOpen,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.4f,
                                transformOrigin = TransformOrigin(1f, 1f),
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                            ) + slideInVertically(
                                initialOffsetY = { it / 3 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(
                                targetScale = 0.4f,
                                transformOrigin = TransformOrigin(1f, 1f)
                            ) + slideOutVertically(targetOffsetY = { it / 3 }),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = popupBottomPadding)
                                .width(224.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(21.dp),
                                color = themeColors.dialogBackground,
                                border = BorderStroke(0.5.dp, themeColors.cardBorder),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                viewModel.setDistinctFunctionColors(!viewModel.useDistinctFunctionColors)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Palette,
                                                contentDescription = null,
                                                tint = themeColors.accent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = "Colori distinti",
                                                color = themeColors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        Switch(
                                            checked = viewModel.useDistinctFunctionColors,
                                            onCheckedChange = { viewModel.setDistinctFunctionColors(it) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = themeColors.accent,
                                                uncheckedThumbColor = themeColors.textSecondary,
                                                uncheckedTrackColor = themeColors.surfaceSecondary
                                            ),
                                            modifier = Modifier.scale(0.8f)
                                        )
                                    }
                                }
                            }
                        }

                        // Menu aggiungi capo / cartella (armadio) ancorato sopra al tasto '+'
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isItemEditMode && isItemEditAddMenuOpen,
                            enter = fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.4f,
                                transformOrigin = TransformOrigin(1f, 1f),
                                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
                            ) + slideInVertically(
                                initialOffsetY = { it / 3 },
                                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            ),
                            exit = fadeOut(tween(130)) + scaleOut(
                                targetScale = 0.4f,
                                transformOrigin = TransformOrigin(1f, 1f)
                            ) + slideOutVertically(targetOffsetY = { it / 3 }),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(bottom = popupBottomPadding)
                                .width(224.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(21.dp),
                                color = themeColors.dialogBackground,
                                border = BorderStroke(0.5.dp, themeColors.cardBorder),
                                tonalElevation = 8.dp,
                                shadowElevation = 16.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .clickable {
                                                isItemEditAddMenuOpen = false
                                                showAddClothingSheet = true
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = null,
                                                tint = themeColors.accent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = "Aggiungi capo",
                                                color = themeColors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(44.dp)
                                            .clickable {
                                                isItemEditAddMenuOpen = false
                                                onRequestCreateFolder = true
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CreateNewFolder,
                                                contentDescription = null,
                                                tint = themeColors.accent,
                                                modifier = Modifier.size(19.dp)
                                            )
                                            Text(
                                                text = "Crea cartella",
                                                color = themeColors.textPrimary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Ricerca Armadio
                AnimatedVisibility(
                    visible = isCurrentlyViewingWardrobe && isWardrobeSearchActive,
                    enter = fadeIn(animationSpec = tween(300)) + slideInVertically(
                        initialOffsetY = { it / 2 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ),
                    exit = fadeOut(animationSpec = tween(240)) + slideOutVertically(
                        targetOffsetY = { it / 2 },
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .imePadding()
                        .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
                        .zIndex(35f)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            viewModel.availableTags.forEach { tag ->
                                val isSel = wardrobeFilterTags.contains(tag)
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSel) themeColors.accent else themeColors.islandBackground,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) themeColors.accent else themeColors.cardBorder
                                    ),
                                    tonalElevation = 6.dp,
                                    shadowElevation = 8.dp,
                                    modifier = Modifier.clickable {
                                        wardrobeFilterTags = if (isSel) {
                                            wardrobeFilterTags - tag
                                        } else {
                                            wardrobeFilterTags + tag
                                        }
                                    }
                                ) {
                                    Text(
                                        text = tag,
                                        color = if (isSel) Color.White else themeColors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = themeColors.islandBackground,
                            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.5f)),
                            tonalElevation = 8.dp,
                            shadowElevation = 16.dp,
                            modifier = Modifier
                                .height(54.dp)
                                .fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Cerca",
                                    tint = themeColors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Box(modifier = Modifier.weight(1f)) {
                                    if (wardrobeSearchQuery.isEmpty()) {
                                        Text(
                                            text = "Cerca nell'armadio...",
                                            color = themeColors.textSecondary,
                                            fontSize = 13.sp
                                        )
                                    }
                                    BasicTextField(
                                        value = wardrobeSearchQuery,
                                        onValueChange = { wardrobeSearchQuery = it },
                                        singleLine = true,
                                        textStyle = ComposeTextStyle(
                                            color = themeColors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        cursorBrush = SolidColor(themeColors.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (wardrobeSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { wardrobeSearchQuery = "" },
                                        modifier = Modifier.size(26.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Cancella",
                                            tint = themeColors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        isWardrobeSearchActive = false
                                        wardrobeSearchQuery = ""
                                        wardrobeFilterTags = emptySet()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Text(
                                        text = "Fine",
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showDeleteSelectedConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteSelectedConfirmDialog = false },
                containerColor = themeColors.dialogBackground,
                shape = RoundedCornerShape(26.dp),
                title = {
                    Text(
                        text = if (selectedItemIds.size == 1) "Eliminare il capo?" else "Eliminare i capi selezionati?",
                        color = themeColors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = if (selectedItemIds.size == 1)
                            "Il capo selezionato verrà eliminato definitivamente dall'armadio."
                        else
                            "I ${selectedItemIds.size} capi selezionati verranno eliminati definitivamente dall'armadio.",
                        color = themeColors.textSecondary,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            selectedItemIds.toList().forEach { id ->
                                val item = viewModel.clothingItems.firstOrNull { it.id == id }
                                if (item != null) {
                                    viewModel.deleteClothingItem(item)
                                }
                            }
                            selectedItemIds.clear()
                            selectedItemQuantities.clear()
                            showDeleteSelectedConfirmDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE55353)),
                        shape = CircleShape
                    ) {
                        Text("Elimina", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteSelectedConfirmDialog = false }) {
                        Text("Annulla", color = themeColors.textPrimary)
                    }
                }
            )
        }

        if (showDiscardConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showDiscardConfirmDialog = false },
                containerColor = themeColors.dialogBackground,
                shape = RoundedCornerShape(26.dp),
                title = { Text("Annullare le modifiche?", color = themeColors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                text = { Text("Tutte le modifiche non salvate andranno perse.", color = themeColors.textSecondary, fontSize = 14.sp) },
                confirmButton = {
                    Button(
                        onClick = {
                            if (isEditMode) {
                                viewModel.updateWidgetsLayout(originalWidgetsState)
                                isEditMode = false
                            }
                            if (isItemEditMode) {
                                viewModel.clothingItems.clear()
                                viewModel.clothingItems.addAll(originalClothingState)
                                viewModel.closetFolders.clear()
                                viewModel.closetFolders.addAll(originalFolderState)
                                selectedItemIds.clear()
                                selectedItemQuantities.clear()
                                isItemEditMode = false
                                isItemEditAddMenuOpen = false
                            }
                            if (isFunctionEditMode) {
                                viewModel.functionOrder.clear()
                                viewModel.functionOrder.addAll(originalFunctionOrder)
                                isFunctionEditMode = false
                                isFunctionOptionsMenuOpen = false
                            }
                            showDiscardConfirmDialog = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE55353)),
                        shape = CircleShape
                    ) { Text("Annulla modifiche", color = Color.White) }
                },
                dismissButton = {
                    TextButton(onClick = { showDiscardConfirmDialog = false }) { Text("Continua a modificare", color = themeColors.textPrimary) }
                }
            )
        }

        if (showWidgetPicker) {
            WidgetPickerDialog(
                viewModel = viewModel,
                availableClosets = viewModel.availableClosets,
                onDismiss = { showWidgetPicker = false },
                onSelectWidget = { widgetType: WidgetType, targetCloset: String? ->
                    viewModel.addWidget(widgetType, targetCloset, preferredPage = currentHomePagerPage)
                    if (isEditMode) {
                        originalWidgetsState = viewModel.homeWidgets.toList()
                    }
                    showWidgetPicker = false
                }
            )
        }

        if (showHomeOptionsDialog) {
            HomeOptionsDialog(
                viewModel = viewModel,
                onDismiss = { showHomeOptionsDialog = false }
            )
        }

        if (showHomePageManagerDialog) {
            HomePageManagerDialog(
                viewModel = viewModel,
                currentPage = currentHomePagerPage,
                onJumpToPage = { targetPage ->
                    requestedHomePageJump = targetPage
                },
                onDismiss = {
                    if (isEditMode) {
                        originalWidgetsState = viewModel.homeWidgets.toList()
                    }
                    showHomePageManagerDialog = false
                }
            )
        }

        if (showIslandTabsEditorDialog) {
            IslandTabsEditorDialog(
                initialTabs = viewModel.islandTabs,
                useDistinctColors = viewModel.useDistinctFunctionColors,
                onDismiss = { showIslandTabsEditorDialog = false },
                onSave = { updatedTabs ->
                    viewModel.updateIslandTabs(updatedTabs)
                    showIslandTabsEditorDialog = false
                }
            )
        }

        if (showFavoriteEditorDialog) {
            FavoriteShortcutsEditorDialog(
                initialShortcuts = viewModel.favoriteShortcuts,
                useDistinctColors = viewModel.useDistinctFunctionColors,
                onDismiss = { showFavoriteEditorDialog = false },
                onSave = { updatedList ->
                    viewModel.updateFavoriteShortcuts(updatedList)
                    showFavoriteEditorDialog = false
                }
            )
        }

        viewModel.startupUpdateRelease?.let { release ->
            StartupUpdateDialog(
                release = release,
                onDismiss = { viewModel.dismissStartupUpdateDialog() }
            )
        }

        if (viewModel.showReleaseNotesDialog) {
            ReleaseNotesDialog(
                versionName = appVersionName,
                onDismiss = { viewModel.dismissReleaseNotes(appVersionName) }
            )
        }

        if (isReminderPopupOpen) {
            ReminderListDialog(
                viewModel = viewModel,
                openCreateNewDirectly = openNewReminderDirectly,
                onConsumeOpenCreateNew = { openNewReminderDirectly = false },
                onDismiss = {
                    openNewReminderDirectly = false
                    isReminderPopupOpen = false
                }
            )
        }
    }
}

// =========================================================================
// DASHBOARD GRID E FLOW LAYOUT (SAMSUNG ONE UI 9.0 MATRIX ENGINE)
// =========================================================================

@Composable
fun HomeDashboardGrid(
    viewModel: ClosetViewModel,
    widgets: List<PlacedWidget>,
    useDistinctColors: Boolean = viewModel.useDistinctFunctionColors,
    isEditMode: Boolean,
    onEnterEditMode: () -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    scrollToTopTrigger: Int = 0,
    requestedPageJump: Int? = null,
    onJumpToPageConsumed: () -> Unit = {},
    onOpenPageManager: () -> Unit = {},
    onPageChanged: (Int) -> Unit = {},
    onRemoveWidget: (String) -> Unit,
    onMoveWidget: (Int, Int) -> Unit,
    onUpdateWidgetsLayout: (List<PlacedWidget>) -> Unit = {},
    onNavigateFunction: (FunctionSubScreen) -> Unit = {},
    onWidgetClick: (PlacedWidget) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalOneUIColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current
    val density = LocalDensity.current
    val horizontalPadding = 16.dp
    val spacing = 12.dp
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    val coroutineScope = rememberCoroutineScope()

    // Snapshot immutabile sempre sincronizzato per evitare cache stantie su SnapshotStateList
    val widgetsSnapshot = widgets.toList()
    val currentWidgetsSnapshot by rememberUpdatedState(widgetsSnapshot)

    // Widget selezionato in modalità modifica (mostra la cornice di ridimensionamento stile telefono)
    var selectedWidgetId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isEditMode) {
        if (!isEditMode) {
            selectedWidgetId = null
        }
    }

    LaunchedEffect(widgetsSnapshot) {
        if (selectedWidgetId != null && widgetsSnapshot.none { it.instanceId == selectedWidgetId }) {
            selectedWidgetId = null
        }
    }

    val emptySpaceGestureModifier = Modifier.pointerInput(isEditMode) {
        detectTapGestures(
            onTap = {
                if (isEditMode) {
                    selectedWidgetId = null
                }
            },
            onLongPress = {
                if (!isEditMode) {
                    onEnterEditMode()
                } else {
                    selectedWidgetId = null
                }
            }
        )
    }

    if (adaptive.isWideLayout && !isEditMode) {
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0 && scrollState.value > 0) {
                scrollState.animateScrollTo(0)
            }
        }

        val columns = adaptive.homeWideColumns
        val wideTopOffset = if (adaptive.isCompactHeight) 46.dp else 64.dp
        val wideTitleEndPad = 60.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size -> viewportHeightPx = size.height.toFloat() }
                .then(emptySpaceGestureModifier)
        ) {
            Text(
                text = "Home",
                fontSize = adaptive.titleFontSize,
                fontWeight = FontWeight.ExtraBold,
                color = colors.textPrimary,
                letterSpacing = 0.5.sp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = horizontalPadding, top = adaptive.headerTopPadding, end = wideTitleEndPad)
                    .zIndex(20f)
            )

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalPadding, end = horizontalPadding)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val topFadePx = (wideTopOffset + 8.dp).toPx()
                        val bottomFadePx = 32.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    (topFadePx / size.height).coerceIn(0f, 1f) to Color.Black,
                                    ((size.height - bottomFadePx) / size.height).coerceIn(0f, 1f) to Color.Black,
                                    1f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .verticalScroll(scrollState)
                    .then(emptySpaceGestureModifier)
                    .padding(top = wideTopOffset, bottom = 32.dp)
            ) {
                val rawUnitCell = (maxWidth - (spacing * (columns - 1))) / columns
                val unitCellSize = rawUnitCell.coerceIn(64.dp, 108.dp)
                val gridTotalWidth = (unitCellSize * columns) + (spacing * (columns - 1))
                val cellStepDp = unitCellSize + spacing
                val sharedCornerRadius = unitCellSize / 2

                val packedPlacements = remember(widgetsSnapshot, columns) {
                    val sorted = widgetsSnapshot.sortedWith(
                        compareBy<PlacedWidget> { it.gridRow }.thenBy { it.gridCol }
                    )
                    val occupied = mutableListOf<BooleanArray>()
                    fun ensureRows(rowsNeeded: Int) {
                        while (occupied.size < rowsNeeded) {
                            occupied.add(BooleanArray(columns))
                        }
                    }
                    sorted.map { w ->
                        val cSpan = w.type.colSpan.coerceIn(1, columns)
                        val rSpan = w.type.rowSpan.coerceAtLeast(1)
                        var placedR = 0
                        var placedC = 0
                        var found = false
                        var r = 0
                        while (!found) {
                            ensureRows(r + rSpan)
                            for (c in 0..(columns - cSpan)) {
                                var free = true
                                for (dr in 0 until rSpan) {
                                    for (dc in 0 until cSpan) {
                                        if (occupied[r + dr][c + dc]) {
                                            free = false
                                            break
                                        }
                                    }
                                    if (!free) break
                                }
                                if (free) {
                                    for (dr in 0 until rSpan) {
                                        for (dc in 0 until cSpan) {
                                            occupied[r + dr][c + dc] = true
                                        }
                                    }
                                    placedR = r
                                    placedC = c
                                    found = true
                                    break
                                }
                            }
                            if (!found) r++
                        }
                        Triple(w, placedC, placedR)
                    }
                }

                val maxPackedRow = packedPlacements.maxOfOrNull { (w, _, r) -> r + w.type.rowSpan } ?: 1
                val containerHeightDp = ((unitCellSize * maxPackedRow) + (spacing * (maxPackedRow - 1).coerceAtLeast(0))).coerceAtLeast(unitCellSize)

                Box(
                    modifier = Modifier
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(gridTotalWidth)
                            .height(containerHeightDp)
                    ) {
                        packedPlacements.forEach { (widget, col, row) ->
                            key(widget.instanceId) {
                                val cSpan = widget.type.colSpan.coerceIn(1, columns)
                                val rSpan = widget.type.rowSpan.coerceAtLeast(1)
                                val wDp = (unitCellSize * cSpan) + (spacing * (cSpan - 1))
                                val hDp = (unitCellSize * rSpan) + (spacing * (rSpan - 1))
                                val cornerDp = if (rSpan == 1 && cSpan == 1) unitCellSize / 2 else sharedCornerRadius
                                Box(
                                    modifier = Modifier
                                        .offset(x = cellStepDp * col, y = cellStepDp * row)
                                        .size(width = wDp, height = hDp)
                                        .pointerInput(widget.instanceId) {
                                            detectTapGestures(
                                                onLongPress = { onEnterEditMode() },
                                                onTap = { onWidgetClick(widget) }
                                            )
                                        }
                                ) {
                                    WidgetCardContainer(
                                        viewModel = viewModel,
                                        widget = widget,
                                        useDistinctColors = useDistinctColors,
                                        isEditMode = false,
                                        isSelected = false,
                                        isBeingDragged = false,
                                        isBeingResized = false,
                                        canResize = false,
                                        cornerRadius = cornerDp,
                                        onRemove = { onRemoveWidget(widget.instanceId) },
                                        onClick = { onWidgetClick(widget) },
                                        onNavigateFunction = onNavigateFunction
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } else if (viewModel.homeLayoutMode == HomeLayoutMode.PAGED) {
        val maxRows = viewModel.homeMaxRowsPerPage
        val highestOccupiedRow = if (widgetsSnapshot.isEmpty()) 0 else widgetsSnapshot.maxOf { it.gridRow.coerceAtLeast(0) + it.type.rowSpan }
        val occupiedPages = if (highestOccupiedRow <= 0) 1 else ((highestOccupiedRow - 1) / maxRows + 1)

        var pagedDraggedWidget by remember { mutableStateOf<PlacedWidget?>(null) }
        var pagedDragStartPage by remember { mutableIntStateOf(0) }
        var pagedDragTouchOffset by remember { mutableStateOf(Offset.Zero) }
        var pagedDragFingerPos by remember { mutableStateOf(Offset.Zero) }
        var pagedHoverRow by remember { mutableIntStateOf(-1) }
        var pagedHoverCol by remember { mutableIntStateOf(-1) }
        var lastEdgeHoverTime by remember { mutableLongStateOf(0L) }
        var edgeHoverDirection by remember { mutableIntStateOf(0) }
        var gridRootCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
        val pageCoordinatesMap = remember { mutableStateMapOf<Int, LayoutCoordinates>() }

        val pageCount = if (isEditMode || pagedDraggedWidget != null) {
            maxOf(occupiedPages + 1, 2)
        } else {
            occupiedPages.coerceAtLeast(1)
        }
        val verticalPagerState = rememberPagerState(initialPage = 0, pageCount = { pageCount })

        LaunchedEffect(pageCount) {
            if (verticalPagerState.currentPage >= pageCount && pageCount > 0) {
                verticalPagerState.scrollToPage((pageCount - 1).coerceAtLeast(0))
            }
        }

        var isDraggingPageIndicator by remember { mutableStateOf(false) }
        var pageIndicatorDragStartPosition by remember { mutableFloatStateOf(0f) }
        var pageIndicatorDragPosition by remember { mutableFloatStateOf(0f) }
        var pageIndicatorAccumulatedDeltaY by remember { mutableFloatStateOf(0f) }

        val currentIndicatorDisplayPosition by remember {
            derivedStateOf {
                if (isDraggingPageIndicator) {
                    pageIndicatorDragPosition
                } else {
                    (verticalPagerState.currentPage + verticalPagerState.currentPageOffsetFraction)
                        .coerceIn(0f, (pageCount - 1).coerceAtLeast(0).toFloat())
                }
            }
        }

        val indicatorActivePage by remember {
            derivedStateOf {
                currentIndicatorDisplayPosition.roundToInt().coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            }
        }

        LaunchedEffect(pageIndicatorDragPosition, isDraggingPageIndicator, pageCount) {
            if (isDraggingPageIndicator && pageCount > 1) {
                val targetPage = pageIndicatorDragPosition.roundToInt().coerceIn(0, pageCount - 1)
                val targetFraction = (pageIndicatorDragPosition - targetPage).coerceIn(-0.5f, 0.5f)
                verticalPagerState.scrollToPage(page = targetPage, pageOffsetFraction = targetFraction)
            }
        }

        LaunchedEffect(isEditMode) {
            if (!isEditMode) {
                pagedDraggedWidget = null
                pagedHoverRow = -1
                pagedHoverCol = -1
                edgeHoverDirection = 0
                lastEdgeHoverTime = 0L
            }
        }

        LaunchedEffect(verticalPagerState.currentPage) {
            onPageChanged(verticalPagerState.currentPage)
        }

        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0 && verticalPagerState.currentPage > 0) {
                verticalPagerState.animateScrollToPage(0)
            }
        }

        LaunchedEffect(requestedPageJump, pageCount) {
            val target = requestedPageJump
            if (target != null && pageCount > 0) {
                val safeTarget = target.coerceIn(0, pageCount - 1)
                verticalPagerState.animateScrollToPage(safeTarget)
                onJumpToPageConsumed()
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size -> viewportHeightPx = size.height.toFloat() }
                .then(emptySpaceGestureModifier)
        ) {
            // Header superiore: Titolo Home / Modifica home + Indicatore pagina in alto a destra
            AnimatedContent(
                targetState = isEditMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220, delayMillis = 40)) + slideInVertically { it / 3 })
                        .togetherWith(fadeOut(animationSpec = tween(160)) + slideOutVertically { -it / 3 })
                },
                label = "homePagedTitleAnim",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = horizontalPadding, top = 18.dp)
                    .zIndex(20f)
            ) { editMode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = if (editMode) horizontalPadding else 70.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (editMode) "Modifica home" else "Home",
                        fontSize = adaptive.titleFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.pointerInput(Unit) {
                            detectTapGestures(onLongPress = { })
                        }
                    )
                    if (editMode) {
                        Surface(
                            onClick = onOpenPageManager,
                            shape = CircleShape,
                            color = colors.accentContainer,
                            border = BorderStroke(0.5.dp, colors.accent.copy(alpha = 0.45f)),
                            tonalElevation = 2.dp,
                            shadowElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = "Gestione pagine",
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Pag. ${verticalPagerState.currentPage + 1}/$pageCount",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalPadding, end = horizontalPadding)
                    .onGloballyPositioned { gridRootCoordinates = it }
                    .then(emptySpaceGestureModifier)
            ) {
                val availableWidth = maxWidth - (spacing * 3)
                val unitCellSize: Dp = if (adaptive.isWideLayout) (availableWidth / 4).coerceAtMost(96.dp) else availableWidth / 4
                val unitCellSizePx = with(density) { unitCellSize.toPx() }
                val spacingPx = with(density) { spacing.toPx() }
                val cellStepPx = unitCellSizePx + spacingPx

                val topHeaderHeight = 64.dp
                val autoMaxRows = ((maxHeight - topHeaderHeight - 104.dp) / (unitCellSize + spacing)).toInt().coerceIn(4, 8)
                LaunchedEffect(autoMaxRows) {
                    if (viewModel.homeMaxRowsPerPage != autoMaxRows) {
                        viewModel.updateHomeMaxRowsPerPage(autoMaxRows)
                    }
                }

                val pageContentHeight = (unitCellSize * maxRows) + (spacing * (maxRows - 1))
                val pageContentHeightPx = with(density) { pageContentHeight.toPx() }
                val topHeaderHeightPx = with(density) { topHeaderHeight.toPx() }
                val minPeek = unitCellSize + spacing
                val bottomPeekHeight = maxOf(maxHeight - topHeaderHeight - pageContentHeight, minPeek)

                // Helper che aggiorna la cella target sulla pagina attiva in base alla posizione del dito
                fun updateHoveredCellFromFinger(fingerPosInGrid: Offset) {
                    val activeW = pagedDraggedWidget ?: return
                    val activePage = verticalPagerState.currentPage
                    val gridCoords = gridRootCoordinates
                    val pageCoords = pageCoordinatesMap[activePage]
                    val pageTopY = if (!verticalPagerState.isScrollInProgress &&
                        gridCoords != null && gridCoords.isAttached &&
                        pageCoords != null && pageCoords.isAttached
                    ) {
                        gridCoords.localPositionOf(pageCoords, Offset.Zero).y
                    } else {
                        topHeaderHeightPx
                    }

                    val cardLeft = fingerPosInGrid.x - pagedDragTouchOffset.x
                    val cardTop = fingerPosInGrid.y - pagedDragTouchOffset.y - pageTopY
                    val rawCol = cardLeft / cellStepPx
                    val rawRow = cardTop / cellStepPx

                    val maxCol = (4 - activeW.type.colSpan).coerceAtLeast(0)
                    val maxRow = (maxRows - activeW.type.rowSpan).coerceAtLeast(0)

                    val prevCol = pagedHoverCol.coerceIn(0, maxCol)
                    val prevRow = pagedHoverRow.coerceIn(0, maxRow)

                    val newCol = if (pagedHoverCol < 0 || kotlin.math.abs(rawCol - prevCol) > 0.42f) {
                        rawCol.roundToInt().coerceIn(0, maxCol)
                    } else {
                        prevCol
                    }
                    val newRow = if (pagedHoverRow < 0 || kotlin.math.abs(rawRow - prevRow) > 0.42f) {
                        rawRow.roundToInt().coerceIn(0, maxRow)
                    } else {
                        prevRow
                    }

                    if (newCol != pagedHoverCol || newRow != pagedHoverRow) {
                        pagedHoverCol = newCol
                        pagedHoverRow = newRow
                    }
                }

                // Gestore cambio pagina fluido ai bordi della griglia durante il trascinamento
                LaunchedEffect(pagedDraggedWidget, pageCount, topHeaderHeightPx, pageContentHeightPx) {
                    val dragged = pagedDraggedWidget
                    if (dragged == null) {
                        edgeHoverDirection = 0
                        lastEdgeHoverTime = 0L
                        return@LaunchedEffect
                    }

                    val dragCardHeightPx = (unitCellSizePx * dragged.type.rowSpan) + (spacingPx * (dragged.type.rowSpan - 1))
                    val edgeTriggerMarginPx = with(density) { 18.dp.toPx() }

                    while (pagedDraggedWidget != null) {
                        val fingerY = pagedDragFingerPos.y
                        val cardTopY = fingerY - pagedDragTouchOffset.y
                        val cardBottomY = cardTopY + dragCardHeightPx
                        val cardCenterY = (cardTopY + cardBottomY) * 0.5f

                        val pageTopBorderY = topHeaderHeightPx + edgeTriggerMarginPx
                        val pageBottomBorderY = topHeaderHeightPx + pageContentHeightPx - edgeTriggerMarginPx

                        val dir = when {
                            (fingerY < pageTopBorderY || cardCenterY < topHeaderHeightPx + edgeTriggerMarginPx * 0.5f) &&
                                verticalPagerState.currentPage > 0 -> -1
                            (fingerY > pageBottomBorderY || cardCenterY > topHeaderHeightPx + pageContentHeightPx - edgeTriggerMarginPx * 0.5f) &&
                                verticalPagerState.currentPage < pageCount - 1 -> 1
                            else -> 0
                        }

                        if (dir != 0 && !verticalPagerState.isScrollInProgress) {
                            val now = System.currentTimeMillis()
                            if (dir != edgeHoverDirection) {
                                edgeHoverDirection = dir
                                lastEdgeHoverTime = now
                            } else if (now - lastEdgeHoverTime >= 220L) {
                                val targetPage = (verticalPagerState.currentPage + dir).coerceIn(0, pageCount - 1)
                                if (targetPage != verticalPagerState.currentPage) {
                                    edgeHoverDirection = 0
                                    lastEdgeHoverTime = 0L
                                    verticalPagerState.animateScrollToPage(
                                        page = targetPage,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    updateHoveredCellFromFinger(pagedDragFingerPos)
                                    delay(340)
                                }
                            }
                        } else if (dir == 0) {
                            edgeHoverDirection = 0
                            lastEdgeHoverTime = 0L
                        }
                        delay(20)
                    }
                }

                val customPageSize = remember(pageContentHeight) {
                    object : PageSize {
                        override fun Density.calculateMainAxisPageSize(availableSpace: Int, pageSpacing: Int): Int {
                            return pageContentHeight.roundToPx()
                        }
                    }
                }

                VerticalPager(
                    state = verticalPagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val topFadePx = 70.dp.toPx()
                            val bottomFadePx = 130.dp.toPx()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0f to Color.Transparent,
                                        (topFadePx / size.height).coerceIn(0f, 1f) to Color.Black,
                                        ((size.height - bottomFadePx) / size.height).coerceIn(0f, 1f) to Color.Black,
                                        1f to Color.Transparent
                                    )
                                ),
                                blendMode = BlendMode.DstIn
                            )
                        },
                    pageSize = customPageSize,
                    pageSpacing = spacing,
                    contentPadding = PaddingValues(top = topHeaderHeight, bottom = bottomPeekHeight),
                    userScrollEnabled = (pagedDraggedWidget == null),
                    beyondViewportPageCount = pageCount.coerceAtLeast(3)
                ) { pageIndex ->
                    val pageStartRow = pageIndex * maxRows
                    val pageEndRow = pageStartRow + maxRows
                    val isCurrentActiveTargetPage = (pagedDraggedWidget != null && verticalPagerState.currentPage == pageIndex)
                    val isDragOriginPage = (pagedDraggedWidget != null && pagedDragStartPage == pageIndex)

                    // Widget appartenenti a questa pagina (escluso il widget attualmente trascinato)
                    val basePageWidgets = remember(widgetsSnapshot, pagedDraggedWidget?.instanceId, pageIndex, maxRows) {
                        val draggedId = pagedDraggedWidget?.instanceId
                        widgetsSnapshot.filter { w ->
                            val r = w.gridRow.coerceAtLeast(0)
                            w.instanceId != draggedId && r in pageStartRow until pageEndRow
                        }.map { w ->
                            w.copy(gridRow = w.gridRow.coerceAtLeast(0) - pageStartRow)
                        }
                    }

                    // Manteniamo il widget trascinato nella lista della pagina di origine per non interrompere mai pointerInput
                    val pageWidgetsForLayout = remember(basePageWidgets, isDragOriginPage, pagedDraggedWidget) {
                        if (isDragOriginPage && pagedDraggedWidget != null) {
                            basePageWidgets + listOf(pagedDraggedWidget!!)
                        } else {
                            basePageWidgets
                        }
                    }

                    val dummyScrollState = rememberScrollState(0)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { coords ->
                                pageCoordinatesMap[pageIndex] = coords
                            }
                            .then(emptySpaceGestureModifier),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        FlowWidgetLayout(
                            viewModel = viewModel,
                            widgets = pageWidgetsForLayout,
                            useDistinctColors = useDistinctColors,
                            unitCellSize = unitCellSize,
                            spacing = spacing,
                            isEditMode = isEditMode,
                            onEnterEditMode = onEnterEditMode,
                            selectedWidgetId = selectedWidgetId,
                            onSelectWidget = { id -> selectedWidgetId = id },
                            scrollState = dummyScrollState,
                            viewportHeightPx = viewportHeightPx,
                            fixedRows = maxRows,
                            pageIndex = pageIndex,
                            totalPageCount = pageCount,
                            externalDraggedWidget = if (isCurrentActiveTargetPage) pagedDraggedWidget else null,
                            externalDragHostId = pagedDraggedWidget?.instanceId,
                            externalHoverRow = if (isCurrentActiveTargetPage) pagedHoverRow else -1,
                            externalHoverCol = if (isCurrentActiveTargetPage) pagedHoverCol else -1,
                            onStartWidgetDrag = { widget, touchOffset, widgetCoords ->
                                selectedWidgetId = widget.instanceId
                                pagedDraggedWidget = widget
                                pagedDragStartPage = pageIndex
                                pagedDragTouchOffset = touchOffset
                                val gridCoords = gridRootCoordinates
                                val posInGrid = if (gridCoords != null && gridCoords.isAttached && widgetCoords.isAttached) {
                                    gridCoords.localPositionOf(widgetCoords, touchOffset)
                                } else {
                                    val root = widgetCoords.localToRoot(touchOffset)
                                    val gridRoot = gridCoords?.localToRoot(Offset.Zero) ?: Offset.Zero
                                    root - gridRoot
                                }
                                pagedDragFingerPos = posInGrid
                                pagedHoverRow = widget.gridRow.coerceIn(0, (maxRows - widget.type.rowSpan).coerceAtLeast(0))
                                pagedHoverCol = widget.gridCol.coerceIn(0, (4 - widget.type.colSpan).coerceAtLeast(0))
                            },
                            onWidgetDrag = { changePos, widgetCoords ->
                                val gridCoords = gridRootCoordinates
                                val posInGrid = if (gridCoords != null && gridCoords.isAttached && widgetCoords.isAttached) {
                                    gridCoords.localPositionOf(widgetCoords, changePos)
                                } else {
                                    val root = widgetCoords.localToRoot(changePos)
                                    val gridRoot = gridCoords?.localToRoot(Offset.Zero) ?: Offset.Zero
                                    root - gridRoot
                                }
                                pagedDragFingerPos = posInGrid
                                updateHoveredCellFromFinger(posInGrid)
                            },
                            onEndWidgetDrag = { completed ->
                                val activeW = pagedDraggedWidget
                                val latestAllWidgets = currentWidgetsSnapshot
                                if (completed && activeW != null) {
                                    val finalPage = verticalPagerState.currentPage
                                    val targetRow = pagedHoverRow.coerceIn(0, (maxRows - activeW.type.rowSpan).coerceAtLeast(0))
                                    val targetCol = pagedHoverCol.coerceIn(0, (4 - activeW.type.colSpan).coerceAtLeast(0))
                                    val startPage = pagedDragStartPage
                                    val movedId = activeW.instanceId

                                    val targetPageExisting = latestAllWidgets
                                        .filter { it.instanceId != movedId && it.gridRow.coerceAtLeast(0) in finalPage * maxRows until (finalPage + 1) * maxRows }
                                        .map { it.copy(gridRow = it.gridRow.coerceAtLeast(0) - finalPage * maxRows) }
                                    val targetBasePlacements = normalizeGridPlacements(targetPageExisting, maxRows)

                                    val resolution = resolvePageGridOperation(
                                        basePlacements = targetBasePlacements,
                                        activeWidget = activeW,
                                        targetRow = targetRow,
                                        targetCol = targetCol,
                                        maxRowsPerPage = maxRows
                                    )

                                    if (resolution.isValid) {
                                        val targetUpdated = resolution.placements.map {
                                            it.widget.copy(gridRow = finalPage * maxRows + it.row, gridCol = it.col)
                                        }
                                        val otherPagesWidgets = latestAllWidgets.filter {
                                            it.instanceId != movedId &&
                                                it.gridRow.coerceAtLeast(0) !in finalPage * maxRows until (finalPage + 1) * maxRows
                                        }
                                        val combined = (otherPagesWidgets + targetUpdated)
                                            .sortedWith(compareBy<PlacedWidget> { it.gridRow }.thenBy { it.gridCol })
                                        onUpdateWidgetsLayout(combined)
                                    } else {
                                        Toast.makeText(
                                            context,
                                            "Spazio insufficiente in questa pagina",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        if (finalPage != startPage) {
                                            coroutineScope.launch {
                                                verticalPagerState.animateScrollToPage(startPage)
                                            }
                                        }
                                    }
                                }
                                pagedDraggedWidget = null
                                pagedHoverRow = -1
                                pagedHoverCol = -1
                                edgeHoverDirection = 0
                                lastEdgeHoverTime = 0L
                            },
                            onRemoveWidget = onRemoveWidget,
                            onUpdateWidgetsLayout = { updatedPageWidgets, _, _ ->
                                val latestAllWidgets = currentWidgetsSnapshot
                                val otherWidgets = latestAllWidgets.filter { w ->
                                    val r = w.gridRow.coerceAtLeast(0)
                                    r !in pageStartRow until pageEndRow
                                }
                                val mappedBack = updatedPageWidgets.map { w ->
                                    w.copy(gridRow = pageStartRow + w.gridRow)
                                }
                                val combined = (otherWidgets + mappedBack)
                                    .sortedWith(compareBy<PlacedWidget> { it.gridRow }.thenBy { it.gridCol })
                                onUpdateWidgetsLayout(combined)
                            },
                            onNavigateFunction = onNavigateFunction,
                            onWidgetClick = onWidgetClick
                        )
                    }
                }

                // Indicatore visivo di cambio pagina ai bordi superiore/inferiore durante il trascinamento
                AnimatedVisibility(
                    visible = pagedDraggedWidget != null && edgeHoverDirection != 0,
                    enter = fadeIn(tween(140)) + scaleIn(initialScale = 0.9f),
                    exit = fadeOut(tween(120)) + scaleOut(targetScale = 0.9f),
                    modifier = Modifier
                        .align(if (edgeHoverDirection < 0) Alignment.TopCenter else Alignment.BottomCenter)
                        .padding(
                            top = if (edgeHoverDirection < 0) topHeaderHeight + 4.dp else 0.dp,
                            bottom = if (edgeHoverDirection > 0) 90.dp else 0.dp
                        )
                        .zIndex(95f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.accent,
                        shadowElevation = 10.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (edgeHoverDirection < 0) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (edgeHoverDirection < 0) {
                                    "Pagina ${verticalPagerState.currentPage}"
                                } else {
                                    "Pagina ${(verticalPagerState.currentPage + 2).coerceAtMost(pageCount)}"
                                },
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Overlay widget fluttuante durante il trascinamento inter-pagina (ancorato al dito a 120fps)
                if (pagedDraggedWidget != null) {
                    val activeW = pagedDraggedWidget!!
                    val dragWidthDp = (unitCellSize * activeW.type.colSpan) + (spacing * (activeW.type.colSpan - 1))
                    val dragHeightDp = (unitCellSize * activeW.type.rowSpan) + (spacing * (activeW.type.rowSpan - 1))
                    val dragCornerRadius = unitCellSize / 2

                    val cardLeftPx = pagedDragFingerPos.x - pagedDragTouchOffset.x
                    val cardTopPx = pagedDragFingerPos.y - pagedDragTouchOffset.y

                    Box(
                        modifier = Modifier
                            .offset {
                                IntOffset(cardLeftPx.roundToInt(), cardTopPx.roundToInt())
                            }
                            .size(width = dragWidthDp, height = dragHeightDp)
                            .zIndex(100f)
                            .scale(1.035f)
                            .graphicsLayer {
                                shadowElevation = 32f
                            }
                    ) {
                        WidgetCardContainer(
                            viewModel = viewModel,
                            widget = activeW,
                            useDistinctColors = useDistinctColors,
                            isEditMode = true,
                            isBeingDragged = true,
                            isBeingResized = false,
                            canResize = false,
                            cornerRadius = dragCornerRadius,
                            onRemove = {},
                            onClick = {},
                            onNavigateFunction = onNavigateFunction
                        )
                    }
                }
            }

            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val islandBottomPadding = when {
                navBarBottom == 0.dp -> 14.dp
                navBarBottom <= 24.dp -> 6.dp
                else -> 8.dp
            }
            val indicatorBottomOffset = islandBottomPadding + 54.dp + 10.dp

            HomePageIndicator(
                pageCount = pageCount,
                currentPage = indicatorActivePage,
                visibility = viewModel.homePageIndicatorVisibility,
                position = viewModel.homePageIndicatorPosition,
                isScrollInProgress = verticalPagerState.isScrollInProgress,
                isEditMode = isEditMode,
                isDragging = isDraggingPageIndicator,
                bottomOffset = indicatorBottomOffset,
                onDragStart = {
                    isDraggingPageIndicator = true
                    pageIndicatorDragStartPosition = currentIndicatorDisplayPosition
                    pageIndicatorDragPosition = pageIndicatorDragStartPosition
                    pageIndicatorAccumulatedDeltaY = 0f
                },
                onDragDelta = { dragAmount ->
                    pageIndicatorAccumulatedDeltaY += dragAmount
                    val pageStepPx = with(density) { 32.dp.toPx() }
                    val deltaPages = pageIndicatorAccumulatedDeltaY / pageStepPx
                    pageIndicatorDragPosition = (pageIndicatorDragStartPosition + deltaPages)
                        .coerceIn(0f, (pageCount - 1).toFloat())
                },
                onDragEnd = {
                    if (isDraggingPageIndicator) {
                        val targetPage = pageIndicatorDragPosition.roundToInt().coerceIn(0, pageCount - 1)
                        isDraggingPageIndicator = false
                        coroutineScope.launch {
                            verticalPagerState.animateScrollToPage(
                                page = targetPage,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                },
                onDragCancel = {
                    if (isDraggingPageIndicator) {
                        val targetPage = pageIndicatorDragPosition.roundToInt().coerceIn(0, pageCount - 1)
                        isDraggingPageIndicator = false
                        coroutineScope.launch {
                            verticalPagerState.animateScrollToPage(
                                page = targetPage,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    }
                },
                onPageClick = { targetP ->
                    coroutineScope.launch {
                        verticalPagerState.animateScrollToPage(
                            page = targetP,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                }
            )
        }
    } else {
        // SCORRIMENTO CONTINUO
        LaunchedEffect(scrollToTopTrigger) {
            if (scrollToTopTrigger > 0 && scrollState.value > 0) {
                scrollState.animateScrollTo(0)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { size ->
                    viewportHeightPx = size.height.toFloat()
                }
                .then(emptySpaceGestureModifier)
        ) {
            // Header superiore: Titolo Home / Modifica home
            AnimatedContent(
                targetState = isEditMode,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(220, delayMillis = 40)) + slideInVertically { it / 3 })
                        .togetherWith(fadeOut(animationSpec = tween(160)) + slideOutVertically { -it / 3 })
                },
                label = "homeTitleAnim",
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(start = horizontalPadding, top = 18.dp, end = 70.dp)
                    .zIndex(20f)
            ) { editMode ->
                Text(
                    text = if (editMode) "Modifica home" else "Home",
                    fontSize = adaptive.titleFontSize,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    letterSpacing = 0.5.sp,
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(onLongPress = { })
                    }
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = horizontalPadding, end = horizontalPadding)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        val topFadePx = 70.dp.toPx()
                        val bottomFadePx = 110.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Transparent,
                                    (topFadePx / size.height).coerceIn(0f, 1f) to Color.Black,
                                    ((size.height - bottomFadePx) / size.height).coerceIn(0f, 1f) to Color.Black,
                                    1f to Color.Transparent
                                )
                            ),
                            blendMode = BlendMode.DstIn
                        )
                    }
                    .verticalScroll(scrollState)
                    .then(emptySpaceGestureModifier)
                    .padding(top = 64.dp, bottom = 100.dp)
            ) {
                val availableWidth = maxWidth - (spacing * 3)
                val unitCellSize: Dp = if (adaptive.isWideLayout) (availableWidth / 4).coerceAtMost(96.dp) else availableWidth / 4

                FlowWidgetLayout(
                    viewModel = viewModel,
                    widgets = widgetsSnapshot,
                    useDistinctColors = useDistinctColors,
                    unitCellSize = unitCellSize,
                    spacing = spacing,
                    isEditMode = isEditMode,
                    onEnterEditMode = onEnterEditMode,
                    selectedWidgetId = selectedWidgetId,
                    onSelectWidget = { id -> selectedWidgetId = id },
                    scrollState = scrollState,
                    viewportHeightPx = viewportHeightPx,
                    fixedRows = 0,
                    onRemoveWidget = onRemoveWidget,
                    onUpdateWidgetsLayout = { updatedWidgets, _, _ ->
                        onUpdateWidgetsLayout(updatedWidgets)
                    },
                    onNavigateFunction = onNavigateFunction,
                    onWidgetClick = onWidgetClick
                )
            }
        }
    }
}

@Composable
fun FlowWidgetLayout(
    viewModel: ClosetViewModel,
    widgets: List<PlacedWidget>,
    useDistinctColors: Boolean = viewModel.useDistinctFunctionColors,
    unitCellSize: Dp,
    spacing: Dp,
    isEditMode: Boolean,
    onEnterEditMode: () -> Unit = {},
    selectedWidgetId: String? = null,
    onSelectWidget: (String?) -> Unit = {},
    scrollState: ScrollState,
    viewportHeightPx: Float = 0f,
    fixedRows: Int = 0,
    pageIndex: Int = 0,
    totalPageCount: Int = 1,
    externalDraggedWidget: PlacedWidget? = null,
    externalDragHostId: String? = null,
    externalHoverRow: Int = -1,
    externalHoverCol: Int = -1,
    onStartWidgetDrag: ((widget: PlacedWidget, touchOffset: Offset, widgetCoords: LayoutCoordinates) -> Unit)? = null,
    onWidgetDrag: ((changePos: Offset, widgetCoords: LayoutCoordinates) -> Unit)? = null,
    onEndWidgetDrag: ((completed: Boolean) -> Unit)? = null,
    onRequestPageChange: (Int) -> Unit = {},
    onRemoveWidget: (String) -> Unit,
    onUpdateWidgetsLayout: (List<PlacedWidget>, destinationPageIndex: Int, movedWidgetId: String?) -> Unit,
    onNavigateFunction: (FunctionSubScreen) -> Unit = {},
    onWidgetClick: (PlacedWidget) -> Unit
) {
    val context = LocalContext.current
    val colors = LocalOneUIColors.current
    val density = LocalDensity.current
    val unitCellSizePx = with(density) { unitCellSize.toPx() }
    val spacingPx = with(density) { spacing.toPx() }
    val cellStepPx = unitCellSizePx + spacingPx
    val cellStepDp = unitCellSize + spacing
    val headerOffsetPx = if (fixedRows > 0) 0f else with(density) { 64.dp.toPx() }
    val tapSlopPx = with(density) { 10.dp.toPx() }

    val sharedCornerRadius = unitCellSize / 2
    var gridContainerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    // Stato trascinamento locale (usato in modalità scorrimento continuo)
    var localDraggedWidgetId by remember { mutableStateOf<String?>(null) }
    var dragStartRow by remember { mutableIntStateOf(0) }
    var dragStartCol by remember { mutableIntStateOf(0) }
    var targetHoverRow by remember { mutableIntStateOf(-1) }
    var targetHoverCol by remember { mutableIntStateOf(-1) }
    var dragTouchOffsetX by remember { mutableFloatStateOf(0f) }
    var dragTouchOffsetY by remember { mutableFloatStateOf(0f) }
    var dragFingerCurrentX by remember { mutableFloatStateOf(0f) }
    var dragFingerCurrentY by remember { mutableFloatStateOf(0f) }

    // Stato ridimensionamento tramite cornice e maniglie (8 direzioni)
    var resizingWidgetId by remember { mutableStateOf<String?>(null) }
    var resizePreviewType by remember { mutableStateOf<WidgetType?>(null) }
    var resizePreviewRow by remember { mutableIntStateOf(0) }
    var resizePreviewCol by remember { mutableIntStateOf(0) }

    LaunchedEffect(isEditMode) {
        if (!isEditMode) {
            localDraggedWidgetId = null
            targetHoverRow = -1
            targetHoverCol = -1
            dragTouchOffsetX = 0f
            dragTouchOffsetY = 0f
            dragFingerCurrentX = 0f
            dragFingerCurrentY = 0f
            resizingWidgetId = null
            resizePreviewType = null
        }
    }

    // Posizionamenti di tutti i widget passati in input (incluso eventuale host nascosto)
    val allInputPlacements = remember(widgets, fixedRows) {
        normalizeGridPlacements(widgets, maxRowsPerPage = fixedRows)
    }

    // Escludiamo l'host di trascinamento se è stato trascinato su un'altra pagina
    val baseWidgetsForPlacements = remember(widgets, externalDragHostId, externalDraggedWidget) {
        if (externalDragHostId != null && externalDraggedWidget == null) {
            widgets.filter { it.instanceId != externalDragHostId }
        } else {
            widgets
        }
    }

    val basePlacements = remember(baseWidgetsForPlacements, fixedRows) {
        normalizeGridPlacements(baseWidgetsForPlacements, maxRowsPerPage = fixedRows)
    }

    val effectiveDragWidget: PlacedWidget? = remember(externalDraggedWidget, localDraggedWidgetId, widgets) {
        when {
            externalDraggedWidget != null -> externalDraggedWidget
            localDraggedWidgetId != null -> widgets.find { it.instanceId == localDraggedWidgetId }
            else -> null
        }
    }
    val effectiveHoverRow = if (externalDraggedWidget != null) externalHoverRow else targetHoverRow
    val effectiveHoverCol = if (externalDraggedWidget != null) externalHoverCol else targetHoverCol

    // Risoluzione collisioni e verifica spazio nella pagina corrente
    val activeResolution: GridResolutionResult = remember(
        basePlacements,
        effectiveDragWidget,
        effectiveHoverRow,
        effectiveHoverCol,
        resizingWidgetId,
        resizePreviewType,
        resizePreviewRow,
        resizePreviewCol,
        fixedRows
    ) {
        val dragW = effectiveDragWidget
        val resizeId = resizingWidgetId
        val previewType = resizePreviewType

        when {
            dragW != null && effectiveHoverRow >= 0 && effectiveHoverCol >= 0 -> {
                resolvePageGridOperation(
                    basePlacements = basePlacements,
                    activeWidget = dragW,
                    targetRow = effectiveHoverRow,
                    targetCol = effectiveHoverCol,
                    maxRowsPerPage = fixedRows
                )
            }
            resizeId != null && previewType != null -> {
                val baseTarget = basePlacements.find { it.widget.instanceId == resizeId }
                if (baseTarget != null) {
                    val previewW = baseTarget.widget.copy(
                        type = previewType,
                        gridRow = resizePreviewRow,
                        gridCol = resizePreviewCol
                    )
                    resolvePageGridOperation(
                        basePlacements = basePlacements,
                        activeWidget = previewW,
                        targetRow = resizePreviewRow,
                        targetCol = resizePreviewCol,
                        maxRowsPerPage = fixedRows
                    )
                } else {
                    GridResolutionResult(isValid = true, placements = basePlacements, targetPlacement = null)
                }
            }
            else -> GridResolutionResult(isValid = true, placements = basePlacements, targetPlacement = null)
        }
    }

    val displayPlacements = if (activeResolution.isValid) {
        activeResolution.placements
    } else {
        basePlacements
    }

    val currentIsEditMode by rememberUpdatedState(isEditMode)
    val currentOnEnterEditMode by rememberUpdatedState(onEnterEditMode)
    val currentOnSelectWidget by rememberUpdatedState(onSelectWidget)
    val currentOnUpdateLayout by rememberUpdatedState(onUpdateWidgetsLayout)
    val currentOnRemoveWidget by rememberUpdatedState(onRemoveWidget)
    val currentOnWidgetClick by rememberUpdatedState(onWidgetClick)
    val currentActiveResolution by rememberUpdatedState(activeResolution)
    val currentBasePlacements by rememberUpdatedState(basePlacements)
    val currentOnStartWidgetDrag by rememberUpdatedState(onStartWidgetDrag)
    val currentOnWidgetDrag by rememberUpdatedState(onWidgetDrag)
    val currentOnEndWidgetDrag by rememberUpdatedState(onEndWidgetDrag)

    // Auto-scroll continuo in modalità scorrimento continuo (fixedRows == 0)
    LaunchedEffect(localDraggedWidgetId) {
        if (localDraggedWidgetId == null || fixedRows > 0) return@LaunchedEffect
        val topScrollZonePx = with(density) { 105.dp.toPx() }
        val bottomScrollZonePx = with(density) { 140.dp.toPx() }
        val maxScrollStepPx = with(density) { 14.dp.toPx() }

        while (localDraggedWidgetId != null) {
            if (viewportHeightPx > 0f) {
                val fingerY = dragFingerCurrentY
                val topZone = topScrollZonePx
                val bottomZone = viewportHeightPx - bottomScrollZonePx

                val scrollDelta: Float = when {
                    fingerY < topZone && scrollState.value > 0 -> {
                        val factor = ((topZone - fingerY) / topZone).coerceIn(0.2f, 1f)
                        -maxScrollStepPx * factor
                    }
                    fingerY > bottomZone && scrollState.value < scrollState.maxValue -> {
                        val factor = ((fingerY - bottomZone) / bottomScrollZonePx).coerceIn(0.2f, 1f)
                        maxScrollStepPx * factor
                    }
                    else -> 0f
                }

                if (scrollDelta != 0f) {
                    val targetScroll = (scrollState.value + scrollDelta.roundToInt()).coerceIn(0, scrollState.maxValue)
                    if (targetScroll != scrollState.value) {
                        scrollState.scrollTo(targetScroll)
                        val currentCardTopPx = dragFingerCurrentY + scrollState.value - headerOffsetPx - dragTouchOffsetY
                        val rawRow = currentCardTopPx / cellStepPx
                        val prevRow = targetHoverRow.coerceAtLeast(0)
                        val maxAllowedRow = maxOf(
                            9,
                            (currentBasePlacements.maxOfOrNull { it.row + it.rowSpan } ?: 0) + 1
                        )
                        val newRow = if (abs(rawRow - prevRow) > 0.45f) {
                            rawRow.roundToInt().coerceIn(0, maxAllowedRow)
                        } else {
                            prevRow.coerceIn(0, maxAllowedRow)
                        }
                        if (newRow != targetHoverRow) {
                            targetHoverRow = newRow
                        }
                    }
                }
            }
            delay(16)
        }
    }

    val maxRow = if (fixedRows > 0) fixedRows else maxOf(
        displayPlacements.maxOfOrNull { it.row + it.rowSpan } ?: 0,
        basePlacements.maxOfOrNull { it.row + it.rowSpan } ?: 0,
        (activeResolution.targetPlacement?.let { it.row + it.rowSpan } ?: 0),
        if (isEditMode) 10 else 0
    )
    val containerHeightDp = if (maxRow > 0) {
        (unitCellSize * maxRow) + (spacing * (maxRow - 1))
    } else 0.dp

    val editModeSpringScale by animateFloatAsState(
        targetValue = if (isEditMode) 0.94f else 0.97f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "widgetEditModeScale"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(containerHeightDp)
            .onGloballyPositioned { gridContainerCoordinates = it }
    ) {
        // 1. SFONDO GRIGLIA E ANTEPRIMA DI COLLISIONE (VERDE = VALIDO, ROSSO = SPAZIO INSUFFICIENTE)
        if (isEditMode && maxRow > 0) {
            HomeGridCellsBackdrop(
                rows = maxRow,
                cols = 4,
                unitCellSize = unitCellSize,
                spacing = spacing,
                sharedCornerRadius = sharedCornerRadius,
                targetPlacement = activeResolution.targetPlacement,
                isTargetValid = activeResolution.isValid,
                editModeScale = editModeSpringScale,
                activePlacements = displayPlacements,
                draggedWidgetId = localDraggedWidgetId ?: externalDragHostId,
                showBottomPageDivider = fixedRows > 0
            )
        }

        // 2. WIDGET DELLA PAGINA
        widgets.forEach { widget ->
            key(widget.instanceId) {
                val isDragged = isEditMode && (localDraggedWidgetId == widget.instanceId)
                val isExternalDragHost = isEditMode && (externalDragHostId == widget.instanceId)
                val isResizing = isEditMode && (resizingWidgetId == widget.instanceId)
                val isSelected = isEditMode && (selectedWidgetId == widget.instanceId)

                val pOrig = allInputPlacements.find { it.widget.instanceId == widget.instanceId }
                val pVirt = displayPlacements.find { it.widget.instanceId == widget.instanceId } ?: pOrig

                if (pOrig != null && pVirt != null) {
                    val renderedWidget = pVirt.widget
                    val slotPosXDp = cellStepDp * pVirt.col
                    val slotPosYDp = cellStepDp * pVirt.row
                    val targetWidthDp = (unitCellSize * pVirt.colSpan) + (spacing * (pVirt.colSpan - 1))
                    val targetHeightDp = (unitCellSize * pVirt.rowSpan) + (spacing * (pVirt.rowSpan - 1))
                    val is1x1 = pVirt.rowSpan == 1 && pVirt.colSpan == 1
                    val targetCornerRadius = if (is1x1) unitCellSize / 2 else sharedCornerRadius

                    val posXDp: Dp
                    val posYDp: Dp
                    val widthDp: Dp
                    val heightDp: Dp
                    val cornerRadiusDp: Dp

                    if (isEditMode) {
                        val animPosX by animateDpAsState(
                            targetValue = slotPosXDp,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "widgetPosX"
                        )
                        val animPosY by animateDpAsState(
                            targetValue = slotPosYDp,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "widgetPosY"
                        )
                        val animWidthDp by animateDpAsState(
                            targetValue = targetWidthDp,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "widgetWidth"
                        )
                        val animHeightDp by animateDpAsState(
                            targetValue = targetHeightDp,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "widgetHeight"
                        )
                        val animCornerRadius by animateDpAsState(
                            targetValue = targetCornerRadius,
                            animationSpec = spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy
                            ),
                            label = "widgetCornerRadius"
                        )
                        posXDp = animPosX
                        posYDp = animPosY
                        widthDp = animWidthDp
                        heightDp = animHeightDp
                        cornerRadiusDp = animCornerRadius
                    } else {
                        posXDp = slotPosXDp
                        posYDp = slotPosYDp
                        widthDp = targetWidthDp
                        heightDp = targetHeightDp
                        cornerRadiusDp = targetCornerRadius
                    }

                    val cardScale by animateFloatAsState(
                        targetValue = when {
                            isDragged -> 1.03f
                            isResizing -> 0.96f
                            isEditMode -> 0.94f
                            else -> 0.97f
                        },
                        animationSpec = spring(
                            stiffness = Spring.StiffnessMediumLow,
                            dampingRatio = Spring.DampingRatioNoBouncy
                        ),
                        label = "widgetScale"
                    )

                    val cardElevation by animateFloatAsState(
                        targetValue = when {
                            isDragged || isResizing -> 28f
                            isSelected -> 12f
                            else -> 0f
                        },
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "widgetElevation"
                    )

                    val isSettling = isEditMode && !isDragged && (
                        abs(posXDp.value - slotPosXDp.value) > 0.5f ||
                            abs(posYDp.value - slotPosYDp.value) > 0.5f
                        )

                    val currentOrigPlacement by rememberUpdatedState(pOrig)
                    val currentWidget by rememberUpdatedState(renderedWidget)
                    val canResize = remember(renderedWidget.type) {
                        renderedWidget.type.getAvailableVariants().size > 1
                    }

                    val currentCardLeftPx = if (isDragged) {
                        dragFingerCurrentX - dragTouchOffsetX
                    } else 0f
                    val currentCardTopPx = if (isDragged) {
                        dragFingerCurrentY + scrollState.value - headerOffsetPx - dragTouchOffsetY
                    } else 0f

                    val dragVisualTranslationX = if (isDragged) {
                        currentCardLeftPx - (cellStepPx * dragStartCol)
                    } else 0f
                    val dragVisualTranslationY = if (isDragged) {
                        currentCardTopPx - (cellStepPx * dragStartRow)
                    } else 0f

                    var itemCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

                    // Durante il trascinamento, l'offset del Box resta fisso alla cella di partenza
                    // così il sistema di coordinate del pointerInput non si muove sotto il dito
                    val boxOffsetX = when {
                        isDragged -> cellStepDp * dragStartCol
                        isExternalDragHost -> cellStepDp * pOrig.col
                        else -> posXDp
                    }
                    val boxOffsetY = when {
                        isDragged -> cellStepDp * dragStartRow
                        isExternalDragHost -> cellStepDp * pOrig.row
                        else -> posYDp
                    }

                    Box(
                        modifier = Modifier
                            .offset(x = boxOffsetX, y = boxOffsetY)
                            .size(width = widthDp, height = heightDp)
                            .zIndex(
                                when {
                                    isDragged || isResizing -> 60f
                                    isSelected -> 25f
                                    isSettling -> 10f
                                    else -> 2f
                                }
                            )
                            .onGloballyPositioned { itemCoordinates = it }
                            .pointerInput(widget.instanceId) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)

                                    if (!currentIsEditMode) {
                                        // Modalità normale: tocco apre il widget, pressione prolungata entra in Modifica,
                                        // seleziona il widget e consente il trascinamento immediato senza staccare il dito
                                        val longPress = awaitLongPressOrCancellation(down.id)
                                        if (longPress != null) {
                                            longPress.consume()
                                            currentOnEnterEditMode()
                                            currentOnSelectWidget(widget.instanceId)

                                            var isDragAfterLongPress = false
                                            var panAfterLongPress = Offset.Zero
                                            awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                                                change.consume()
                                                panAfterLongPress = overSlop
                                                isDragAfterLongPress = true
                                            }

                                            if (isDragAfterLongPress) {
                                                val startW = currentWidget
                                                val startP = currentOrigPlacement
                                                val extStart = currentOnStartWidgetDrag

                                                if (extStart != null) {
                                                    val savedCoords = itemCoordinates ?: return@awaitEachGesture
                                                    extStart(startW, down.position, savedCoords)
                                                    var completed = false
                                                    try {
                                                        completed = drag(down.id) { change ->
                                                            change.consume()
                                                            val curCoords = itemCoordinates ?: savedCoords
                                                            currentOnWidgetDrag?.invoke(change.position, curCoords)
                                                        }
                                                    } catch (_: Exception) {
                                                        completed = false
                                                    }
                                                    currentOnEndWidgetDrag?.invoke(completed)
                                                } else {
                                                    val startR = startP.row
                                                    val startC = startP.col
                                                    localDraggedWidgetId = startW.instanceId
                                                    dragStartRow = startR
                                                    dragStartCol = startC
                                                    targetHoverRow = startR
                                                    targetHoverCol = startC
                                                    dragTouchOffsetX = down.position.x
                                                    dragTouchOffsetY = down.position.y
                                                    dragFingerCurrentX = (cellStepPx * startC) + down.position.x + panAfterLongPress.x
                                                    dragFingerCurrentY = headerOffsetPx + (cellStepPx * startR) + down.position.y + panAfterLongPress.y - scrollState.value

                                                    var completed = false
                                                    try {
                                                        completed = drag(down.id) { change ->
                                                            change.consume()
                                                            dragFingerCurrentX = (cellStepPx * startC) + change.position.x
                                                            dragFingerCurrentY = headerOffsetPx + (cellStepPx * startR) + change.position.y - scrollState.value

                                                            val cardLeftPx = dragFingerCurrentX - dragTouchOffsetX
                                                            val cardTopPx = dragFingerCurrentY + scrollState.value - headerOffsetPx - dragTouchOffsetY
                                                            val rawCol = cardLeftPx / cellStepPx
                                                            val rawRow = cardTopPx / cellStepPx
                                                            val prevCol = targetHoverCol.coerceAtLeast(0)
                                                            val prevRow = targetHoverRow.coerceAtLeast(0)

                                                            val newCol = if (abs(rawCol - prevCol) > 0.42f) {
                                                                rawCol.roundToInt().coerceIn(0, (4 - startP.colSpan).coerceAtLeast(0))
                                                            } else {
                                                                prevCol.coerceIn(0, (4 - startP.colSpan).coerceAtLeast(0))
                                                            }
                                                            val maxAllowedRow = if (fixedRows > 0) {
                                                                (fixedRows - startP.rowSpan).coerceAtLeast(0)
                                                            } else {
                                                                maxOf(9, (currentBasePlacements.maxOfOrNull { it.row + it.rowSpan } ?: 0) + 1)
                                                            }
                                                            val newRow = if (abs(rawRow - prevRow) > 0.42f) {
                                                                rawRow.roundToInt().coerceIn(0, maxAllowedRow)
                                                            } else {
                                                                prevRow.coerceIn(0, maxAllowedRow)
                                                            }
                                                            if (newRow != targetHoverRow || newCol != targetHoverCol) {
                                                                targetHoverRow = newRow
                                                                targetHoverCol = newCol
                                                            }
                                                        }
                                                    } catch (_: Exception) {
                                                        completed = false
                                                    }

                                                    if (completed && localDraggedWidgetId == startW.instanceId) {
                                                        val res = currentActiveResolution
                                                        if (res.isValid) {
                                                            val updatedWidgets = res.placements
                                                                .sortedWith(compareBy<WidgetPlacement> { it.row }.thenBy { it.col })
                                                                .map { it.widget.copy(gridRow = it.row, gridCol = it.col) }
                                                            currentOnUpdateLayout(updatedWidgets, pageIndex, startW.instanceId)
                                                        } else {
                                                            Toast.makeText(
                                                                context,
                                                                "Spazio insufficiente in questa posizione",
                                                                Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    }
                                                    localDraggedWidgetId = null
                                                    targetHoverRow = -1
                                                    targetHoverCol = -1
                                                }
                                            }
                                        } else {
                                            val currentChanges = currentEvent.changes
                                            val upChange = currentChanges.firstOrNull { it.id == down.id }
                                            if (upChange != null && !upChange.pressed && !upChange.isConsumed) {
                                                val dist = (upChange.position - down.position).getDistance()
                                                if (dist <= viewConfiguration.touchSlop) {
                                                    upChange.consume()
                                                    currentOnWidgetClick(currentWidget)
                                                }
                                            }
                                        }
                                    } else {
                                        // MODALITÀ MODIFICA:
                                        // Se il tocco è già stato consumato da un figlio (es. maniglia iOS di ridimensionamento o tasto rimuovi), non intervenire
                                        if (down.isConsumed) return@awaitEachGesture

                                        // Fallback sicurezza: se il tocco è avvenuto nella zona del tasto Rimuovi in alto a sinistra
                                        val isSmall1x1 = currentOrigPlacement.rowSpan == 1 && currentOrigPlacement.colSpan == 1
                                        val effectiveRemoveZonePx = with(density) { if (isSmall1x1) 28.dp.toPx() else 34.dp.toPx() }
                                        val isOnRemoveButton = down.position.x <= effectiveRemoveZonePx &&
                                            down.position.y <= effectiveRemoveZonePx

                                        if (isOnRemoveButton) {
                                            down.consume()
                                            val up = waitForUpOrCancellation()
                                            if (up != null) {
                                                up.consume()
                                                currentOnRemoveWidget(widget.instanceId)
                                            }
                                            return@awaitEachGesture
                                        }

                                        // Tocco sul corpo del widget: SOLO SPOSTAMENTO (mai ridimensionamento)
                                        down.consume()
                                        var isDragStarted = false
                                        var pan = Offset.Zero
                                        awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
                                            change.consume()
                                            pan = overSlop
                                            isDragStarted = true
                                        }

                                        if (!isDragStarted) {
                                            return@awaitEachGesture
                                        }

                                        if (localDraggedWidgetId == null && resizingWidgetId == null) {
                                            val startW = currentWidget
                                            val startP = currentOrigPlacement
                                            val extStart = currentOnStartWidgetDrag

                                            if (extStart != null) {
                                                val savedCoords = itemCoordinates ?: return@awaitEachGesture
                                                extStart(startW, down.position, savedCoords)
                                                var completed = false
                                                try {
                                                    completed = drag(down.id) { change ->
                                                        change.consume()
                                                        val curCoords = itemCoordinates ?: savedCoords
                                                        currentOnWidgetDrag?.invoke(change.position, curCoords)
                                                    }
                                                } catch (_: Exception) {
                                                    completed = false
                                                }
                                                currentOnEndWidgetDrag?.invoke(completed)
                                            } else {
                                                val startR = startP.row
                                                val startC = startP.col

                                                localDraggedWidgetId = startW.instanceId
                                                dragStartRow = startR
                                                dragStartCol = startC
                                                targetHoverRow = startR
                                                targetHoverCol = startC

                                                dragTouchOffsetX = down.position.x
                                                dragTouchOffsetY = down.position.y
                                                dragFingerCurrentX = (cellStepPx * startC) + down.position.x + pan.x
                                                dragFingerCurrentY = headerOffsetPx + (cellStepPx * startR) + down.position.y + pan.y - scrollState.value

                                                var completed = false
                                                try {
                                                    completed = drag(down.id) { change ->
                                                        change.consume()
                                                        if (localDraggedWidgetId == startW.instanceId) {
                                                            dragFingerCurrentX = (cellStepPx * startC) + change.position.x
                                                            dragFingerCurrentY = headerOffsetPx + (cellStepPx * startR) + change.position.y - scrollState.value

                                                            val cardLeftPx = dragFingerCurrentX - dragTouchOffsetX
                                                            val cardTopPx = dragFingerCurrentY + scrollState.value - headerOffsetPx - dragTouchOffsetY

                                                            val rawCol = cardLeftPx / cellStepPx
                                                            val rawRow = cardTopPx / cellStepPx

                                                            val prevCol = targetHoverCol.coerceAtLeast(0)
                                                            val prevRow = targetHoverRow.coerceAtLeast(0)

                                                            val newCol = if (abs(rawCol - prevCol) > 0.42f) {
                                                                rawCol.roundToInt().coerceIn(0, (4 - startP.colSpan).coerceAtLeast(0))
                                                            } else {
                                                                prevCol.coerceIn(0, (4 - startP.colSpan).coerceAtLeast(0))
                                                            }

                                                            val maxAllowedRow = if (fixedRows > 0) {
                                                                (fixedRows - startP.rowSpan).coerceAtLeast(0)
                                                            } else {
                                                                maxOf(
                                                                    9,
                                                                    (currentBasePlacements.maxOfOrNull { it.row + it.rowSpan } ?: 0) + 1
                                                                )
                                                            }
                                                            val newRow = if (abs(rawRow - prevRow) > 0.42f) {
                                                                rawRow.roundToInt().coerceIn(0, maxAllowedRow)
                                                            } else {
                                                                prevRow.coerceIn(0, maxAllowedRow)
                                                            }

                                                            if (newRow != targetHoverRow || newCol != targetHoverCol) {
                                                                targetHoverRow = newRow
                                                                targetHoverCol = newCol
                                                            }
                                                        }
                                                    }
                                                } catch (_: Exception) {
                                                    completed = false
                                                }

                                                if (completed && localDraggedWidgetId == startW.instanceId) {
                                                    val res = currentActiveResolution
                                                    if (res.isValid) {
                                                        val updatedWidgets = res.placements
                                                            .sortedWith(compareBy<WidgetPlacement> { it.row }.thenBy { it.col })
                                                            .map { it.widget.copy(gridRow = it.row, gridCol = it.col) }
                                                        currentOnUpdateLayout(updatedWidgets, pageIndex, startW.instanceId)
                                                    } else {
                                                        Toast.makeText(
                                                            context,
                                                            "Spazio insufficiente in questa posizione",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }

                                                localDraggedWidgetId = null
                                                targetHoverRow = -1
                                                targetHoverCol = -1
                                                dragTouchOffsetX = 0f
                                                dragTouchOffsetY = 0f
                                                dragFingerCurrentX = 0f
                                                dragFingerCurrentY = 0f
                                            }
                                        }
                                    }
                                }
                            }
                            .graphicsLayer {
                                clip = false
                                alpha = if (isExternalDragHost) 0f else 1f
                                scaleX = cardScale
                                scaleY = cardScale
                                translationX = dragVisualTranslationX
                                translationY = dragVisualTranslationY
                                shadowElevation = if (isExternalDragHost) 0f else cardElevation
                            }
                    ) {
                        WidgetCardContainer(
                            viewModel = viewModel,
                            widget = renderedWidget,
                            useDistinctColors = useDistinctColors,
                            isEditMode = isEditMode,
                            isSelected = false,
                            isBeingDragged = isDragged,
                            isBeingResized = isResizing,
                            canResize = canResize,
                            cornerRadius = cornerRadiusDp,
                            onRemove = {
                                if (selectedWidgetId == widget.instanceId) {
                                    onSelectWidget(null)
                                }
                                onRemoveWidget(widget.instanceId)
                            },
                            onClick = { onWidgetClick(renderedWidget) },
                            onNavigateFunction = onNavigateFunction
                        )

                        // Badge dimensione in alto a destra durante il ridimensionamento
                        AnimatedVisibility(
                            visible = isEditMode && isResizing,
                            enter = scaleIn() + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = 4.dp, y = (-4).dp)
                                .zIndex(22f)
                        ) {
                            val activeType = resizePreviewType ?: renderedWidget.type
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (activeResolution.isValid) colors.accent else Color(0xFFE55353),
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    text = "${activeType.colSpan} \u00D7 ${activeType.rowSpan}",
                                    color = Color.White,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        // Maniglia singola in basso a destra (stile iOS)
                        AnimatedVisibility(
                            visible = isEditMode && canResize && !isDragged,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                            exit = scaleOut() + fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .offset(x = 1.dp, y = 1.dp)
                                .zIndex(21f)
                        ) {
                            var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                            val is1x1 = renderedWidget.type.colSpan == 1 && renderedWidget.type.rowSpan == 1
                            val touchTargetSize = if (is1x1) 32.dp else 38.dp

                            val handleBg = if (isResizing) {
                                colors.accent
                            } else {
                                if (colors.isDark) Color(0xEBFFFFFF) else Color(0xF2FFFFFF)
                            }
                            val handleGripColor = if (isResizing) Color.White else Color(0xFF8E8E93)

                            Box(
                                modifier = Modifier
                                    .size(touchTargetSize)
                                    .onGloballyPositioned { handleCoordinates = it }
                                    .pointerInput(widget.instanceId) {
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = true)
                                            down.consume()

                                            val startW = currentWidget
                                            val startType = startW.type
                                            val startR = currentOrigPlacement.row
                                            val startC = currentOrigPlacement.col
                                            val baseWidthPx = (unitCellSizePx * startType.colSpan) + (spacingPx * (startType.colSpan - 1))
                                            val baseHeightPx = (unitCellSizePx * startType.rowSpan) + (spacingPx * (startType.rowSpan - 1))

                                            val gridCoords = gridContainerCoordinates
                                            val curHandleCoords = handleCoordinates
                                            val startInGrid = if (gridCoords != null && curHandleCoords != null && gridCoords.isAttached && curHandleCoords.isAttached) {
                                                gridCoords.localPositionOf(curHandleCoords, down.position)
                                            } else {
                                                down.position
                                            }

                                            resizingWidgetId = startW.instanceId
                                            resizePreviewType = startType
                                            resizePreviewRow = startR
                                            resizePreviewCol = startC

                                            var maxDistance = 0f
                                            var completed = false

                                            try {
                                                completed = drag(down.id) { change ->
                                                    change.consume()
                                                    val latestGridCoords = gridContainerCoordinates
                                                    val latestHandleCoords = handleCoordinates
                                                    val currentInGrid = if (latestGridCoords != null && latestHandleCoords != null && latestGridCoords.isAttached && latestHandleCoords.isAttached) {
                                                        latestGridCoords.localPositionOf(latestHandleCoords, change.position)
                                                    } else {
                                                        change.position
                                                    }

                                                    val totalDelta = currentInGrid - startInGrid
                                                    val dist = kotlin.math.hypot(totalDelta.x, totalDelta.y)
                                                    if (dist > maxDistance) maxDistance = dist

                                                    val targetWidthPx = (baseWidthPx + totalDelta.x).coerceAtLeast(unitCellSizePx * 0.6f)
                                                    val targetHeightPx = (baseHeightPx + totalDelta.y).coerceAtLeast(unitCellSizePx * 0.6f)

                                                    val desiredCols = ((targetWidthPx + spacingPx) / cellStepPx).roundToInt().coerceIn(1, 4)
                                                    val maxAllowedRows = if (fixedRows > 0) fixedRows else 4
                                                    val desiredRows = ((targetHeightPx + spacingPx) / cellStepPx).roundToInt().coerceIn(1, maxAllowedRows)

                                                    val candidateVariant = startType.findBestVariantForSize(desiredCols, desiredRows)
                                                    val clampedCol = startC.coerceIn(0, (4 - candidateVariant.colSpan).coerceAtLeast(0))
                                                    val maxRowBound = if (fixedRows > 0) (fixedRows - candidateVariant.rowSpan).coerceAtLeast(0) else startR + 4
                                                    val clampedRow = startR.coerceIn(0, maxRowBound)

                                                    if (candidateVariant != resizePreviewType || clampedRow != resizePreviewRow || clampedCol != resizePreviewCol) {
                                                        resizePreviewType = candidateVariant
                                                        resizePreviewRow = clampedRow
                                                        resizePreviewCol = clampedCol
                                                    }
                                                }
                                            } catch (_: Exception) {
                                                completed = false
                                            }

                                            val isTap = maxDistance < tapSlopPx
                                            if (isTap) {
                                                val variants = startType.getAvailableVariants()
                                                if (variants.size > 1) {
                                                    val curIdx = variants.indexOf(startType).coerceAtLeast(0)
                                                    var foundValid: GridResolutionResult? = null
                                                    for (offset in 1 until variants.size) {
                                                        val candidate = variants[(curIdx + offset) % variants.size]
                                                        val clampedC = startC.coerceIn(0, (4 - candidate.colSpan).coerceAtLeast(0))
                                                        val clampedR = if (fixedRows > 0) {
                                                            startR.coerceIn(0, (fixedRows - candidate.rowSpan).coerceAtLeast(0))
                                                        } else {
                                                            startR.coerceAtLeast(0)
                                                        }
                                                        val testW = startW.copy(
                                                            type = candidate,
                                                            gridRow = clampedR,
                                                            gridCol = clampedC
                                                        )
                                                        val testRes = resolvePageGridOperation(
                                                            basePlacements = currentBasePlacements,
                                                            activeWidget = testW,
                                                            targetRow = clampedR,
                                                            targetCol = clampedC,
                                                            maxRowsPerPage = fixedRows
                                                        )
                                                        if (testRes.isValid) {
                                                            foundValid = testRes
                                                            break
                                                        }
                                                    }
                                                    if (foundValid != null) {
                                                        val updated = foundValid.placements
                                                            .sortedWith(compareBy<WidgetPlacement> { it.row }.thenBy { it.col })
                                                            .map { it.widget.copy(gridRow = it.row, gridCol = it.col) }
                                                        currentOnUpdateLayout(updated, pageIndex, startW.instanceId)
                                                    } else {
                                                        Toast.makeText(
                                                            context,
                                                            "Spazio insufficiente nella pagina per ingrandire il widget",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                }
                                            } else if (completed) {
                                                val res = currentActiveResolution
                                                if (res.isValid) {
                                                    val updated = res.placements
                                                        .sortedWith(compareBy<WidgetPlacement> { it.row }.thenBy { it.col })
                                                        .map { it.widget.copy(gridRow = it.row, gridCol = it.col) }
                                                    currentOnUpdateLayout(updated, pageIndex, startW.instanceId)
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Spazio insufficiente nella pagina per ridimensionare",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            }

                                            resizingWidgetId = null
                                            resizePreviewType = null
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer { rotationZ = -45f }
                                        .shadow(elevation = 4.dp, shape = CircleShape)
                                        .size(width = if (isResizing) 28.dp else 24.dp, height = 8.dp)
                                        .clip(CircleShape)
                                        .background(handleBg)
                                        .border(0.5.dp, Color.Black.copy(alpha = 0.15f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 11.dp, height = 2.5.dp)
                                            .clip(CircleShape)
                                            .background(handleGripColor.copy(alpha = 0.65f))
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

// =========================================================================
// SFONDO GRIGLIA CELLE E SILHOUETTE DI COLLISIONE (STILE LAUNCHER TELEFONO)
// =========================================================================

@Composable
private fun HomeGridCellsBackdrop(
    rows: Int,
    cols: Int,
    unitCellSize: Dp,
    spacing: Dp,
    sharedCornerRadius: Dp,
    targetPlacement: WidgetPlacement?,
    isTargetValid: Boolean,
    editModeScale: Float,
    activePlacements: List<WidgetPlacement> = emptyList(),
    draggedWidgetId: String? = null,
    showBottomPageDivider: Boolean = false
) {
    val colors = LocalOneUIColors.current
    val cellStepDp = unitCellSize + spacing

    val dotColor = if (colors.isDark) {
        Color.White.copy(alpha = 0.15f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }
    val pageDividerColor = colors.accent.copy(alpha = if (colors.isDark) 0.45f else 0.36f)

    Box(modifier = Modifier.fillMaxSize().zIndex(0.2f)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stepPx = cellStepDp.toPx()
            val spacingPx = spacing.toPx()
            val dotRadius = 1.9.dp.toPx()

            // Disegna solo i puntini d'intersezione INTERNI (esclude i bordi c=0, c=cols, r=0, r=rows)
            // e salta i puntini coperti internamente da widget esistenti
            for (c in 1 until cols) {
                val x = c * stepPx - spacingPx / 2f
                for (r in 1 until rows) {
                    val isCovered = activePlacements.any { p ->
                        if (p.widget.instanceId == draggedWidgetId) return@any false
                        c > p.col && c < (p.col + p.colSpan) && r > p.row && r < (p.row + p.rowSpan)
                    }
                    if (!isCovered) {
                        val y = r * stepPx - spacingPx / 2f
                        drawCircle(
                            color = dotColor,
                            radius = dotRadius,
                            center = Offset(x, y)
                        )
                    }
                }
            }

            if (showBottomPageDivider) {
                val dividerY = size.height + spacingPx / 2f
                val dividerStrokePx = 1.5.dp.toPx()
                drawLine(
                    brush = Brush.horizontalGradient(
                        0f to pageDividerColor.copy(alpha = pageDividerColor.alpha * 0.4f),
                        0.08f to pageDividerColor,
                        0.92f to pageDividerColor,
                        1f to pageDividerColor.copy(alpha = pageDividerColor.alpha * 0.4f)
                    ),
                    start = Offset(0f, dividerY),
                    end = Offset(size.width, dividerY),
                    strokeWidth = dividerStrokePx,
                    cap = StrokeCap.Round
                )
            }
        }

        // Silhouette cella/area bersaglio durante spostamento o ridimensionamento
        if (targetPlacement != null) {
            val dropTargetX by animateDpAsState(
                targetValue = cellStepDp * targetPlacement.col,
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "dropZoneX"
            )
            val dropTargetY by animateDpAsState(
                targetValue = cellStepDp * targetPlacement.row,
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "dropZoneY"
            )
            val dropWidthDp by animateDpAsState(
                targetValue = (unitCellSize * targetPlacement.colSpan) + (spacing * (targetPlacement.colSpan - 1)),
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "dropZoneW"
            )
            val dropHeightDp by animateDpAsState(
                targetValue = (unitCellSize * targetPlacement.rowSpan) + (spacing * (targetPlacement.rowSpan - 1)),
                animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioNoBouncy),
                label = "dropZoneH"
            )

            val previewTint = if (isTargetValid) colors.accent else Color(0xFFE55353)
            val is1x1 = targetPlacement.colSpan == 1 && targetPlacement.rowSpan == 1
            val previewShape = RoundedCornerShape(if (is1x1) unitCellSize / 2 else sharedCornerRadius)

            Box(
                modifier = Modifier
                    .offset(x = dropTargetX, y = dropTargetY)
                    .size(width = dropWidthDp, height = dropHeightDp)
                    .scale(editModeScale)
                    .clip(previewShape)
                    .background(previewTint.copy(alpha = if (colors.isDark) 0.22f else 0.16f))
                    .border(
                        width = 2.2.dp,
                        color = previewTint.copy(alpha = 0.9f),
                        shape = previewShape
                    )
            )
        }
    }
}

// =========================================================================
// CONTENITORE SINGOLO WIDGET E CATALOGO WIDGET
// =========================================================================

@Composable
fun WidgetCardContainer(
    viewModel: ClosetViewModel,
    widget: PlacedWidget,
    useDistinctColors: Boolean = viewModel.useDistinctFunctionColors,
    isEditMode: Boolean,
    isSelected: Boolean = false,
    isBeingDragged: Boolean = false,
    isBeingResized: Boolean = false,
    canResize: Boolean = false,
    cornerRadius: Dp = 28.dp,
    onRemove: () -> Unit,
    onClick: () -> Unit,
    onNavigateFunction: (FunctionSubScreen) -> Unit = {}
) {
    val colors = LocalOneUIColors.current
    val is1x1 = widget.type.rowSpan == 1 && widget.type.colSpan == 1
    val widgetShape: Shape = RoundedCornerShape(cornerRadius)
    val isActiveInteraction = isBeingDragged || isBeingResized

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = widgetShape,
            color = colors.cardBackground,
            tonalElevation = if (isActiveInteraction) 8.dp else 2.dp,
            shadowElevation = if (isActiveInteraction) 16.dp else if (colors.isDark) 0.dp else 4.dp,
            border = BorderStroke(
                width = when {
                    isActiveInteraction -> 2.dp
                    isSelected -> 1.8.dp
                    isEditMode -> 1.2.dp
                    else -> 0.5.dp
                },
                color = when {
                    isActiveInteraction || isSelected -> colors.accent
                    isEditMode -> colors.accent.copy(alpha = 0.55f)
                    else -> colors.cardBorder
                }
            ),
            modifier = Modifier
                .fillMaxSize()
                .clip(widgetShape)
        ) {
            AnimatedContent(
                targetState = Pair(widget.type, useDistinctColors),
                transitionSpec = {
                    fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                },
                label = "widgetContentResizeAnim"
            ) { (currentType, distinctColors) ->
                when (currentType) {
                    WidgetType.CALENDAR_TODAY_1X1 -> CalendarTodayWidget1x1(viewModel)
                    WidgetType.CALENDAR_TODAY_2X1 -> CalendarTodayWidget2x1(viewModel)
                    WidgetType.CALENDAR_TODAY_2X2 -> CalendarTodayWidget2x2(viewModel)
                    WidgetType.CALENDAR_MONTH_2X2 -> CalendarMonthWidget2x2(viewModel)
                    WidgetType.CALENDAR_AGENDA_4X2 -> CalendarAgendaWidget4x2(viewModel)
                    WidgetType.CALENDAR_ADD_EVENT_1X1 -> CalendarAddEventWidget1x1()
                    WidgetType.CALENDAR_ADD_EVENT_1X2 -> CalendarAddEventWidget1x2()

                    WidgetType.WARDROBE_COUNT_1X1 -> WardrobeCountWidget1x1(viewModel, widget.targetCloset)
                    WidgetType.WARDROBE_COUNT_1X2 -> WardrobeCountWidget1x2(viewModel, widget.targetCloset)
                    WidgetType.WARDROBE_COUNT_2X2 -> WardrobeCountWidget2x2(viewModel, widget.targetCloset)
                    WidgetType.WARDROBE_COUNT_2X4 -> WardrobeCountWidget2x4(viewModel, widget.targetCloset)

                    WidgetType.WARDROBE_LIST_1X4 -> WardrobeListWidget1x4(viewModel, widget.targetCloset)
                    WidgetType.WARDROBE_LIST_2X2 -> WardrobeListWidget2x2(viewModel, widget.targetCloset)
                    WidgetType.WARDROBE_LIST_2X4 -> WardrobeListWidget2x4(viewModel, widget.targetCloset)

                    WidgetType.WARDROBE_SEARCH_1X1 -> WardrobeSearchWidget1x1()
                    WidgetType.WARDROBE_SEARCH_1X2 -> WardrobeSearchWidget1x2()
                    WidgetType.WARDROBE_ADD_ITEM_1X1 -> WardrobeAddItemWidget1x1()
                    WidgetType.WARDROBE_ADD_ITEM_1X2 -> WardrobeAddItemWidget1x2()
                    WidgetType.WARDROBE_ADD_ITEM_2X2 -> WardrobeAddItemWidget2x2(viewModel)

                    WidgetType.FUNCTION_CALENDAR_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.CalendarMonth,
                        tint = if (distinctColors) Color(0xFF388AF6) else colors.accent,
                        label = "Calendario"
                    )
                    WidgetType.FUNCTION_TOOLS_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.Construction,
                        tint = if (distinctColors) Color(0xFFEAB308) else colors.accent,
                        label = "Strumenti"
                    )
                    WidgetType.FUNCTION_QUICK_ACTIONS_1X4 -> FunctionQuickActionsWidget1x4(
                        useDistinctColors = distinctColors,
                        isEditMode = isEditMode,
                        onSelectFunction = onNavigateFunction
                    )
                    WidgetType.FUNCTION_QUICK_ACTIONS_2X2 -> FunctionQuickActionsWidget2x2(
                        useDistinctColors = distinctColors,
                        isEditMode = isEditMode,
                        onSelectFunction = onNavigateFunction
                    )
                    WidgetType.FUNCTION_PHOTO_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.CameraAlt,
                        tint = if (distinctColors) Color(0xFF53B5A2) else colors.accent,
                        label = "Foto"
                    )
                    WidgetType.FUNCTION_PHOTO_2X2 -> FunctionPhotoWidget2x2(viewModel, widget.targetCloset, useDistinctColors = distinctColors)
                    WidgetType.FUNCTION_PHOTO_2X4 -> FunctionPhotoWidget2x4(viewModel, widget.targetCloset, useDistinctColors = distinctColors)

                    WidgetType.FUNCTION_MOVE_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.SyncAlt,
                        tint = if (distinctColors) Color(0xFF10B981) else colors.accent,
                        label = "Sposta"
                    )
                    WidgetType.FUNCTION_MOVE_1X2 -> FunctionMoveWidget1x2(viewModel, useDistinctColors = distinctColors)
                    WidgetType.FUNCTION_MOVE_2X2 -> FunctionMoveWidget2x2(viewModel, useDistinctColors = distinctColors)

                    WidgetType.FUNCTION_LAUNDRY_1X1 -> FunctionLaundryWidget1x1(viewModel, useDistinctColors = useDistinctColors)
                    WidgetType.FUNCTION_LAUNDRY_1X2 -> FunctionLaundryWidget1x2(viewModel, useDistinctColors = useDistinctColors)
                    WidgetType.FUNCTION_LAUNDRY_2X2 -> FunctionLaundryWidget2x2(viewModel, useDistinctColors = useDistinctColors)
                    WidgetType.FUNCTION_LAUNDRY_2X4 -> FunctionLaundryWidget2x4(viewModel, useDistinctColors = useDistinctColors)

                    WidgetType.FUNCTION_TRIP_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.Work,
                        tint = if (distinctColors) Color(0xFF8B5CF6) else colors.accent,
                        label = "Viaggio"
                    )
                    WidgetType.FUNCTION_TRIP_1X2 -> FunctionTripWidget1x2(viewModel, useDistinctColors = distinctColors)
                    WidgetType.FUNCTION_TRIP_2X2 -> FunctionTripWidget2x2(viewModel, useDistinctColors = distinctColors)
                    WidgetType.FUNCTION_TRIP_2X4 -> FunctionTripWidget2x4(viewModel, useDistinctColors = distinctColors)

                    WidgetType.FUNCTION_TRANSFERS_1X1 -> FunctionShortcutWidget1x1(
                        icon = Icons.Outlined.History,
                        tint = if (distinctColors) Color(0xFFF97316) else colors.accent,
                        label = "Registro"
                    )
                    WidgetType.FUNCTION_TRANSFERS_1X2 -> FunctionTransfersWidget1x2(viewModel, useDistinctColors = distinctColors)
                    WidgetType.FUNCTION_TRANSFERS_2X2 -> FunctionTransfersWidget2x2(viewModel, useDistinctColors = distinctColors)

                    WidgetType.UTILITY_TORCH_1X1 -> UtilityTorchWidget1x1(isEditMode = isEditMode)
                    WidgetType.UTILITY_TORCH_1X2 -> UtilityTorchWidget1x2(isEditMode = isEditMode)
                    WidgetType.UTILITY_TORCH_2X2 -> UtilityTorchWidget2x2(isEditMode = isEditMode)

                    WidgetType.UTILITY_COMPASS_1X1 -> UtilityCompassWidget1x1()
                    WidgetType.UTILITY_COMPASS_1X2 -> UtilityCompassWidget1x2()
                    WidgetType.UTILITY_COMPASS_2X2 -> UtilityCompassWidget2x2()
                    WidgetType.UTILITY_COMPASS_2X4 -> UtilityCompassWidget2x4()

                    WidgetType.UTILITY_LEVEL_1X1 -> UtilityLevelWidget1x1()
                    WidgetType.UTILITY_LEVEL_1X2 -> UtilityLevelWidget1x2()
                    WidgetType.UTILITY_LEVEL_2X2 -> UtilityLevelWidget2x2()
                    WidgetType.UTILITY_LEVEL_2X4 -> UtilityLevelWidget2x4()

                    WidgetType.CLOCK_DIGITAL_1X2 -> ClockDigitalWidget1x2()
                    WidgetType.CLOCK_DIGITAL_2X2 -> ClockDigitalWidget2x2()
                    WidgetType.CLOCK_DIGITAL_2X4 -> ClockDigitalWidget2x4()
                    WidgetType.CLOCK_ANALOG_1X1 -> ClockAnalogWidget1x1()
                    WidgetType.CLOCK_ANALOG_2X2 -> ClockAnalogWidget2x2()
                    WidgetType.CLOCK_ANALOG_2X4 -> ClockAnalogWidget2x4(viewModel)
                }
            }
        }

        // Pulsante Rimuovi (-) in alto a sinistra in modalità modifica
        AnimatedVisibility(
            visible = isEditMode && !isBeingDragged,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = if (is1x1) 0.dp else (-4).dp, y = if (is1x1) 0.dp else (-4).dp)
                .zIndex(20f)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Color(0xFFE55353))
                    .border(1.5.dp, colors.cardBackground, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Rimuovi widget",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun FusedMoveOrLaundryBar(
    controller: MoveDockedController,
    accentColor: Color,
    isLaundry: Boolean,
    exactMainIslandWidthDp: Dp,
    themeColors: OneUIColors
) {
    val hasSelection = controller.selectedCount > 0
    val isUltraCompact = exactMainIslandWidthDp < (if (isLaundry) 210.dp else 180.dp)
    val showCompactActionIconOnly = isUltraCompact ||
            (exactMainIslandWidthDp < (if (isLaundry) 245.dp else 200.dp) && hasSelection) ||
            (isLaundry && exactMainIslandWidthDp < 235.dp)
    val iconBtnSize = when {
        isUltraCompact && hasSelection -> 26.dp
        isUltraCompact -> 29.dp
        hasSelection && exactMainIslandWidthDp < (if (isLaundry) 250.dp else 220.dp) -> 30.dp
        else -> 34.dp
    }
    val itemSpacing = if (isUltraCompact) 3.dp else if (isLaundry && hasSelection) 4.dp else 6.dp

    Row(
        modifier = Modifier
            .width(exactMainIslandWidthDp)
            .padding(
                horizontal = if (isUltraCompact) 4.dp else 10.dp,
                vertical = 6.dp
            ),
        horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = hasSelection,
            enter = fadeIn(tween(180)) + expandHorizontally(tween(200)),
            exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .size(iconBtnSize)
                    .clip(CircleShape)
                    .background(Color(0xFFE55353).copy(alpha = 0.16f))
                    .clickable { controller.clearSelectionTrigger++ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Annulla",
                    tint = Color(0xFFE55353),
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(iconBtnSize)
                .clip(CircleShape)
                .background(if (controller.isSearchActive) accentColor else themeColors.surfaceSecondary)
                .clickable { controller.isSearchActive = !controller.isSearchActive },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Cerca",
                tint = if (controller.isSearchActive) Color.White else themeColors.textPrimary,
                modifier = Modifier.size(if (isUltraCompact) 14.dp else 17.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(iconBtnSize)
                .clip(CircleShape)
                .background(themeColors.surfaceSecondary)
                .clickable { controller.openCustomizeTrigger++ },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Opzioni",
                tint = themeColors.textPrimary,
                modifier = Modifier.size(if (isUltraCompact) 14.dp else 17.dp)
            )
        }

        if (isLaundry) {
            Box(
                modifier = Modifier
                    .size(iconBtnSize)
                    .clip(CircleShape)
                    .background(themeColors.surfaceSecondary)
                    .clickable { controller.openHistoryTrigger++ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = "Cronologia Spostamenti",
                    tint = accentColor,
                    modifier = Modifier.size(if (isUltraCompact) 15.dp else 18.dp)
                )
            }
        }

        Surface(
            onClick = {
                if (controller.canMove) {
                    controller.executeMoveTrigger++
                }
            },
            enabled = controller.canMove,
            shape = CircleShape,
            color = if (controller.canMove) accentColor else accentColor.copy(alpha = 0.35f),
            modifier = Modifier
                .height(iconBtnSize)
                .then(
                    if (showCompactActionIconOnly) {
                        Modifier.width(if (isUltraCompact) 30.dp else 40.dp)
                    } else {
                        Modifier.wrapContentWidth()
                    }
                )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(
                    horizontal = if (showCompactActionIconOnly) 0.dp else 12.dp
                )
            ) {
                if (showCompactActionIconOnly) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Sposta",
                        tint = if (controller.canMove) Color.White else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Text(
                        text = "Sposta",
                        color = if (controller.canMove) Color.White else Color.White.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun FusedTripBar(
    controller: TripDockedController,
    accentColor: Color,
    exactMainIslandWidthDp: Dp,
    themeColors: OneUIColors
) {
    if (controller.hasActiveTrip) {
        val isUltraCompact = exactMainIslandWidthDp < 190.dp
        val isCompact = exactMainIslandWidthDp < 260.dp

        Row(
            modifier = Modifier
                .width(exactMainIslandWidthDp)
                .padding(
                    horizontal = if (isUltraCompact) 6.dp else 10.dp,
                    vertical = 6.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(if (isUltraCompact) 6.dp else 8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isUltraCompact) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE55353).copy(alpha = 0.16f))
                        .clickable { controller.cancelActiveTripTrigger++ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Annulla Viaggio",
                        tint = Color(0xFFE55353),
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Surface(
                    onClick = { controller.cancelActiveTripTrigger++ },
                    shape = CircleShape,
                    color = Color(0xFFE55353).copy(alpha = 0.12f),
                    modifier = Modifier.height(34.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = if (isCompact) 10.dp else 12.dp)
                    ) {
                        Text(
                            text = if (isCompact) "Annulla" else "Annulla Viaggio",
                            color = Color(0xFFE55353),
                            fontSize = if (isCompact) 12.sp else 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Surface(
                onClick = { controller.finishActiveTripTrigger++ },
                shape = CircleShape,
                color = accentColor,
                modifier = Modifier.height(if (isUltraCompact) 32.dp else 34.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 14.dp)
                ) {
                    Text(
                        text = if (isCompact) "Termina" else "Termina Viaggio",
                        color = Color.White,
                        fontSize = if (isCompact) 12.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    } else {
        val hasSelection = controller.selectedCount > 0
        val canStart = hasSelection
        val isUltraCompact = exactMainIslandWidthDp < 180.dp
        val showCompactActionIconOnly = isUltraCompact ||
                (exactMainIslandWidthDp < 205.dp && hasSelection)
        val iconBtnSize = when {
            isUltraCompact && hasSelection -> 28.dp
            isUltraCompact -> 30.dp
            hasSelection && exactMainIslandWidthDp < 220.dp -> 32.dp
            else -> 34.dp
        }
        val itemSpacing = if (isUltraCompact) 4.dp else 6.dp

        Row(
            modifier = Modifier
                .width(exactMainIslandWidthDp)
                .padding(
                    horizontal = if (isUltraCompact) 4.dp else 10.dp,
                    vertical = 6.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.animation.AnimatedVisibility(
                visible = hasSelection,
                enter = fadeIn(tween(180)) + expandHorizontally(tween(200)),
                exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
            ) {
                Box(
                    modifier = Modifier
                        .size(iconBtnSize)
                        .clip(CircleShape)
                        .background(Color(0xFFE55353).copy(alpha = 0.16f))
                        .clickable { controller.clearSelectionTrigger++ },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Annulla",
                        tint = Color(0xFFE55353),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(iconBtnSize)
                    .clip(CircleShape)
                    .background(if (controller.isSearchActive) accentColor else themeColors.surfaceSecondary)
                    .clickable { controller.isSearchActive = !controller.isSearchActive },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Cerca",
                    tint = if (controller.isSearchActive) Color.White else themeColors.textPrimary,
                    modifier = Modifier.size(if (isUltraCompact) 15.dp else 17.dp)
                )
            }

            Box(
                modifier = Modifier
                    .size(iconBtnSize)
                    .clip(CircleShape)
                    .background(themeColors.surfaceSecondary)
                    .clickable { controller.openCustomizeTrigger++ },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Personalizza Viaggio",
                    tint = themeColors.textPrimary,
                    modifier = Modifier.size(if (isUltraCompact) 15.dp else 17.dp)
                )
            }

            Surface(
                onClick = {
                    if (canStart) {
                        controller.startTripTrigger++
                    }
                },
                enabled = canStart,
                shape = CircleShape,
                color = if (canStart) accentColor else accentColor.copy(alpha = 0.35f),
                modifier = Modifier
                    .height(iconBtnSize)
                    .then(
                        if (showCompactActionIconOnly) {
                            Modifier.width(if (isUltraCompact) 32.dp else 44.dp)
                        } else {
                            Modifier.wrapContentWidth()
                        }
                    )
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(
                        horizontal = if (showCompactActionIconOnly) 0.dp else 12.dp
                    )
                ) {
                    if (showCompactActionIconOnly) {
                        Icon(
                            imageVector = Icons.Outlined.Work,
                            contentDescription = "Parti",
                            tint = if (canStart) Color.White else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Work,
                                contentDescription = null,
                                tint = if (canStart) Color.White else Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Parti",
                                color = if (canStart) Color.White else Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}



