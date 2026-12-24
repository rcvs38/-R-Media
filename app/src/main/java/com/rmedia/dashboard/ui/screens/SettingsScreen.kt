package com.rmedia.dashboard.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.data.AppIconLoader
import com.rmedia.dashboard.data.AppPreferences
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.AssistantEngine
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.data.VoiceAssistantMode
import com.rmedia.dashboard.data.toSlot
import com.rmedia.dashboard.notifications.MessageChannels
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.system.UpdateManager
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.components.SlotIcon
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmGreen
import com.rmedia.dashboard.ui.theme.RmPanel
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import java.util.Locale

internal enum class SettingsTab(val label: String, val emoji: String) {
    APPS("Uygulamalar", "🧩"),
    SPEECH("Sesli Okuma", "🔊"),
    CAR("Araç Bağlantısı", "🚗"),
    APPEARANCE("Görünüm", "🎨"),
    PERMISSIONS("İzinler", "🛡️"),
    UPDATE("Güncelleme", "↻")
}

/** İzin sekmesindeki alt detay sayfaları. */
internal enum class PermissionDetail(val key: String, val title: String) {
    MEDIA("MEDIA", "Müzik / Video / USB"),
    MICROPHONE("MICROPHONE", "Mikrofon"),
    CONTACTS("CONTACTS", "Rehber"),
    PHONE("PHONE", "Telefon"),
    LOCATION("LOCATION", "Konum / GPS"),
    NOTIFICATIONS("NOTIFICATIONS", "Bildirim Erişimi");

    companion object {
        fun fromKey(key: String): PermissionDetail? =
            entries.firstOrNull { it.key == key }
    }
}

/**
 * İzin kategorisinin detay sayfası: başlıkta "Ger" geri butonu,
 * içerikte kategoriye özel "Aç/Kapa" anahtarları.
 */
@Composable
internal fun PermissionDetailPage(
    detail: PermissionDetail,
    onBack: () -> Unit,
    viewModel: RMediaViewModel,
    dims: RmDimens,
    context: android.content.Context
) {
    val compact = dims.compact
    val prefs = viewModel.prefs

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        // ---------------------------------------------------- Ger (back) başlığı
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.ArrowBack,
                contentDescription = "Ger",
                tint = RmAccent,
                modifier = Modifier
                    .size(if (compact) 22.dp else 26.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { onBack() }
                    .padding(if (compact) 3.dp else 4.dp)
            )
            Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
            Text(
                text = detail.title,
                color = Color.White,
                fontSize = if (compact) 12.sp else 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(RmPanelRaised)
                    .border(1.dp, RmBorder, RoundedCornerShape(50))
                    .clickable(role = Role.Button) { onBack() }
                    .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 5.dp else 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "← Geri",
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        when (detail) {
            PermissionDetail.MEDIA -> MediaDetailContent(prefs = prefs, compact = compact)
            PermissionDetail.MICROPHONE -> MicrophoneDetailContent(prefs = prefs, compact = compact)
            PermissionDetail.CONTACTS -> ContactsDetailContent(prefs = prefs, compact = compact)
            PermissionDetail.PHONE -> PhoneDetailContent(prefs = prefs, compact = compact)
            PermissionDetail.LOCATION -> LocationDetailContent(prefs = prefs, compact = compact)
            PermissionDetail.NOTIFICATIONS -> NotificationsDetailContent(prefs = prefs, compact = compact)
        }
    }
}

/** Müzik / Video / USB detay ayarları. */
@Composable
private fun MediaDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    DetailSwitchCard(
        title = "Otomatik USB Taraması",
        description = "USB bellek takıldığında medya kütüphanesi otomatik taranır.",
        checked = prefs.autoUsbScan,
        onToggle = { prefs.autoUsbScan = it }
    )
    DetailSwitchCard(
        title = "Harici Depolamayı Dahil Et",
        description = "USB bellek ve SD kart birimleri müzik kütüphanesine eklenir.",
        checked = prefs.includeRemovableStorage,
        onToggle = { prefs.includeRemovableStorage = it }
    )
    DetailSwitchCard(
        title = "Video Dosyalarını Tara",
        description = "MP4, MKV, WEBM ve AVI dosyaları da kütüphaneye eklenir.",
        checked = prefs.scanVideoFiles,
        onToggle = { prefs.scanVideoFiles = it }
    )
}

/** Mikrofon detay ayarları. */
@Composable
private fun MicrophoneDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    DetailSwitchCard(
        title = "Türkçe Sesli Komutlar",
        description = "\"Şarkıyı değiştir\", \"Ara\" gibi komutlar mikrofonla dinlenir.",
        checked = prefs.micCommandsEnabled,
        onToggle = { prefs.micCommandsEnabled = it }
    )
    DetailSwitchCard(
        title = "Asistan Sürekli Dinleme",
        description = "\"Hey R-Media\" anahtar kelimesi sürekli dinlenir (daha fazla pil kullanır).",
        checked = prefs.assistantAlwaysListening,
        onToggle = { prefs.assistantAlwaysListening = it }
    )
}

/** Rehber detay ayarları. */
@Composable
private fun ContactsDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    DetailSwitchCard(
        title = "İsimleri Komutlarda Çözümle",
        description = "Sesli komutlarda geçen isimler rehberden bulunur.",
        checked = prefs.contactsResolveEnabled,
        onToggle = { prefs.contactsResolveEnabled = it }
    )
    DetailSwitchCard(
        title = "Sesle Kişi Arama",
        description = "\"Babamı ara\", \"Ahmet'i çaldır\" gibi komutlarla rehberden aranır.",
        checked = prefs.voiceContactCall,
        onToggle = { prefs.voiceContactCall = it }
    )
}

/** Telefon detay ayarları. */
@Composable
private fun PhoneDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    DetailSwitchCard(
        title = "Doğrudan Arama",
        description = "CALL_PHONE izniyle rehberdeki kişi tek dokunuşla aranır.",
        checked = prefs.directCallEnabled,
        onToggle = { prefs.directCallEnabled = it }
    )
    DetailSwitchCard(
        title = "Tuş Takımı Yedeği",
        description = "Arama izni yoksa numara varsayılan çeviricide (tuş takımı) açılır.",
        checked = prefs.dialerFallback,
        onToggle = { prefs.dialerFallback = it }
    )
}

/** Konum / GPS detay ayarları. */
@Composable
private fun LocationDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    DetailSwitchCard(
        title = "GPS Hız Uyarısı",
        description = "Alt durum şeridinde anlık hız gösterilir ve eşiği aşınca uyarı verir.",
        checked = prefs.gpsSpeedWarningEnabled,
        onToggle = { prefs.gpsSpeedWarningEnabled = it }
    )
    DetailSwitchCard(
        title = "Rota ve Navigasyon",
        description = "\"Eve git\", \"İşe git\" komutları için konum hizmetleri kullanılır.",
        checked = prefs.locationRouteEnabled,
        onToggle = { prefs.locationRouteEnabled = it }
    )
    SettingCard(compact = compact) {
        Column {
            Text(
                text = "Hız Uyarısı Eşiği: ${prefs.gpsSpeedWarningLimit} km/s",
                color = Color.White,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Bu hızın üzerine çıkıldığında uyarı verilir (60-220 km/s arası).",
                color = RmTextSecondary,
                fontSize = if (compact) 9.sp else 10.5.sp
            )
        }
    }
}

/** Bildirim erişimi: mesajlaşma uygulamaları için uygulama bazlı aç/kapa. */
@Composable
private fun NotificationsDetailContent(prefs: com.rmedia.dashboard.data.AppPreferences, compact: Boolean) {
    val apps = mutableMapOf<String, String>()
    MessageChannels.whatsAppPackages.forEach { apps[it] = "WhatsApp" }
    MessageChannels.telegramPackages.forEach { apps[it] = "Telegram" }
    MessageChannels.smsPackages.forEach { apps[it] = "SMS" }
    Text(
        text = "Her mesajlaşma uygulaması için bildirimleri ayrı ayrı açabilir veya kapatabilirsiniz.",
        color = RmTextSecondary,
        fontSize = if (compact) 9.5.sp else 11.5.sp
    )
    apps.entries.forEach { (pkg, label) ->
        DetailSwitchCard(
            title = label,
            description = if (prefs.notificationAppEnabled(pkg)) "Bildirimler açık" else "Bildirimler kapalı",
            checked = prefs.notificationAppEnabled(pkg),
            onToggle = { prefs.setNotificationAppEnabled(pkg, it) }
        )
    }
}

