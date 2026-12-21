package com.rmedia.dashboard.ui.preview

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.toSlot
import com.rmedia.dashboard.media.MusicSource
import com.rmedia.dashboard.media.PlayerUiState
import com.rmedia.dashboard.media.RadioManager
import com.rmedia.dashboard.media.RadioStation
import com.rmedia.dashboard.media.RadioUiState
import com.rmedia.dashboard.media.Track
import com.rmedia.dashboard.notifications.MessageItem
import com.rmedia.dashboard.ui.components.HomeEmpty
import com.rmedia.dashboard.ui.components.LeftPanel
import com.rmedia.dashboard.ui.components.NavRail
import com.rmedia.dashboard.ui.components.RightPaneHeader
import com.rmedia.dashboard.ui.components.StatusStrip
import com.rmedia.dashboard.ui.screens.AllAppsContent
import com.rmedia.dashboard.ui.screens.AppsTabContent
import com.rmedia.dashboard.ui.screens.MapContent
import com.rmedia.dashboard.ui.screens.MapDestinations
import com.rmedia.dashboard.ui.screens.MapNavState
import com.rmedia.dashboard.ui.screens.MessagesContent
import com.rmedia.dashboard.ui.screens.MusicContent
import com.rmedia.dashboard.ui.screens.MusicUiState
import com.rmedia.dashboard.ui.screens.NotificationsContent
import com.rmedia.dashboard.ui.screens.PermissionsTabContent
import com.rmedia.dashboard.ui.screens.PhoneScreen
import com.rmedia.dashboard.ui.screens.RadioContent
import com.rmedia.dashboard.ui.screens.SettingsScaffold
import com.rmedia.dashboard.ui.screens.SettingsTab
import com.rmedia.dashboard.ui.screens.SpeechTabContent
import com.rmedia.dashboard.ui.theme.RmBg
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanel
import com.rmedia.dashboard.ui.theme.RMediaTheme

/**
 * Android Studio önizlemeleri için örnek veriler.
 * Gerçek cihaz/emülatör olmadan tüm ekranlar 1280×720 yatay araç ekranı boyutunda görüntülenebilir.
 */
private val previewDims = RmDimens.Normal

private val previewSlots: List<AppSlot> = listOf(
    BuiltInApp.MUSIC,
    BuiltInApp.MAPS,
    BuiltInApp.PHONE,
    BuiltInApp.MESSAGES,
    BuiltInApp.RADIO,
    BuiltInApp.WHATSAPP
).map { it.toSlot() }

private val previewPlayerState = PlayerUiState(
    queue = listOf(
        Track(
            id = "preview:gece-yolu",
            title = "Gece Yolu",
            artist = "Mavi Hat",
            album = "R-Media Seçkisi",
            durationMs = 184_000L,
            uri = Uri.parse("content://media/external/audio/media/1"),
            source = MusicSource.PHONE,
            isDemo = true
        )
    ),
    currentIndex = 0,
    isPlaying = true,
    positionMs = 74_000L,
    durationMs = 184_000L,
    isDemo = true
)

private val previewMusicTracks = listOf(
    Track("preview:1", "Gece Yolu", "Mavi Hat", "R-Media Seçkisi", 184_000L, Uri.parse("content://media/external/audio/media/1"), MusicSource.PHONE, true),
    Track("preview:2", "Sahil Yolu", "Mavi Hat", "R-Media Seçkisi", 212_000L, Uri.parse("content://media/external/audio/media/2"), MusicSource.PHONE),
    Track("preview:3", "Frankfurt Akşamı", "Nova", "Şehir Işıkları", 198_000L, Uri.parse("content://media/external/audio/media/3"), MusicSource.PHONE),
    Track("preview:4", "Uzun Yol", "Kuzey", "Otoban", 236_000L, Uri.parse("content://media/external/audio/media/4"), MusicSource.PHONE),
    Track("preview:5", "Yıldız Tozu", "Echo", "Gece", 175_000L, Uri.parse("content://media/external/audio/media/5"), MusicSource.PHONE)
)

private val previewMessages = listOf(
    MessageItem(
        id = "preview:m1",
        packageName = "com.whatsapp",
        appLabel = "WhatsApp",
        sender = "Anne",
        text = "Akşam yemeğe geliyor musun?",
        timestamp = System.currentTimeMillis() - 4 * 60_000L,
        read = false,
        demo = true
    ),
    MessageItem(
        id = "preview:m2",
        packageName = "com.google.android.apps.messaging",
        appLabel = "Mesajlar",
        sender = "Ali",
        text = "Toplantı 15:00'e alındı, haberin olsun.",
        timestamp = System.currentTimeMillis() - 26 * 60_000L,
        read = false,
        demo = true
    ),
    MessageItem(
        id = "preview:m3",
        packageName = "com.google.android.apps.messaging",
        appLabel = "Mesajlar",
        sender = "Kargo",
        text = "Paketiniz dağıtıma çıktı. Bugün 14:00–18:00 arasında teslim edilecek.",
        timestamp = System.currentTimeMillis() - 75 * 60_000L,
        read = true,
        demo = true
    )
)

