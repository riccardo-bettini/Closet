package com.example.closet.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import com.example.closet.ui.backup.BackupSummary
import com.example.closet.ui.backup.ClosetBackupManager
import com.example.closet.ui.viewmodel.ClosetSwipeDirection
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// =========================================================================
// TEMI DELL'APP (INCLUSO TEMA AMOLED)
// =========================================================================

enum class AppTheme(val label: String, val subtitle: String) {
    SYSTEM("Sistema", "Automatico"),
    LIGHT("Chiaro", "Luminoso"),
    DARK("Scuro", "One UI Dark"),
    AMOLED("AMOLED", "Nero puro")
}

// =========================================================================
// MODELLO DATI PER LE SCHEDE DELL'ISOLA PRINCIPALE (RIGA SINGOLA)
// =========================================================================

const val MAX_ISLAND_TABS = 4

enum class IslandTabType(
    val id: String,
    val label: String,
    val isMandatory: Boolean = false,
    val functionKey: String? = null
) {
    HOME("HOME", "Home", isMandatory = true, functionKey = null),
    WARDROBE("WARDROBE", "Armadio", isMandatory = false, functionKey = "WARDROBE"),
    FUNCTIONS("FUNCTIONS", "Funzioni", isMandatory = true, functionKey = null),
    CALENDAR("CALENDAR", "Calendario", isMandatory = false, functionKey = "CALENDAR"),
    CLOSET_PHOTOS("CLOSET_PHOTOS", "Foto armadio", isMandatory = false, functionKey = "CLOSET_PHOTOS"),
    MOVE("MOVE", "Spostamento", isMandatory = false, functionKey = "MOVE"),
    LAUNDRY("LAUNDRY", "Panni", isMandatory = false, functionKey = "LAUNDRY"),
    TRIP("TRIP", "Viaggio", isMandatory = false, functionKey = "TRIP"),
    TRANSFERS_ACTIVITY("TRANSFERS_ACTIVITY", "Trasferimenti", isMandatory = false, functionKey = "TRANSFERS_ACTIVITY"),
    TOOLS("TOOLS", "Strumenti", isMandatory = false, functionKey = "TOOLS")
}

/**
 * Garantisce che HOME e FUNCTIONS siano sempre presenti nell'isola,
 * senza duplicati e rispettando il limite massimo di schede per singola riga.
 */
fun normalizeIslandTabs(tabs: List<IslandTabType>): List<IslandTabType> {
    val distinct = tabs.distinct().toMutableList()
    if (!distinct.contains(IslandTabType.HOME)) {
        distinct.add(0, IslandTabType.HOME)
    }
    if (!distinct.contains(IslandTabType.FUNCTIONS)) {
        distinct.add(IslandTabType.FUNCTIONS)
    }
    if (distinct.size > MAX_ISLAND_TABS) {
        val result = mutableListOf<IslandTabType>()
        for (t in distinct) {
            if (result.size < MAX_ISLAND_TABS) {
                result.add(t)
            }
        }
        if (!result.contains(IslandTabType.HOME)) {
            result[0] = IslandTabType.HOME
        }
        if (!result.contains(IslandTabType.FUNCTIONS)) {
            val replaceIdx = result.indexOfLast { !it.isMandatory }.takeIf { it != -1 } ?: (result.size - 1)
            result[replaceIdx] = IslandTabType.FUNCTIONS
        }
        return result.distinct()
    }
    return distinct
}

// =========================================================================
// MODELLI DATI PER LE FUNZIONI PREFERITE (TASTO STELLA ★)
// =========================================================================

enum class FavoriteActionType(
    val id: String,
    val label: String
) {
    ADD_CLOTHING("ADD_CLOTHING", "Aggiungi capo"),
    SEARCH_WARDROBE("SEARCH_WARDROBE", "Cerca capo"),
    WARDROBE("WARDROBE", "Armadio"),
    TORCH("TORCH", "Torcia"),
    CALENDAR("CALENDAR", "Calendario"),
    ADD_CALENDAR_EVENT("ADD_CALENDAR_EVENT", "Nuovo evento"),
    REMINDERS("REMINDERS", "Promemoria"),
    ADD_REMINDER("ADD_REMINDER", "Nuovo promemoria"),
    MOVE("MOVE", "Spostamento"),
    LAUNDRY("LAUNDRY", "Panni"),
    TRIP("TRIP", "Viaggio"),
    TRANSFERS("TRANSFERS", "Trasferimenti"),
    CLOSET_PHOTOS("CLOSET_PHOTOS", "Foto armadio"),
    TOOLS("TOOLS", "Strumenti"),
    SETTINGS("SETTINGS", "Impostazioni")
}

@Immutable
data class PlacedFavoriteShortcut(
    val id: String = java.util.UUID.randomUUID().toString(),
    val action: FavoriteActionType,
    val row: Int,
    val col: Int
)

private fun colorToHexString(color: Color): String {
    val argb = color.toArgb()
    return String.format("#%06X", 0xFFFFFF and argb)
}

private fun extractHueFromColor(color: Color): Float {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    return hsv[0]
}

// =========================================================================
// SCHERMATA IMPOSTAZIONI (ONE UI 9.0)
// =========================================================================