/** Detay sayfalarında kullanılan tek satır aç/kapa kartı. */
@Composable
private fun DetailSwitchCard(
    title: String,
    description: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    SettingCard(compact = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    color = RmTextSecondary,
                    fontSize = 9.sp,
                    style = TextStyle(lineHeight = 12.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = RmAccent,
                    uncheckedThumbColor = Color(0xFFB9C0DD),
                    uncheckedTrackColor = RmPanelRaised,
                    uncheckedBorderColor = RmBorder
                )
            )
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    var tab by rememberSaveable { mutableStateOf(SettingsTab.APPS) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding)
    ) {
        Button(
            onClick = { viewModel.restartWizard() },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
            modifier = Modifier.fillMaxWidth().height(if (dims.compact) 40.dp else 48.dp)
        ) {
            Text("Kurulum ve İzin Sihirbazını Başlat", color = Color.White, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(if (dims.compact) 6.dp else 12.dp))

        SettingsScaffold(
            selectedTab = tab,
            onTabSelected = { tab = it },
            dims = dims
        ) {
            when (tab) {
                SettingsTab.APPS -> AppsTab(viewModel, dims)
                SettingsTab.SPEECH -> SpeechTab(viewModel, dims)
                SettingsTab.CAR -> CarTab(viewModel, dims)
                SettingsTab.APPEARANCE -> AppearanceTab(viewModel, dims)
                SettingsTab.PERMISSIONS -> PermissionsTab(viewModel, dims)
                SettingsTab.UPDATE -> UpdateTab(viewModel, dims, onCheckUpdates = { viewModel.checkForUpdates() })
            }
        }
    }
}

/** Sekme çubuğu + içerik alanı; @Preview'ler bu iskeleti kullanır. */
@Composable
internal fun SettingsScaffold(
    selectedTab: SettingsTab,
    onTabSelected: (SettingsTab) -> Unit,
    dims: RmDimens,
    content: @Composable () -> Unit
) {
    val compact = dims.compact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        // ------------------------------------------------------ Sekme çubuğu
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            SettingsTab.entries.forEach { item ->
                val selected = item == selectedTab
                val shape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 29.dp else 36.dp)
                        .clip(shape)
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0)))
                            } else {
                                Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) Color.White.copy(alpha = 0.30f) else RmBorder,
                            shape = shape
                        )
                        .clickable(role = Role.Tab) { onTabSelected(item) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.emoji,
                        fontSize = if (compact) 10.sp else 12.sp,
                        style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
                    )
                    Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                    Text(
                        text = item.label,
                        color = if (selected) Color.White else RmTextSecondary,
                        fontSize = if (compact) 10.5.sp else 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            content()
        }
    }
}

// =====================================================================
// 1) Uygulama Ekle / Değiştir
// =====================================================================

@Composable
private fun AppsTab(viewModel: RMediaViewModel, dims: RmDimens) {
    val installed by viewModel.installedApps.collectAsStateWithLifecycle()
    val loading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val warning by viewModel.slotWarning.collectAsStateWithLifecycle()
    // Hangi kart yuvasının değiştirileceği: 1..6. Varsayılan son kart (6) eski davranışla uyumlu.
    var targetSlot by rememberSaveable { mutableIntStateOf(5) }
    val safeSlot = targetSlot.coerceIn(0, 5)
    AppsTabContent(
        installed = installed,
        loading = loading,
        slots = slots,
        warning = warning,
        dims = dims,
        onDismissWarning = viewModel::dismissSlotWarning,
        onAssignBuiltIn = { builtIn -> viewModel.assignBuiltInToSlot(builtIn, safeSlot) },
        onAssignInstalled = { appItem -> viewModel.assignInstalledAppToSlot(appItem, safeSlot) },
        selectedSlot = safeSlot,
        onSelectSlot = { targetSlot = it.coerceIn(0, 5) }
    )
}

/** Uygulama Ekle / Değiştir sekmesinin ViewModel'siz hali (@Preview). */
@Composable
internal fun AppsTabContent(
    installed: List<InstalledApp>,
    loading: Boolean,
    slots: List<AppSlot>,
    warning: String?,
    dims: RmDimens,
    onDismissWarning: () -> Unit,
    onAssignBuiltIn: (BuiltInApp) -> Unit,
    onAssignInstalled: (InstalledApp) -> Unit,
    selectedSlot: Int = 5,
    onSelectSlot: (Int) -> Unit = {}
) {
    val compact = dims.compact
    var query by rememberSaveable { mutableStateOf("") }

    val filtered = remember(installed, query) {
        val q = query.trim().lowercase(Locale("tr", "TR"))
        if (q.isEmpty()) installed else installed.filter {
            it.label.lowercase(Locale("tr", "TR")).contains(q) || it.packageName.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        Text(
            text = "Değiştirmek istediğin kart yuvasını seç, sonra aşağıdan bir uygulamaya dokun. Seçili yuva hemen değişir ve DataStore'a kaydedilir. (${slots.size}/6 dolu)",
            color = RmTextSecondary,
            fontSize = if (compact) 9.5.sp else 11.5.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )

        // 6 kart yuvası seçici: herhangi bir kart doğrudan değiştirilebilir.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (index in 0 until 6) {
                val slot = slots.getOrNull(index)
                val selected = index == selectedSlot
                val shape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(
                            if (selected) {
                                Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0)))
                            } else {
                                Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                            }
                        )
                        .border(
                            1.dp,
                            if (selected) Color.White.copy(alpha = 0.32f) else RmBorderSoft,
                            shape
                        )
                        .clickable(role = Role.Tab) { onSelectSlot(index) }
                        .padding(
                            horizontal = if (compact) 6.dp else 8.dp,
                            vertical = if (compact) 3.dp else 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${index + 1}",
                        color = if (selected) Color.White else RmTextTertiary,
                        fontSize = if (compact) 8.5.sp else 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
                    if (slot != null) {
                        SlotIcon(slot = slot, size = if (compact) 14.dp else 17.dp)
                        Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
                        Text(
                            text = slot.title,
                            color = if (selected) Color.White else RmTextPrimary,
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else {
                        Text(
                            text = "Boş",
                            color = if (selected) Color.White else RmTextTertiary,
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Kartlar doluysa gösterilen uyarı
        if (warning != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                    .background(Color(0xFF3A2A12))
                    .border(1.dp, Color(0xFFFFB74D).copy(alpha = 0.65f), RoundedCornerShape(if (compact) 10.dp else 12.dp))
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFFC46B),
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
                Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                Text(
                    text = warning.orEmpty(),
                    color = Color(0xFFFFE0B2),
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .size(if (compact) 22.dp else 25.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onDismissWarning() }
                        .semantics { contentDescription = "Uyarıyı kapat" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color(0xFFFFE0B2),
                        modifier = Modifier.size(if (compact) 13.dp else 15.dp)
                    )
                }
            }
        }

        // Gömülü uygulamaları geri getirme şeridi + arama kutusu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.5.sp else 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(RmAccent),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Row(
                        modifier = Modifier
                            .height(if (compact) 28.dp else 34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(RmPanelSoft)
                            .border(1.dp, RmBorder, RoundedCornerShape(50))
                            .padding(horizontal = if (compact) 8.dp else 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = RmTextTertiary,
                            modifier = Modifier.size(if (compact) 13.dp else 16.dp)
                        )
                        Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Uygulama ara…",
                                    color = RmTextTertiary,
                                    fontSize = if (compact) 10.5.sp else 12.sp
                                )
                            }
                            inner()
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Aramayı temizle",
                                tint = RmTextSecondary,
                                modifier = Modifier
                                    .size(if (compact) 14.dp else 17.dp)
                                    .clickable(role = Role.Button) { query = "" }
                            )
                        }
                    }
                }
            )
        }

        // Gömülü (silinemeyen) uygulamaları tekrar karta ekleme kısayolları
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Gömülü:",
                color = RmTextTertiary,
                fontSize = if (compact) 8.5.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            BuiltInApp.entries.forEach { builtIn ->
                val shape = RoundedCornerShape(50)
                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(RmPanelRaised)
                        .border(1.dp, RmBorderSoft, shape)
                        .clickable(role = Role.Button) { onAssignBuiltIn(builtIn) }
                        .padding(
                            horizontal = if (compact) 6.dp else 8.dp,
                            vertical = if (compact) 3.dp else 4.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SlotIcon(slot = builtIn.toSlot(), size = if (compact) 14.dp else 17.dp)
                    Spacer(Modifier.width(if (compact) 4.dp else 5.dp))
                    Text(
                        text = builtIn.title,
                        color = RmTextPrimary,
                        fontSize = if (compact) 8.5.sp else 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Yüklü uygulamalar ızgarası
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 12.dp else 15.dp))
                .background(RmPanelSoft)
                .border(1.dp, RmBorderSoft, RoundedCornerShape(if (compact) 12.dp else 15.dp))
        ) {
            when {
                loading -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = RmAccent, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Yüklü uygulamalar taranıyor…",
                        color = RmTextSecondary,
                        fontSize = if (compact) 10.sp else 12.sp
                    )
                }

                filtered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (installed.isEmpty()) "Açılabilir uygulama bulunamadı." else "\"$query\" ile eşleşen uygulama yok.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 10.sp else 12.sp
                    )
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (compact) 148.dp else 182.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(if (compact) 6.dp else 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                ) {
                    items(filtered, key = { it.packageName }) { appItem ->
                        InstalledAppRow(appItem = appItem, compact = compact) {
                            onAssignInstalled(appItem)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InstalledAppRow(
    appItem: InstalledApp,
    compact: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(appItem.packageName) { AppIconLoader.load(context, appItem.packageName) }
    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RmPanelRaised)
            .border(1.dp, RmBorderSoft, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${appItem.label} uygulamasını karta ata" }
            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(if (compact) 26.dp else 32.dp)
                    .clip(RoundedCornerShape(if (compact) 7.dp else 9.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (compact) 26.dp else 32.dp)
                    .clip(RoundedCornerShape(if (compact) 7.dp else 9.dp))
                    .background(Color(0xFF39406E)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
            }
        }
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = appItem.label,
                color = RmTextPrimary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
            )
            Text(
                text = appItem.packageName,
                color = RmTextTertiary,
                fontSize = if (compact) 7.5.sp else 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 9.sp else 11.sp)
            )
        }
    }
}

