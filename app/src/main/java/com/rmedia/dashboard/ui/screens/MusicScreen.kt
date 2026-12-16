package com.rmedia.dashboard.ui.screens

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.media.MusicSource
import com.rmedia.dashboard.media.PlayerUiState
import com.rmedia.dashboard.media.Track
import com.rmedia.dashboard.media.VideoTrack
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.components.GradientNoteIcon
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmGreen
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import java.util.Locale
import kotlin.math.roundToInt

/** Medya ekranındaki üst filtre: Müzik veya Video. */
enum class MediaFilter(val label: String, val emoji: String) {
    MUSIC("Müzik", "🎵"),
    VIDEO("Video", "🎬")
}

@Composable
fun MusicScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    val context = LocalContext.current
    var source by rememberSaveable { mutableStateOf(MusicSource.PHONE) }
    var filter by rememberSaveable { mutableStateOf(MediaFilter.MUSIC) }
    var hasAudioPermission by remember { mutableStateOf(PermissionUtils.hasAudioPermission(context)) }
    var hasVideoPermission by remember { mutableStateOf(PermissionUtils.hasVideoPermission(context)) }

    val tracksBySource by viewModel.tracksBySource.collectAsStateWithLifecycle()
    val videosBySource by viewModel.videosBySource.collectAsStateWithLifecycle()
    val loadingSource by viewModel.loadingSource.collectAsStateWithLifecycle()
    val removableVolumes by viewModel.removableVolumes.collectAsStateWithLifecycle()
    val playerState by viewModel.player.state.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioPermission = PermissionUtils.hasAudioPermission(context)
                hasVideoPermission = PermissionUtils.hasVideoPermission(context)
                viewModel.refreshRemovableVolumes()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val audioNow = PermissionUtils.hasAudioPermission(context)
        val videoNow = PermissionUtils.hasVideoPermission(context)
        hasAudioPermission = audioNow
        hasVideoPermission = videoNow
        if (audioNow || videoNow) {
            viewModel.loadSource(source, force = true)
        } else {
            viewModel.postMessage("Medya dosyalarına (ses / video) erişim izni verilmedi.")
        }
    }

    // Dosya seçici (birden fazla ses/video dosyası) - MIME tipleri launch()'a verilir
    val filePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addFilesFromUris(uris)
        }
    }

    // Klasör seçici (DocumentTree) - launch() parametresiz
    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addFolderFromTreeUri(treeUri)
        }
    }

    LaunchedEffect(source) {
        viewModel.loadSource(source)
    }

    val queue = viewModel.queueFor(source)
    val videos = videosBySource[source].orEmpty()
    val hasPermission = if (filter == MediaFilter.VIDEO) hasVideoPermission else hasAudioPermission
    MusicContent(
        state = MusicUiState(
            source = source,
            queue = queue,
            trackCount = tracksBySource[source]?.size ?: 0,
            loading = loadingSource == source,
            volumeCount = removableVolumes.count { it.source == source },
            volumePresent = removableVolumes.any { it.source == source },
            player = playerState,
            hasPermission = hasPermission,
            videos = videos,
            filter = filter
        ),
        dims = dims,
        onSourceChange = { source = it },
        onRefresh = {
            viewModel.refreshRemovableVolumes()
            viewModel.loadSource(source, force = true)
        },
        onRequestPermission = { permissionLauncher.launch(PermissionUtils.mediaPermissions) },
        onSeek = { viewModel.player.seekTo(it) },
        onToggleShuffle = { viewModel.player.toggleShuffle() },
        onPrevious = { viewModel.player.previous() },
        onPlayPause = { viewModel.player.togglePlayPause() },
        onNext = { viewModel.player.next() },
        onTrackClick = { index -> viewModel.playFromSource(source, index) },
        onFilterChange = { filter = it },
        onVideoClick = { video -> viewModel.playVideo(video) },
        onPickFiles = { filePickerLauncher.launch(arrayOf("audio/*", "video/*")) },
        onPickFolder = { folderPickerLauncher.launch(null) }
    )
}