enum class SettingsCategory(val title: String) {
    NAVIGATION("Navigazione & Schede"),
    THEME("Tema"),
    NOTIFICATIONS("Notifiche"),
    RESET("Backup e Ripristino")
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    icon: ImageVector,
    iconTint: Color,
    iconBgColor: Color,
    isSelected: Boolean = false,
    onClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isSelected) colors.accentContainer else colors.cardBackground,
        border = BorderStroke(
            width = if (isSelected) 1.2.dp else 0.5.dp,
            color = if (isSelected) colors.accent.copy(alpha = 0.7f) else colors.cardBorder
        ),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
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
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(23.dp)
                    )
                }

                Text(
                    text = title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun SettingsScreen(
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit,
    currentAccentColor: Color,
    isCustomAccent: Boolean,
    onAccentColorChange: (Color) -> Unit,
    onResetAccentColor: () -> Unit,
    useDistinctFunctionColors: Boolean,
    onToggleDistinctFunctionColors: (Boolean) -> Unit,
    notificationsSoundEnabled: Boolean = true,
    onToggleNotificationsSound: (Boolean) -> Unit = {},
    notificationsVibrationEnabled: Boolean = true,
    onToggleNotificationsVibration: (Boolean) -> Unit = {},
    autoCheckUpdatesOnStartup: Boolean = true,
    onToggleAutoCheckUpdates: (Boolean) -> Unit = {},
    islandTabs: List<IslandTabType> = listOf(IslandTabType.HOME, IslandTabType.WARDROBE, IslandTabType.FUNCTIONS),
    onSaveIslandTabs: (List<IslandTabType>) -> Unit = {},
    favoriteShortcuts: List<PlacedFavoriteShortcut> = emptyList(),
    onSaveFavoriteShortcuts: (List<PlacedFavoriteShortcut>) -> Unit = {},
    closetSwipeChangeEnabled: Boolean = true,
    onToggleClosetSwipeChange: (Boolean) -> Unit = {},
    closetSwipeDirection: ClosetSwipeDirection = ClosetSwipeDirection.VERTICAL,
    onSelectClosetSwipeDirection: (ClosetSwipeDirection) -> Unit = {},
    wheelHapticsEnabled: Boolean = true,
    onToggleWheelHaptics: (Boolean) -> Unit = {},
    wheelHapticIntensity: Float = 0.5f,
    onWheelHapticIntensityChange: (Float) -> Unit = {},
    landscapeViewEnabled: Boolean = true,
    onToggleLandscapeView: (Boolean) -> Unit = {},
    tabletViewEnabled: Boolean = true,
    onToggleTabletView: (Boolean) -> Unit = {},
    onExportBackup: suspend (Uri) -> Result<BackupSummary> = { Result.failure(IllegalStateException("Non configurato")) },
    onInspectBackup: suspend (Uri) -> Result<BackupSummary> = { Result.failure(IllegalStateException("Non configurato")) },
    onRestoreBackup: suspend (Uri) -> Result<BackupSummary> = { Result.failure(IllegalStateException("Non configurato")) },
    onOpenReleaseNotes: () -> Unit = {},
    onClearAllData: () -> Unit,
    onResetSettings: () -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var currentCategory by remember { mutableStateOf<SettingsCategory?>(null) }
    var isBackupBusy by remember { mutableStateOf(false) }
    var backupBusyMessage by remember { mutableStateOf("") }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreSummary by remember { mutableStateOf<BackupSummary?>(null) }
    var backupResultDialogTitle by remember { mutableStateOf<String?>(null) }
    var backupResultDialogMessage by remember { mutableStateOf<String?>(null) }
    var backupResultDialogIsError by remember { mutableStateOf(false) }

    BackHandler(enabled = !adaptive.isWideLayout && currentCategory != null && !isBackupBusy) {
        currentCategory = null
    }

    var showIslandTabsEditorDialog by remember { mutableStateOf(false) }
    var showFavoriteEditorDialog by remember { mutableStateOf(false) }
    var showResetSettingsDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isBackupBusy = true
                backupBusyMessage = "Esportazione del backup in corso..."
                val result = onExportBackup(uri)
                isBackupBusy = false
                result.onSuccess { summary ->
                    backupResultDialogIsError = false
                    backupResultDialogTitle = "Backup esportato"
                    backupResultDialogMessage = buildString {
                        append("Salvataggio completato con successo!\n\n")
                        append("• Capi: ${summary.itemCount}\n")
                        append("• Armadi: ${summary.closetCount}\n")
                        append("• Cartelle: ${summary.folderCount}\n")
                        append("• Eventi calendario: ${summary.eventCount}\n")
                        append("• Promemoria: ${summary.reminderCount}\n")
                        append("• Foto incluse: ${summary.photoCount}")
                    }
                }.onFailure { err ->
                    backupResultDialogIsError = true
                    backupResultDialogTitle = "Errore esportazione"
                    backupResultDialogMessage = err.localizedMessage ?: "Impossibile creare il file di backup."
                }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                isBackupBusy = true
                backupBusyMessage = "Analisi del file di backup..."
                val inspectResult = onInspectBackup(uri)
                isBackupBusy = false
                inspectResult.onSuccess { summary ->
                    pendingRestoreUri = uri
                    pendingRestoreSummary = summary
                }.onFailure { err ->
                    backupResultDialogIsError = true
                    backupResultDialogTitle = "Backup non valido"
                    backupResultDialogMessage = err.localizedMessage ?: "Il file selezionato non è un backup valido di Closet."
                }
            }
        }
    }

    var sliderHue by remember(currentAccentColor) {
        mutableFloatStateOf(extractHueFromColor(currentAccentColor))
    }

    val hexCode = remember(currentAccentColor) {
        colorToHexString(currentAccentColor)
    }

    val appVersionName = remember(context) {
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            "1.0.0"
        }
    }

    val topFadeColor = when {
        currentTheme == AppTheme.AMOLED -> Color(0xFF000000)
        colors.isDark -> Color(0xFF13171E)
        else -> Color(0xFFF2F4F8)
    }
    val bottomFadeColor = colors.fadeColorBottom

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        val wideSelectedCategory = currentCategory ?: SettingsCategory.NAVIGATION

        @Composable
        fun RenderSettingsMainPane(
            selectedForHighlight: SettingsCategory?,
            modifier: Modifier = Modifier
        ) {
            val mainScrollState = rememberScrollState()
            Column(
                modifier = modifier
                    .verticalScroll(mainScrollState)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 56.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = adaptive.headerTopPadding, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(52.dp))
                    Text(
                        text = "Impostazioni",
                        fontSize = adaptive.titleFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        letterSpacing = 0.4.sp
                    )
                }

                SettingsSectionHeader(
                    title = "Sezioni",
                    icon = Icons.Outlined.Tune
                )

                SettingsCategoryCard(
                    title = "Navigazione & Schede",
                    icon = Icons.Outlined.TouchApp,
                    iconTint = Color(0xFF10B981),
                    iconBgColor = Color(0xFF10B981).copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                    isSelected = selectedForHighlight == SettingsCategory.NAVIGATION,
                    onClick = { currentCategory = SettingsCategory.NAVIGATION }
                )

                SettingsCategoryCard(
                    title = "Tema",
                    icon = Icons.Outlined.Palette,
                    iconTint = colors.accent,
                    iconBgColor = colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                    isSelected = selectedForHighlight == SettingsCategory.THEME,
                    onClick = { currentCategory = SettingsCategory.THEME }
                )

                SettingsCategoryCard(
                    title = "Notifiche",
                    icon = Icons.Outlined.Notifications,
                    iconTint = Color(0xFF388AF6),
                    iconBgColor = Color(0xFF388AF6).copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                    isSelected = selectedForHighlight == SettingsCategory.NOTIFICATIONS,
                    onClick = { currentCategory = SettingsCategory.NOTIFICATIONS }
                )

                SettingsCategoryCard(
                    title = "Backup e Ripristino",
                    icon = Icons.Outlined.Backup,
                    iconTint = Color(0xFFF97316),
                    iconBgColor = Color(0xFFF97316).copy(alpha = if (colors.isDark) 0.22f else 0.14f),
                    isSelected = selectedForHighlight == SettingsCategory.RESET,
                    onClick = { currentCategory = SettingsCategory.RESET }
                )

                SettingsSectionHeader(
                    title = "Aggiornamento Software",
                    icon = Icons.Outlined.SystemUpdate
                )

                AppUpdateSection(
                    currentVersionName = appVersionName,
                    autoCheckUpdatesOnStartup = autoCheckUpdatesOnStartup,
                    onToggleAutoCheckUpdates = onToggleAutoCheckUpdates,
                    onOpenReleaseNotes = onOpenReleaseNotes
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Closet v$appVersionName",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textSecondary
                    )
                    Text(
                        text = "Autore: Riccardo Bettini",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal,
                        color = colors.textMuted
                    )
                }
            }
        }

        @Composable
        fun RenderSettingsCategoryDetail(
            detailCat: SettingsCategory,
            showBackSpacer: Boolean
        ) {
            when (detailCat) {
                SettingsCategory.NAVIGATION -> {
                    val navScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(navScrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = adaptive.headerTopPadding, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBackSpacer) {
                                Spacer(modifier = Modifier.width(52.dp))
                            }
                            Text(
                                text = "Navigazione",
                                fontSize = adaptive.titleFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                letterSpacing = 0.4.sp
                            )
                        }

                        // Sezione Gestione Isola & Scorciatoie
                        SettingsSectionHeader(
                            title = "Isola & Scorciatoie",
                            icon = Icons.Outlined.Widgets
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.ViewStream,
                                    iconTint = colors.accent,
                                    title = "Gestione schede dell'isola",
                                    onClick = { showIslandTabsEditorDialog = true }
                                )

                                HorizontalDivider(
                                    color = colors.cardBorder,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                SettingsActionRow(
                                    icon = Icons.Outlined.Star,
                                    iconTint = Color(0xFFEAB308),
                                    title = "Gestione preferiti",
                                    onClick = { showFavoriteEditorDialog = true }
                                )
                            }
                        }

                        // Sezione Cambio Armadio con Swipe
                        SettingsSectionHeader(
                            title = "Armadio rapido",
                            icon = Icons.Outlined.MeetingRoom
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleClosetSwipeChange(!closetSwipeChangeEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.TouchApp,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Cambia armadio con swipe",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Switch(
                                        checked = closetSwipeChangeEnabled,
                                        onCheckedChange = { onToggleClosetSwipeChange(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }

                                if (closetSwipeChangeEnabled) {
                                    HorizontalDivider(color = colors.cardBorder)

                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(
                                            text = "Direzione swipe",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )

                                        ClosetSwipeDirection2PositionSlider(
                                            currentDirection = closetSwipeDirection,
                                            onDirectionChange = onSelectClosetSwipeDirection
                                        )
                                    }
                                }
                            }
                        }

                        SettingsSectionHeader(
                            title = "Selettori e feedback",
                            icon = Icons.Outlined.TouchApp
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val view = LocalView.current
                            var lastHapticPreviewStep by remember {
                                mutableIntStateOf((wheelHapticIntensity * 20).roundToInt())
                            }
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleWheelHaptics(!wheelHapticsEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Vibration,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Feedback aptico orologio",
                                            color = colors.textPrimary,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Switch(
                                        checked = wheelHapticsEnabled,
                                        onCheckedChange = onToggleWheelHaptics,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }

                                if (wheelHapticsEnabled) {
                                    HorizontalDivider(color = colors.cardBorder)

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Intensità feedback",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textSecondary
                                            )
                                            Text(
                                                text = "${(wheelHapticIntensity * 100).roundToInt()}%",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent
                                            )
                                        }

                                        Slider(
                                            value = wheelHapticIntensity,
                                            onValueChange = { newVal ->
                                                val clamped = newVal.coerceIn(0.1f, 1.0f)
                                                onWheelHapticIntensityChange(clamped)
                                                val step = (clamped * 20).roundToInt()
                                                if (step != lastHapticPreviewStep) {
                                                    lastHapticPreviewStep = step
                                                    performCustomTickHaptic(context, view, clamped)
                                                }
                                            },
                                            valueRange = 0.1f..1.0f,
                                            colors = SliderDefaults.colors(
                                                thumbColor = colors.accent,
                                                activeTrackColor = colors.accent,
                                                inactiveTrackColor = colors.surfaceSecondary
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        // Sezione Schermo & Orientamento
                        SettingsSectionHeader(
                            title = "Schermo & Orientamento",
                            icon = Icons.Outlined.ScreenRotation
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleLandscapeView(!landscapeViewEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "Layout orizzontale (Landscape)",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Adatta l'interfaccia quando ruoti il telefono.",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Switch(
                                        checked = landscapeViewEnabled,
                                        onCheckedChange = onToggleLandscapeView,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }

                                HorizontalDivider(color = colors.cardBorder)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleTabletView(!tabletViewEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            text = "Layout Tablet / Schermi grandi",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Mostra viste a due colonne e griglie estese.",
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Switch(
                                        checked = tabletViewEnabled,
                                        onCheckedChange = onToggleTabletView,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsCategory.THEME -> {
                    val themeScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(themeScrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = adaptive.headerTopPadding, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBackSpacer) {
                                Spacer(modifier = Modifier.width(52.dp))
                            }
                            Text(
                                text = "Tema",
                                fontSize = adaptive.titleFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                letterSpacing = 0.4.sp
                            )
                        }

                        SettingsSectionHeader(
                            title = "Aspetto e Tema",
                            icon = Icons.Outlined.DarkMode
                        )

                        Theme4PositionSlider(
                            currentTheme = currentTheme,
                            onThemeChange = onThemeChange
                        )

                        SettingsSectionHeader(
                            title = "Colore Principale",
                            icon = Icons.Outlined.Palette
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Tonalità personalizzata",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = colors.surfaceSecondary,
                                        border = BorderStroke(1.dp, currentAccentColor.copy(alpha = 0.65f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(currentAccentColor)
                                                    .border(0.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                                            )
                                            Text(
                                                text = hexCode,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }

                                HueColorSlider(
                                    currentHue = sliderHue,
                                    activeColor = currentAccentColor,
                                    onHueChanged = { newHue ->
                                        sliderHue = newHue
                                        val newColor = Color.hsv(newHue, 0.72f, 0.92f)
                                        onAccentColorChange(newColor)
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val quickPresets = remember {
                                        listOf(
                                            Color(0xFF53B5A2),
                                            Color(0xFF388AF6),
                                            Color(0xFF8B5CF6),
                                            Color(0xFFEC4899),
                                            Color(0xFFF97316),
                                            Color(0xFF10B981)
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        quickPresets.forEach { preset ->
                                            val isCurrent = colorToHexString(preset) == hexCode
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(preset)
                                                    .border(
                                                        width = if (isCurrent) 2.dp else 0.5.dp,
                                                        color = if (isCurrent) colors.textPrimary else Color.White.copy(alpha = 0.3f),
                                                        shape = CircleShape
                                                    )
                                                    .clickable {
                                                        sliderHue = extractHueFromColor(preset)
                                                        onAccentColorChange(preset)
                                                    }
                                            )
                                        }
                                    }

                                    if (isCustomAccent) {
                                        Surface(
                                            shape = CircleShape,
                                            color = colors.surfaceSecondary,
                                            modifier = Modifier.clickable { onResetAccentColor() }
                                        ) {
                                            Text(
                                                text = "Default",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = colors.cardBorder)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleDistinctFunctionColors(!useDistinctFunctionColors) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Colori distinti nelle Funzioni",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Switch(
                                        checked = useDistinctFunctionColors,
                                        onCheckedChange = { onToggleDistinctFunctionColors(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsCategory.NOTIFICATIONS -> {
                    val notifScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(notifScrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = adaptive.headerTopPadding, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBackSpacer) {
                                Spacer(modifier = Modifier.width(52.dp))
                            }
                            Text(
                                text = "Notifiche",
                                fontSize = adaptive.titleFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                letterSpacing = 0.4.sp
                            )
                        }

                        SettingsSectionHeader(
                            title = "Suoni e Vibrazione",
                            icon = Icons.Outlined.Notifications
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Toggle Suono Notifiche
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleNotificationsSound(!notificationsSoundEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.VolumeUp,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Suono notifiche",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Switch(
                                        checked = notificationsSoundEnabled,
                                        onCheckedChange = { onToggleNotificationsSound(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }

                                HorizontalDivider(color = colors.cardBorder)

                                // Toggle Vibrazione Notifiche
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onToggleNotificationsVibration(!notificationsVibrationEnabled) }
                                        .padding(vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Vibration,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Vibrazione notifiche",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }

                                    Switch(
                                        checked = notificationsVibrationEnabled,
                                        onCheckedChange = { onToggleNotificationsVibration(it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = colors.accent,
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceSecondary
                                        ),
                                        modifier = Modifier.scale(0.88f)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsCategory.RESET -> {
                    val resetScrollState = rememberScrollState()
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(resetScrollState)
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 56.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = adaptive.headerTopPadding, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (showBackSpacer) {
                                Spacer(modifier = Modifier.width(52.dp))
                            }
                            Text(
                                text = "Backup e Ripristino",
                                fontSize = adaptive.titleFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                letterSpacing = 0.4.sp
                            )
                        }

                        SettingsSectionHeader(
                            title = "Backup dei dati",
                            icon = Icons.Outlined.Backup
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.FileUpload,
                                    iconTint = colors.accent,
                                    title = "Esporta backup completo",
                                    onClick = {
                                        if (!isBackupBusy) {
                                            exportBackupLauncher.launch(ClosetBackupManager.suggestedFileName())
                                        }
                                    }
                                )

                                HorizontalDivider(
                                    color = colors.cardBorder,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                SettingsActionRow(
                                    icon = Icons.Outlined.FileDownload,
                                    iconTint = Color(0xFF10B981),
                                    title = "Importa backup (.zip)",
                                    onClick = {
                                        if (!isBackupBusy) {
                                            importBackupLauncher.launch(
                                                arrayOf(
                                                    "application/zip",
                                                    "application/x-zip-compressed",
                                                    "application/octet-stream",
                                                    "*/*"
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }

                        Text(
                            text = "Il file .zip include capi, armadi, cartelle, foto, calendario, promemoria, impostazioni e pagine Home.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )

                        SettingsSectionHeader(
                            title = "Opzioni di ripristino",
                            icon = Icons.Outlined.Storage
                        )

                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                SettingsActionRow(
                                    icon = Icons.Outlined.RestartAlt,
                                    iconTint = colors.accent,
                                    title = "Ripristina impostazioni predefinite",
                                    onClick = { showResetSettingsDialog = true }
                                )

                                HorizontalDivider(
                                    color = colors.cardBorder,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )

                                SettingsActionRow(
                                    icon = Icons.Outlined.DeleteForever,
                                    iconTint = Color(0xFFE55353),
                                    title = "Cancella tutti i dati dell'armadio",
                                    titleColor = Color(0xFFE55353),
                                    onClick = { showClearDataDialog = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = if (adaptive.isWideLayout) null else currentCategory,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally { width -> width / 3 } + fadeIn(tween(250)))
                        .togetherWith(slideOutHorizontally { width -> -width / 3 } + fadeOut(tween(200)))
                } else {
                    (slideInHorizontally { width -> -width / 3 } + fadeIn(tween(250)))
                        .togetherWith(slideOutHorizontally { width -> width / 3 } + fadeOut(tween(200)))
                }
            },
            label = "SettingsCategoryTransition",
            modifier = Modifier.fillMaxSize()
        ) { category ->
            when (category) {
                null -> {
                    if (adaptive.isWideLayout) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RenderSettingsMainPane(
                                selectedForHighlight = wideSelectedCategory,
                                modifier = Modifier
                                    .weight(0.38f)
                                    .widthIn(max = 360.dp)
                                    .fillMaxHeight()
                            )

                            Box(
                                modifier = Modifier
                                    .weight(0.62f)
                                    .fillMaxHeight()
                            ) {
                                AnimatedContent(
                                    targetState = wideSelectedCategory,
                                    transitionSpec = {
                                        fadeIn(tween(200)).togetherWith(fadeOut(tween(150)))
                                    },
                                    label = "WideSettingsDetailTransition",
                                    modifier = Modifier.fillMaxSize()
                                ) { detailCat ->
                                    RenderSettingsCategoryDetail(
                                        detailCat = detailCat,
                                        showBackSpacer = false
                                    )
                                }
                            }
                        }
                    } else {
                        RenderSettingsMainPane(
                            selectedForHighlight = null,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                else -> {
                    RenderSettingsCategoryDetail(
                        detailCat = category,
                        showBackSpacer = true
                    )
                }
            }
        }

        // SFUMATURA SUPERIORE IN USCITA
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(36.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            topFadeColor,
                            topFadeColor.copy(alpha = 0.85f),
                            topFadeColor.copy(alpha = 0.40f),
                            Color.Transparent
                        )
                    )
                )
                .zIndex(15f)
        )

        // SFUMATURA INFERIORE
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(48.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            bottomFadeColor.copy(alpha = 0.72f),
                            bottomFadeColor
                        )
                    )
                )
                .zIndex(10f)
        )

        // Tasto Indietro Fluttuante e Fisso sullo schermo
        Surface(
            shape = CircleShape,
            color = colors.surfaceSecondary,
            border = BorderStroke(0.5.dp, colors.cardBorder),
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = adaptive.headerTopPadding)
                .size(40.dp)
                .zIndex(20f)
        ) {
            IconButton(
                onClick = {
                    if (!adaptive.isWideLayout && currentCategory != null) {
                        currentCategory = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Indietro",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    // Dialog Gestione Schede dell'Isola (Riga Singola)
    if (showIslandTabsEditorDialog) {
        IslandTabsEditorDialog(
            initialTabs = islandTabs,
            useDistinctColors = useDistinctFunctionColors,
            onDismiss = { showIslandTabsEditorDialog = false },
            onSave = { updatedTabs ->
                onSaveIslandTabs(updatedTabs)
                showIslandTabsEditorDialog = false
            }
        )
    }

    // Dialog Editor Funzioni Preferite (Tasto Stella)
    if (showFavoriteEditorDialog) {
        FavoriteShortcutsEditorDialog(
            initialShortcuts = favoriteShortcuts,
            useDistinctColors = useDistinctFunctionColors,
            onDismiss = { showFavoriteEditorDialog = false },
            onSave = { updatedList ->
                onSaveFavoriteShortcuts(updatedList)
                showFavoriteEditorDialog = false
            }
        )
    }

    // Dialog conferma ripristino impostazioni
    if (showResetSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showResetSettingsDialog = false },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Ripristinare le impostazioni?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Il tema, il colore principale, le schede dell'isola e la disposizione dei widget torneranno ai valori predefiniti. I tuoi capi nell'armadio non verranno toccati.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onResetSettings()
                        showResetSettingsDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = CircleShape
                ) {
                    Text("Ripristina", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetSettingsDialog = false }) {
                    Text("Annulla", color = colors.textPrimary)
                }
            }
        )
    }

    // Dialog conferma cancellazione totale dati
    if (showClearDataDialog) {
        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Cancellare tutti i dati?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Tutti i capi, le cartelle, le foto degli armadi, gli impegni del calendario e i trasferimenti verranno eliminati definitivamente.",
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAllData()
                        showClearDataDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE55353)),
                    shape = CircleShape
                ) {
                    Text("Elimina tutto", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text("Annulla", color = colors.textPrimary)
                }
            }
        )
    }

    val restoreUri = pendingRestoreUri
    val restoreSummary = pendingRestoreSummary
    if (restoreUri != null && restoreSummary != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isBackupBusy) {
                    pendingRestoreUri = null
                    pendingRestoreSummary = null
                }
            },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Ripristinare il backup?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = buildString {
                            append("Backup del ${restoreSummary.formattedDate} (v${restoreSummary.appVersionName})\n\n")
                            append("Contenuto rilevato:\n")
                            append("• Capi: ${restoreSummary.itemCount}\n")
                            append("• Armadi: ${restoreSummary.closetCount}\n")
                            append("• Cartelle: ${restoreSummary.folderCount}\n")
                            append("• Eventi calendario: ${restoreSummary.eventCount}\n")
                            append("• Promemoria: ${restoreSummary.reminderCount}\n")
                            append("• Foto incluse: ${restoreSummary.photoCount}")
                        },
                        color = colors.textPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )
                    Text(
                        text = "Tutti i dati e le foto attualmente presenti nell'app verranno sostituiti dal contenuto di questo backup.",
                        color = Color(0xFFF97316),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingRestoreUri = null
                        pendingRestoreSummary = null
                        coroutineScope.launch {
                            isBackupBusy = true
                            backupBusyMessage = "Ripristino dei dati e delle foto..."
                            val restoreResult = onRestoreBackup(restoreUri)
                            isBackupBusy = false
                            restoreResult.onSuccess { summary ->
                                backupResultDialogIsError = false
                                backupResultDialogTitle = "Backup ripristinato"
                                backupResultDialogMessage = "Dati ripristinati con successo!\n\nSono stati caricati ${summary.itemCount} capi, ${summary.closetCount} armadi, ${summary.eventCount} eventi, ${summary.reminderCount} promemoria e ${summary.photoCount} foto."
                            }.onFailure { err ->
                                backupResultDialogIsError = true
                                backupResultDialogTitle = "Errore ripristino"
                                backupResultDialogMessage = err.localizedMessage ?: "Si è verificato un errore durante il ripristino del backup."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = CircleShape
                ) {
                    Text("Ripristina backup", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        pendingRestoreSummary = null
                    }
                ) {
                    Text("Annulla", color = colors.textPrimary)
                }
            }
        )
    }

    if (isBackupBusy) {
        Dialog(
            onDismissRequest = {},
            properties = DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false
            )
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.dialogBackground,
                border = BorderStroke(0.5.dp, colors.cardBorder),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = backupBusyMessage.ifBlank { "Operazione in corso..." },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    val resultTitle = backupResultDialogTitle
    val resultMsg = backupResultDialogMessage
    if (resultTitle != null && resultMsg != null) {
        AlertDialog(
            onDismissRequest = {
                backupResultDialogTitle = null
                backupResultDialogMessage = null
            },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            icon = {
                Icon(
                    imageVector = if (backupResultDialogIsError) Icons.Outlined.ErrorOutline else Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = if (backupResultDialogIsError) Color(0xFFE55353) else colors.accent,
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = resultTitle,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = resultMsg,
                    color = colors.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        backupResultDialogTitle = null
                        backupResultDialogMessage = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                    shape = CircleShape
                ) {
                    Text("OK", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    icon: ImageVector
) {
    val colors = LocalOneUIColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = colors.accent,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
private fun Theme4PositionSlider(
    currentTheme: AppTheme,
    onThemeChange: (AppTheme) -> Unit
) {
    val colors = LocalOneUIColors.current
    val themes = remember { AppTheme.entries }
    val selectedIndex = themes.indexOf(currentTheme).coerceIn(0, 3)

    var containerWidthPx by remember { mutableFloatStateOf(0f) }

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "themeSliderAnim"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.cardBackground,
        border = BorderStroke(0.5.dp, colors.cardBorder),
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .onGloballyPositioned { coords ->
                containerWidthPx = coords.size.width.toFloat()
            }
            .pointerInput(themes) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        val segmentWidth = size.width / 4f
                        val tappedIndex = (offset.x / segmentWidth).toInt().coerceIn(0, 3)
                        onThemeChange(themes[tappedIndex])
                    }
                }
            }
            .pointerInput(themes) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        val segmentWidth = size.width / 4f
                        val draggedIndex = (change.position.x / segmentWidth).toInt().coerceIn(0, 3)
                        if (themes[draggedIndex] != currentTheme) {
                            onThemeChange(themes[draggedIndex])
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val density = LocalDensity.current
            val thumbPadding = 4.dp
            val thumbPaddingPx = with(density) { thumbPadding.toPx() }
            val netWidthPx = (containerWidthPx - thumbPaddingPx * 2).coerceAtLeast(1f)
            val segmentWidthPx = netWidthPx / 4f
            val thumbWidthDp = with(density) { segmentWidthPx.toDp() }
            val thumbOffsetXDp = with(density) { (animatedIndex * segmentWidthPx).toDp() }

            // Cursore/Pillola mobile a molla One UI
            if (containerWidthPx > 0f) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (colors.isDark) colors.surfaceSecondary else Color.White,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f)),
                    shadowElevation = 3.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .offset(x = thumbOffsetXDp)
                        .width(thumbWidthDp)
                        .fillMaxHeight()
                ) {}
            }

            // 4 Opzioni cliccabili distribuite uniformemente
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                themes.forEachIndexed { index, theme ->
                    val isSelected = index == selectedIndex
                    val (icon, label) = when (theme) {
                        AppTheme.SYSTEM -> Icons.Outlined.BrightnessAuto to "Sistema"
                        AppTheme.LIGHT -> Icons.Outlined.LightMode to "Chiaro"
                        AppTheme.DARK -> Icons.Outlined.DarkMode to "Scuro"
                        AppTheme.AMOLED -> Icons.Outlined.Contrast to "AMOLED"
                    }

                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) colors.accent else colors.textSecondary,
                        animationSpec = tween(180),
                        label = "themeIconTint_$index"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                        animationSpec = tween(180),
                        label = "themeTextColor_$index"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onThemeChange(theme) },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = iconTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosetSwipeDirection2PositionSlider(
    currentDirection: ClosetSwipeDirection,
    onDirectionChange: (ClosetSwipeDirection) -> Unit
) {
    val colors = LocalOneUIColors.current
    val directions = remember { ClosetSwipeDirection.entries }
    val selectedIndex = directions.indexOf(currentDirection).coerceIn(0, 1)

    var containerWidthPx by remember { mutableFloatStateOf(0f) }

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "swipeDirSliderAnim"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceSecondary,
        border = BorderStroke(0.5.dp, colors.cardBorder),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .onGloballyPositioned { coords ->
                containerWidthPx = coords.size.width.toFloat()
            }
            .pointerInput(directions) {
                detectTapGestures { offset ->
                    if (size.width > 0) {
                        val segmentWidth = size.width / 2f
                        val tappedIndex = (offset.x / segmentWidth).toInt().coerceIn(0, 1)
                        onDirectionChange(directions[tappedIndex])
                    }
                }
            }
            .pointerInput(directions) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    if (size.width > 0) {
                        val segmentWidth = size.width / 2f
                        val draggedIndex = (change.position.x / segmentWidth).toInt().coerceIn(0, 1)
                        if (directions[draggedIndex] != currentDirection) {
                            onDirectionChange(directions[draggedIndex])
                        }
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val density = LocalDensity.current
            val thumbPadding = 4.dp
            val thumbPaddingPx = with(density) { thumbPadding.toPx() }
            val netWidthPx = (containerWidthPx - thumbPaddingPx * 2).coerceAtLeast(1f)
            val segmentWidthPx = netWidthPx / 2f
            val thumbWidthDp = with(density) { segmentWidthPx.toDp() }
            val thumbOffsetXDp = with(density) { (animatedIndex * segmentWidthPx).toDp() }

            if (containerWidthPx > 0f) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (colors.isDark) colors.cardBackground else Color.White,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f)),
                    shadowElevation = 2.dp,
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .offset(x = thumbOffsetXDp)
                        .width(thumbWidthDp)
                        .fillMaxHeight()
                ) {}
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                directions.forEachIndexed { index, direction ->
                    val isSelected = index == selectedIndex
                    val itemTextColor by animateColorAsState(
                        targetValue = if (isSelected) colors.accent else colors.textSecondary,
                        animationSpec = tween(150),
                        label = "directionTextColor"
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (direction == ClosetSwipeDirection.VERTICAL) Icons.Outlined.SwapVert else Icons.Outlined.SwapHoriz,
                            contentDescription = null,
                            tint = itemTextColor,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = direction.label,
                            color = itemTextColor,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HueColorSlider(
    currentHue: Float,
    activeColor: Color,
    onHueChanged: (Float) -> Unit
) {
    val hueColors = remember {
        listOf(
            Color.hsv(0f, 0.75f, 0.95f),
            Color.hsv(60f, 0.75f, 0.95f),
            Color.hsv(120f, 0.75f, 0.95f),
            Color.hsv(180f, 0.75f, 0.95f),
            Color.hsv(240f, 0.75f, 0.95f),
            Color.hsv(300f, 0.75f, 0.95f),
            Color.hsv(360f, 0.75f, 0.95f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onHueChanged(fraction * 360f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onHueChanged(fraction * 360f)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            val trackHeight = 14.dp.toPx()
            val topOffset = (size.height - trackHeight) / 2f

            drawRoundRect(
                brush = Brush.horizontalGradient(hueColors),
                topLeft = Offset(0f, topOffset),
                size = androidx.compose.ui.geometry.Size(size.width, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            )

            val thumbX = ((currentHue.coerceIn(0f, 360f) / 360f) * size.width)
                .coerceIn(12.dp.toPx(), size.width - 12.dp.toPx())
            val center = Offset(thumbX, size.height / 2f)

            drawCircle(
                color = Color.White,
                radius = 12.dp.toPx(),
                center = center
            )
            drawCircle(
                color = activeColor,
                radius = 9.dp.toPx(),
                center = center
            )
            drawCircle(
                color = Color.Black.copy(alpha = 0.2f),
                radius = 12.dp.toPx(),
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    titleColor: Color = LocalOneUIColors.current.textPrimary,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = if (colors.isDark) 0.20f else 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

// =========================================================================
// SISTEMA ICONE E COLORI PER PREFERITI E SCHEDE DELL'ISOLA
// =========================================================================

@Immutable
data class FavoriteActionVisual(
    val icon: ImageVector,
    val distinctColor: Color
)

@Composable
fun getIslandTabVisual(
    tab: IslandTabType,
    useDistinctColors: Boolean
): FavoriteActionVisual {
    val colors = LocalOneUIColors.current
    val raw = when (tab) {
        IslandTabType.HOME ->
            Icons.Outlined.Home to colors.accent
        IslandTabType.WARDROBE ->
            Icons.Outlined.Checkroom to Color(0xFF14B8A6)
        IslandTabType.FUNCTIONS ->
            Icons.Outlined.GridView to colors.accent
        IslandTabType.CALENDAR ->
            Icons.Outlined.CalendarMonth to Color(0xFF388AF6)
        IslandTabType.CLOSET_PHOTOS ->
            Icons.Outlined.CameraAlt to Color(0xFF53B5A2)
        IslandTabType.MOVE ->
            Icons.Outlined.SyncAlt to Color(0xFF10B981)
        IslandTabType.LAUNDRY ->
            Icons.Outlined.LocalLaundryService to Color(0xFFEF4444)
        IslandTabType.TRIP ->
            Icons.Outlined.Work to Color(0xFF8B5CF6)
        IslandTabType.TRANSFERS_ACTIVITY ->
            Icons.Outlined.History to Color(0xFFF97316)
        IslandTabType.TOOLS ->
            Icons.Outlined.Construction to Color(0xFFEAB308)
    }
    return FavoriteActionVisual(
        icon = raw.first,
        distinctColor = if (useDistinctColors && !tab.isMandatory) raw.second else colors.accent
    )
}

@Composable
fun getFavoriteActionVisual(
    action: FavoriteActionType,
    useDistinctColors: Boolean,
    isTorchOn: Boolean = false
): FavoriteActionVisual {
    val colors = LocalOneUIColors.current
    val raw = when (action) {
        FavoriteActionType.ADD_CLOTHING ->
            Icons.Default.Add to colors.accent
        FavoriteActionType.SEARCH_WARDROBE ->
            Icons.Default.Search to Color(0xFF06B6D4)
        FavoriteActionType.WARDROBE ->
            Icons.Outlined.Checkroom to Color(0xFF3B82F6)
        FavoriteActionType.TORCH ->
            (if (isTorchOn) Icons.Filled.FlashlightOn else Icons.Outlined.FlashlightOff) to Color(0xFFEAB308)
        FavoriteActionType.CALENDAR ->
            Icons.Outlined.CalendarMonth to Color(0xFF388AF6)
        FavoriteActionType.ADD_CALENDAR_EVENT ->
            Icons.Default.EditCalendar to Color(0xFF388AF6)
        FavoriteActionType.REMINDERS ->
            Icons.Outlined.NotificationsActive to Color(0xFFF59E0B)
        FavoriteActionType.ADD_REMINDER ->
            Icons.Outlined.AddAlert to Color(0xFFF59E0B)
        FavoriteActionType.MOVE ->
            Icons.Outlined.SyncAlt to Color(0xFF10B981)
        FavoriteActionType.LAUNDRY ->
            Icons.Outlined.LocalLaundryService to Color(0xFFEF4444)
        FavoriteActionType.TRIP ->
            Icons.Outlined.Work to Color(0xFF8B5CF6)
        FavoriteActionType.TRANSFERS ->
            Icons.Outlined.History to Color(0xFFF97316)
        FavoriteActionType.CLOSET_PHOTOS ->
            Icons.Outlined.CameraAlt to Color(0xFF53B5A2)
        FavoriteActionType.TOOLS ->
            Icons.Outlined.Construction to Color(0xFFEAB308)
        FavoriteActionType.SETTINGS ->
            Icons.Outlined.Settings to Color(0xFF64748B)
    }
    return FavoriteActionVisual(
        icon = raw.first,
        distinctColor = if (useDistinctColors || action == FavoriteActionType.TORCH) raw.second else colors.accent
    )
}

fun compactFavoriteRows(
    items: List<PlacedFavoriteShortcut>
): List<PlacedFavoriteShortcut> {
    if (items.isEmpty()) return emptyList()
    val distinctSortedRows = items.map { it.row }.distinct().sorted()
    val topOffset = if (distinctSortedRows.size < 4) 1 else 0
    val rowMap = distinctSortedRows.withIndex().associate { (newIdx, oldRow) -> oldRow to (newIdx + topOffset) }
    return items.map { item ->
        item.copy(
            row = rowMap[item.row] ?: topOffset,
            col = item.col.coerceIn(0, 3)
        )
    }.sortedWith(compareBy({ it.row }, { it.col }))
}

fun resolveFavoriteGridDragLayout(
    baseItems: List<PlacedFavoriteShortcut>,
    draggedId: String,
    targetRow: Int,
    targetCol: Int
): List<PlacedFavoriteShortcut> {
    val dragged = baseItems.find { it.id == draggedId } ?: return baseItems
    val safeCol = targetCol.coerceIn(0, 3)
    val safeRow = targetRow.coerceAtLeast(0)

    if (dragged.row == safeRow && dragged.col == safeCol) return baseItems

    val others = baseItems.filter { it.id != draggedId }.toMutableList()
    val collidingIdx = others.indexOfFirst { it.row == safeRow && it.col == safeCol }

    if (collidingIdx != -1) {
        val colliding = others[collidingIdx]
        others[collidingIdx] = colliding.copy(row = dragged.row, col = dragged.col)
    }

    others.add(dragged.copy(row = safeRow, col = safeCol))
    return others
}

/**
 * Isola Popup che compare sopra il tasto Stella (★) con raggio di curvatura 27.dp
 * identico al tasto stella e all'isola principale (altezza 54.dp, raggio 27.dp).
 * Nel caso di 1 colonna ha larghezza esattamente 54.dp, uguale al tasto stella.
 * La colonna più a destra è sempre perfettamente allineata al tasto stella.
 */
@Composable
fun FavoriteShortcutsIslandPopup(
    shortcuts: List<PlacedFavoriteShortcut>,
    useDistinctColors: Boolean,
    isTorchOn: Boolean,
    onShortcutClick: (FavoriteActionType) -> Unit,
    onOpenEditorClick: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val compacted = remember(shortcuts) { compactFavoriteRows(shortcuts) }

    Surface(
        shape = RoundedCornerShape(27.dp),
        color = colors.islandBackground,
        border = BorderStroke(0.5.dp, colors.cardBorder),
        tonalElevation = 8.dp,
        shadowElevation = 18.dp
    ) {
        if (compacted.isEmpty()) {
            Row(
                modifier = Modifier
                    .height(54.dp)
                    .clickable { onOpenEditorClick() }
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = "Configura funzioni preferite",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }
        } else {
            val minRow = compacted.minOf { it.row }
            val maxRow = compacted.maxOf { it.row }
            val minCol = compacted.minOf { it.col }
            val maxCol = compacted.maxOf { it.col }

            val byCell = remember(compacted) {
                compacted.associateBy { it.row to it.col }
            }

            Column(
                modifier = Modifier.wrapContentSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (r in minRow..maxRow) {
                    Row(
                        modifier = Modifier.wrapContentSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (c in minCol..maxCol) {
                            val item = byCell[r to c]
                            Box(
                                modifier = Modifier.size(54.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (item != null) {
                                    val visual = getFavoriteActionVisual(
                                        action = item.action,
                                        useDistinctColors = useDistinctColors,
                                        isTorchOn = isTorchOn
                                    )
                                    val isActiveTorch = item.action == FavoriteActionType.TORCH && isTorchOn

                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isActiveTorch) visual.distinctColor
                                                else visual.distinctColor.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                                            )
                                            .border(
                                                width = if (isActiveTorch) 1.5.dp else 0.5.dp,
                                                color = if (isActiveTorch) Color.White.copy(alpha = 0.6f) else visual.distinctColor.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                            .clickable { onShortcutClick(item.action) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = visual.icon,
                                            contentDescription = item.action.label,
                                            tint = if (isActiveTorch) Color(0xFF1A1600) else visual.distinctColor,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(42.dp))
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
// DIALOG GESTIONE SCHEDE DELL'ISOLA INFERIORE (RIGA SINGOLA - STILE WIDGET)
// =========================================================================

fun resolveSingleRowDragLayout(
    baseTabs: List<IslandTabType>,
    draggedTab: IslandTabType,
    targetCol: Int
): List<IslandTabType> {
    if (baseTabs.isEmpty()) return baseTabs
    val safeCol = targetCol.coerceIn(0, baseTabs.size - 1)
    val currentIdx = baseTabs.indexOf(draggedTab)
    if (currentIdx == -1 || currentIdx == safeCol) return baseTabs

    val mutable = baseTabs.toMutableList()
    mutable.removeAt(currentIdx)
    mutable.add(safeCol, draggedTab)
    return mutable
}