// =====================================================================
// 2) Türkçe Sesli Okuma
// =====================================================================

@Composable
private fun SpeechTab(viewModel: RMediaViewModel, dims: RmDimens) {
    val autoRead by viewModel.autoRead.collectAsStateWithLifecycle()
    val rate by viewModel.speechRate.collectAsStateWithLifecycle()
    val languageAvailable by viewModel.speech.languageAvailable.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.speech.isSpeaking.collectAsStateWithLifecycle()
    val selectedVoice by viewModel.speech.selectedVoice.collectAsStateWithLifecycle()
    val selectedVoiceQuality by viewModel.speech.selectedVoiceQuality.collectAsStateWithLifecycle()
    val assistantEngine by viewModel.assistantEngine.collectAsStateWithLifecycle()
    val voiceAssistantMode by viewModel.voiceAssistantMode.collectAsStateWithLifecycle()
    val gpsSpeedEnabled by viewModel.gpsSpeedEnabled.collectAsStateWithLifecycle()
    val homeAddress by viewModel.homeAddress.collectAsStateWithLifecycle()
    val workAddress by viewModel.workAddress.collectAsStateWithLifecycle()
    SpeechTabContent(
        autoRead = autoRead,
        rate = rate,
        languageAvailable = languageAvailable,
        isSpeaking = isSpeaking,
        dims = dims,
        onAutoReadChange = viewModel::setAutoRead,
        onRateChange = { viewModel.setSpeechRate(it) },
        onTestSpeech = viewModel::testSpeech,
        onStopSpeech = { viewModel.speech.stop() },
        assistantEngine = assistantEngine,
        voiceAssistantMode = voiceAssistantMode,
        gpsSpeedEnabled = gpsSpeedEnabled,
        homeAddress = homeAddress,
        workAddress = workAddress,
        selectedVoice = selectedVoice,
        selectedVoiceQuality = selectedVoiceQuality,
        onAssistantEngineChange = viewModel::setAssistantEngine,
        onVoiceAssistantModeChange = viewModel::setVoiceAssistantMode,
        onGpsSpeedChange = viewModel::setGpsSpeedEnabled,
        onSaveHomeAddress = viewModel::setHomeAddress,
        onSaveWorkAddress = viewModel::setWorkAddress
    )
}

