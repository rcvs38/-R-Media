package com.rmedia.dashboard.ui.components

import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.data.AppIconLoader
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.externalSlot
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.screens.AllAppsScreen
import com.rmedia.dashboard.ui.screens.AppPickerScreen
import com.rmedia.dashboard.ui.screens.MapScreen
import com.rmedia.dashboard.ui.screens.MessagesScreen
import com.rmedia.dashboard.ui.screens.MusicScreen
import com.rmedia.dashboard.ui.screens.NotificationsScreen
import com.rmedia.dashboard.ui.screens.ParkingScreen
import com.rmedia.dashboard.ui.screens.RadioScreen
import com.rmedia.dashboard.ui.screens.SettingsScreen
import com.rmedia.dashboard.ui.screens.VideoScreen
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBellYellow
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmBorderSoftGlass
import com.rmedia.dashboard.ui.theme.RmBorderGlass
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanel
import com.rmedia.dashboard.ui.theme.RmPanelGlass
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelRaisedGlass
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary

/**
 * Sağ panel (%65): üst bar + aktif uygulama ekranı.
 * Kapladığı gerçek pencere sınırlarını [onBoundsChanged] ile bildirir; harici uygulamalar
 * ActivityOptions.setLaunchBounds için bu dikdörtgeni kullanır.
 */
@Composable
fun RightPane(
    viewModel: RMediaViewModel,
    content: RightContent,
    fullscreenPanel: Boolean,
    dims: RmDimens,
    onBoundsChanged: (Rect) -> Unit,
    onVoiceSearch: () -> Unit,
    modifier: Modifier = Modifier,
    useGlassTheme: Boolean = false
) {
    val shape = RoundedCornerShape(dims.panelCorner)
    val density = LocalDensity.current
    
    val panelBg = if (useGlassTheme) RmPanelGlass else RmPanel
    val panelBorder = if (useGlassTheme) RmBorderGlass else RmBorder

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                val bounds = coords.boundsInWindow()
                if (bounds.width > 0f && bounds.height > 0f) {
                    val rect = with(density) {
                        Rect(
                            bounds.left.toInt(),
                            bounds.top.toInt(),
                            bounds.right.toInt(),
                            bounds.bottom.toInt()
                        )
                    }
                    onBoundsChanged(rect)
                }
            }
    ) {
        if (content is RightContent.Home) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(panelBg)
                    .border(1.dp, panelBorder, shape)
            ) {
                HomeEmpty(dims = dims)
            }
            return@Box
        }

        // Tam ekran videoda üst bar otomatik gizlenir; görüntüye dokununca görünür.
        val isVideo = content is RightContent.Video
        var chromeVisible by remember(content, fullscreenPanel) {
            mutableStateOf(!(isVideo && fullscreenPanel))
        }
        val showHeader = !isVideo || (if (fullscreenPanel) chromeVisible else true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(panelBg)
                .border(1.dp, panelBorder, shape)
        ) {
            if (showHeader) {
                RightPaneHeader(
                    content = content,
                    fullscreen = fullscreenPanel,
                    dims = dims,
                    onBack = viewModel::navigateBack,
                    onToggleFullscreen = viewModel::toggleFullscreen,
                    onClose = viewModel::closeContent,
                    onReturnHome = viewModel::goHome
                )
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (content) {
                    is RightContent.App -> when (content.app) {
                        BuiltInApp.MUSIC -> MusicScreen(viewModel, dims)
                        BuiltInApp.MAPS -> MapScreen(viewModel, dims, onVoiceSearch)
                        BuiltInApp.MESSAGES -> MessagesScreen(viewModel, dims, whatsAppOnly = false)
                        BuiltInApp.RADIO -> RadioScreen(viewModel, dims)
                        else -> Unit // PHONE, WHATSAPP are launched as external apps
                    }

                    is RightContent.Video -> VideoScreen(
                        viewModel = viewModel,
                        content = content,
                        onToggleChrome = { chromeVisible = !chromeVisible }
                    )

                    is RightContent.AppPicker -> AppPickerScreen(viewModel, content, dims)
                    is RightContent.Settings -> SettingsScreen(viewModel, dims)
                    RightContent.Notifications -> NotificationsScreen(viewModel, dims)
                    RightContent.AllApps -> AllAppsScreen(viewModel, dims)
                    RightContent.Parking -> ParkingScreen(
                        viewModel = viewModel,
                        dims = dims,
                        onNavigateToParking = viewModel::navigateToParkingLocation,
                        modifier = Modifier.fillMaxSize(),
                        useGlassTheme = useGlassTheme
                    )
                    is RightContent.External -> ExternalAppScreen(viewModel, content, dims)
                    RightContent.Home -> Unit
                }
            }
        }
    }
}