private val previewStations = listOf(
    RadioStation("hr3", "hr3", "Pop & Rock · Frankfurt", "", 0xFFE64A19, 0xFFD81B60),
    RadioStation("ffh", "Radio FFH", "Hit Müzik · Frankfurt", "", 0xFFFF8F00, 0xFFE53935),
    RadioStation("hr1", "hr1", "Haber & Müzik · Hessen", "", 0xFF1565C0, 0xFF00838F),
    RadioStation("planet", "planet radio", "Rock & Alternatif", "", 0xFF4527A0, 0xFF1565C0),
    RadioStation("harmony", "Harmony FM", "Soft Pop & Chill", "", 0xFF00897B, 0xFF2E7D32),
    RadioStation("powerturk", "Power Türk", "Türkçe Pop", "", 0xFFC62828, 0xFFAD1457)
)

private val previewInstalledApps = listOf(
    InstalledApp("com.spotify.music", "Spotify"),
    InstalledApp("com.google.android.youtube", "YouTube"),
    InstalledApp("com.google.android.apps.maps", "Google Maps"),
    InstalledApp("com.waze", "Waze"),
    InstalledApp("com.netflix.mediaclient", "Netflix"),
    InstalledApp("com.google.android.gm", "Gmail"),
    InstalledApp("com.android.chrome", "Chrome"),
    InstalledApp("com.google.android.apps.photos", "Photos"),
    InstalledApp("com.samsung.android.messaging", "Mesajlar"),
    InstalledApp("com.telegram.messenger", "Telegram")
)

// =====================================================================
//  Tam dashboard kabuğu: koyu zemin + nav rail + sol panel + sağ panel
// =====================================================================