/** Sesli Okuma sekmesinin ViewModel'siz hali (@Preview). */
@Composable
internal fun SpeechTabContent(
    autoRead: Boolean,
    rate: Float,
    languageAvailable: Boolean?,
    isSpeaking: Boolean,
    dims: RmDimens,
    onAutoReadChange: (Boolean) -> Unit,
    onRateChange: (Float) -> Unit,
    onTestSpeech: () -> Unit,
    onStopSpeech: () -> Unit,
    assistantEngine: AssistantEngine = AssistantEngine.RMEDIA,
    voiceAssistantMode: VoiceAssistantMode = VoiceAssistantMode.HYBRID_SMART,
    gpsSpeedEnabled: Boolean = false,
    homeAddress: String = "",
    workAddress: String = "",
    selectedVoice: String? = null,
    selectedVoiceQuality: Int? = null,
    onAssistantEngineChange: (AssistantEngine) -> Unit = {},
    onVoiceAssistantModeChange: (VoiceAssistantMode) -> Unit = {},
    onGpsSpeedChange: (Boolean) -> Unit = {},
    onSaveHomeAddress: (String) -> Unit = {},
    onSaveWorkAddress: (String) -> Unit = {}
) {
    val compact = dims.compact
    val context = LocalContext.current
    var sliderValue by remember(rate) { mutableStateOf(rate) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        // Otomatik okuma anahtarı
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF3A1B4E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = Color(0xFFE1A6FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Otomatik Türkçe Sesli Okuma",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                    )
                    Text(
                        text = "WhatsApp, Telegram ve SMS bildirimleri geldiğinde otomatik okunur.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = autoRead,
                    onCheckedChange = { onAutoReadChange(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RmAccent,
                        uncheckedThumbColor = Color(0xFFB9C0DD),
                        uncheckedTrackColor = RmPanelRaised,
                        uncheckedBorderColor = RmBorder
                    )
                )
            }
        }

        // Okuma hızı
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF16304A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = Color(0xFF7FD4FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Okuma Hızı",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Türkçe seslendirme hızı: ${sliderValue.formatRate()}",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp
                    )
                }
                Text(
                    text = sliderValue.formatRate(),
                    color = RmAccent,
                    fontSize = if (compact) 13.sp else 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(lineHeight = 18.sp)
                )
            }
            Spacer(Modifier.height(if (compact) 0.dp else 2.dp))
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    onRateChange(sliderValue)
                    sliderValue = rate
                },
                valueRange = 0.5f..2.0f,
                steps = 14,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = RmAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.14f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 22.dp else 28.dp)
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text("0.5x Yavaş", color = RmTextTertiary, fontSize = if (compact) 8.sp else 9.5.sp)
                Spacer(Modifier.weight(1f))
                Text("1.0x Normal", color = RmTextTertiary, fontSize = if (compact) 8.sp else 9.5.sp)
                Spacer(Modifier.weight(1f))
                Text("2.0x Hızlı", color = RmTextTertiary, fontSize = if (compact) 8.sp else 9.5.sp)
            }
        }

        // ------------------------------------------------- Asistan motoru seçimi
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF1E2A4A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color(0xFF9AD8FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "\"Hey Google\" Asistanı",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Sol taraftaki Hey Google butonunun açacağı asistanı seç. Mikrofon butonu her zaman R-Media Türkçe asistanını dinler.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 5.dp else 7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
            ) {
                AssistantEngine.entries.forEach { item ->
                    val selected = item == assistantEngine
                    val shape = RoundedCornerShape(50)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(if (compact) 29.dp else 35.dp)
                            .clip(shape)
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0)))
                                } else {
                                    Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                                }
                            )
                            .border(1.dp, if (selected) Color.White.copy(alpha = 0.30f) else RmBorder, shape)
                            .clickable(role = Role.Button) { onAssistantEngineChange(item) }
                            .semantics { contentDescription = "${item.label} seç" },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.emoji,
                            fontSize = if (compact) 9.5.sp else 11.5.sp,
                            style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                        )
                        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                        Text(
                            text = item.label,
                            color = if (selected) Color.White else RmTextSecondary,
                            fontSize = if (compact) 9.5.sp else 11.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // ------------------------------------------------- Sesli Asistan Modu
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF2A1E4A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = Color(0xFFD8A8FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sesli Asistan Modu",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "R-Media'nın sesli komutlara nasıl yanıt vereceğini seçin. Hibrit mod araç komutlarını yerel işler, genel soruları Google'ya yönlendirir.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
            }
            Spacer(Modifier.height(if (compact) 5.dp else 7.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
            ) {
                VoiceAssistantMode.entries.forEach { item ->
                    val selected = item == voiceAssistantMode
                    val shape = RoundedCornerShape(if (compact) 10.dp else 12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 48.dp else 56.dp)
                            .clip(shape)
                            .background(
                                if (selected) {
                                    Brush.horizontalGradient(listOf(Color(0xFF3A1B4E), Color(0xFF5C2D7A)))
                                } else {
                                    Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                                }
                            )
                            .border(1.dp, if (selected) Color(0xFFE91E63).copy(alpha = 0.5f) else RmBorder, shape)
                            .clickable(role = Role.Button) { onVoiceAssistantModeChange(item) }
                            .semantics { contentDescription = "${item.label} seç" },
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.emoji,
                            fontSize = if (compact) 14.sp else 18.sp,
                            style = TextStyle(lineHeight = if (compact) 18.sp else 22.sp)
                        )
                        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = item.label,
                                color = if (selected) Color.White else RmTextPrimary,
                                fontSize = if (compact) 11.sp else 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = item.description,
                                color = if (selected) Color(0xFFD8A8FF) else RmTextSecondary,
                                fontSize = if (compact) 8.5.sp else 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Seçili",
                                tint = RmAccent,
                                modifier = Modifier.size(if (compact) 20.dp else 24.dp).padding(end = if (compact) 8.dp else 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // ------------------------------------------- Canlı GPS hız göstergesi
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF163A34)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = Color(0xFF7FE8D0),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Canlı GPS Hız Göstergesi",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                    )
                    Text(
                        text = "Alt durum şeridinde anlık hızı km/h olarak gösterir. Konum izni gerekir.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = gpsSpeedEnabled,
                    onCheckedChange = { onGpsSpeedChange(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RmAccent,
                        uncheckedThumbColor = Color(0xFFB9C0DD),
                        uncheckedTrackColor = RmPanelRaised,
                        uncheckedBorderColor = RmBorder
                    )
                )
            }
        }

        // --------------------------------------------- Kayıtlı Ev / İş adresleri
        SettingCard(compact = compact) {
            Text(
                text = "Kayıtlı Adresler (Ev / İş)",
                color = Color.White,
                fontSize = if (compact) 11.5.sp else 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "\"Eve git\" ya da \"İşe git\" dediğinde rota bu adreslere göre hazırlanır.",
                color = RmTextSecondary,
                fontSize = if (compact) 9.sp else 10.5.sp,
                style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
            )
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            AddressSettingRow(
                label = "🏠 Ev adresi",
                value = homeAddress,
                placeholder = "Örn. Berliner Str. 12, Frankfurt",
                compact = compact,
                onSave = onSaveHomeAddress
            )
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            AddressSettingRow(
                label = "🏢 İş adresi",
                value = workAddress,
                placeholder = "Örn. Main Tower, Frankfurt",
                compact = compact,
                onSave = onSaveWorkAddress
            )
        }

        // Dil / motor durumu
        val voiceQualityText = when (selectedVoiceQuality) {
            500 -> "Çok Yüksek kalite"
            400 -> "Yüksek kalite"
            300 -> "Normal kalite"
            200 -> "Düşük kalite"
            100 -> "Çok Düşük kalite"
            else -> null
        }
        val statusText = when (languageAvailable) {
            null -> "Türkçe ses motoru hazırlanıyor…"
            true -> buildString {
                append("Türkçe (tr-TR) ses motoru hazır.")
                if (!selectedVoice.isNullOrBlank()) {
                    append(" Ses: $selectedVoice")
                    if (voiceQualityText != null) append(" ($voiceQualityText)")
                }
            }
            false -> "Türkçe ses verisi bulunamadı. Cihazın TTS ayarlarından Türkçe sesi yükleyin."
        }
        val statusOk = languageAvailable == true
        val statusColor = when (languageAvailable) {
            true -> RmGreen
            false -> Color(0xFFFFB74D)
            null -> RmTextSecondary
        }
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 8.dp else 10.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(Modifier.width(if (compact) 7.dp else 9.dp))
                Text(
                    text = statusText,
                    color = if (statusOk) Color(0xFFB9F5D3) else statusColor,
                    fontSize = if (compact) 9.5.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp),
                    modifier = Modifier.weight(1f)
                )
                if (languageAvailable == false) {
                    Spacer(Modifier.width(6.dp))
                    SmallPillButton(
                        text = "TTS Ayarları",
                        compact = compact,
                        onClick = { PermissionUtils.openTtsSettings(context) }
                    )
                }
            }
        }

        // Türkçe ses testi
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (compact) 34.dp else 42.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0))))
                    .clickable(role = Role.Button) { onTestSpeech() }
                    .semantics { contentDescription = "Türkçe ses testi başlat" },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🔊  Türkçe Ses Testi",
                    color = Color.White,
                    fontSize = if (compact) 11.5.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                )
            }
            if (isSpeaking) {
                SmallPillButton(
                    text = "Durdur",
                    compact = compact,
                    onClick = onStopSpeech
                )
            }
        }

        Text(
            text = "Sesli okuma; gelen mesajın göndericisi ve içeriğini \"Anne: Akşam yemeğe geliyor musun?\" biçiminde Türkçe okur. Mesajlar ekranındaki 🔊 Sesli Oku butonu her mesajı anında okur. Ses motoru cihazda yoksa Google Play'den \"Speech Recognition & Synthesis\" ve Türkçe ses paketini yükleyin.",
            color = RmTextTertiary,
            fontSize = if (compact) 8.5.sp else 10.sp,
            style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
        )
    }
}

// =====================================================================
// 4) Araç Bağlantısı (Bluetooth, Park Yeri, Gece Sürüşü)
// =====================================================================

@Composable
private fun CarTab(viewModel: RMediaViewModel, dims: RmDimens) {
    val autoLaunchBt by viewModel.autoLaunchOnBluetooth.collectAsStateWithLifecycle()
    val autoBrightness by viewModel.autoBrightnessEnabled.collectAsStateWithLifecycle()
    val parkingLat = viewModel.prefs.parkingLatitude
    val parkingLng = viewModel.prefs.parkingLongitude
    val parkingTime = viewModel.prefs.parkingTimestamp
    val hasParking = parkingLat != 0.0 && parkingLng != 0.0 && parkingTime > 0
    val quickReplies by viewModel.quickReplyTemplates.collectAsStateWithLifecycle()

    CarTabContent(
        autoLaunchOnBluetooth = autoLaunchBt,
        autoBrightnessEnabled = autoBrightness,
        hasParkingLocation = hasParking,
        parkingLat = parkingLat,
        parkingLng = parkingLng,
        parkingTimestamp = parkingTime,
        quickReplyTemplates = quickReplies,
        dims = dims,
        onAutoLaunchBtChange = { viewModel.prefs.autoLaunchOnBluetooth = it },
        onAutoBrightnessChange = viewModel::setAutoBrightnessEnabled,
        onNavigateToParking = viewModel::navigateToParkingLocation,
        onAddQuickReply = viewModel::addQuickReplyTemplate,
        onRemoveQuickReply = viewModel::removeQuickReplyTemplate
    )
}