@Composable
internal fun RightPaneHeader(
    content: RightContent,
    fullscreen: Boolean,
    dims: RmDimens,
    onBack: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onClose: () -> Unit,
    onReturnHome: () -> Unit = {},
    useGlassTheme: Boolean = false
) {
    val compact = dims.compact
    val buttonSize: Dp = if (compact) 30.dp else 36.dp
    val iconSize: Dp = if (compact) 25.dp else 31.dp
    val borderSoft = if (useGlassTheme) RmBorderSoftGlass else RmBorderSoft

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(dims.headerHeight)
                .padding(horizontal = if (compact) 8.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeaderIconButton(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Geri",
                size = buttonSize,
                onClick = onBack,
                useGlassTheme = useGlassTheme
            )
            Spacer(Modifier.width(if (compact) 6.dp else 9.dp))

            HeaderLeadingIcon(content = content, size = iconSize, useGlassTheme = useGlassTheme)

            Spacer(Modifier.width(if (compact) 6.dp else 9.dp))
            Text(
                text = content.title,
                color = Color.White,
                fontSize = if (compact) 14.5.sp else 17.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 19.sp else 23.sp),
                modifier = Modifier.weight(1f)
            )

            ReturnHomeCapsule(
                onClick = onReturnHome,
                compact = compact
            )
            HeaderIconButton(
                icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                contentDescription = if (fullscreen) "Tam ekrandan çık" else "Tam ekran",
                size = buttonSize,
                onClick = onToggleFullscreen,
                useGlassTheme = useGlassTheme
            )
            Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
            HeaderIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Kapat",
                size = buttonSize,
                onClick = onClose,
                useGlassTheme = useGlassTheme
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(borderSoft)
        )
    }
}

@Composable
private fun HeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    onClick: () -> Unit,
    useGlassTheme: Boolean = false
) {
    val shape = RoundedCornerShape(size * 0.30f)
    val panelRaisedBg = if (useGlassTheme) RmPanelRaisedGlass else RmPanelRaised
    val borderSoft = if (useGlassTheme) RmBorderSoftGlass else RmBorderSoft
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(panelRaisedBg)
            .border(1.dp, borderSoft, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = RmTextPrimary,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
private fun HeaderLeadingIcon(content: RightContent, size: Dp, useGlassTheme: Boolean = false) {
    val context = LocalContext.current
    val panelRaisedBg = if (useGlassTheme) RmPanelRaisedGlass else RmPanelRaised
    val borderSoft = if (useGlassTheme) RmBorderSoftGlass else RmBorderSoft
    when (content) {
        is RightContent.App -> BuiltInGlassIcon(app = content.app, size = size)

        is RightContent.External -> {
            val slot = remember(content.packageName) {
                externalSlot(content.packageName, content.label)
            }
            SlotIcon(slot = slot, size = size)
        }

        is RightContent.Video -> SimpleHeaderIcon(
            icon = Icons.Rounded.Movie,
            tint = Color(0xFFFFA6C4),
            background = Color(0xFF3D1B2C),
            size = size
        )

        is RightContent.AppPicker -> SimpleHeaderIcon(
            icon = Icons.Rounded.Apps,
            tint = Color.White,
            background = RmAccent,
            size = size
        )

        RightContent.Settings -> SimpleHeaderIcon(
            icon = Icons.Rounded.Settings,
            tint = Color(0xFFB4BCDD),
            background = panelRaisedBg,
            size = size
        )

        RightContent.Notifications -> SimpleHeaderIcon(
            icon = Icons.Rounded.Notifications,
            tint = Color(0xFF151824),
            background = RmBellYellow,
            size = size
        )

        RightContent.AllApps -> Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(size * 0.30f))
                .background(panelRaisedBg)
                .border(1.dp, borderSoft, RoundedCornerShape(size * 0.30f)),
            contentAlignment = Alignment.Center
        ) {
            FourSquaresIcon(size = size * 0.48f, tint = RmTextPrimary)
        }

        RightContent.Parking -> SimpleHeaderIcon(
            icon = Icons.Rounded.LocalParking,
            tint = Color(0xFF7FE8D0),
            background = Color(0xFF1E3A2A),
            size = size
        )

        RightContent.Home -> Unit
    }
}