/** Müzik ekranının ViewModel'siz durumu; @Preview ve testler tarafından doldurulur. */
internal data class MusicUiState(
    val source: MusicSource = MusicSource.PHONE,
    val queue: List<Track> = emptyList(),
    val trackCount: Int = 0,
    val loading: Boolean = false,
    val volumeCount: Int = 0,
    val volumePresent: Boolean = false,
    val player: PlayerUiState = PlayerUiState(),
    val hasPermission: Boolean = true,
    val videos: List<VideoTrack> = emptyList(),
    val filter: MediaFilter = MediaFilter.MUSIC
)

@Composable
internal fun MusicContent(
    state: MusicUiState,
    dims: RmDimens,
    onSourceChange: (MusicSource) -> Unit,
    onRefresh: () -> Unit,
    onRequestPermission: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onTrackClick: (Int) -> Unit,
    onFilterChange: (MediaFilter) -> Unit = {},
    onVideoClick: (VideoTrack) -> Unit = {},
    onPickFiles: () -> Unit = {},
    onPickFolder: () -> Unit = {}
) {
    val compact = dims.compact
    val source = state.source
    val queue = state.queue
    val videos = state.videos
    val filter = state.filter
    val showingVideos = filter == MediaFilter.VIDEO
    val isLoading = state.loading
    val playerState = state.player
    val nowPlaying = playerState.currentTrack ?: queue.firstOrNull()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        // ------------------------------------------- 📂 Dosya / Klasör Seç butonları (en üstte)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
        ) {
            // 📂 Telefondan Dosya Seç
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 40.dp else 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF6A1B9A), Color(0xFFE91E63)))
                    )
                    .clickable(role = Role.Button) { onPickFiles() }
                    .semantics { contentDescription = "Telefondan dosya seç" },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = "📂", fontSize = if (compact) 16.sp else 20.sp)
                    Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                    Text(
                        text = "Telefondan Dosya Seç",
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // 📁 Klasör Seç (USB / SD / Dahili)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 40.dp else 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(listOf(Color(0xFF0288D1), Color(0xFF00ACC1)))
                    )
                    .clickable(role = Role.Button) { onPickFolder() }
                    .semantics { contentDescription = "Klasör seç (USB / SD / Dahili)" },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                    )
                    Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                    Text(
                        text = "Klasör Seç",
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // ------------------------------------------- 🎵 Müzik / 🎬 Video filtreleri
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            MediaFilter.entries.forEach { item ->
                MediaFilterChip(
                    filter = item,
                    selected = filter == item,
                    compact = compact,
                    onClick = { onFilterChange(item) }
                )
            }
            Spacer(Modifier.weight(1f))
            val volumeCount = state.volumeCount
            if (source != MusicSource.PHONE && volumeCount > 0) {
                Text(
                    text = "$volumeCount birim",
                    color = RmGreen,
                    fontSize = if (compact) 9.sp else 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(if (compact) 28.dp else 34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RmPanelRaised)
                    .border(1.dp, RmBorder, RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) {
                        onRefresh()
                    }
                    .semantics { contentDescription = "Kaynağı yenile" },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = RmTextSecondary,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
            }
        }

        // ------------------------------------------------ Kaynak butonları
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            MusicSource.entries.forEach { item ->
                SourceChip(
                    source = item,
                    selected = source == item,
                    compact = compact,
                    accentStart = if (item == MusicSource.PHONE) Color(0xFFD81B60) else if (item == MusicSource.USB) Color(0xFF0288D1) else Color(0xFF5E35B1),
                    accentEnd = if (item == MusicSource.PHONE) Color(0xFF880E4F) else if (item == MusicSource.USB) Color(0xFF00ACC1) else Color(0xFF8E24AA),
                    onClick = { onSourceChange(item) }
                )
            }
        }

        // ------------------------------------------- İzin uyarısı (gerekirse)
        if (!state.hasPermission) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF2A2138))
                    .border(1.dp, Color(0xFF4A3558), RoundedCornerShape(12.dp))
                    .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 5.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showingVideos) {
                        "Telefonundaki videoları listelemek için video izni gerekli."
                    } else {
                        "Telefonundaki müzikleri listelemek için ses dosyası izni gerekli."
                    },
                    color = Color(0xFFFFD9A8),
                    fontSize = if (compact) 9.5.sp else 11.5.sp,
                    maxLines = 2,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(RmAccent)
                        .clickable(role = Role.Button) {
                            onRequestPermission()
                        }
                        .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 5.dp else 6.dp)
                ) {
                    Text(
                        text = "İzin Ver",
                        color = Color.White,
                        fontSize = if (compact) 10.sp else 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }

        // ------------------------------------------------- Şimdi çalan kartı
        if (!showingVideos) {
            NowPlayingCard(
                track = nowPlaying,
                isPlaying = playerState.isPlaying,
                positionMs = playerState.positionMs,
                durationMs = playerState.durationMs.takeIf { it > 0L } ?: (nowPlaying?.durationMs ?: 0L),
                shuffle = playerState.shuffle,
                compact = compact,
                onSeek = onSeek,
                onToggleShuffle = onToggleShuffle,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext
            )
        }

        // ------------------------------------------------------- Parça / video listesi
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 12.dp else 15.dp))
                .background(RmPanelSoft)
                .border(1.dp, RmBorderSoft, RoundedCornerShape(if (compact) 12.dp else 15.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 6.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showingVideos) {
                        when (source) {
                            MusicSource.PHONE -> "Telefondaki Videolar"
                            MusicSource.USB -> "USB Bellekteki Videolar"
                            MusicSource.SD -> "SD Karttaki Videolar"
                        }
                    } else {
                        when (source) {
                            MusicSource.PHONE -> "Telefondaki Parçalar"
                            MusicSource.USB -> "USB Bellekteki Parçalar"
                            MusicSource.SD -> "SD Karttaki Parçalar"
                        }
                    },
                    color = RmTextPrimary,
                    fontSize = if (compact) 11.5.sp else 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (showingVideos) "${videos.size} video" else "${state.trackCount} parça",
                    color = RmTextTertiary,
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(RmBorderSoft)
            )
            when {
                isLoading && (if (showingVideos) videos.isEmpty() else queue.isEmpty()) ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = RmAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }

                showingVideos && videos.isEmpty() ->
                    EmptyVideoList(source = source, volumesPresent = state.volumePresent, compact = compact)

                !showingVideos && queue.isEmpty() ->
                    EmptyTrackList(source = source, volumesPresent = state.volumePresent, compact = compact)

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = if (compact) 4.dp else 6.dp)
                ) {
                    if (showingVideos) {
                        itemsIndexed(videos, key = { _, video -> video.id }) { index, video ->
                            VideoRow(
                                index = index,
                                video = video,
                                compact = compact,
                                onClick = { onVideoClick(video) }
                            )
                        }
                    } else {
                        itemsIndexed(queue, key = { _, track -> track.id }) { index, track ->
                            TrackRow(
                                index = index,
                                track = track,
                                isCurrent = nowPlaying?.id == track.id,
                                isPlaying = playerState.isPlaying && nowPlaying?.id == track.id,
                                compact = compact,
                                onClick = { onTrackClick(index) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaFilterChip(
    filter: MediaFilter,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val start = if (filter == MediaFilter.MUSIC) Color(0xFFD81B60) else Color(0xFF3949AB)
    val end = if (filter == MediaFilter.MUSIC) Color(0xFF880E4F) else Color(0xFF1A237E)
    val background = if (selected) {
        Brush.linearGradient(listOf(start, end))
    } else {
        Brush.linearGradient(listOf(RmPanelRaised, RmPanelRaised))
    }
    Row(
        modifier = Modifier
            .height(if (compact) 28.dp else 35.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.80f) else RmBorder,
                shape = shape
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = "${filter.label} filtresi" }
            .padding(horizontal = if (compact) 12.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = filter.emoji,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
            text = filter.label,
            color = if (selected) Color.White else RmTextSecondary,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
        )
    }
}

@Composable
private fun VideoRow(
    index: Int,
    video: VideoTrack,
    compact: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 1.5.dp else 2.dp)
            .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
            .background(Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${video.title} videosunu oynat" }
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 30.dp else 38.dp)
                .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF5E35B1), Color(0xFF283593)))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (compact) 18.dp else 23.dp)
            )
        }
        Spacer(Modifier.width(if (compact) 7.dp else 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = video.title,
                color = RmTextPrimary,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
            )
            Text(
                text = "Video · ${formatTime(video.durationMs)}",
                color = RmTextTertiary,
                fontSize = if (compact) 9.sp else 10.5.sp,
                maxLines = 1,
                style = TextStyle(lineHeight = if (compact) 11.sp else 13.sp)
            )
        }
        Text(
            text = (index + 1).toString().padStart(2, '0'),
            color = RmTextTertiary,
            fontSize = if (compact) 8.5.sp else 10.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(lineHeight = 12.sp)
        )
    }
}