/** Araç Bağlantısı sekmesinin ViewModel'siz hali (@Preview). */
@Composable
internal fun CarTabContent(
    autoLaunchOnBluetooth: Boolean,
    autoBrightnessEnabled: Boolean,
    hasParkingLocation: Boolean,
    parkingLat: Double,
    parkingLng: Double,
    parkingTimestamp: Long,
    quickReplyTemplates: List<String>,
    dims: RmDimens,
    onAutoLaunchBtChange: (Boolean) -> Unit,
    onAutoBrightnessChange: (Boolean) -> Unit,
    onNavigateToParking: () -> Unit,
    onAddQuickReply: (String) -> Unit,
    onRemoveQuickReply: (Int) -> Unit
) {
    val compact = dims.compact
    var newReplyDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        // ------------------------------------------------- Bluetooth otomatik başlatma
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF1E2A4A)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DirectionsCar,
                        contentDescription = null,
                        tint = Color(0xFF9AD8FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aracın Bluetooth'u Bağlandığında",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Araç Bluetooth'u bağlandığında R-Media otomatik açılır. Araçtan inip Bluetooth ayrıldığında park konumu kaydedilir.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = autoLaunchOnBluetooth,
                    onCheckedChange = { onAutoLaunchBtChange(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RmAccent,
                        uncheckedThumbColor = Color(0xFFB9C0DD),
                        uncheckedTrackColor = RmPanelRaised,
                        uncheckedBorderColor = RmBorder
                    )
                )
            }
        }

        // ------------------------------------------------- Park yeri hafızası
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF163A34)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalParking,
                        contentDescription = null,
                        tint = Color(0xFF7FE8D0),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Park Yeri Hafızası",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (hasParkingLocation) {
                        val timeAgo = (System.currentTimeMillis() - parkingTimestamp) / 60_000L
                        val timeStr = when {
                            timeAgo < 1 -> "az önce"
                            timeAgo < 60 -> "$timeAgo dk önce"
                            timeAgo < 24 * 60 -> "${timeAgo / 60} sa önce"
                            else -> "${timeAgo / (24 * 60)} gn önce"
                        }
                        Text(
                            text = "Son park: $timeStr · ($parkingLat, $parkingLng)",
                            color = RmTextSecondary,
                            fontSize = if (compact) 9.sp else 10.5.sp,
                            style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                        )
                    } else {
                        Text(
                            text = "Henüz park konumu kaydedilmedi. Araç Bluetooth'u ayrıldığında kaydedilecek.",
                            color = RmTextSecondary,
                            fontSize = if (compact) 9.sp else 10.5.sp,
                            style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                        )
                    }
                }
                if (hasParkingLocation) {
                    Spacer(Modifier.width(8.dp))
                    SmallPillButton(
                        text = "Aracıma Yürü",
                        compact = compact,
                        onClick = onNavigateToParking
                    )
                }
            }
        }

        // ------------------------------------------------- Otomatik ekran parlaklığı (Gece sürüşü)
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 30.dp else 38.dp)
                        .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                        .background(Color(0xFF2A2A1E)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrightnessAuto,
                        contentDescription = null,
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Otomatik Ekran Parlaklığı (Gece Sürüşü)",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Gece sürüşünde sistem otomatik parlaklığını açar. WRITE_SETTINGS izni gerektirir.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = autoBrightnessEnabled,
                    onCheckedChange = { onAutoBrightnessChange(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = RmAccent,
                        uncheckedThumbColor = Color(0xFFB9C0DD),
                        uncheckedTrackColor = RmPanelRaised,
                        uncheckedBorderColor = RmBorder
                    )
                )
            }
        }

        // ------------------------------------------------- Hızlı yanıt şablonları
        SettingCard(compact = compact) {
            Text(
                text = "Hızlı Yanıt Şablonları (Sürüş Modu)",
                color = Color.White,
                fontSize = if (compact) 11.5.sp else 13.5.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Mesajlar ekranında tek dokunuşla gönderilecek hazır yanıtlar. En fazla 10 adet.",
                color = RmTextSecondary,
                fontSize = if (compact) 9.sp else 10.5.sp,
                style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
            )
            Spacer(Modifier.height(if (compact) 4.dp else 6.dp))

            // Mevcut şablonlar
            if (quickReplyTemplates.isNotEmpty()) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                ) {
                    quickReplyTemplates.forEachIndexed { index, template ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                                .background(RmPanelRaised)
                                .border(1.dp, RmBorderSoft, RoundedCornerShape(if (compact) 8.dp else 10.dp))
                                .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 6.dp else 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                        ) {
                            Text(
                                text = "⚡",
                                fontSize = if (compact) 12.sp else 14.sp,
                                style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                            )
                            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                            Text(
                                text = template,
                                color = RmTextPrimary,
                                fontSize = if (compact) 10.sp else 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFF331C2A))
                                    .border(1.dp, Color(0xFF5A2A3D), CircleShape)
                                    .clickable(role = Role.Button) { onRemoveQuickReply(index) }
                                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 4.dp else 5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Şablonu sil",
                                    tint = Color(0xFFFF8FA3),
                                    modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
            }

            // Yeni şablon ekleme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = newReplyDraft,
                    onValueChange = { newReplyDraft = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = RmTextPrimary,
                        fontSize = if (compact) 10.sp else 11.5.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(RmAccent),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(if (compact) 28.dp else 34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(RmPanelRaised)
                                .border(1.dp, RmBorder, RoundedCornerShape(9.dp))
                                .padding(horizontal = if (compact) 8.dp else 10.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (newReplyDraft.isEmpty()) {
                                Text(
                                    text = "Yeni hızlı yanıt yazın…",
                                    color = RmTextTertiary,
                                    fontSize = if (compact) 10.sp else 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    }
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(RmAccent)
                        .clickable(role = Role.Button) {
                            if (newReplyDraft.trim().isNotBlank()) {
                                onAddQuickReply(newReplyDraft.trim())
                                newReplyDraft = ""
                            }
                        }
                        .padding(horizontal = if (compact) 11.dp else 14.dp, vertical = if (compact) 5.dp else 7.dp)
                ) {
                    Text(
                        text = "Ekle",
                        color = Color.White,
                        fontSize = if (compact) 10.sp else 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// =====================================================================
// 5) Görünüm (Arka Plan Teması)
// =====================================================================

@Composable
private fun AppearanceTab(viewModel: RMediaViewModel, dims: RmDimens) {
    val bgTheme by viewModel.backgroundTheme.collectAsStateWithLifecycle()
    AppearanceTabContent(
        bgTheme = bgTheme,
        dims = dims,
        onBgThemeChange = { viewModel.setBackgroundTheme(it) }
    )
}

/** Görünüm sekmesinin ViewModel'siz hali (@Preview). */
@Composable
internal fun AppearanceTabContent(
    bgTheme: Int,
    dims: RmDimens,
    onBgThemeChange: (Int) -> Unit
) {
    val compact = dims.compact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Text(
            text = "Arka plan temasını seçin. Mor Dalga teması, mor tonlarda bir dalga deseni arka planı ve cam efektli paneller sunar.",
            color = RmTextSecondary,
            fontSize = if (compact) 9.5.sp else 11.5.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )

        // Mor Dalga teması seçeneği
        SettingCard(compact = compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 48.dp else 64.dp)
                        .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF6A1B9A), Color(0xFF9C27B0), Color(0xFFE91E63)),
                                start = androidx.compose.ui.geometry.Offset.Zero,
                                end = androidx.compose.ui.geometry.Offset.Infinite
                            )
                        )
                        .border(2.dp, if (bgTheme == AppPreferences.BG_THEME_MOR_WAVE) RmAccent else RmBorderSoft, RoundedCornerShape(if (compact) 10.dp else 12.dp))
                ) {
                    // Mini önizleme: cam efekti
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0x400B0D18))
                            .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xB3131629))
                                .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                        )
                    }
                }
                Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mor Dalga (Varsayılan)",
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Mor tonlarında dalga deseni arka plan + yarı saydam cam paneller",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                if (bgTheme == AppPreferences.BG_THEME_MOR_WAVE) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Seçili",
                        tint = RmAccent,
                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                    )
                }
            }
        }

        // Orijinal Koyu Lacivert teması seçeneği
        SettingCard(compact = compact) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 48.dp else 64.dp)
                        .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                        .background(Color(0xFF0B0D18))
                        .border(2.dp, if (bgTheme == AppPreferences.BG_THEME_ORIGINAL_DARK) RmAccent else RmBorderSoft, RoundedCornerShape(if (compact) 10.dp else 12.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF131629))
                            .clip(RoundedCornerShape(if (compact) 8.dp else 10.dp))
                            .padding(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFF1A1E38))
                                .clip(RoundedCornerShape(if (compact) 6.dp else 8.dp))
                        )
                    }
                }
                Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Orijinal Koyu Lacivert",
                        color = Color.White,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Orijinal koyu mavi/lacivert arka plan + mat paneller (eski görünüm)",
                        color = RmTextSecondary,
                        fontSize = if (compact) 9.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                if (bgTheme == AppPreferences.BG_THEME_ORIGINAL_DARK) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Seçili",
                        tint = RmAccent,
                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                    )
                }
            }
        }

        // Açıklama
        SettingCard(compact = compact) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)) {
                Text(
                    text = "Not: Tema değişikliği anında uygulanır ve DataStore'a kaydedilir. Uygulama yeniden başlatılmadan aktif olur.",
                    color = RmTextTertiary,
                    fontSize = if (compact) 8.5.sp else 10.sp,
                    style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                )
            }
        }
    }
}

