package com.example.closet.ui.screens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.closet.ui.viewmodel.ClosetViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// =========================================================================
// SLIDER A SEGMENTI ONE UI 9 CON ANIMAZIONE A MOLLA
// =========================================================================

@Composable
fun OneUISegmentedSlider(
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean = true,
    height: Dp = 46.dp,
    onSelectIndex: (Int) -> Unit
) {
    val colors = LocalOneUIColors.current
    val density = LocalDensity.current
    val safeIndex = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))

    var containerWidthPx by remember { mutableFloatStateOf(0f) }

    val animatedIndex by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "segmentedSliderThumbAnim"
    )

    val thumbPadding = 3.dp
    val thumbPaddingPx = with(density) { thumbPadding.toPx() }
    val segmentCount = options.size.coerceAtLeast(1)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (colors.isDark) Color(0xFF161A22) else Color(0xFFE9ECF2),
        border = BorderStroke(0.5.dp, colors.cardBorder),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                alpha = if (enabled) 1f else 0.38f
            }
            .onGloballyPositioned { coords ->
                containerWidthPx = coords.size.width.toFloat()
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(options) {
                            detectTapGestures { offset ->
                                if (size.width > 0) {
                                    val segmentWidth = size.width / segmentCount.toFloat()
                                    val tappedIndex = (offset.x / segmentWidth).toInt().coerceIn(0, segmentCount - 1)
                                    onSelectIndex(tappedIndex)
                                }
                            }
                        }
                        .pointerInput(options) {
                            detectHorizontalDragGestures { change, _ ->
                                change.consume()
                                if (size.width > 0) {
                                    val segmentWidth = size.width / segmentCount.toFloat()
                                    val draggedIndex = (change.position.x / segmentWidth).toInt().coerceIn(0, segmentCount - 1)
                                    if (draggedIndex != safeIndex) {
                                        onSelectIndex(draggedIndex)
                                    }
                                }
                            }
                        }
                } else Modifier
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(thumbPadding)
        ) {
            val netWidthPx = (containerWidthPx - thumbPaddingPx * 2).coerceAtLeast(1f)
            val segmentWidthPx = netWidthPx / segmentCount.toFloat()
            val thumbWidthDp = with(density) { segmentWidthPx.toDp() }
            val thumbOffsetXDp = with(density) { (animatedIndex * segmentWidthPx).toDp() }

            // Pillola/Cursore mobile con animazione a molla
            if (containerWidthPx > 0f) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (colors.isDark) Color(0xFF282D37) else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (enabled) colors.accent.copy(alpha = 0.5f) else Color.Transparent
                    ),
                    shadowElevation = if (enabled) 3.dp else 0.dp,
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .offset(x = thumbOffsetXDp)
                        .width(thumbWidthDp)
                        .fillMaxHeight()
                ) {}
            }

            // Etichette di testo delle opzioni
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                options.forEachIndexed { index, title ->
                    val isSelected = index == safeIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = title,
                            color = when {
                                !enabled -> colors.textMuted
                                isSelected -> if (colors.isDark) Color.White else colors.accent
                                else -> colors.textSecondary
                            },
                            fontSize = if (options.size > 2) 11.5.sp else 13.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected && enabled) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// DIALOG CONFIGURAZIONE DELLA HOME
// =========================================================================