@Composable
private fun EmptyVideoList(source: MusicSource, volumesPresent: Boolean, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = RmTextTertiary,
                modifier = Modifier.size(if (compact) 26.dp else 34.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (source) {
                    MusicSource.PHONE -> "Telefonda video dosyası bulunamadı."
                    MusicSource.USB -> if (volumesPresent) "USB bellekte video dosyası yok." else "Takılı USB bellek yok."
                    MusicSource.SD -> if (volumesPresent) "SD kartta video dosyası yok." else "Takılı SD kart yok."
                },
                color = RmTextSecondary,
                fontSize = if (compact) 10.5.sp else 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Desteklenen biçimler: MP4, MKV, WEBM, AVI. Videoya dokununca sağ panelde tam sığdırılarak oynatılır.",
                color = RmTextTertiary,
                fontSize = if (compact) 9.sp else 11.sp
            )
        }
    }
}

@Composable
private fun SourceChip(
    source: MusicSource,
    selected: Boolean,
    compact: Boolean,
    accentStart: Color,
    accentEnd: Color,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val background = if (selected) {
        Brush.linearGradient(listOf(accentStart, accentEnd))
    } else {
        Brush.linearGradient(listOf(RmPanelRaised, RmPanelRaised))
    }
    Row(
        modifier = Modifier
            .height(if (compact) 28.dp else 35.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) Color.White.copy(alpha = 0.80f) else RmBorder,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = source.chipLabel }
            .padding(horizontal = if (compact) 9.dp else 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = source.emoji,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
            text = source.label,
            color = Color.White,
            fontSize = if (compact) 10.5.sp else 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
        )
    }
}