/** Kayıtlı Ev / İş adresi satırı: yaz, Kaydet'e bas; değer DataStore'a kalıcı yazılır. */
@Composable
private fun AddressSettingRow(
    label: String,
    value: String,
    placeholder: String,
    compact: Boolean,
    onSave: (String) -> Unit
) {
    var draft by remember(value) { mutableStateOf(value) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = RmTextSecondary,
                fontSize = if (compact) 8.5.sp else 10.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(lineHeight = if (compact) 11.sp else 13.sp)
            )
            Spacer(Modifier.height(2.dp))
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                singleLine = true,
                textStyle = TextStyle(
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(RmAccent),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 28.dp else 34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(RmPanelRaised)
                            .border(1.dp, RmBorder, RoundedCornerShape(9.dp))
                            .padding(horizontal = if (compact) 8.dp else 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = placeholder,
                                color = RmTextTertiary,
                                fontSize = if (compact) 10.sp else 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        inner()
                    }
                }
            )
        }
        SmallPillButton(
            text = "Kaydet",
            compact = compact,
            onClick = { onSave(draft.trim()) }
        )
    }
}

@Composable
private fun SettingCard(
    compact: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 15.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RmPanelSoft)
            .border(1.dp, RmBorderSoft, shape)
            .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 7.dp else 10.dp)
    ) {
        content()
    }
}

@Composable
private fun SmallPillButton(
    text: String,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .height(if (compact) 27.dp else 33.dp)
            .clip(shape)
            .background(RmPanelRaised)
            .border(1.dp, RmBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 11.dp else 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = RmTextPrimary,
            fontSize = if (compact) 10.sp else 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

// =====================================================================
// 3) İzin Kontrol Paneli
// =====================================================================

@Composable
private fun PermissionsTab(viewModel: RMediaViewModel, dims: RmDimens) {
    val context = LocalContext.current
    // Ekrana dönüldüğünde izin durumlarını tazelemek için sayaç.
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Detay alt sayfasının açık olup olmadığı; null ise ana liste görünür.
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }

    val notificationAccess = remember(refresh) { PermissionUtils.hasNotificationAccess(context) }
    val audioGranted = remember(refresh) { PermissionUtils.hasAudioPermission(context) }
    val videoGranted = remember(refresh) { PermissionUtils.hasVideoPermission(context) }
    val micGranted = remember(refresh) { PermissionUtils.hasMicrophonePermission(context) }
    val contactsGranted = remember(refresh) { PermissionUtils.hasContactsPermission(context) }
    val phoneGranted = remember(refresh) { PermissionUtils.hasPhonePermission(context) }
    val locationGranted = remember(refresh) { PermissionUtils.hasLocationPermission(context) }
    val mediaGranted = audioGranted && videoGranted

    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refresh++
        if (PermissionUtils.hasAudioPermission(context) || PermissionUtils.hasVideoPermission(context)) {
            viewModel.postMessage("Medya izinleri verildi. Telefon, USB ve SD kart taranıyor.")
            viewModel.loadSource(com.rmedia.dashboard.media.MusicSource.PHONE, force = true)
        } else {
            viewModel.postMessage("Medya izni verilmedi.")
        }
    }
    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refresh++
        if (granted) viewModel.postMessage("Mikrofon izni verildi. Artık sesle komut verebilirsin.")
        else viewModel.postMessage("Mikrofon izni verilmedi.")
    }
    val contactsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refresh++
        if (granted) viewModel.postMessage("Rehber izni verildi. Artık \"Babamı ara\" diyebilirsin.")
        else viewModel.postMessage("Rehber izni verilmedi.")
    }
    val phoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refresh++
        if (granted) viewModel.postMessage("Telefon izni verildi. Aramalar doğrudan başlatılır.")
        else viewModel.postMessage("Telefon izni verilmedi. Aramalar tuş takımında açılır.")
    }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refresh++
        if (PermissionUtils.hasLocationPermission(context)) {
            viewModel.setGpsSpeedEnabled(true)
            viewModel.postMessage("Konum izni verildi. GPS hız göstergesi açıldı.")
        } else {
            viewModel.postMessage("Konum izni verilmedi.")
        }
    }

    // Güncelleme durumunu topla
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateProgress.collectAsStateWithLifecycle()
    val updateError by viewModel.updateError.collectAsStateWithLifecycle()

    if (detailKey == null) {
        PermissionsTabContent(
        notificationAccess = notificationAccess,
        audioGranted = audioGranted,
        videoGranted = videoGranted,
        micGranted = micGranted,
        contactsGranted = contactsGranted,
        phoneGranted = phoneGranted,
        locationGranted = locationGranted,
        dims = dims,
        onOpenNotificationSettings = { PermissionUtils.openNotificationAccess(context) },
        onRequestMedia = { mediaLauncher.launch(PermissionUtils.mediaPermissions) },
        onRequestMic = { micLauncher.launch(PermissionUtils.microphonePermission) },
        onRequestContacts = { contactsLauncher.launch(PermissionUtils.contactsPermission) },
        onRequestPhone = { phoneLauncher.launch(PermissionUtils.phonePermission) },
        onRequestLocation = {
            if (locationGranted) viewModel.setGpsSpeedEnabled(true)
            else locationLauncher.launch(PermissionUtils.locationPermissions)
        },
        onOpenDeveloperOptions = { PermissionUtils.openDeveloperOptions(context) },
        onOpenAppSettings = { PermissionUtils.openAppDetailsSettings(context) },
        // Güncelleme parametreleri
        updateState = updateState,
        updateProgress = updateProgress,
        updateError = updateError,
        onCheckUpdates = { viewModel.checkForUpdates() },
        onDownloadAndInstall = { activity -> viewModel.downloadAndInstallUpdate(activity) },
        onDismissUpdate = { viewModel.dismissUpdateState() },
        activity = context as? android.app.Activity,
        onOpenDetail = { detailKey = it.key }
    )
    } else {
        PermissionDetailPage(
            detail = PermissionDetail.fromKey(detailKey ?: "MEDIA") ?: PermissionDetail.MEDIA,
            onBack = { detailKey = null },
            viewModel = viewModel,
            dims = dims,
            context = context
        )
    }
}

/** Güncelleme sekmesi: sürüm bilgisi, kontrol ve indirme butonları. */
@Composable
private fun UpdateTab(viewModel: RMediaViewModel, dims: RmDimens, onCheckUpdates: () -> Unit = {}) {
    val context = LocalContext.current
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateProgress.collectAsStateWithLifecycle()
    val updateError by viewModel.updateError.collectAsStateWithLifecycle()
    val currentVersionName = remember(context) {
        runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"
    }
    val compact = dims.compact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Text(
            text = "GitHub Releases üzerinden güncelleme kontrolü",
            color = RmTextSecondary,
            fontSize = if (compact) 9.5.sp else 11.5.sp
        )
        Text(
            text = "Mevcut sürüm: v$currentVersionName",
            color = RmTextPrimary,
            fontSize = if (compact) 12.sp else 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(if (compact) 6.dp else 12.dp))

        // Güncelleme durumu gösterimi
        val state = updateState
        when (state) {
            is com.rmedia.dashboard.system.UpdateManager.UpdateResult.UpdateAvailable -> {
                val release = state.release
                Text(
                    text = "Yeni sürüm mevcut: v${release.versionName}",
                    color = RmGreen,
                    fontSize = if (compact) 11.sp else 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Yayınlanma: ${formatReleaseDate(release.publishedAt)}",
                    color = RmTextSecondary,
                    fontSize = if (compact) 8.5.sp else 10.sp
                )
                Spacer(Modifier.height(if (compact) 6.dp else 8.dp))
                Text(
                    text = release.releaseNotes.take(300),
                    color = RmTextPrimary,
                    fontSize = if (compact) 9.5.sp else 11.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                val progress = updateProgress
                if (progress != null) {
                    val (downloaded, total) = progress
                    if (total > 0) {
                        val percent = (downloaded * 100 / total)
                        Text(
                            text = "İndirme: %$percent",
                            color = RmAccent,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
                val activity = context as? android.app.Activity
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 36.dp else 44.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0))))
                        .clickable(role = androidx.compose.ui.semantics.Role.Button) { activity?.let { viewModel.downloadAndInstallUpdate(it) } }
                        .semantics { contentDescription = "Güncellemeyi indir ve kur" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "İndir ve Kur",
                        color = Color.White,
                        fontSize = if (compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            is com.rmedia.dashboard.system.UpdateManager.UpdateResult.UpToDate -> {
                Row {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 20.dp else 24.dp)
                            .clip(CircleShape)
                            .background(RmGreen.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = RmGreen,
                            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                        )
                    }
                    Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                    Column {
                        Text(
                            text = "Uygulama güncel",
                            color = RmGreen,
                            fontSize = if (compact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "v$currentVersionName - En son sürümü kullanıyorsunuz",
                            color = RmTextSecondary,
                            fontSize = if (compact) 8.5.sp else 10.sp
                        )
                    }
                }
            }
            is com.rmedia.dashboard.system.UpdateManager.UpdateResult.Error -> {
                Row {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 20.dp else 24.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF3B4F).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Error,
                            contentDescription = null,
                            tint = Color(0xFFFF3B4F),
                            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                        )
                    }
                    Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                    Column {
                        Text(
                            text = "Güncelleme kontrolü başarısız",
                            color = Color(0xFFFF3B4F),
                            fontSize = if (compact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = updateError ?: "",
                            color = RmTextSecondary,
                            fontSize = if (compact) 8.5.sp else 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            null -> {
                Row {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 20.dp else 24.dp)
                            .clip(CircleShape)
                            .background(RmBorder),
                        contentAlignment = Alignment.Center
                    ) {
                    }
                    Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                    Text(
                        text = "Güncelleme kontrolü yapılmadı",
                        color = RmTextSecondary,
                        fontSize = if (compact) 11.sp else 13.sp
                    )
                }
            }
        }

        // Kontrol et butonu
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 36.dp else 44.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0))))
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onCheckUpdates() }
                .semantics { contentDescription = "Güncellemeleri kontrol et" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🔍  Güncellemeleri Kontrol Et",
                color = Color.White,
                fontSize = if (compact) 11.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }

        Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
        Text(
            text = "Otomatik güncelleme kontrolü uygulama başlarken sessizce yapılır.",
            color = RmTextTertiary,
            fontSize = if (compact) 8.5.sp else 10.sp
        )
    }
}