@Composable
private fun SimpleHeaderIcon(
    icon: ImageVector,
    tint: Color,
    background: Color,
    size: Dp
) {
    val shape = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(background)
            .border(1.dp, RmBorderSoft, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

@Composable
internal fun HomeEmpty(dims: RmDimens, useGlassTheme: Boolean = false) {
    val compact = dims.compact
    val panelBorder = if (useGlassTheme) RmBorderGlass else RmBorder
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 66.dp else 92.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color(0xFF252C57), Color(0xFF151932))
                        )
                    )
                    .border(1.dp, panelBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DirectionsCar,
                    contentDescription = null,
                    tint = Color(0xFF8D9BD6),
                    modifier = Modifier.size(if (compact) 34.dp else 46.dp)
                )
            }
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            Text(
                text = "R-Media hazır",
                color = Color.White,
                fontSize = if (compact) 19.sp else 25.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(lineHeight = if (compact) 24.sp else 32.sp)
            )
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            Text(
                text = "Soldaki uygulamalardan birini seç.",
                color = RmTextSecondary,
                fontSize = if (compact) 11.5.sp else 14.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}

/** Ayarlardan bir telefon uygulaması karta atanıp açıldığında sağ panelde kalan yer tutucu. */
@Composable
private fun ReturnHomeCapsule(onClick: () -> Unit, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = if (compact) 12.dp else 16.dp)
            .padding(vertical = if (compact) 8.dp else 12.dp)
            .background(
                if (compact) Color(0xFF6C4DFF) else Color(0xFF7C4DFF)
            )
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "R-Media'ye Dön",
            color = Color.White,
            fontSize = if (compact) 13.sp else 16.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

/** Ayarlardan bir telefon uygulaması karta atanıp açıldığında sağ panelde kalan yer tutucu. */
@Composable
private fun ExternalAppScreen(
    viewModel: RMediaViewModel,
    content: RightContent.External,
    dims: RmDimens,
    useGlassTheme: Boolean = false
) {
    val context = LocalContext.current
    val compact = dims.compact
    val bitmap = remember(content.packageName) { AppIconLoader.load(context, content.packageName) }
    val slot = remember(content.packageName, content.label) { externalSlot(content.packageName, content.label) }

    Box(
        modifier = Modifier.fillMaxSize().padding(dims.contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = content.label,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(if (compact) 58.dp else 82.dp)
                        .clip(RoundedCornerShape(if (compact) 16.dp else 22.dp))
                )
            } else {
                SlotIcon(slot = slot, size = if (compact) 64.dp else 88.dp)
            }
            Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
            Text(
                text = content.label,
                color = Color.White,
                fontSize = if (compact) 18.sp else 23.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Bu uygulama R-Media'nın sağ panelinde açılır.",
                color = RmTextSecondary,
                fontSize = if (compact) 11.5.sp else 13.5.sp
            )
            Spacer(Modifier.height(if (compact) 12.dp else 18.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(RmAccent)
                    .clickable(role = Role.Button) { viewModel.relaunchExternal(context) }
                    .padding(horizontal = if (compact) 18.dp else 24.dp, vertical = if (compact) 8.dp else 11.dp)
            ) {
                Text(
                    text = "Tekrar Aç",
                    color = Color.White,
                    fontSize = if (compact) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