@Composable
private fun NowPlayingCard(
    track: Track?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffle: Boolean,
    compact: Boolean,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 14.dp else 17.dp)
    val duration = durationMs.coerceAtLeast(0L)
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val realFraction = if (duration > 0L) (positionMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val fraction = dragFraction ?: realFraction

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF2B1B47), Color(0xFF1A1F44), Color(0xFF14253A)),
                    start = Offset.Zero,
                    end = Offset.Infinite
                )
            )
            .border(1.dp, Color(0xFF3A3F72), shape)
            .padding(
                horizontal = if (compact) 11.dp else 15.dp,
                vertical = if (compact) 8.dp else 11.dp
            )
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 44.dp)
                    .clip(RoundedCornerShape(if (compact) 11.dp else 14.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(if (compact) 11.dp else 14.dp)),
                contentAlignment = Alignment.Center
            ) {
                GradientNoteIcon(size = if (compact) 21.dp else 27.dp)
            }
            Spacer(Modifier.width(if (compact) 9.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track?.title ?: "Müzik seçilmedi",
                    color = Color.White,
                    fontSize = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 16.sp else 20.sp)
                )
                Text(
                    text = buildString {
                        append(track?.artist ?: "Sanatçı bilinmiyor")
                        track?.album?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                        if (track?.isDemo == true) append(" · Demo")
                    },
                    color = RmTextSecondary,
                    fontSize = if (compact) 9.5.sp else 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
                )
            }
            if (isPlaying) {
                EqualizerBadge(compact = compact)
            }
        }

        Spacer(Modifier.height(if (compact) 2.dp else 5.dp))

        Slider(
            value = fraction,
            onValueChange = { dragFraction = it },
            onValueChangeFinished = {
                val target = dragFraction
                if (target != null && duration > 0L) onSeek((target * duration).toLong())
                dragFraction = null
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = RmAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 20.dp else 26.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTime((fraction * duration).toLong()),
                color = RmTextSecondary,
                fontSize = if (compact) 8.5.sp else 10.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(lineHeight = 12.sp)
            )
            Spacer(Modifier.weight(1f))
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MusicControlButton(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = if (shuffle) "Karışık çalmayı kapat" else "Karışık çal",
                    size = if (compact) 27.dp else 34.dp,
                    iconSize = if (compact) 15.dp else 19.dp,
                    tint = if (shuffle) RmAccent else RmTextSecondary,
                    active = shuffle,
                    onClick = onToggleShuffle
                )
                MusicControlButton(
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Önceki parça",
                    size = if (compact) 30.dp else 38.dp,
                    iconSize = if (compact) 19.dp else 24.dp,
                    onClick = onPrevious
                )
                Box(
                    modifier = Modifier
                        .size(if (compact) 36.dp else 46.dp)
                        .shadow(
                            elevation = if (compact) 8.dp else 12.dp,
                            shape = CircleShape,
                            ambientColor = RmAccent.copy(alpha = 0.7f),
                            spotColor = RmAccent.copy(alpha = 0.6f)
                        )
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(Color(0xFFF0528A), RmAccent, Color(0xFFD6155B))))
                        .clickable(role = Role.Button, onClick = onPlayPause)
                        .semantics { contentDescription = if (isPlaying) "Duraklat" else "Oynat" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(if (compact) 21.dp else 26.dp)
                    )
                }
                MusicControlButton(
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Sonraki parça",
                    size = if (compact) 30.dp else 38.dp,
                    iconSize = if (compact) 19.dp else 24.dp,
                    onClick = onNext
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = formatTime(duration),
                color = RmTextSecondary,
                fontSize = if (compact) 8.5.sp else 10.5.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(lineHeight = 12.sp)
            )
        }
    }
}