@Composable
fun HomeOptionsDialog(
    viewModel: ClosetViewModel,
    onDismiss: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val currentMode = viewModel.homeLayoutMode
    val isPaged = currentMode == HomeLayoutMode.PAGED

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.dialogBackground,
                border = BorderStroke(0.5.dp, colors.cardBorder),
                tonalElevation = 8.dp,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Header con Titolo e tasto Chiusura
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
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesomeMosaic,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Opzioni home",
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Chiudi",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    // 1. SELETTORE MODALITÀ SCHERMATA (Scorrimento continuo vs A pagine)
                    HomeOptionSection(
                        icon = Icons.Outlined.Layers,
                        title = "Modalità schermata"
                    ) {
                        val modeOptions = listOf("Scorrimento continuo", "A pagine")
                        val selectedModeIndex = if (currentMode == HomeLayoutMode.INFINITE_SCROLL) 0 else 1
                        OneUISegmentedSlider(
                            options = modeOptions,
                            selectedIndex = selectedModeIndex,
                            enabled = true,
                            onSelectIndex = { index ->
                                val newMode = if (index == 0) HomeLayoutMode.INFINITE_SCROLL else HomeLayoutMode.PAGED
                                viewModel.updateHomeLayoutMode(newMode)
                            }
                        )
                    }

                    // 2. OPZIONI PERSONALIZZAZIONE PAGINE (Inutilizzabili e scurite se scorrimento continuo)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = if (isPaged) 1f else 0.38f
                            },
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // VISUALIZZAZIONE INDICATORE PAGINE (Non visibile, Solo in movimento, Sempre visibile)
                        HomeOptionSection(
                            icon = Icons.Outlined.Visibility,
                            title = "Indicatore pagine"
                        ) {
                            val visibilityOptions = listOf("Non visibile", "Solo in\nmovimento", "Sempre\nvisibile")
                            val selectedVisIndex = when (viewModel.homePageIndicatorVisibility) {
                                PageIndicatorVisibility.NEVER -> 0
                                PageIndicatorVisibility.ON_SCROLL -> 1
                                PageIndicatorVisibility.ALWAYS -> 2
                            }
                            OneUISegmentedSlider(
                                options = visibilityOptions,
                                selectedIndex = selectedVisIndex,
                                enabled = isPaged,
                                height = 48.dp,
                                onSelectIndex = { index ->
                                    val vis = when (index) {
                                        0 -> PageIndicatorVisibility.NEVER
                                        2 -> PageIndicatorVisibility.ALWAYS
                                        else -> PageIndicatorVisibility.ON_SCROLL
                                    }
                                    viewModel.updateHomePageIndicatorVisibility(vis)
                                }
                            )
                        }

                        // POSIZIONE INDICATORE (Sinistra, Destra)
                        HomeOptionSection(
                            icon = Icons.Outlined.ViewSidebar,
                            title = "Posizione indicatore"
                        ) {
                            val positionOptions = listOf("Sinistra", "Destra")
                            val selectedPosIndex = if (viewModel.homePageIndicatorPosition == PageIndicatorPosition.LEFT) 0 else 1
                            OneUISegmentedSlider(
                                options = positionOptions,
                                selectedIndex = selectedPosIndex,
                                enabled = isPaged,
                                onSelectIndex = { index ->
                                    val pos = if (index == 0) PageIndicatorPosition.LEFT else PageIndicatorPosition.RIGHT
                                    viewModel.updateHomePageIndicatorPosition(pos)
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    // Bottone di Chiusura
                    Surface(
                        shape = CircleShape,
                        color = colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Fine",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeOptionSection(
    icon: ImageVector,
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalOneUIColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        content()
    }
}

// =========================================================================
// INDICATORE VERTICALE DELLE PAGINE A LATO DELLO SCHERMO (STILE ONE UI / iOS)
// =========================================================================

@Composable
fun HomePageIndicator(
    pageCount: Int,
    currentPage: Int,
    visibility: PageIndicatorVisibility,
    position: PageIndicatorPosition,
    isScrollInProgress: Boolean,
    isEditMode: Boolean,
    isDragging: Boolean = false,
    bottomOffset: androidx.compose.ui.unit.Dp = 76.dp,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onPageClick: (Int) -> Unit = {}
) {
    if (pageCount <= 1 || visibility == PageIndicatorVisibility.NEVER) return

    val colors = LocalOneUIColors.current
    var isVisibleByScroll by remember { mutableStateOf(false) }

    LaunchedEffect(isScrollInProgress, isDragging) {
        if (isScrollInProgress || isDragging) {
            isVisibleByScroll = true
        } else {
            delay(1200)
            isVisibleByScroll = false
        }
    }

    val targetAlpha = when (visibility) {
        PageIndicatorVisibility.NEVER -> 0f
        PageIndicatorVisibility.ALWAYS -> 1f
        PageIndicatorVisibility.ON_SCROLL -> if (isVisibleByScroll || isEditMode || isDragging) 1f else 0f
    }

    val animatedAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = tween(280),
        label = "pageIndicatorFade"
    )

    if (animatedAlpha <= 0.01f && !isDragging) return

    when (position) {
        PageIndicatorPosition.RIGHT, PageIndicatorPosition.LEFT -> {
            // INDICATORE VERTICALE LATERALE (centrato nello spazio di 16 dp tra i widget e il bordo dello schermo)
            val isRight = position == PageIndicatorPosition.RIGHT
            val sideMargin = 16.dp

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = animatedAlpha },
                contentAlignment = if (isRight) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                // Fascia laterale di 16 dp: l'indicatore è perfettamente centrato in questo spazio
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(sideMargin),
                    contentAlignment = Alignment.Center
                ) {
                    val surfaceScale by animateFloatAsState(
                        targetValue = if (isDragging) 1.15f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "indicatorSurfaceScale"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDragging) colors.islandBackground else (if (colors.isDark) Color(0x33000000) else Color(0x1F000000)),
                        border = if (isDragging) BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f)) else null,
                        tonalElevation = if (isDragging) 4.dp else 0.dp,
                        shadowElevation = if (isDragging) 6.dp else 0.dp,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = surfaceScale
                                scaleY = surfaceScale
                            }
                            .pointerInput(pageCount) {
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        isVisibleByScroll = true
                                        onDragStart()
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        change.consume()
                                        onDragDelta(dragAmount)
                                    },
                                    onDragEnd = { onDragEnd() },
                                    onDragCancel = { onDragCancel() }
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            for (i in 0 until pageCount) {
                                val isSelected = i == currentPage
                                val pillHeight by animateFloatAsState(
                                    targetValue = if (isSelected) (if (isDragging) 22f else 18f) else 5f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "pillHeight_$i"
                                )
                                val pillWidth by animateFloatAsState(
                                    targetValue = if (isDragging && isSelected) 5f else 3.5f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    label = "pillWidth_$i"
                                )

                                Box(
                                    modifier = Modifier
                                        .width(pillWidth.dp)
                                        .height(pillHeight.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isSelected) colors.accent
                                            else colors.textSecondary.copy(alpha = if (colors.isDark) 0.45f else 0.35f)
                                        )
                                        .clickable { onPageClick(i) }
                                )
                            }
                        }
                    }
                }

                // Badge pagina fluttuante posizionato verso l'interno dello schermo durante il drag
                AnimatedVisibility(
                    visible = isDragging,
                    enter = fadeIn(tween(150)) + scaleIn(spring(stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut(tween(150)) + scaleOut(spring(stiffness = Spring.StiffnessMediumLow)),
                    modifier = Modifier
                        .align(if (isRight) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(
                            end = if (isRight) sideMargin + 6.dp else 0.dp,
                            start = if (!isRight) sideMargin + 6.dp else 0.dp
                        )
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.islandBackground,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)),
                        shadowElevation = 8.dp,
                        tonalElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "${currentPage + 1}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                color = colors.accent
                            )
                            Text(
                                text = "/ $pageCount",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VerticalPageIndicator(
    pageCount: Int,
    currentPage: Int,
    visibility: PageIndicatorVisibility,
    position: PageIndicatorPosition,
    isScrollInProgress: Boolean,
    isEditMode: Boolean,
    isDragging: Boolean = false,
    bottomOffset: androidx.compose.ui.unit.Dp = 76.dp,
    onDragStart: () -> Unit = {},
    onDragDelta: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {},
    onPageClick: (Int) -> Unit = {}
) = HomePageIndicator(
    pageCount, currentPage, visibility, position, isScrollInProgress, isEditMode, isDragging,
    bottomOffset, onDragStart, onDragDelta, onDragEnd, onDragCancel, onPageClick
)

// =========================================================================
// MENU DI GESTIONE PAGINE DELLA HOME (ANTEPRIMA, ORDINE ED ELIMINAZIONE)
// =========================================================================

private data class HomePagePreviewEntry(
    val stableKey: String,
    val originalPageIndex: Int,
    val widgets: List<PlacedWidget>,
    val isCurrentViewed: Boolean
)

@Composable
fun HomePageManagerDialog(
    viewModel: ClosetViewModel,
    currentPage: Int,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalOneUIColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val wheelHapticsEnabled = LocalWheelHapticsEnabled.current
    val wheelHapticIntensity = LocalWheelHapticIntensity.current
    val coroutineScope = rememberCoroutineScope()

    val maxRows = viewModel.homeMaxRowsPerPage.coerceIn(4, 8)
    val totalPages = viewModel.getOccupiedHomePageCount()
    val allWidgets = viewModel.homeWidgets.toList()

    var activePageIdx by remember(currentPage, totalPages) {
        mutableIntStateOf(currentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0)))
    }
    var pendingDeletePage by remember { mutableStateOf<Int?>(null) }

    val gridState = rememberLazyGridState()
    val workingPages = remember { mutableStateListOf<HomePagePreviewEntry>() }

    var draggedPageKey by remember { mutableStateOf<String?>(null) }
    var dragInitialIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedX by remember { mutableFloatStateOf(0f) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }
    var dragFingerViewportY by remember { mutableFloatStateOf(0f) }
    var viewportHeightPx by remember { mutableFloatStateOf(0f) }
    var gridTopRootY by remember { mutableFloatStateOf(0f) }
    var cellTotalWidthPx by remember { mutableFloatStateOf(0f) }
    var cellTotalHeightPx by remember { mutableFloatStateOf(0f) }

    var settlingPageKey by remember { mutableStateOf<String?>(null) }
    val settleOffset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    LaunchedEffect(allWidgets, totalPages, maxRows, activePageIdx, draggedPageKey) {
        if (draggedPageKey == null) {
            val fresh = (0 until totalPages).map { pageIdx ->
                val startRow = pageIdx * maxRows
                val endRow = startRow + maxRows
                val pageWidgets = allWidgets.filter { w ->
                    w.gridRow.coerceAtLeast(0) in startRow until endRow
                }
                val preservedKey = if (workingPages.size == totalPages) {
                    workingPages[pageIdx].stableKey
                } else {
                    "home_page_slot_$pageIdx"
                }
                HomePagePreviewEntry(
                    stableKey = preservedKey,
                    originalPageIndex = pageIdx,
                    widgets = pageWidgets,
                    isCurrentViewed = (pageIdx == activePageIdx)
                )
            }
            workingPages.clear()
            workingPages.addAll(fresh)
        }
    }

    fun computeTargetAndOffset(curIdx: Int): Pair<Int, Offset> {
        if (dragInitialIndex == -1 || cellTotalHeightPx <= 0f || cellTotalWidthPx <= 0f || workingPages.isEmpty()) {
            return curIdx to Offset.Zero
        }
        val count = workingPages.size
        val dragInitialRow = dragInitialIndex / 2
        val dragInitialCol = dragInitialIndex % 2
        val curRow = curIdx / 2
        val curCol = curIdx % 2
        val maxRow = (count - 1) / 2

        val minAllowedY = (0 - dragInitialRow) * cellTotalHeightPx - cellTotalHeightPx * 0.35f
        val maxAllowedY = (maxRow - dragInitialRow) * cellTotalHeightPx + cellTotalHeightPx * 0.35f
        val effectiveY = dragAccumulatedY.coerceIn(minAllowedY, maxAllowedY)

        val minAllowedX = (0 - dragInitialCol) * cellTotalWidthPx - cellTotalWidthPx * 0.35f
        val maxAllowedX = (1 - dragInitialCol) * cellTotalWidthPx + cellTotalWidthPx * 0.35f
        val effectiveX = dragAccumulatedX.coerceIn(minAllowedX, maxAllowedX)

        val targetRow = (dragInitialRow + (effectiveY / cellTotalHeightPx).roundToInt()).coerceIn(0, maxRow)
        val targetCol = (dragInitialCol + (effectiveX / cellTotalWidthPx).roundToInt()).coerceIn(0, 1)
        val targetIdx = (targetRow * 2 + targetCol).coerceIn(0, count - 1)

        val tx = effectiveX - (curCol - dragInitialCol) * cellTotalWidthPx
        val ty = effectiveY - (curRow - dragInitialRow) * cellTotalHeightPx
        return targetIdx to Offset(tx, ty)
    }

    // Auto-scroll continuo durante il trascinamento vicino ai bordi superiore/inferiore
    LaunchedEffect(draggedPageKey) {
        if (draggedPageKey == null) return@LaunchedEffect
        val scrollEdgePx = with(density) { 64.dp.toPx() }
        val maxScrollStepPx = with(density) { 10.dp.toPx() }

        while (draggedPageKey != null) {
            if (viewportHeightPx > 0f && scrollEdgePx > 0f) {
                val fingerY = dragFingerViewportY
                val topZone = scrollEdgePx
                val bottomZone = viewportHeightPx - scrollEdgePx

                val scrollDelta = when {
                    fingerY in 0f..topZone && gridState.canScrollBackward -> {
                        val factor = ((topZone - fingerY) / topZone).coerceIn(0.2f, 1f)
                        -maxScrollStepPx * factor
                    }
                    fingerY > bottomZone && gridState.canScrollForward -> {
                        val factor = ((fingerY - bottomZone) / scrollEdgePx).coerceIn(0.2f, 1f)
                        maxScrollStepPx * factor
                    }
                    else -> 0f
                }

                if (scrollDelta != 0f) {
                    val consumed = gridState.scrollBy(scrollDelta)
                    if (consumed != 0f) {
                        dragAccumulatedY += consumed
                        val curKey = draggedPageKey
                        val curIdx = if (curKey != null) workingPages.indexOfFirst { it.stableKey == curKey } else -1
                        if (curIdx != -1) {
                            val (targetIdx, _) = computeTargetAndOffset(curIdx)
                            if (targetIdx != curIdx) {
                                val moved = workingPages.removeAt(curIdx)
                                workingPages.add(targetIdx, moved)
                                if (wheelHapticsEnabled) {
                                    performCustomTickHaptic(view.context, view, wheelHapticIntensity)
                                }
                            }
                        }
                    }
                }
            }
            delay(16)
        }
    }

    fun finishDrag(key: String) {
        val curIdx = workingPages.indexOfFirst { it.stableKey == key }
        val (_, residual) = if (curIdx != -1) computeTargetAndOffset(curIdx) else (0 to Offset.Zero)

        val finalOrder = workingPages.map { it.originalPageIndex }
        val hasMoved = finalOrder.indices.any { finalOrder[it] != it }
        if (hasMoved) {
            val newCurrentIdx = workingPages.indexOfFirst { it.isCurrentViewed }
                .takeIf { it != -1 } ?: activePageIdx.coerceIn(0, (workingPages.size - 1).coerceAtLeast(0))
            val updatedWorking = workingPages.mapIndexed { newIdx, entry ->
                val rowShift = (newIdx - entry.originalPageIndex) * maxRows
                entry.copy(
                    originalPageIndex = newIdx,
                    widgets = entry.widgets.map { w -> w.copy(gridRow = w.gridRow + rowShift) }
                )
            }
            workingPages.clear()
            workingPages.addAll(updatedWorking)
            activePageIdx = newCurrentIdx
            viewModel.reorderHomePages(finalOrder)
            onJumpToPage(newCurrentIdx)
        }

        draggedPageKey = null
        dragInitialIndex = -1
        dragAccumulatedX = 0f
        dragAccumulatedY = 0f
        dragFingerViewportY = 0f

        if (abs(residual.x) > 0.5f || abs(residual.y) > 0.5f) {
            settlingPageKey = key
            coroutineScope.launch {
                settleOffset.snapTo(residual)
                settleOffset.animateTo(
                    targetValue = Offset.Zero,
                    animationSpec = spring(
                        stiffness = Spring.StiffnessMedium,
                        dampingRatio = Spring.DampingRatioNoBouncy
                    )
                )
                if (settlingPageKey == key) {
                    settlingPageKey = null
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.dialogBackground,
                border = BorderStroke(0.5.dp, colors.cardBorder),
                tonalElevation = 8.dp,
                shadowElevation = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .wrapContentHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header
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
                                    .background(colors.accentContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = "Gestione pagine",
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Chiudi",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    // Griglia fluida a 2 colonne con riordino Drag & Drop stile Armadio
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        state = gridState,
                        userScrollEnabled = draggedPageKey == null,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .onGloballyPositioned { coords ->
                                gridTopRootY = coords.localToRoot(Offset.Zero).y
                            }
                            .onSizeChanged { size ->
                                viewportHeightPx = size.height.toFloat()
                            }
                    ) {
                        itemsIndexed(
                            items = workingPages,
                            key = { _, entry -> entry.stableKey }
                        ) { index, entry ->
                            val isDragged = (draggedPageKey == entry.stableKey)
                            val isSettling = (settlingPageKey == entry.stableKey)
                            val currentScale by animateFloatAsState(
                                targetValue = if (isDragged) 1.06f else 1f,
                                animationSpec = spring(
                                    stiffness = Spring.StiffnessMediumLow,
                                    dampingRatio = Spring.DampingRatioNoBouncy
                                ),
                                label = "pageGridScale"
                            )
                            var itemRootY by remember { mutableFloatStateOf(0f) }

                            val animModifier = if (isDragged || isSettling) {
                                Modifier
                            } else {
                                Modifier.animateItem(
                                    fadeInSpec = null,
                                    fadeOutSpec = null,
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow,
                                        dampingRatio = Spring.DampingRatioNoBouncy
                                    )
                                )
                            }

                            Box(
                                modifier = animModifier
                                    .zIndex(
                                        when {
                                            isDragged -> 100f
                                            isSettling -> 50f
                                            else -> 1f
                                        }
                                    )
                                    .onGloballyPositioned { coords ->
                                        itemRootY = coords.localToRoot(Offset.Zero).y
                                    }
                                    .onSizeChanged { size ->
                                        if (size.width > 0 && size.height > 0) {
                                            val spacingPx = with(density) { 12.dp.toPx() }
                                            cellTotalWidthPx = size.width.toFloat() + spacingPx
                                            cellTotalHeightPx = size.height.toFloat() + spacingPx
                                        }
                                    }
                                    .then(
                                        if (workingPages.size > 1) {
                                            Modifier.pointerInput(entry.stableKey) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = { offset ->
                                                        settlingPageKey = null
                                                        draggedPageKey = entry.stableKey
                                                        dragInitialIndex = workingPages.indexOfFirst { it.stableKey == entry.stableKey }
                                                        dragAccumulatedX = 0f
                                                        dragAccumulatedY = 0f
                                                        dragFingerViewportY = (itemRootY - gridTopRootY) + offset.y
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDrag = { change, dragAmount ->
                                                        change.consume()
                                                        dragAccumulatedX += dragAmount.x
                                                        dragAccumulatedY += dragAmount.y
                                                        dragFingerViewportY += dragAmount.y

                                                        val curIdx = workingPages.indexOfFirst { it.stableKey == entry.stableKey }
                                                        if (curIdx != -1) {
                                                            val (targetIdx, _) = computeTargetAndOffset(curIdx)
                                                            if (targetIdx != curIdx) {
                                                                val moved = workingPages.removeAt(curIdx)
                                                                workingPages.add(targetIdx, moved)
                                                                if (wheelHapticsEnabled) {
                                                                    performCustomTickHaptic(view.context, view, wheelHapticIntensity)
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        finishDrag(entry.stableKey)
                                                    },
                                                    onDragCancel = {
                                                        finishDrag(entry.stableKey)
                                                    }
                                                )
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .graphicsLayer {
                                        scaleX = currentScale
                                        scaleY = currentScale
                                        when {
                                            isDragged -> {
                                                val curIdx = workingPages.indexOfFirst { it.stableKey == entry.stableKey }
                                                val (_, offset) = if (curIdx != -1) computeTargetAndOffset(curIdx) else (0 to Offset.Zero)
                                                translationX = offset.x
                                                translationY = offset.y
                                                shadowElevation = 24f
                                            }
                                            isSettling -> {
                                                translationX = settleOffset.value.x
                                                translationY = settleOffset.value.y
                                                shadowElevation = 12f
                                            }
                                            else -> {
                                                translationX = 0f
                                                translationY = 0f
                                                shadowElevation = 0f
                                            }
                                        }
                                    }
                            ) {
                                HomePagePreviewCard(
                                    pageIndex = index,
                                    sourcePageIndex = entry.originalPageIndex,
                                    totalPages = workingPages.size,
                                    maxRows = maxRows,
                                    pageWidgets = entry.widgets,
                                    isCurrent = entry.isCurrentViewed,
                                    isDragging = isDragged,
                                    useDistinctColors = viewModel.useDistinctFunctionColors,
                                    onSelectPage = {
                                        if (draggedPageKey == null) {
                                            onJumpToPage(entry.originalPageIndex)
                                            onDismiss()
                                        }
                                    },
                                    onDeleteClick = {
                                        if (draggedPageKey == null && totalPages > 1) {
                                            val deleteIdx = entry.originalPageIndex
                                            if (entry.widgets.isEmpty()) {
                                                viewModel.deleteHomePage(deleteIdx)
                                                val nextTotal = (totalPages - 1).coerceAtLeast(1)
                                                val nextPage = when {
                                                    activePageIdx == deleteIdx -> deleteIdx.coerceIn(0, nextTotal - 1)
                                                    activePageIdx > deleteIdx -> (activePageIdx - 1).coerceIn(0, nextTotal - 1)
                                                    else -> activePageIdx.coerceIn(0, nextTotal - 1)
                                                }
                                                activePageIdx = nextPage
                                                onJumpToPage(nextPage)
                                            } else {
                                                pendingDeletePage = deleteIdx
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = colors.cardBorder)

                    // Bottone Fine
                    Surface(
                        shape = CircleShape,
                        color = colors.accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Fine",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val deleteTarget = pendingDeletePage
    if (deleteTarget != null) {
        val startRow = deleteTarget * maxRows
        val endRow = startRow + maxRows
        val widgetsCount = allWidgets.count { it.gridRow.coerceAtLeast(0) in startRow until endRow }

        AlertDialog(
            onDismissRequest = { pendingDeletePage = null },
            containerColor = colors.dialogBackground,
            shape = RoundedCornerShape(26.dp),
            title = {
                Text(
                    text = "Eliminare Pagina ${deleteTarget + 1}?",
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (widgetsCount == 1) {
                        "Questa pagina contiene 1 widget. Eliminandola verrà rimosso anche il widget e le pagine successive scorreranno indietro."
                    } else {
                        "Questa pagina contiene $widgetsCount widget. Eliminandola verranno rimossi anche i suoi widget e le pagine successive scorreranno indietro."
                    },
                    color = colors.textSecondary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteHomePage(deleteTarget)
                        val nextTotal = (totalPages - 1).coerceAtLeast(1)
                        val nextPage = when {
                            activePageIdx == deleteTarget -> deleteTarget.coerceIn(0, nextTotal - 1)
                            activePageIdx > deleteTarget -> (activePageIdx - 1).coerceIn(0, nextTotal - 1)
                            else -> activePageIdx.coerceIn(0, nextTotal - 1)
                        }
                        activePageIdx = nextPage
                        onJumpToPage(nextPage)
                        pendingDeletePage = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE55353)),
                    shape = CircleShape
                ) {
                    Text("Elimina", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePage = null }) {
                    Text("Annulla", color = colors.textPrimary)
                }
            }
        )
    }
}

@Composable
private fun HomePagePreviewCard(
    pageIndex: Int,
    sourcePageIndex: Int,
    totalPages: Int,
    maxRows: Int,
    pageWidgets: List<PlacedWidget>,
    isCurrent: Boolean,
    isDragging: Boolean,
    useDistinctColors: Boolean,
    onSelectPage: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalOneUIColors.current
    val startRow = sourcePageIndex * maxRows
    val deleteEnabled = totalPages > 1
    val borderColor by animateColorAsState(
        targetValue = when {
            isDragging -> colors.accent
            else -> colors.cardBorder
        },
        animationSpec = tween(160),
        label = "homePageCardBorder"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceSecondary,
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 0.7.dp,
            color = borderColor
        ),
        tonalElevation = if (isDragging) 6.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelectPage)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Intestazione compatta: Pagina X + Elimina in alto a destra
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Pagina ${pageIndex + 1}",
                        color = if (isDragging) colors.accent else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (deleteEnabled) Color(0xFFE55353).copy(alpha = 0.14f) else Color.Transparent,
                    border = BorderStroke(
                        0.6.dp,
                        if (deleteEnabled) Color(0xFFE55353).copy(alpha = 0.45f) else colors.cardBorder.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable(enabled = deleteEnabled, onClick = onDeleteClick)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Elimina pagina",
                            tint = if (deleteEnabled) Color(0xFFE55353) else colors.textMuted,
                            modifier = Modifier.size(14.5.dp)
                        )
                    }
                }
            }

            // Anteprima schematica griglia 4 x maxRows
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (colors.isDark) Color(0xFF0E1117) else Color(0xFFF3F5FA),
                border = BorderStroke(0.5.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(142.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                ) {
                    val gridGap = 4.dp
                    val cellW = (maxWidth - gridGap * 3) / 4f
                    val cellH = (maxHeight - gridGap * (maxRows - 1)) / maxRows.toFloat()

                    // Traccia leggera delle celle vuote
                    for (r in 0 until maxRows) {
                        for (c in 0 until 4) {
                            Box(
                                modifier = Modifier
                                    .offset(
                                        x = (cellW + gridGap) * c,
                                        y = (cellH + gridGap) * r
                                    )
                                    .size(width = cellW, height = cellH)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(
                                        if (colors.isDark) Color.White.copy(alpha = 0.03f)
                                        else Color.Black.copy(alpha = 0.03f)
                                    )
                            )
                        }
                    }

                    // Mini widget posizionati
                    pageWidgets.forEach { widget ->
                        val localR = (widget.gridRow - startRow).coerceIn(0, maxRows - 1)
                        val safeCol = widget.gridCol.coerceIn(0, 3)
                        val rSpan = widget.type.rowSpan.coerceIn(1, maxRows - localR)
                        val cSpan = widget.type.colSpan.coerceIn(1, 4 - safeCol)
                        val wWidth = cellW * cSpan + gridGap * (cSpan - 1)
                        val wHeight = cellH * rSpan + gridGap * (rSpan - 1)
                        val previewColor = getHomePagePreviewWidgetColor(widget.type, useDistinctColors, colors.accent)
                        val previewIcon = getHomePagePreviewWidgetIcon(widget.type)

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = previewColor.copy(alpha = if (colors.isDark) 0.28f else 0.20f),
                            border = BorderStroke(0.8.dp, previewColor.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .offset(
                                    x = (cellW + gridGap) * safeCol,
                                    y = (cellH + gridGap) * localR
                                )
                                .size(width = wWidth, height = wHeight)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = previewIcon,
                                    contentDescription = widget.type.title,
                                    tint = previewColor,
                                    modifier = Modifier.size(if (rSpan >= 2 && cSpan >= 2) 15.dp else 11.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getHomePagePreviewWidgetColor(
    type: WidgetType,
    useDistinctColors: Boolean,
    defaultAccent: Color
): Color {
    if (!useDistinctColors) return defaultAccent
    return when (type) {
        WidgetType.CALENDAR_TODAY_1X1,
        WidgetType.CALENDAR_TODAY_2X1,
        WidgetType.CALENDAR_TODAY_2X2,
        WidgetType.CALENDAR_MONTH_2X2,
        WidgetType.CALENDAR_AGENDA_4X2,
        WidgetType.CALENDAR_ADD_EVENT_1X1,
        WidgetType.CALENDAR_ADD_EVENT_1X2,
        WidgetType.FUNCTION_CALENDAR_1X1 -> Color(0xFF388AF6)

        WidgetType.WARDROBE_COUNT_1X1,
        WidgetType.WARDROBE_COUNT_1X2,
        WidgetType.WARDROBE_COUNT_2X2,
        WidgetType.WARDROBE_COUNT_2X4,
        WidgetType.WARDROBE_LIST_1X4,
        WidgetType.WARDROBE_LIST_2X2,
        WidgetType.WARDROBE_LIST_2X4,
        WidgetType.WARDROBE_SEARCH_1X1,
        WidgetType.WARDROBE_SEARCH_1X2,
        WidgetType.WARDROBE_ADD_ITEM_1X1,
        WidgetType.WARDROBE_ADD_ITEM_1X2,
        WidgetType.WARDROBE_ADD_ITEM_2X2 -> Color(0xFF14B8A6)

        WidgetType.FUNCTION_PHOTO_1X1,
        WidgetType.FUNCTION_PHOTO_2X2,
        WidgetType.FUNCTION_PHOTO_2X4 -> Color(0xFF53B5A2)

        WidgetType.FUNCTION_MOVE_1X1,
        WidgetType.FUNCTION_MOVE_1X2,
        WidgetType.FUNCTION_MOVE_2X2 -> Color(0xFF10B981)

        WidgetType.FUNCTION_LAUNDRY_1X1,
        WidgetType.FUNCTION_LAUNDRY_1X2,
        WidgetType.FUNCTION_LAUNDRY_2X2,
        WidgetType.FUNCTION_LAUNDRY_2X4 -> Color(0xFFEF4444)

        WidgetType.FUNCTION_TRIP_1X1,
        WidgetType.FUNCTION_TRIP_1X2,
        WidgetType.FUNCTION_TRIP_2X2,
        WidgetType.FUNCTION_TRIP_2X4 -> Color(0xFF8B5CF6)

        WidgetType.FUNCTION_TRANSFERS_1X1,
        WidgetType.FUNCTION_TRANSFERS_1X2,
        WidgetType.FUNCTION_TRANSFERS_2X2 -> Color(0xFFF97316)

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
        WidgetType.UTILITY_LEVEL_2X4,
        WidgetType.FUNCTION_TOOLS_1X1 -> Color(0xFFEAB308)

        else -> defaultAccent
    }
}

private fun getHomePagePreviewWidgetIcon(type: WidgetType): ImageVector = when (type) {
    WidgetType.CALENDAR_TODAY_1X1,
    WidgetType.CALENDAR_TODAY_2X1,
    WidgetType.CALENDAR_TODAY_2X2,
    WidgetType.CALENDAR_MONTH_2X2,
    WidgetType.CALENDAR_AGENDA_4X2,
    WidgetType.CALENDAR_ADD_EVENT_1X1,
    WidgetType.CALENDAR_ADD_EVENT_1X2,
    WidgetType.FUNCTION_CALENDAR_1X1 -> Icons.Outlined.CalendarMonth

    WidgetType.WARDROBE_COUNT_1X1,
    WidgetType.WARDROBE_COUNT_1X2,
    WidgetType.WARDROBE_COUNT_2X2,
    WidgetType.WARDROBE_COUNT_2X4,
    WidgetType.WARDROBE_LIST_1X4,
    WidgetType.WARDROBE_LIST_2X2,
    WidgetType.WARDROBE_LIST_2X4,
    WidgetType.WARDROBE_SEARCH_1X1,
    WidgetType.WARDROBE_SEARCH_1X2,
    WidgetType.WARDROBE_ADD_ITEM_1X1,
    WidgetType.WARDROBE_ADD_ITEM_1X2,
    WidgetType.WARDROBE_ADD_ITEM_2X2 -> Icons.Outlined.Checkroom

    WidgetType.FUNCTION_PHOTO_1X1,
    WidgetType.FUNCTION_PHOTO_2X2,
    WidgetType.FUNCTION_PHOTO_2X4 -> Icons.Outlined.CameraAlt

    WidgetType.FUNCTION_MOVE_1X1,
    WidgetType.FUNCTION_MOVE_1X2,
    WidgetType.FUNCTION_MOVE_2X2 -> Icons.Outlined.SyncAlt

    WidgetType.FUNCTION_LAUNDRY_1X1,
    WidgetType.FUNCTION_LAUNDRY_1X2,
    WidgetType.FUNCTION_LAUNDRY_2X2,
    WidgetType.FUNCTION_LAUNDRY_2X4 -> Icons.Outlined.LocalLaundryService

    WidgetType.FUNCTION_TRIP_1X1,
    WidgetType.FUNCTION_TRIP_1X2,
    WidgetType.FUNCTION_TRIP_2X2,
    WidgetType.FUNCTION_TRIP_2X4 -> Icons.Outlined.Work

    WidgetType.FUNCTION_TRANSFERS_1X1,
    WidgetType.FUNCTION_TRANSFERS_1X2,
    WidgetType.FUNCTION_TRANSFERS_2X2 -> Icons.Outlined.History

    WidgetType.UTILITY_TORCH_1X1,
    WidgetType.UTILITY_TORCH_1X2,
    WidgetType.UTILITY_TORCH_2X2 -> Icons.Outlined.FlashlightOn

    WidgetType.UTILITY_COMPASS_1X1,
    WidgetType.UTILITY_COMPASS_1X2,
    WidgetType.UTILITY_COMPASS_2X2,
    WidgetType.UTILITY_COMPASS_2X4 -> Icons.Outlined.Explore

    WidgetType.UTILITY_LEVEL_1X1,
    WidgetType.UTILITY_LEVEL_1X2,
    WidgetType.UTILITY_LEVEL_2X2,
    WidgetType.UTILITY_LEVEL_2X4 -> Icons.Outlined.Straighten

    WidgetType.CLOCK_DIGITAL_1X2,
    WidgetType.CLOCK_DIGITAL_2X2,
    WidgetType.CLOCK_DIGITAL_2X4,
    WidgetType.CLOCK_ANALOG_1X1,
    WidgetType.CLOCK_ANALOG_2X2,
    WidgetType.CLOCK_ANALOG_2X4 -> Icons.Outlined.Schedule

    WidgetType.FUNCTION_TOOLS_1X1 -> Icons.Outlined.Construction
    WidgetType.FUNCTION_QUICK_ACTIONS_1X4,
    WidgetType.FUNCTION_QUICK_ACTIONS_2X2 -> Icons.Outlined.Widgets
}
