package com.example.closet.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class AdaptiveLayoutInfo(
    val isWideLayout: Boolean = false,
    val isCompactHeight: Boolean = false,
    val screenWidthDp: Int = 360,
    val screenHeightDp: Int = 800,
    val titleFontSize: TextUnit = 28.sp,
    val headerTopPadding: Dp = 18.dp,
    val rightIslandReservedPadding: Dp = 0.dp,
    val homeWideColumns: Int = 6,
    val wardrobeColumns: Int = 2,
    val closetPhotosColumns: Int = 2,
    val functionsColumns: Int = 1
)

val LocalAdaptiveLayoutInfo = staticCompositionLocalOf { AdaptiveLayoutInfo() }

@Composable
fun rememberAdaptiveLayoutInfo(
    landscapeEnabled: Boolean = true,
    tabletEnabled: Boolean = true
): AdaptiveLayoutInfo {
    val configuration = LocalConfiguration.current
    val orientation = configuration.orientation
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp

    return remember(orientation, screenWidthDp, screenHeightDp, landscapeEnabled, tabletEnabled) {
        val isLandscape = (orientation == Configuration.ORIENTATION_LANDSCAPE) && landscapeEnabled
        val isTablet = (screenWidthDp >= 600) && tabletEnabled
        val isWide = isLandscape || isTablet
        val isCompactH = screenHeightDp < 500
        AdaptiveLayoutInfo(
            isWideLayout = isWide,
            isCompactHeight = isCompactH,
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp,
            titleFontSize = if (isCompactH) 22.sp else 28.sp,
            headerTopPadding = if (isCompactH) 8.dp else 18.dp,
            rightIslandReservedPadding = if (isWide) 74.dp else 0.dp,
            homeWideColumns = if (screenWidthDp >= 840) 8 else 6,
            wardrobeColumns = when {
                !isWide -> 2
                screenWidthDp >= 840 -> 5
                else -> 4
            },
            closetPhotosColumns = when {
                !isWide -> 2
                screenWidthDp >= 840 -> 4
                else -> 3
            },
            functionsColumns = when {
                !isWide -> 1
                screenWidthDp >= 840 -> 4
                else -> 3
            }
        )
    }
}

fun Modifier.adaptiveDialogWidth(): Modifier = this.widthIn(max = 460.dp)
