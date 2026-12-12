@file:OptIn(ExperimentalMaterial3Api::class)

package com.example.closet.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.closet.ui.viewmodel.ClosetViewModel
import com.example.closet.ui.viewmodel.TripEndAction
import kotlinx.coroutines.delay
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import java.time.LocalTime
import java.time.ZoneId
import java.time.Instant
import java.util.Locale
import java.time.format.DateTimeFormatter

@Stable
class TripDockedController {
    var isSearchActive by mutableStateOf(false)
    var hasActiveTrip by mutableStateOf(false)
    var selectedCount by mutableIntStateOf(0)
    var clearSelectionTrigger by mutableIntStateOf(0)
    var openCustomizeTrigger by mutableIntStateOf(0)
    var startTripTrigger by mutableIntStateOf(0)
    var cancelActiveTripTrigger by mutableIntStateOf(0)
    var finishActiveTripTrigger by mutableIntStateOf(0)
}

@Composable
fun TripScreen(
    viewModel: ClosetViewModel,
    onBack: (() -> Unit)? = null,
    dockedController: TripDockedController? = null
) {
    val colors = LocalOneUIColors.current
    val adaptive = LocalAdaptiveLayoutInfo.current
    val closets = viewModel.availableClosets
    val activeTrip = viewModel.activeTrip
    val tripAccent = if (viewModel.useDistinctFunctionColors) Color(0xFF8B5CF6) else colors.accent

    var selectedClosetFilter by remember { mutableStateOf<String?>("Tutti gli armadi") }
    var viewMode by remember { mutableStateOf(ViewMode.GRID) }
    var localSearchActive by remember { mutableStateOf(false) }
    val isSearchActive = if (dockedController != null) dockedController.isSearchActive else localSearchActive
    fun setSearchActiveState(value: Boolean) {
        localSearchActive = value
        if (dockedController != null) {
            dockedController.isSearchActive = value
        }
    }
    var searchQuery by remember { mutableStateOf("") }
    var filterTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showTripTimeWheelPicker by remember { mutableStateOf(false) }
    var showTripDurationWheelPicker by remember { mutableStateOf(false) }
    var showTripDatePicker by remember { mutableStateOf(false) }
    var showTripLaundryDurationWheelPicker by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    var showCancelTripConfirmDialog by remember { mutableStateOf(false) }

    val selectedQuantities = remember { mutableStateMapOf<String, Int>() }

    LaunchedEffect(Unit) {
        if (viewModel.savedTripSelections.isNotEmpty()) {
            selectedQuantities.putAll(viewModel.savedTripSelections)
        }
    }

    val handleBack: () -> Unit = {
        if (isSearchActive) {
            setSearchActiveState(false)
            searchQuery = ""
            filterTags = emptySet()
        } else if (activeTrip != null) {
            onBack?.invoke()
        } else if (selectedQuantities.isNotEmpty() && onBack != null) {
            showExitDialog = true
        } else {
            onBack?.invoke()
        }
    }

    BackHandler(enabled = onBack != null || isSearchActive) {
        handleBack()
    }

    val allAvailableItems = remember(viewModel.clothingItems.toList(), selectedClosetFilter, searchQuery, filterTags, isSearchActive) {
        val baseItems = if (selectedClosetFilter == null || selectedClosetFilter == "Tutti gli armadi") {
            viewModel.clothingItems.toList()
        } else {
            viewModel.clothingItems.filter { it.closetName == selectedClosetFilter }
        }

        if (isSearchActive) {
            baseItems.filter { item ->
                val matchQuery = if (searchQuery.isBlank()) true else {
                    item.name.contains(searchQuery.trim(), ignoreCase = true) ||
                    (item.folderName?.contains(searchQuery.trim(), ignoreCase = true) == true) ||
                    item.tags.any { it.contains(searchQuery.trim(), ignoreCase = true) }
                }
                val matchTag = if (filterTags.isEmpty()) true else filterTags.all { fTag ->
                    item.tags.any { it.equals(fTag, ignoreCase = true) }
                }
                matchQuery && matchTag
            }
        } else {
            baseItems
        }
    }

    val totalSelectedPieces = remember(selectedQuantities.toMap()) {
        selectedQuantities.values.sum()
    }

    val isDockedTripMode = dockedController != null
    LaunchedEffect(activeTrip, totalSelectedPieces, isDockedTripMode) {
        if (isDockedTripMode) {
            dockedController?.hasActiveTrip = activeTrip != null
            dockedController?.selectedCount = totalSelectedPieces
        }
    }

    LaunchedEffect(dockedController?.clearSelectionTrigger, isDockedTripMode) {
        val trigger = dockedController?.clearSelectionTrigger ?: 0
        if (isDockedTripMode && trigger > 0) {
            viewModel.savedTripSelections.clear()
            selectedQuantities.clear()
        }
    }

    LaunchedEffect(dockedController?.openCustomizeTrigger, isDockedTripMode) {
        val trigger = dockedController?.openCustomizeTrigger ?: 0
        if (isDockedTripMode && trigger > 0) {
            showCustomizeSheet = true
        }
    }

    LaunchedEffect(dockedController?.startTripTrigger, isDockedTripMode) {
        val trigger = dockedController?.startTripTrigger ?: 0
        if (isDockedTripMode && trigger > 0 && totalSelectedPieces > 0) {
            viewModel.startTrip(selectedQuantities.toMap())
            viewModel.savedTripSelections.clear()
            selectedQuantities.clear()
        }
    }

    LaunchedEffect(dockedController?.cancelActiveTripTrigger, isDockedTripMode) {
        val trigger = dockedController?.cancelActiveTripTrigger ?: 0
        if (isDockedTripMode && trigger > 0 && activeTrip != null) {
            showCancelTripConfirmDialog = true
        }
    }

    LaunchedEffect(dockedController?.finishActiveTripTrigger, isDockedTripMode) {
        val trigger = dockedController?.finishActiveTripTrigger ?: 0
        if (isDockedTripMode && trigger > 0 && activeTrip != null) {
            viewModel.finishTrip(activeTrip)
        }
    }

    val topFadeColor = when {
        viewModel.currentTheme == AppTheme.AMOLED -> Color.Black
        colors.isDark -> Color(0xFF13171E)
        else -> Color(0xFFF2F4F8)
    }
    val bottomFadeColor = colors.fadeColorBottom

    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val activeTripListState = rememberLazyListState()
    val isScrolled = if (activeTrip != null) {
        activeTripListState.firstVisibleItemIndex > 0 || activeTripListState.firstVisibleItemScrollOffset > 4
    } else if (viewMode == ViewMode.GRID) {
        gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 4
    } else {
        listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 4
    }
    val topFadeAlpha by animateFloatAsState(
        targetValue = if (isScrolled) 1f else 0f,
        animationSpec = tween(180),
        label = "tripTopFadeAlpha"
    )
    val activeTripBottomFadeAlpha by animateFloatAsState(
        targetValue = if (activeTripListState.canScrollForward) 1f else 0f,
        animationSpec = tween(180),
        label = "activeTripBottomFadeAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 20.dp, end = 20.dp, top = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp)
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = onBack != null,
                    enter = fadeIn(tween(200)) + expandHorizontally(tween(220)),
                    exit = fadeOut(tween(160)) + shrinkHorizontally(tween(200))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = colors.surfaceSecondary,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 4.dp,
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(40.dp)
                        ) {
                            IconButton(
                                onClick = handleBack,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Torna alle funzioni",
                                    tint = tripAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                    }
                }

                Text(
                    text = "Viaggio",
                    fontSize = adaptive.titleFontSize,
                    fontWeight = FontWeight.ExtraBold,
                    color = colors.textPrimary,
                    letterSpacing = 0.5.sp
                )

                if (activeTrip != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = tripAccent.copy(alpha = 0.16f),
                        border = BorderStroke(0.8.dp, tripAccent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "In corso",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = tripAccent,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (activeTrip != null) {
                var currentMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        currentMillis = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                val remaining = if (activeTrip.endTimeMillis != null) {
                    (activeTrip.endTimeMillis - currentMillis).coerceAtLeast(0L)
                } else null

                val countdownStr = if (remaining != null) {
                    val hours = remaining / 3600000L
                    val minutes = (remaining % 3600000L) / 60000L
                    val seconds = (remaining % 60000L) / 1000L
                    String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
                } else "Senza scadenza"

                val totalPackedPieces = remember(activeTrip.items) {
                    activeTrip.items.sumOf { it.quantity }
                }

                val tripProgress = if (activeTrip.endTimeMillis != null && activeTrip.endTimeMillis > activeTrip.startTimeMillis) {
                    val total = (activeTrip.endTimeMillis - activeTrip.startTimeMillis).toFloat()
                    val elapsed = (currentMillis - activeTrip.startTimeMillis).coerceAtLeast(0L).toFloat()
                    (elapsed / total).coerceIn(0f, 1f)
                } else null

                // Hero Card Viaggio Attivo (One UI 9)
                @Composable
                fun TripHeroCard(modifier: Modifier = Modifier) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.cardBackground,
                    border = BorderStroke(1.2.dp, tripAccent.copy(alpha = 0.5f)),
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    modifier = modifier
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(tripAccent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Work,
                                        contentDescription = null,
                                        tint = tripAccent,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = activeTrip.name.ifBlank { "Valigia Viaggio" },
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$totalPackedPieces capi in valigia",
                                        fontSize = 12.sp,
                                        color = colors.textSecondary
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            // Countdown Pill
                            Surface(
                                shape = CircleShape,
                                color = tripAccent.copy(alpha = 0.16f),
                                border = BorderStroke(0.8.dp, tripAccent.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Schedule,
                                        contentDescription = null,
                                        tint = tripAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = countdownStr,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tripAccent
                                    )
                                }
                            }
                        }

                        if (tripProgress != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceSecondary)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(tripProgress.coerceAtLeast(0.02f))
                                        .clip(CircleShape)
                                        .background(tripAccent)
                                )
                            }
                        }

                        // Visualizzatore Percorso & Regola di rientro
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surfaceSecondary,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Dagli Armadi",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = tripAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "In Valigia",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = tripAccent
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(0.5.dp)
                                        .background(colors.cardBorder.copy(alpha = 0.7f))
                                )

                                val ruleIcon = when (activeTrip.endAction) {
                                    TripEndAction.RETURN_TO_ORIGIN -> Icons.AutoMirrored.Filled.KeyboardReturn
                                    TripEndAction.GO_TO_CLOSET -> Icons.Outlined.Inventory2
                                    TripEndAction.GO_TO_LAUNDRY -> Icons.Outlined.LocalLaundryService
                                }
                                val ruleText = when (activeTrip.endAction) {
                                    TripEndAction.RETURN_TO_ORIGIN -> "Al rientro: ritorno nella posizione di partenza"
                                    TripEndAction.GO_TO_CLOSET -> "Al rientro: tutti i capi in ${activeTrip.targetCloset ?: "Armadio specifico"}"
                                    TripEndAction.GO_TO_LAUNDRY -> "Al rientro: nei Panni (${activeTrip.laundryDurationHours}h ${activeTrip.laundryDurationMinutes}m)"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = ruleIcon,
                                        contentDescription = null,
                                        tint = tripAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = ruleText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }
                }

                @Composable
                fun TripPackedListArea(modifier: Modifier = Modifier) {
                Column(modifier = modifier) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Capi in valigia",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textSecondary
                    )
                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceSecondary,
                        border = BorderStroke(0.5.dp, colors.cardBorder)
                    ) {
                        Text(
                            text = "${activeTrip.items.size} elementi",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = activeTripListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(activeTrip.items, key = { it.itemId }) { tripItem ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = colors.cardBackground,
                                border = BorderStroke(0.8.dp, colors.cardBorder),
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(13.dp))
                                                .background(colors.surfaceSecondary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (tripItem.imageUri != null) {
                                                Image(
                                                    painter = rememberOptimizedPainter(tripItem.imageUri, 92),
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else if (!tripItem.emoji.isNullOrBlank()) {
                                                Text(normalizeEmoji(tripItem.emoji) ?: tripItem.emoji.orEmpty(), fontSize = 22.sp)
                                            } else {
                                                Icon(Icons.Default.Checkroom, contentDescription = null, tint = tripAccent, modifier = Modifier.size(20.dp))
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = tripItem.itemName,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${tripItem.originalCloset}${if (tripItem.originalFolder != null) " • ${tripItem.originalFolder}" else ""}",
                                                fontSize = 11.5.sp,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (tripItem.isCountable) {
                                        Surface(
                                            shape = CircleShape,
                                            color = tripAccent.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "×${tripItem.quantity}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = tripAccent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(28.dp)
                            .graphicsLayer { alpha = topFadeAlpha }
                            .background(Brush.verticalGradient(listOf(topFadeColor, topFadeColor.copy(alpha = 0.6f), Color.Transparent)))
                            .zIndex(10f)
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(52.dp)
                            .graphicsLayer { alpha = activeTripBottomFadeAlpha }
                            .background(Brush.verticalGradient(listOf(Color.Transparent, bottomFadeColor.copy(alpha = 0.65f), bottomFadeColor)))
                            .zIndex(10f)
                    )
                }
                }
                }

                if (adaptive.isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 90.dp)
                        ) {
                            TripHeroCard(modifier = Modifier.fillMaxWidth())
                        }
                        TripPackedListArea(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    TripHeroCard(modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(14.dp))
                    TripPackedListArea(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            } else {
                // Selettore Armadi a Capsule (One UI 9)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val filterOptions = listOf("Tutti gli armadi") + closets
                    filterOptions.forEach { cl ->
                        val isSel = (selectedClosetFilter == cl)
                        val chipBg by animateColorAsState(
                            targetValue = if (isSel) tripAccent else colors.surfaceSecondary,
                            animationSpec = tween(180),
                            label = "tripClosetChipBg"
                        )
                        val chipBorder by animateColorAsState(
                            targetValue = if (isSel) tripAccent else colors.cardBorder,
                            animationSpec = tween(180),
                            label = "tripClosetChipBorder"
                        )
                        Surface(
                            shape = CircleShape,
                            color = chipBg,
                            border = BorderStroke(0.8.dp, chipBorder),
                            modifier = Modifier
                                .height(34.dp)
                                .clip(CircleShape)
                                .clickable { selectedClosetFilter = cl }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = cl,
                                    color = if (isSel) Color.White else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Toolbar Azioni Rapide + Switcher Griglia/Elenco (allineata a Spostamento/Panni)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (allAvailableItems.isNotEmpty()) {
                            val hasSelection = selectedQuantities.isNotEmpty()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (hasSelection) tripAccent.copy(alpha = 0.15f) else colors.surfaceSecondary,
                                border = BorderStroke(0.8.dp, if (hasSelection) tripAccent.copy(alpha = 0.4f) else colors.cardBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (hasSelection) {
                                            selectedQuantities.clear()
                                        } else {
                                            allAvailableItems.forEach { item ->
                                                selectedQuantities[item.id] = if (item.isCountable) item.quantity else 1
                                            }
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (hasSelection) "Deseleziona tutti" else "Seleziona tutti",
                                    fontSize = 12.sp,
                                    color = if (hasSelection) tripAccent else colors.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Text(
                            text = "$totalSelectedPieces selezionati",
                            fontSize = 12.5.sp,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = colors.surfaceSecondary,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (viewMode == ViewMode.GRID) tripAccent.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { viewMode = ViewMode.GRID },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = "Griglia",
                                    tint = if (viewMode == ViewMode.GRID) tripAccent else colors.textSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(if (viewMode == ViewMode.LIST) tripAccent.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { viewMode = ViewMode.LIST },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ViewList,
                                    contentDescription = "Elenco",
                                    tint = if (viewMode == ViewMode.LIST) tripAccent else colors.textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }

                val emptyTripText = if (!isSearchActive && (selectedClosetFilter == null || selectedClosetFilter == "Tutti gli armadi")) {
                    "Nessun capo presente"
                } else null

                val gridCols = adaptive.closetPhotosColumns

                @Composable
                fun TripSelectionBox(modifier: Modifier = Modifier) {
                Box(
                    modifier = modifier
                ) {
                    if (viewMode == ViewMode.GRID) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridCols),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (allAvailableItems.isEmpty()) {
                                item(span = { GridItemSpan(gridCols) }) {
                                    EmptyClosetState(isFolder = false, isSearch = isSearchActive, customEmptyText = emptyTripText)
                                }
                            } else {
                                items(allAvailableItems, key = { it.id }) { item ->
                                    val selectedQty = selectedQuantities[item.id] ?: 0

                                    SuitcaseClothingGridCard(
                                        item = item,
                                        selectedQty = selectedQty,
                                        itemAccentColor = tripAccent,
                                        onToggleSelection = {
                                            if (selectedQty > 0) {
                                                selectedQuantities.remove(item.id)
                                            } else {
                                                selectedQuantities[item.id] = 1
                                            }
                                        },
                                        onIncrement = {
                                            val current = selectedQuantities[item.id] ?: 0
                                            if (current < item.quantity) {
                                                selectedQuantities[item.id] = current + 1
                                            }
                                        },
                                        onDecrement = {
                                            val current = selectedQuantities[item.id] ?: 0
                                            if (current > 1) {
                                                selectedQuantities[item.id] = current - 1
                                            } else {
                                                selectedQuantities.remove(item.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (allAvailableItems.isEmpty()) {
                                item {
                                    EmptyClosetState(isFolder = false, isSearch = isSearchActive, customEmptyText = emptyTripText)
                                }
                            } else {
                                items(allAvailableItems, key = { it.id }) { item ->
                                    val selectedQty = selectedQuantities[item.id] ?: 0

                                    SuitcaseClothingListCard(
                                        item = item,
                                        selectedQty = selectedQty,
                                        itemAccentColor = tripAccent,
                                        onToggleSelection = {
                                            if (selectedQty > 0) {
                                                selectedQuantities.remove(item.id)
                                            } else {
                                                selectedQuantities[item.id] = 1
                                            }
                                        },
                                        onIncrement = {
                                            val current = selectedQuantities[item.id] ?: 0
                                            if (current < item.quantity) {
                                                selectedQuantities[item.id] = current + 1
                                            }
                                        },
                                        onDecrement = {
                                            val current = selectedQuantities[item.id] ?: 0
                                            if (current > 1) {
                                                selectedQuantities[item.id] = current - 1
                                            } else {
                                                selectedQuantities.remove(item.id)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(28.dp)
                            .graphicsLayer { alpha = topFadeAlpha }
                            .background(Brush.verticalGradient(listOf(topFadeColor, topFadeColor.copy(alpha = 0.6f), Color.Transparent)))
                            .zIndex(10f)
                    )

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, bottomFadeColor.copy(alpha = 0.65f), bottomFadeColor)))
                            .zIndex(10f)
                    )
                }
                }

                if (adaptive.isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        TripSelectionBox(
                            modifier = Modifier
                                .weight(0.60f)
                                .fillMaxHeight()
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = colors.cardBackground,
                            border = BorderStroke(0.5.dp, colors.cardBorder),
                            tonalElevation = 3.dp,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .weight(0.40f)
                                .fillMaxHeight()
                                .padding(bottom = if (dockedController != null) 72.dp else 14.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Prepara Valigia",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Seleziona i capi a sinistra da mettere in valigia.",
                                    fontSize = 12.5.sp,
                                    color = colors.textSecondary,
                                    lineHeight = 17.sp
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = tripAccent.copy(alpha = 0.12f),
                                    border = BorderStroke(0.8.dp, tripAccent.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Capi selezionati",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${selectedQuantities.values.sum()}",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = tripAccent
                                        )
                                    }
                                }
                                if (selectedQuantities.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { selectedQuantities.clear() },
                                        shape = CircleShape,
                                        modifier = Modifier.fillMaxWidth().height(40.dp)
                                    ) {
                                        Text("Azzera selezione", fontSize = 13.sp, color = colors.textPrimary)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    TripSelectionBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !isSearchActive && dockedController == null,
            enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 2 }),
            exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { it / 2 }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 20.dp)
                .zIndex(30f)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.islandBackground,
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                border = BorderStroke(0.5.dp, colors.cardBorder),
                modifier = Modifier
                    .height(54.dp)
                    .wrapContentWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (activeTrip != null) {
                        TextButton(onClick = { showCancelTripConfirmDialog = true }) {
                            Text("Annulla Viaggio", color = Color(0xFFE55353), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Button(
                            onClick = { viewModel.finishTrip(activeTrip) },
                            colors = ButtonDefaults.buttonColors(containerColor = tripAccent),
                            shape = CircleShape,
                            modifier = Modifier.height(40.dp)
                        ) {
                            Text("Termina Viaggio", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        AnimatedVisibility(
                            visible = selectedQuantities.isNotEmpty(),
                            enter = fadeIn(tween(180)) + expandHorizontally(tween(200)),
                            exit = fadeOut(tween(140)) + shrinkHorizontally(tween(180))
                        ) {
                            TextButton(
                                onClick = {
                                    if (onBack != null) {
                                        showExitDialog = true
                                    } else {
                                        viewModel.savedTripSelections.clear()
                                        selectedQuantities.clear()
                                    }
                                }
                            ) {
                                Text(
                                    text = "Annulla",
                                    color = Color(0xFFE55353),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        // Tasto Cerca (a sinistra del pulsante opzioni)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isSearchActive) tripAccent else colors.surfaceSecondary)
                                .clickable { setSearchActiveState(!isSearchActive) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Cerca",
                                tint = if (isSearchActive) Color.White else colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        // Pulsante Opzioni con icona Icons.Outlined.Tune
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceSecondary)
                                .clickable { showCustomizeSheet = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Personalizza Viaggio",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        val canStart = totalSelectedPieces > 0
                        Button(
                            onClick = {
                                viewModel.startTrip(selectedQuantities.toMap())
                                selectedQuantities.clear()
                                onBack?.invoke()
                            },
                            enabled = canStart,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = tripAccent,
                                disabledContainerColor = tripAccent.copy(alpha = 0.35f)
                            ),
                            shape = CircleShape,
                            modifier = Modifier.height(40.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Work, contentDescription = null, tint = if (canStart) Color.White else Color.White.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                                Text("Parti", color = if (canStart) Color.White else Color.White.copy(alpha = 0.6f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Barra di Ricerca (come in armadio)
        AnimatedVisibility(
            visible = isSearchActive,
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
                if (viewModel.availableTags.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        viewModel.availableTags.forEach { tag ->
                            val isSel = filterTags.contains(tag)
                            Surface(
                                shape = CircleShape,
                                color = if (isSel) tripAccent else colors.islandBackground,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSel) tripAccent else colors.cardBorder
                                ),
                                tonalElevation = 6.dp,
                                shadowElevation = 8.dp,
                                modifier = Modifier.clickable {
                                    filterTags = if (isSel) {
                                        filterTags - tag
                                    } else {
                                        filterTags + tag
                                    }
                                }
                            ) {
                                Text(
                                    text = tag,
                                    color = if (isSel) Color.White else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colors.islandBackground,
                    border = BorderStroke(1.dp, tripAccent.copy(alpha = 0.5f)),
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
                            tint = tripAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Cerca nei capi...",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = ComposeTextStyle(
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(tripAccent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cancella",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                setSearchActiveState(false)
                                searchQuery = ""
                                filterTags = emptySet()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tripAccent),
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
    if (showCancelTripConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showCancelTripConfirmDialog = false },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Annullare il viaggio?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Tutti i capi in valigia torneranno all'istante nei rispettivi armadi di provenienza.", color = colors.textSecondary, fontSize = 14.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.cancelTrip()
                        showCancelTripConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE55353)),
                    shape = CircleShape
                ) { Text("Annulla viaggio", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCancelTripConfirmDialog = false }) { Text("Continua viaggio", color = colors.textPrimary) }
            }
        )
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = { Text("Uscire da Viaggio?", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = { Text("Puoi salvare la valigia preparata per continuare più tardi oppure annullare e scartare le selezioni.", color = colors.textSecondary, fontSize = 14.sp) },
            confirmButton = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            viewModel.savedTripSelections.clear()
                            viewModel.savedTripSelections.putAll(selectedQuantities)
                            showExitDialog = false
                            onBack?.invoke()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = tripAccent),
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) { Text("Salva e continua dopo", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp) }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            viewModel.savedTripSelections.clear()
                            selectedQuantities.clear()
                            showExitDialog = false
                            onBack?.invoke()
                        }) { Text("Scarta modifiche", color = Color(0xFFE55353), fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }

                        TextButton(onClick = { showExitDialog = false }) { Text("Continua", color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    }
                }
            },
            dismissButton = null
        )
    }

    if (showCustomizeSheet) {
        Dialog(
            onDismissRequest = { showCustomizeSheet = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.dialogBackground,
                border = BorderStroke(0.8.dp, colors.cardBorder),
                tonalElevation = 8.dp,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 660.dp)
                    .padding(vertical = 16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(tripAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Work,
                                    contentDescription = null,
                                    tint = tripAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Impostazioni Viaggio",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceSecondary)
                                .clickable { showCustomizeSheet = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Chiudi",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Sezione Durata Viaggio (One UI Grouped Card)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = colors.surfaceSecondary,
                            border = BorderStroke(0.6.dp, colors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = tripAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Imposta Durata Viaggio",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary
                                        )
                                    }
                                    Switch(
                                        checked = viewModel.tripDurationEnabled,
                                        onCheckedChange = { viewModel.tripDurationEnabled = it },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = tripAccent
                                        )
                                    )
                                }

                                if (viewModel.tripDurationEnabled) {
                                    // Segmented Switcher One UI
                                    Surface(
                                        shape = CircleShape,
                                        color = colors.dialogBackground,
                                        border = BorderStroke(0.6.dp, colors.cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(38.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            val isHours = !viewModel.tripUseExactEndTime
                                            Surface(
                                                shape = CircleShape,
                                                color = if (isHours) tripAccent else Color.Transparent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.tripUseExactEndTime = false }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "Per Ore",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isHours) Color.White else colors.textSecondary
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = CircleShape,
                                                color = if (!isHours) tripAccent else Color.Transparent,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .fillMaxHeight()
                                                    .clip(CircleShape)
                                                    .clickable { viewModel.tripUseExactEndTime = true }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = "Giorno e Ora",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (!isHours) Color.White else colors.textSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (!viewModel.tripUseExactEndTime) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = colors.dialogBackground,
                                            border = BorderStroke(0.5.dp, colors.cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { showTripDurationWheelPicker = true }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Icon(Icons.Outlined.Schedule, contentDescription = null, tint = tripAccent, modifier = Modifier.size(18.dp))
                                                    Text("Durata (Ore)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text("${viewModel.tripDurationHours} h", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = tripAccent)
                                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    } else {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.dialogBackground,
                                                border = BorderStroke(0.5.dp, colors.cardBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { showTripDatePicker = true }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, tint = tripAccent, modifier = Modifier.size(18.dp))
                                                        Text("Giorno di Ritorno", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text(viewModel.tripExactDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = tripAccent)
                                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(14.dp),
                                                color = colors.dialogBackground,
                                                border = BorderStroke(0.5.dp, colors.cardBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { showTripTimeWheelPicker = true }
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = tripAccent, modifier = Modifier.size(18.dp))
                                                        Text("Ora di Ritorno", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                        Text(
                                                            text = String.format(Locale.ROOT, "%02d:%02d", viewModel.tripExactHour, viewModel.tripExactMinute),
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = tripAccent
                                                        )
                                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text("Azione al termine del viaggio", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = colors.textSecondary)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TripEndAction.entries.forEach { action ->
                                val isSel = viewModel.tripEndAction == action
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSel) tripAccent.copy(alpha = 0.14f) else colors.surfaceSecondary,
                                    border = BorderStroke(0.9.dp, if (isSel) tripAccent else colors.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { viewModel.tripEndAction = action }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isSel) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = null,
                                            tint = if (isSel) tripAccent else colors.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = action.label,
                                            fontSize = 13.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        if (viewModel.tripEndAction == TripEndAction.GO_TO_CLOSET) {
                            var showClosetMenu by remember { mutableStateOf(false) }
                            val currentTarget = viewModel.tripTargetCloset ?: closets.firstOrNull() ?: "Armadio Principale"

                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = colors.surfaceSecondary,
                                    border = BorderStroke(0.6.dp, colors.cardBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { showClosetMenu = true }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Destinazione: $currentTarget", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tripAccent)
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = colors.textSecondary)
                                    }
                                }
                                DropdownMenu(
                                    expanded = showClosetMenu,
                                    onDismissRequest = { showClosetMenu = false },
                                    modifier = Modifier.background(colors.dialogBackground)
                                ) {
                                    closets.forEach { cl ->
                                        DropdownMenuItem(
                                            text = { Text(cl, color = if (cl == currentTarget) tripAccent else colors.textPrimary) },
                                            trailingIcon = {
                                                if (cl == currentTarget) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = tripAccent, modifier = Modifier.size(16.dp))
                                                }
                                            },
                                            onClick = {
                                                viewModel.tripTargetCloset = cl
                                                showClosetMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (viewModel.tripEndAction == TripEndAction.GO_TO_LAUNDRY) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surfaceSecondary,
                                border = BorderStroke(0.6.dp, colors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Opzioni Panni preconfigurate", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = tripAccent)
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = colors.dialogBackground,
                                        border = BorderStroke(0.5.dp, colors.cardBorder),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { showTripLaundryDurationWheelPicker = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = tripAccent, modifier = Modifier.size(16.dp))
                                                Text("Durata lavaggio", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
                                            }
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text("${viewModel.tripLaundryDurationHours} h", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tripAccent)
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = { showCustomizeSheet = false },
                        colors = ButtonDefaults.buttonColors(containerColor = tripAccent),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) { Text("Salva impostazioni", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            }
        }
    }

    if (showTripDurationWheelPicker) {
        SamsungTimeWheelPickerDialog(
            initialTime = LocalTime.of(viewModel.tripDurationHours.coerceIn(1, 23), 0),
            title = "Imposta durata (Ore)",
            onDismiss = { showTripDurationWheelPicker = false },
            onConfirm = { time ->
                viewModel.tripDurationHours = time.hour.coerceAtLeast(1)
                showTripDurationWheelPicker = false
            }
        )
    }

    if (showTripTimeWheelPicker) {
        SamsungTimeWheelPickerDialog(
            initialTime = LocalTime.of(viewModel.tripExactHour.coerceIn(0, 23), viewModel.tripExactMinute.coerceIn(0, 59)),
            title = "Imposta orario",
            onDismiss = { showTripTimeWheelPicker = false },
            onConfirm = { time ->
                viewModel.tripExactHour = time.hour
                viewModel.tripExactMinute = time.minute
                showTripTimeWheelPicker = false
            }
        )
    }

    if (showTripDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = viewModel.tripExactDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showTripDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        viewModel.tripExactDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                    showTripDatePicker = false
                }) { Text("OK", color = tripAccent) }
            },
            dismissButton = {
                TextButton(onClick = { showTripDatePicker = false }) { Text("Annulla", color = colors.textSecondary) }
            },
            colors = DatePickerDefaults.colors(containerColor = colors.dialogBackground)
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTripLaundryDurationWheelPicker) {
        SamsungTimeWheelPickerDialog(
            initialTime = LocalTime.of(viewModel.tripLaundryDurationHours.coerceIn(1, 23), 0),
            title = "Durata lavaggio (Ore)",
            onDismiss = { showTripLaundryDurationWheelPicker = false },
            onConfirm = { time ->
                viewModel.tripLaundryDurationHours = time.hour.coerceAtLeast(1)
                showTripLaundryDurationWheelPicker = false
            }
        )
    }
}
