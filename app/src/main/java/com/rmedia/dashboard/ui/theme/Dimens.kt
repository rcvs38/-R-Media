package com.rmedia.dashboard.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ekran yüksekliğine göre ölçeklenen ana yerleşim ölçüleri. */
@Immutable
data class RmDimens(
    val compact: Boolean,
    val outer: Dp,
    val gap: Dp,
    val railWidth: Dp,
    val railIcon: Dp,
    val panelCorner: Dp,
    val panelPadding: Dp,
    val statusHeight: Dp,
    val headerHeight: Dp,
    val contentPadding: Dp
) {
    companion object {
        val Normal = RmDimens(
            compact = false,
            outer = 12.dp,
            gap = 10.dp,
            railWidth = 78.dp,
            railIcon = 46.dp,
            panelCorner = 22.dp,
            panelPadding = 16.dp,
            statusHeight = 54.dp,
            // Sağ panel üst barı kompakt: aktif içeriğe daha fazla alan bırakır.
            headerHeight = 36.dp,
            // Sağ panel iç boşluğu minimumda tutulur; içerik alanı geniş kalır.
            contentPadding = 6.dp
        )

        val Compact = RmDimens(
            compact = true,
            outer = 6.dp,
            gap = 6.dp,
            railWidth = 58.dp,
            railIcon = 37.dp,
            panelCorner = 17.dp,
            panelPadding = 11.dp,
            statusHeight = 40.dp,
            headerHeight = 30.dp,
            contentPadding = 4.dp
        )

        fun forSize(width: Dp, height: Dp): RmDimens =
            if (height < 500.dp || width < 760.dp) Compact else Normal
    }
}

val LocalRmDimens = staticCompositionLocalOf { RmDimens.Normal }