@Composable
private fun PreviewShell(
    content: RightContent,
    rightPane: @Composable () -> Unit
) {
    RMediaTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RmBg)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(previewDims.outer),
                horizontalArrangement = Arrangement.spacedBy(previewDims.gap)
            ) {
                NavRail(
                    content = content,
                    unreadCount = previewMessages.count { !it.read },
                    dims = previewDims,
                    onHome = {},
                    onAllApps = {},
                    onAssistant = {},
                    onNotifications = {},
                    onSettings = {},
                    onMic = {},
                    onParking = {}
                )
                LeftPanel(
                    slots = previewSlots,
                    content = content,
                    playerState = previewPlayerState,
                    dims = previewDims,
                    onSlotClick = {},
                    onPrevious = {},
                    onPlayPause = {},
                    onNext = {},
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxHeight()
                )
                Column(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(previewDims.gap)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(previewDims.panelCorner))
                            .background(RmPanel)
                            .border(1.dp, RmBorder, RoundedCornerShape(previewDims.panelCorner))
                    ) {
                        if (content is RightContent.Home) {
                            HomeEmpty(dims = previewDims)
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                RightPaneHeader(
                                    content = content,
                                    fullscreen = false,
                                    dims = previewDims,
                                    onBack = {},
                                    onToggleFullscreen = {},
                                    onClose = {}
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    rightPane()
                                }
                            }
                        }
                    }
                    StatusStrip(dims = previewDims, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

// =====================================================================
//  Ekran önizlemeleri — 1280×720 yatay araç ekranı
// =====================================================================

@Preview(name = "01 · Maps (Frankfurt Hbf)", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun MapsPreview() {
    PreviewShell(RightContent.App(BuiltInApp.MAPS)) {
        MapContent(
            nav = MapNavState(destination = MapDestinations.defaultDestination),
            dims = previewDims,
            onVoiceSearch = {},
            onToggleNavigation = {},
            onSelectDestination = {},
            onOpenProvider = {}
        )
    }
}

@Preview(name = "01b · Maps (navigasyon)", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun MapsNavigatingPreview() {
    PreviewShell(RightContent.App(BuiltInApp.MAPS)) {
        MapContent(
            nav = MapNavState(destination = MapDestinations.custom("Havalimanı"), navigating = true),
            dims = previewDims,
            onVoiceSearch = {},
            onToggleNavigation = {},
            onSelectDestination = {},
            onOpenProvider = {}
        )
    }
}

@Preview(name = "02 · Müzik", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun MusicPreview() {
    PreviewShell(RightContent.App(BuiltInApp.MUSIC)) {
        MusicContent(
            state = MusicUiState(
                source = MusicSource.PHONE,
                queue = previewMusicTracks,
                trackCount = previewMusicTracks.size - 1,
                loading = false,
                volumeCount = 0,
                volumePresent = false,
                player = previewPlayerState,
                hasPermission = true
            ),
            dims = previewDims,
            onSourceChange = {},
            onRefresh = {},
            onRequestPermission = {},
            onSeek = {},
            onToggleShuffle = {},
            onPrevious = {},
            onPlayPause = {},
            onNext = {},
            onTrackClick = {}
        )
    }
}

@Preview(name = "03 · Mesajlar", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun MessagesPreview() {
    PreviewShell(RightContent.App(BuiltInApp.MESSAGES)) {
        MessagesContent(
            messages = previewMessages,
            whatsAppOnly = false,
            hasAccess = true,
            dims = previewDims,
            onMarkAllRead = {},
            onClear = {},
            onMarkRead = {},
            onSpeak = {}
        )
    }
}

@Preview(name = "04 · WhatsApp", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun WhatsAppPreview() {
    PreviewShell(RightContent.App(BuiltInApp.WHATSAPP)) {
        MessagesContent(
            messages = previewMessages,
            whatsAppOnly = true,
            hasAccess = true,
            dims = previewDims,
            onMarkAllRead = {},
            onClear = {},
            onMarkRead = {},
            onSpeak = {}
        )
    }
}

@Preview(name = "05 · Radyo", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun RadioPreview() {
    PreviewShell(RightContent.App(BuiltInApp.RADIO)) {
        RadioContent(
            state = RadioUiState(station = previewStations.first(), isPlaying = true),
            stations = previewStations,
            allStations = previewStations,
            isLoading = false,
            loadError = "",
            currentFilter = RadioManager.FilterType.SEARCH,
            searchQuery = "",
            favorites = emptySet(),
            dims = previewDims,
            onToggle = {},
            onFilterChange = {},
            onSearchChange = {},
            onFavoriteToggle = {},
            isFavorite = { false }
        )
    }
}

@Preview(name = "06 · Telefon", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun PhonePreview() {
    PreviewShell(RightContent.App(BuiltInApp.PHONE)) {
        PhoneScreen(dims = previewDims)
    }
}

@Preview(name = "07 · Bildirimler", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun NotificationsPreview() {
    PreviewShell(RightContent.Notifications) {
        NotificationsContent(
            messages = previewMessages,
            hasAccess = true,
            dims = previewDims,
            onMarkAllRead = {},
            onClear = {},
            onMarkRead = {},
            onSpeak = {}
        )
    }
}

@Preview(name = "08 · Tüm Uygulamalar", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun AllAppsPreview() {
    PreviewShell(RightContent.AllApps) {
        AllAppsContent(
            installed = previewInstalledApps,
            loading = false,
            dims = previewDims,
            onOpen = {}
        )
    }
}

@Preview(name = "09 · Ayarlar · Uygulamalar", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun SettingsAppsPreview() {
    PreviewShell(RightContent.Settings) {
        SettingsScaffold(
            selectedTab = SettingsTab.APPS,
            onTabSelected = {},
            dims = previewDims
        ) {
            AppsTabContent(
                installed = previewInstalledApps,
                loading = false,
                slots = previewSlots,
                warning = "Tüm kartlar doluydu: \"WhatsApp\" yerine \"Spotify\" atandı.",
                dims = previewDims,
                onDismissWarning = {},
                onAssignBuiltIn = {},
                onAssignInstalled = {}
            )
        }
    }
}

@Preview(name = "10 · Ayarlar · Sesli Okuma", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun SettingsSpeechPreview() {
    PreviewShell(RightContent.Settings) {
        SettingsScaffold(
            selectedTab = SettingsTab.SPEECH,
            onTabSelected = {},
            dims = previewDims
        ) {
            SpeechTabContent(
                autoRead = true,
                rate = 1.0f,
                languageAvailable = true,
                isSpeaking = false,
                dims = previewDims,
                onAutoReadChange = {},
                onRateChange = {},
                onTestSpeech = {},
                onStopSpeech = {}
            )
        }
    }
}

@Preview(name = "11 · Ayarlar · İzinler", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun SettingsPermissionsPreview() {
    PreviewShell(RightContent.Settings) {
        SettingsScaffold(
            selectedTab = SettingsTab.PERMISSIONS,
            onTabSelected = {},
            dims = previewDims
        ) {
            PermissionsTabContent(
                notificationAccess = true,
                audioGranted = true,
                micGranted = false,
                dims = previewDims,
                onOpenNotificationSettings = {},
                onRequestAudio = {},
                onRequestMic = {},
                onOpenAppSettings = {}
            )
        }
    }
}

@Preview(name = "12 · Ana ekran (boş)", widthDp = 1280, heightDp = 720, showBackground = true, locale = "tr")
@Composable
private fun HomePreview() {
    PreviewShell(RightContent.Home) {}
}