@Composable
private fun EqualizerBadge(compact: Boolean) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(RmGreen.copy(alpha = 0.16f))
            .border(1.dp, RmGreen.copy(alpha = 0.4f), RoundedCornerShape(50))
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 3.dp else 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = "Çalıyor",
            tint = RmGreen,
            modifier = Modifier.size(if (compact) 12.dp else 15.dp)
        )
    }
}

@Composable
private fun MusicControlButton(
    icon: ImageVector,
    contentDescription: String,
    size: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    tint: Color = RmTextPrimary,
    active: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (active) RmAccent.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.07f))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun TrackRow(
    index: Int,
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    compact: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 1.5.dp else 2.dp)
            .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
            .background(if (isCurrent) RmAccent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 27.dp else 35.dp)
                .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                .background(
                    if (isCurrent) Brush.linearGradient(listOf(Color(0xFFD81B60), Color(0xFF880E4F)))
                    else Brush.linearGradient(listOf(RmPanelRaised, RmPanelRaised))
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isCurrent) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 15.dp else 19.dp)
                )
            } else {
                Text(
                    text = (index + 1).toString().padStart(2, '0'),
                    color = RmTextSecondary,
                    fontSize = if (compact) 8.5.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(lineHeight = 12.sp)
                )
            }
        }
        Spacer(Modifier.width(if (compact) 7.dp else 10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = track.title,
                    color = if (isCurrent) Color.White else RmTextPrimary,
                    fontSize = if (compact) 11.sp else 13.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track.isDemo) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "DEMO",
                        color = Color(0xFF151824),
                        fontSize = 7.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFFFD54F))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = "${track.artist} · ${formatTime(track.durationMs)}",
                color = RmTextTertiary,
                fontSize = if (compact) 9.sp else 10.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 11.sp else 13.sp)
            )
        }
        if (isCurrent) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = RmAccent,
                modifier = Modifier.size(if (compact) 16.dp else 19.dp)
            )
        }
    }
}

@Composable
private fun EmptyTrackList(source: MusicSource, volumesPresent: Boolean, compact: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = RmTextTertiary,
                modifier = Modifier.size(if (compact) 26.dp else 34.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (source) {
                    MusicSource.PHONE -> "Telefonda müzik dosyası bulunamadı."
                    MusicSource.USB -> if (volumesPresent) "USB bellekte müzik dosyası yok." else "Takılı USB bellek yok."
                    MusicSource.SD -> if (volumesPresent) "SD kartta müzik dosyası yok." else "Takılı SD kart yok."
                },
                color = RmTextSecondary,
                fontSize = if (compact) 10.5.sp else 12.5.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when (source) {
                    MusicSource.PHONE -> "Demo parçayı yukarıdaki karttan çalabilirsin."
                    MusicSource.USB -> "USB belleğini takıp yenile butonuna bas."
                    MusicSource.SD -> "SD kartı takıp yenile butonuna bas."
                },
                color = RmTextTertiary,
                fontSize = if (compact) 9.sp else 11.sp
            )
        }
    }
}

internal fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

internal fun Float.formatRate(): String = String.format(Locale.US, "%.1fx", this)

@Suppress("unused")
private fun unusedRound(value: Float): Int = value.roundToInt()