/** İzin Kontrol Paneli sekmesinin ViewModel'siz hali (@Preview). */
@Composable
internal fun PermissionsTabContent(
    notificationAccess: Boolean,
    audioGranted: Boolean,
    micGranted: Boolean,
    dims: RmDimens,
    onOpenNotificationSettings: () -> Unit,
    onRequestAudio: () -> Unit = {},
    onRequestMic: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    videoGranted: Boolean = audioGranted,
    contactsGranted: Boolean = false,
    phoneGranted: Boolean = false,
    locationGranted: Boolean = false,
    onRequestMedia: (() -> Unit)? = null,
    onRequestContacts: () -> Unit = {},
    onRequestPhone: () -> Unit = {},
    onRequestLocation: () -> Unit = {},
    onOpenDeveloperOptions: () -> Unit = {},
    // Güncelleme parametreleri (ViewModel'den gelir)
    updateState: com.rmedia.dashboard.system.UpdateManager.UpdateResult? = null,
    updateProgress: Pair<Long, Long>? = null,
    updateError: String? = null,
    onCheckUpdates: () -> Unit = {},
    onDownloadAndInstall: (android.app.Activity) -> Unit = { _ -> },
    onDismissUpdate: () -> Unit = {},
    activity: android.app.Activity? = null,
    onOpenDetail: ((PermissionDetail) -> Unit)? = null
) {
    val compact = dims.compact
    val appContext = androidx.compose.ui.platform.LocalContext.current
    val currentVersionName = remember(appContext) {
        runCatching {
            @Suppress("DEPRECATION")
            appContext.packageManager.getPackageInfo(appContext.packageName, 0).versionName
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "1.0.0"
    }
    val mediaGranted = audioGranted && videoGranted
    val requestMedia = onRequestMedia ?: onRequestAudio
    var detailKey by rememberSaveable { mutableStateOf<String?>(null) }
    // Detay alt sayfasını açan lambda; null ise tıklama devre dışıdır.
    val openDetail: (PermissionDetail) -> Unit = onOpenDetail ?: { }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Text(
            text = "R-Media'nın tüm özelliklerini tek tıkla etkinleştir.",
            color = RmTextSecondary,
            fontSize = if (compact) 9.5.sp else 11.5.sp
        )

        PermissionCard(
            icon = Icons.Rounded.Notifications,
            iconTint = Color(0xFFFFD54F),
            iconBackground = Color(0xFF3A3116),
            title = "Bildirim Erişimi",
            description = "WhatsApp, Telegram ve SMS bildirimlerini yakalar, listeler ve Türkçe sesli okur.",
            granted = notificationAccess,
            compact = compact,
            actionLabel = if (notificationAccess) "Ayarları Aç" else "İzin Ver",
            onAction = onOpenNotificationSettings,
            onDetail = { openDetail(PermissionDetail.NOTIFICATIONS) }
        )

        PermissionCard(
            icon = Icons.Rounded.Storage,
            iconTint = Color(0xFF7FD4FF),
            iconBackground = Color(0xFF16304A),
            title = "Medya / USB / SD Kart",
            description = if (android.os.Build.VERSION.SDK_INT >= 33) {
                "Telefon, USB bellek ve SD karttaki ses (MP3, FLAC, WAV, M4A, OGG) ve video (MP4, MKV, WEBM, AVI) dosyalarını READ_MEDIA_AUDIO + READ_MEDIA_VIDEO ile tarar."
            } else {
                "Telefon, USB bellek ve SD karttaki ses ve video dosyalarını READ_EXTERNAL_STORAGE ile tarar."
            },
            granted = mediaGranted,
            compact = compact,
            actionLabel = if (mediaGranted) "İzin Verildi" else "İzin Ver",
            actionEnabled = !mediaGranted,
            onAction = requestMedia,
            onDetail = { openDetail(PermissionDetail.MEDIA) }
        )

        PermissionCard(
            icon = Icons.Rounded.Mic,
            iconTint = Color(0xFFFF8FB3),
            iconBackground = Color(0xFF3D1B2C),
            title = "Mikrofon",
            description = "Türkçe sesli komut, asistan ve sesli yanıt için konuşma tanımayı kullanır.",
            granted = micGranted,
            compact = compact,
            actionLabel = if (micGranted) "İzin Verildi" else "İzin Ver",
            actionEnabled = !micGranted,
            onAction = onRequestMic,
            onDetail = { openDetail(PermissionDetail.MICROPHONE) }
        )

        PermissionCard(
            icon = Icons.Rounded.Contacts,
            iconTint = Color(0xFF8BE28B),
            iconBackground = Color(0xFF173A22),
            title = "Kişiler (Rehber)",
            description = "\"Babamı ara\", \"Ahmet'i çaldır\", \"Ayşe'ye yaz\" gibi komutlarda isimleri rehberden bulur.",
            granted = contactsGranted,
            compact = compact,
            actionLabel = if (contactsGranted) "İzin Verildi" else "İzin Ver",
            actionEnabled = !contactsGranted,
            onAction = onRequestContacts,
            onDetail = { openDetail(PermissionDetail.CONTACTS) }
        )

        PermissionCard(
            icon = Icons.Rounded.Call,
            iconTint = Color(0xFF9EE7A8),
            iconBackground = Color(0xFF173A22),
            title = "Telefon",
            description = "Rehberdeki kişiyi tek dokunuşla doğrudan arar (CALL_PHONE). İzin yoksa tuş takımı açılır.",
            granted = phoneGranted,
            compact = compact,
            actionLabel = if (phoneGranted) "İzin Verildi" else "İzin Ver",
            actionEnabled = !phoneGranted,
            onAction = onRequestPhone,
            onDetail = { openDetail(PermissionDetail.PHONE) }
        )

        PermissionCard(
            icon = Icons.Rounded.LocationOn,
            iconTint = Color(0xFF7FE8D0),
            iconBackground = Color(0xFF163A34),
            title = "Konum (GPS Hız)",
            description = "Alt durum şeridinde anlık hızı km/h olarak gösterir ve rota için konum sağlar.",
            granted = locationGranted,
            compact = compact,
            actionLabel = if (locationGranted) "Aç" else "İzin Ver",
            onAction = onRequestLocation,
            onDetail = { openDetail(PermissionDetail.LOCATION) }
        )

        // Geliştirici Seçenekleri: Serbest Biçimli Pencereler / Yeniden Boyutlandırmaya Zorla
        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 32.dp else 40.dp)
                        .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                        .background(Color(0xFF2C2545)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = Color(0xFFC7B3FF),
                        modifier = Modifier.size(if (compact) 17.dp else 21.dp)
                    )
                }
                Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Geliştirici Seçenekleri",
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                    )
                    Text(
                        text = "Uygulamaların sağ panelde bölünmüş (split) açılması için \"Serbest Biçimli Pencereler\" ve \"Yeniden Boyutlandırmaya Zorla\" seçeneklerini aç. Tek dokunuşla Geliştirici Seçenekleri'ne git.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 8.5.sp else 10.5.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                SmallPillButton(
                    text = "Geliştirici Seçenekleri",
                    compact = compact,
                    onClick = onOpenDeveloperOptions
                )
            }
        }

        SettingCard(compact = compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = RmTextSecondary,
                    modifier = Modifier.size(if (compact) 15.dp else 18.dp)
                )
                Spacer(Modifier.width(if (compact) 6.dp else 9.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "İzinler verilmiyor mu?",
                        color = RmTextPrimary,
                        fontSize = if (compact) 10.sp else 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Bazı cihazlarda bildirim erişimi yalnızca sistem ayarlarından açılır. Uygulama bilgi ekranını açıp izinleri buradan yönetebilirsin.",
                        color = RmTextTertiary,
                        fontSize = if (compact) 8.5.sp else 10.sp,
                        style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                SmallPillButton(
                    text = "Uygulama Ayarları",
                    compact = compact,
                    onClick = onOpenAppSettings
                )
            }
        }

        // ============================================================
        // Sürüm & Güncelleme kartı
        // ============================================================
        SettingCard(compact = compact) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 40.dp else 48.dp)
                            .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFFE91E63), Color(0xFF9C27B0))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (compact) 20.dp else 24.dp)
                        )
                    }
                    Spacer(Modifier.width(if (compact) 8.dp else 12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sürüm & Güncelleme",
                            color = Color.White,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Mevcut sürüm: v$currentVersionName • GitHub Releases üzerinden güncelleme kontrolü",
                            color = RmTextSecondary,
                            fontSize = if (compact) 9.sp else 10.5.sp,
                            style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                        )
                    }
                }

                // Güncelleme durumu gösterimi
                when (updateState) {
                    is com.rmedia.dashboard.system.UpdateManager.UpdateResult.UpdateAvailable -> {
                        val release = updateState.release
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
                        ) {
                            // Sürüm bilgisi
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Yeni sürüm mevcut: v${release.versionName}",
                                        color = RmGreen,
                                        fontSize = if (compact) 11.sp else 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Yayınlanma: ${formatReleaseDate(release.publishedAt)}",
                                        color = RmTextSecondary,
                                        fontSize = if (compact) 8.5.sp else 10.sp
                                    )
                                }
                                if (release.isPrerelease) {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = if (compact) 6.dp else 8.dp, vertical = 2.dp)
                                            .background(Color(0xFFFFB74D).copy(alpha = 0.2f))
                                            .clip(RoundedCornerShape(4.dp))
                                    ) {
                                        Text(
                                            text = "ÖN SÜRÜM",
                                            color = Color(0xFFFFB74D),
                                            fontSize = if (compact) 7.sp else 8.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            // Yayın notları
                            Text(
                                text = release.releaseNotes.take(300),
                                color = RmTextPrimary,
                                fontSize = if (compact) 9.5.sp else 11.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
                            )

                            // İndirme butonu
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(if (compact) 36.dp else 44.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0))))
                                        .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                            activity?.let { onDownloadAndInstall(it) }
                                        }
                                        .semantics { contentDescription = "Güncellemeyi indir ve kur" },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "İndir ve Kur",
                                        color = Color.White,
                                        fontSize = if (compact) 11.sp else 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                                if (updateProgress != null) {
                                    val (downloaded, total) = updateProgress
                                    val percent = if (total > 0) (downloaded * 100 / total) else 0
                                    Text(
                                        text = "%$percent",
                                        color = RmAccent,
                                        fontSize = if (compact) 12.sp else 14.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }

                            // İndirme ilerleme çubuğu
                            if (updateProgress != null) {
                                val (downloaded, total) = updateProgress
                                if (total > 0) {
                                    androidx.compose.material3.LinearProgressIndicator(
                                        progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f),
                                        color = RmAccent,
                                        trackColor = Color.White.copy(alpha = 0.1f),
                                        modifier = Modifier.fillMaxWidth().height(4.dp)
                                    )
                                }
                            }
                        }
                    }
                    is com.rmedia.dashboard.system.UpdateManager.UpdateResult.UpToDate -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 20.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(RmGreen.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = RmGreen,
                                    modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Uygulama güncel",
                                    color = RmGreen,
                                    fontSize = if (compact) 11.sp else 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "v$currentVersionName - En son sürümü kullanıyorsunuz",
                                    color = RmTextSecondary,
                                    fontSize = if (compact) 8.5.sp else 10.sp
                                )
                            }
                        }
                    }
                    is com.rmedia.dashboard.system.UpdateManager.UpdateResult.Error -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 20.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFF3B4F).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Error,
                                    contentDescription = null,
                                    tint = Color(0xFFFF3B4F),
                                    modifier = Modifier.size(if (compact) 12.dp else 14.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Güncelleme kontrolü başarısız",
                                    color = Color(0xFFFF3B4F),
                                    fontSize = if (compact) 11.sp else 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = updateError ?: updateState.message,
                                    color = RmTextSecondary,
                                    fontSize = if (compact) 8.5.sp else 10.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    null -> {
                        // Henüz kontrol yapılmamış
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Güncelleme kontrolü yapılmadı",
                                    color = RmTextSecondary,
                                    fontSize = if (compact) 11.sp else 13.sp
                                )
                                Text(
                                    text = "Aşağıdaki butona basarak GitHub Releases'tan yeni sürümü kontrol edin",
                                    color = RmTextTertiary,
                                    fontSize = if (compact) 8.5.sp else 10.sp
                                )
                            }
                        }
                    }
                }

                // Kontrol et / Tekrar dene butonu
                if (updateState != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (compact) 32.dp else 38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(RmPanelRaised)
                                .border(1.dp, RmBorder, RoundedCornerShape(50))
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onCheckUpdates() }
                                .semantics { contentDescription = "Güncellemeleri tekrar kontrol et" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "🔄  Tekrar Kontrol Et",
                                color = RmTextPrimary,
                                fontSize = if (compact) 10.sp else 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(if (compact) 32.dp else 38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(RmPanelSoft)
                                .border(1.dp, RmBorderSoft, RoundedCornerShape(50))
                                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onDismissUpdate() }
                                .semantics { contentDescription = "Güncelleme bilgisini kapat" },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Kapat",
                                color = RmTextSecondary,
                                fontSize = if (compact) 10.sp else 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 36.dp else 44.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFF9C27B0))))
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) { onCheckUpdates() }
                            .semantics { contentDescription = "Güncellemeleri kontrol et" },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔍  Güncellemeleri Kontrol Et",
                            color = Color.White,
                            fontSize = if (compact) 11.sp else 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

// Yardımcı fonksiyon: GitHub tarih formatını çevir
private fun formatReleaseDate(isoDate: String): String {
    return try {
        val formatter = java.time.format.DateTimeFormatter.ISO_INSTANT
        val instant = java.time.Instant.from(formatter.parse(isoDate))
        val zdt = instant.atZone(java.time.ZoneId.systemDefault())
        java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").format(zdt)
    } catch (e: Exception) {
        isoDate.take(16).replace("T", " ").replace("Z", "")
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    title: String,
    description: String,
    granted: Boolean,
    compact: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    actionEnabled: Boolean = true,
    onDetail: (() -> Unit)? = null
) {
    SettingCard(compact = compact) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(enabled = onDetail != null) { onDetail?.invoke() }
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 32.dp else 40.dp)
                    .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            }
            Spacer(Modifier.width(if (compact) 8.dp else 11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = if (compact) 11.5.sp else 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (granted) RmGreen.copy(alpha = 0.16f) else Color(0xFFFFB74D).copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(if (granted) RmGreen else Color(0xFFFFB74D))
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (granted) "Verildi" else "Gerekli",
                            color = if (granted) RmGreen else Color(0xFFFFC46B),
                            fontSize = if (compact) 7.5.sp else 9.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(1.dp))
                Text(
                    text = description,
                    color = RmTextSecondary,
                    fontSize = if (compact) 8.5.sp else 10.5.sp,
                    style = TextStyle(lineHeight = if (compact) 11.sp else 14.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            val shape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .height(if (compact) 28.dp else 34.dp)
                    .clip(shape)
                    .background(
                        when {
                            !actionEnabled -> Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                            granted -> Brush.horizontalGradient(listOf(RmPanelRaised, RmPanelRaised))
                            else -> Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFFB0186B)))
                        }
                    )
                    .border(
                        1.dp,
                        if (!actionEnabled) RmBorder else if (granted) RmBorder else Color.White.copy(alpha = 0.28f),
                        shape
                    )
                    .clickable(enabled = actionEnabled, role = Role.Button, onClick = onAction)
                    .padding(horizontal = if (compact) 11.dp else 15.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel,
                    color = if (!actionEnabled && !granted) RmTextSecondary else Color.White,
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
