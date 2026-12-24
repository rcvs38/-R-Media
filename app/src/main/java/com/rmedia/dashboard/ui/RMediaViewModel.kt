package com.rmedia.dashboard.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Application
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.Log
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rmedia.dashboard.RMediaApp
import com.rmedia.dashboard.contacts.ContactCommand
import com.rmedia.dashboard.contacts.ContactNameMatcher
import com.rmedia.dashboard.contacts.MusicCommand
import com.rmedia.dashboard.contacts.MusicProvider
import com.rmedia.dashboard.contacts.RadioCommand
import com.rmedia.dashboard.contacts.TurkishNaturalCommandParser
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.AssistantEngine
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.VoiceAssistantMode
import com.rmedia.dashboard.data.WizardState
import com.rmedia.dashboard.data.ContactAction
import com.rmedia.dashboard.data.ContactChoice
import com.rmedia.dashboard.data.ContactPrompt
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.data.MapProvider
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.VoiceMode
import com.rmedia.dashboard.data.externalSlot
import com.rmedia.dashboard.data.toSlot
import com.rmedia.dashboard.media.MusicSource
import com.rmedia.dashboard.media.PlayerManager
import com.rmedia.dashboard.media.RadioManager
import com.rmedia.dashboard.media.RemovableVolume
import com.rmedia.dashboard.media.Track
import com.rmedia.dashboard.media.VideoManager
import com.rmedia.dashboard.media.VideoTrack
import com.rmedia.dashboard.notifications.MessageItem
import com.rmedia.dashboard.notifications.MessageKind
import com.rmedia.dashboard.notifications.MessageStore
import com.rmedia.dashboard.speech.SpeechManager
import com.rmedia.dashboard.system.CallManager
import com.rmedia.dashboard.system.ExternalAppLauncher
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.system.UpdateManager
import com.rmedia.dashboard.ui.screens.MapDestinations
import com.rmedia.dashboard.ui.screens.MapDestination
import com.rmedia.dashboard.ui.screens.MapNavState
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

class RMediaViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RMediaApp

    val prefs = app.prefs
    val player: PlayerManager = app.player
    val video: VideoManager = app.video
    val radio: RadioManager = app.radio
    val speech: SpeechManager = app.speech
    val messages: MessageStore = app.messages

    // ------------------------------------------------------------------ Durumlar

    private val _slots = MutableStateFlow(app.prefs.loadSlots())
    val slots: StateFlow<List<AppSlot>> = _slots.asStateFlow()

    private val _content = MutableStateFlow<RightContent>(RightContent.App(BuiltInApp.MAPS))
    val content: StateFlow<RightContent> = _content.asStateFlow()

    private val _previousContent = MutableStateFlow<RightContent>(RightContent.App(BuiltInApp.MAPS))

    private val _fullscreen = MutableStateFlow(false)
    val fullscreen: StateFlow<Boolean> = _fullscreen.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    val installedApps: StateFlow<List<InstalledApp>> = _installedApps.asStateFlow()

    private val _appsLoading = MutableStateFlow(true)
    val appsLoading: StateFlow<Boolean> = _appsLoading.asStateFlow()

    private val _slotWarning = MutableStateFlow<String?>(null)
    val slotWarning: StateFlow<String?> = _slotWarning.asStateFlow()

    private val _autoRead = MutableStateFlow(app.prefs.autoRead)
    val autoRead: StateFlow<Boolean> = _autoRead.asStateFlow()

    // ------------------------------------------------------------------ Wizard restart trigger
    private val _wizardRestart = MutableStateFlow(false)
    val wizardRestart: StateFlow<Boolean> = _wizardRestart.asStateFlow()

    fun restartWizard() {
        prefs.wizardState = WizardState.PERMISSIONS
        _wizardRestart.value = true
    }

    fun dismissWizard() {
        prefs.wizardState = WizardState.COMPLETE
        _wizardRestart.value = false
    }

    fun completeWizard() {
        prefs.wizardState = WizardState.COMPLETE
        _wizardRestart.value = false
    }

    private val _speechRate = MutableStateFlow(app.prefs.speechRate)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    private val _assistantEngine = MutableStateFlow(app.prefs.assistantEngine)
    val assistantEngine: StateFlow<AssistantEngine> = _assistantEngine.asStateFlow()

    private val _voiceAssistantMode = MutableStateFlow(app.prefs.voiceAssistantMode)
    val voiceAssistantMode: StateFlow<VoiceAssistantMode> = _voiceAssistantMode.asStateFlow()

    private val _gpsSpeedEnabled = MutableStateFlow(app.prefs.gpsSpeedEnabled)
    val gpsSpeedEnabled: StateFlow<Boolean> = _gpsSpeedEnabled.asStateFlow()

    val speedKmh: StateFlow<Float?> = app.speedTracker.speedKmh

    private val _homeAddress = MutableStateFlow(app.prefs.homeAddress)
    val homeAddress: StateFlow<String> = _homeAddress.asStateFlow()

    private val _workAddress = MutableStateFlow(app.prefs.workAddress)
    val workAddress: StateFlow<String> = _workAddress.asStateFlow()

    // --------------------------------------------------- Gelen arama durumu (CallManager)
    private val _incomingCall = MutableStateFlow<CallManager.IncomingCall?>(null)
    val incomingCall: StateFlow<CallManager.IncomingCall?> = _incomingCall.asStateFlow()

    // --------------------------------------------------- Otomatik ekran parlaklığı (Gece sürüşü)
    private val _autoBrightnessEnabled = MutableStateFlow(app.prefs.autoBrightnessEnabled)
    val autoBrightnessEnabled: StateFlow<Boolean> = _autoBrightnessEnabled.asStateFlow()

    // --------------------------------------------------- Bluetooth otomatik başlatma
    private val _autoLaunchOnBluetooth = MutableStateFlow(app.prefs.autoLaunchOnBluetooth)
    val autoLaunchOnBluetooth: StateFlow<Boolean> = _autoLaunchOnBluetooth.asStateFlow()

    // --------------------------------------------------- Wi-Fi otomatik bağlanma
    private val _autoConnectToWifi = MutableStateFlow(app.prefs.autoConnectToWifi)
    val autoConnectToWifi: StateFlow<Boolean> = _autoConnectToWifi.asStateFlow()

    // --------------------------------------------------- Ekran yayınlaşma (screen cast)
    private val _screenCastEnabled = MutableStateFlow(app.prefs.screenCastEnabled)
    val screenCastEnabled: StateFlow<Boolean> = _screenCastEnabled.asStateFlow()

    // --------------------------------------------------- Çoklu pencere / Split-screen modu
    private val _isMultiWindowMode = MutableStateFlow(false)
    val isMultiWindowMode: StateFlow<Boolean> = _isMultiWindowMode.asStateFlow()

    fun setMultiWindowMode(isMultiWindow: Boolean) {
        if (_isMultiWindowMode.value != isMultiWindow) {
            _isMultiWindowMode.value = isMultiWindow
        }
    }

    // --------------------------------------------------- Arka Plan Teması
    private val _backgroundTheme = MutableStateFlow(app.prefs.backgroundTheme)
    val backgroundTheme: StateFlow<Int> = _backgroundTheme.asStateFlow()

    // --------------------------------------------------- Hızlı yanıt şablonları
    private val _quickReplyTemplates = MutableStateFlow(app.prefs.quickReplyTemplates)
    val quickReplyTemplates: StateFlow<List<String>> = _quickReplyTemplates.asStateFlow()

    // --------------------------------------------------- Güncelleme durumu
    private val _updateState = MutableStateFlow<UpdateManager.UpdateResult?>(null)
    val updateState: StateFlow<UpdateManager.UpdateResult?> = _updateState.asStateFlow()

    private val _updateProgress = MutableStateFlow<Pair<Long, Long>?>(null)
    val updateProgress: StateFlow<Pair<Long, Long>?> = _updateProgress.asStateFlow()

    private val _updateError = MutableStateFlow<String?>(null)
    private val _isManualUpdateCheck = MutableStateFlow<Boolean>(false)
    val isManualUpdateCheck: StateFlow<Boolean> = _isManualUpdateCheck.asStateFlow()
    val updateError: StateFlow<String?> = _updateError.asStateFlow()

    private var autoUpdateCheckInFlight = false
    private var lastAutoUpdateCheckAt = 0L
    private var dismissedUpdateVersion: String? = null
    private var updateDownloadInFlight = false

    // --------------------------------------------------- Park konumu (Harita hedefi)
    private val _parkingLocation = MutableStateFlow<MapDestination?>(null)
    val parkingLocation: StateFlow<MapDestination?> = _parkingLocation.asStateFlow()

    /** Konum alma işlemi sürüyor mu? (Park Yeri ekranındaki yükleniyor göstergesi) */
    private val _locatingLocation = MutableStateFlow(false)
    val locatingLocation: StateFlow<Boolean> = _locatingLocation.asStateFlow()

    /** Kayıtlı park konumunun okunabilir adresi (Geocoder; yoksa null). */
    private val _parkingAddress = MutableStateFlow<String?>(null)
    val parkingAddress: StateFlow<String?> = _parkingAddress.asStateFlow()

    private val _mapNav = MutableStateFlow(MapNavState())
    val mapNav: StateFlow<MapNavState> = _mapNav.asStateFlow()

    // --------------------------------------------------------- Kişi seçim kartları
    private val _contactPrompt = MutableStateFlow<ContactPrompt?>(null)
    val contactPrompt: StateFlow<ContactPrompt?> = _contactPrompt.asStateFlow()

    // ------------------------------------------------------------------ Müzik / video
    private val _tracksBySource = MutableStateFlow<Map<MusicSource, List<Track>>>(emptyMap())
    val tracksBySource: StateFlow<Map<MusicSource, List<Track>>> = _tracksBySource.asStateFlow()

    private val _videosBySource = MutableStateFlow<Map<MusicSource, List<VideoTrack>>>(emptyMap())
    val videosBySource: StateFlow<Map<MusicSource, List<VideoTrack>>> = _videosBySource.asStateFlow()

    private val _loadingSource = MutableStateFlow<MusicSource?>(null)
    val loadingSource: StateFlow<MusicSource?> = _loadingSource.asStateFlow()

    private val _removableVolumes = MutableStateFlow<List<RemovableVolume>>(emptyList())
    val removableVolumes: StateFlow<List<RemovableVolume>> = _removableVolumes.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _replyRequests = MutableSharedFlow<MessageItem>(extraBufferCapacity = 4)
    val replyRequests: SharedFlow<MessageItem> = _replyRequests.asSharedFlow()

    /** Sistem sesli komut sonucu geldiğinde hangi modda olduğumuzu tutar. */
    var pendingVoiceMode: VoiceMode? = null

    /** "Sesli Yanıtla" ile yanıtlanacak mesaj (ses tanıma tamamlanınca kullanılır). */
    var pendingReplyTarget: MessageItem? = null

    /** Park Yeri ekranı açıldığında konum izni otomatik olarak bir kez istendi mi? */
    var parkingPermissionAutoRequested: Boolean = false

    private var normalPanelBounds: Rect? = null
    private var fullscreenPanelBounds: Rect? = null

    init {
        // CallManager'ın ViewModel'e erişebilmesi için zayıf referansı kaydet
        app.viewModelRef = java.lang.ref.WeakReference(this)

        // CallManager'dan gelen arama durumunu dinle
        viewModelScope.launch {
            // CallManager singleton'ına erişim için Application context üzerinden
            // Basitçe: CallManager servisi başladığında state'ini paylaşacak
            // Şimdilik boş; RMediaScreen'de toplanacak
        }

        viewModelScope.launch {
            val apps = app.installedAppsRepository.loadInstalledApps()
            _installedApps.value = apps
            _appsLoading.value = false
        }
        viewModelScope.launch {
            app.player.errors.collect { postMessage(it) }
        }
        viewModelScope.launch {
            app.radio.messages.collect { postMessage(it) }
        }

        // Park konumu değişikliklerini dinle (Bluetooth ayrıldığında güncellenir)
        viewModelScope.launch {
            // prefs değişikliklerini dinlemek için basit polling veya event
            // Şimdilik park konumu prefs'ten okunur
            updateParkingLocationFromPrefs()
        }
    }

    override fun onCleared() {
        runCatching { app.video.stop() }
        super.onCleared()
    }

    fun postMessage(message: String) {
        _events.tryEmit(message)
    }

    // ------------------------------------------------------------ Navigasyon

    private fun stopVideoIfLeaving(newContent: RightContent) {
        if (_content.value is RightContent.Video && newContent !is RightContent.Video) {
            app.video.stop()
        }
    }

    fun openBuiltIn(builtIn: BuiltInApp, context: Context? = null) {
        // MAPS kartına tıklandığında sahte harita DEĞİL, gerçek Google Maps'i aç
        if (builtIn == BuiltInApp.MAPS && context != null) {
            val launched = ExternalAppLauncher.launchPackage(context, "com.google.android.apps.maps", currentPanelBounds())
            if (launched) {
                postMessage("Google Maps sağ pencerede açılıyor…")
            } else {
                postMessage("Google Maps bu cihazda yüklü değil.")
            }
            return
        }
        // WHATSAPP kartına tıklandığında gerçek WhatsApp uygulamasını aç
        if (builtIn == BuiltInApp.WHATSAPP && context != null) {
            val launched = ExternalAppLauncher.launchPackage(context, "com.whatsapp", currentPanelBounds())
            if (launched) {
                postMessage("WhatsApp sağ pencerede açılıyor…")
            } else {
                postMessage("WhatsApp bu cihazda yüklü değil.")
            }
            return
        }
        // TELEFON kartına tıklandığında varsayılan çevirici (TelecomManager.getDefaultDialerPackage) uygulamasını sağ panelde aç
        if (builtIn == BuiltInApp.PHONE && context != null) {
            val launched = ExternalAppLauncher.launchDefaultDialer(context, currentPanelBounds())
            if (launched) {
                postMessage("Telefon (varsayılan çevirici) sağ pencerede açılıyor…")
            } else {
                postMessage("Varsayılan çevirici uygulaması açılamadı.")
            }
            return
        }
        stopVideoIfLeaving(RightContent.App(builtIn))
        _fullscreen.value = false
        _content.value = RightContent.App(builtIn)
    }

    fun openSlot(slot: AppSlot, context: Context): Boolean {
        val builtIn = slot.builtin
        if (builtIn != null) {
            openBuiltIn(builtIn, context)
            return true
        }
        val pkg = slot.packageName ?: return false
        return openExternalApp(pkg, slot.title, context)
    }

    /** Kurulu bir uygulamayı sağ panel sınırlarında açar. Başarısızsa false döner. */
    fun openExternalApp(packageName: String, label: String, context: Context): Boolean {
        val launched = ExternalAppLauncher.launchPackage(context, packageName, currentPanelBounds())
        if (!launched) {
            postMessage("\"$label\" açılamadı. Uygulama kaldırılmış olabilir.")
            return false
        }
        stopVideoIfLeaving(RightContent.External(packageName, label))
        _fullscreen.value = false
        _content.value = RightContent.External(packageName, label)
        return true
    }

    fun relaunchExternal(context: Context) {
        val current = _content.value as? RightContent.External ?: return
        if (!ExternalAppLauncher.launchPackage(context, current.packageName, currentPanelBounds())) {
            postMessage("\"${current.label}\" açılamadı.")
        }
    }

    private fun openTool(tool: RightContent) {
        val cur = _content.value
        if (cur !is RightContent.Settings && cur !is RightContent.Notifications &&
            cur !is RightContent.AllApps && cur !is RightContent.AppPicker
        ) {
            _previousContent.value = if (cur is RightContent.Video) RightContent.Home else cur
        }
        stopVideoIfLeaving(tool)
        _fullscreen.value = false
        _content.value = tool
    }

    fun onRailSettings() {
        if (_content.value is RightContent.Settings) navigateBack() else openTool(RightContent.Settings)
    }

    fun onRailNotifications() {
        if (_content.value is RightContent.Notifications) navigateBack() else openTool(RightContent.Notifications)
    }

    fun onRailAllApps() {
        if (_content.value is RightContent.AllApps) navigateBack() else openTool(RightContent.AllApps)
    }

    // ------------------------------------------------------ Kart değiştirici ekran

    /** Sol kartlardan birine uzun basınca açılan "Uygulama Seç / Değiştir" ekranı. */
    fun openAppPicker(slotIndex: Int) {
        val cur = _content.value
        if (cur !is RightContent.AppPicker && cur !is RightContent.Settings &&
            cur !is RightContent.Notifications && cur !is RightContent.AllApps
        ) {
            _previousContent.value = if (cur is RightContent.Video) RightContent.Home else cur
        }
        stopVideoIfLeaving(RightContent.Home)
        _fullscreen.value = false
        val title = _slots.value.getOrNull(slotIndex)?.title.orEmpty()
        _content.value = RightContent.AppPicker(slotIndex, title)
    }

    fun chooseAppForPicker(installed: InstalledApp) {
        val picker = _content.value as? RightContent.AppPicker ?: return
        assignInstalledAppToSlot(installed, picker.slotIndex)
        closeAppPicker()
    }

    fun chooseBuiltInForPicker(builtIn: BuiltInApp) {
        val picker = _content.value as? RightContent.AppPicker ?: return
        assignBuiltInToSlot(builtIn, picker.slotIndex)
        closeAppPicker()
    }

    fun closeAppPicker() {
        val previous = _previousContent.value
        val target = when (previous) {
            is RightContent.Settings, is RightContent.Notifications, is RightContent.AllApps,
            is RightContent.AppPicker, is RightContent.Video -> RightContent.Home
            else -> previous
        }
        _fullscreen.value = false
        _content.value = target
    }

    fun goHome() {
        stopVideoIfLeaving(RightContent.Home)
        _fullscreen.value = false
        _content.value = RightContent.Home
    }

    /** Üst soldaki geri oku: araç ekranından önceki uygulamaya, uygulamadan ana ekrana döner. */
    fun navigateBack() {
        when (val cur = _content.value) {
            is RightContent.Settings, is RightContent.Notifications, is RightContent.AllApps,
            is RightContent.AppPicker -> {
                val previous = _previousContent.value
                val target = if (previous is RightContent.Settings || previous is RightContent.Notifications ||
                    previous is RightContent.AllApps || previous is RightContent.AppPicker ||
                    previous is RightContent.Video
                ) {
                    RightContent.Home
                } else {
                    previous
                }
                _fullscreen.value = false
                _content.value = target
            }

            RightContent.Home -> Unit
            else -> {
                stopVideoIfLeaving(RightContent.Home)
                _fullscreen.value = false
                _content.value = RightContent.Home
            }
        }
    }

    /** Sistem geri tuşu: önce tam ekrandan çıkar, sonra ana ekrana döner. true = tüketildi. */
    fun handleSystemBack(): Boolean {
        if (_fullscreen.value) {
            _fullscreen.value = false
            return true
        }
        if (_content.value !is RightContent.Home) {
            stopVideoIfLeaving(RightContent.Home)
            _content.value = RightContent.Home
            return true
        }
        return false
    }

    /** Üst sağdaki X: her zaman ana ekrana döner. */
    fun closeContent() {
        stopVideoIfLeaving(RightContent.Home)
        _fullscreen.value = false
        _content.value = RightContent.Home
    }

    fun toggleFullscreen() {
        _fullscreen.value = !_fullscreen.value
    }

    // ------------------------------------------------------- Harici haritalar

    fun updatePanelBounds(bounds: Rect, fullscreenPanel: Boolean) {
        if (fullscreenPanel) fullscreenPanelBounds = Rect(bounds) else normalPanelBounds = Rect(bounds)
    }

    private fun currentPanelBounds(): Rect? =
        if (_fullscreen.value) (fullscreenPanelBounds ?: normalPanelBounds) else normalPanelBounds

    fun launchExternalMaps(provider: MapProvider, context: Context) {
        val destination = _mapNav.value.destination
        val launched = ExternalAppLauncher.launchExternalNavigation(
            context = context,
            provider = provider,
            destination = destination.externalQuery,
            bounds = currentPanelBounds()
        )
        val label = if (provider == MapProvider.GOOGLE_MAPS) "Google Maps" else "Waze"
        if (launched) {
            postMessage("$label sağ pencerede açılıyor…")
        } else {
            postMessage("$label bu cihazda yüklü değil.")
        }
    }

    // ----------------------------------------------------------- Harita / rota

    fun selectMapDestination(destination: MapDestination) {
        _mapNav.value = _mapNav.value.copy(destination = resolveSavedAddress(destination), navigating = false)
    }

    fun toggleNavigation() {
        val current = _mapNav.value
        val next = !current.navigating
        _mapNav.value = current.copy(navigating = next)
        if (next) {
            speech.speak("Rota hazır, gidiyoruz. Hedef: ${current.destination.title}. İyi yolculuklar.")
        } else {
            postMessage("Navigasyon durduruldu.")
        }
    }

    /** Kayıtlı Ev / İş adresi varsa rota hedefini onunla günceller. */
    private fun resolveSavedAddress(destination: MapDestination): MapDestination {
        return when (destination.key) {
            "home" -> _homeAddress.value.takeIf { it.isNotBlank() }?.let { address ->
                destination.copy(externalQuery = address, instruction = "$address yönüne ilerleyin")
            } ?: destination

            "work" -> _workAddress.value.takeIf { it.isNotBlank() }?.let { address ->
                destination.copy(externalQuery = address, instruction = "$address yönüne ilerleyin")
            } ?: destination

            else -> destination
        }
    }

    private fun applyDestination(destination: MapDestination, announce: Boolean = true) {
        val resolved = resolveSavedAddress(destination)
        stopVideoIfLeaving(RightContent.App(BuiltInApp.MAPS))
        _fullscreen.value = false
        _content.value = RightContent.App(BuiltInApp.MAPS)
        _mapNav.value = _mapNav.value.copy(destination = resolved, navigating = true)

        // Gerçek Google Maps'i sağ panelde rota hedefiyle aç (yüklüyse)
        val realMapsLaunched = runCatching {
            resolved.externalQuery.isNotBlank() && ExternalAppLauncher.launchExternalNavigation(
                context = getApplication(),
                provider = MapProvider.GOOGLE_MAPS,
                destination = resolved.externalQuery,
                bounds = currentPanelBounds()
            )
        }.getOrDefault(false)

        postMessage(
            if (realMapsLaunched) "Google Maps'te rota başlatılıyor: ${resolved.title}"
            else "Hedef: ${resolved.title}"
        )
        if (announce) {
            if (realMapsLaunched) {
                speech.speak("Rota başlatılıyor. Hedef: ${resolved.title}.")
            } else {
                speech.speak("Rota hazır, gidiyoruz. Hedef: ${resolved.title}.")
            }
        }
    }

    fun applyManualDestination(title: String) {
        val clean = title.trim()
        if (clean.isBlank()) {
            postMessage("Lütfen bir hedef yazın.")
            return
        }
        val preset = matchPreset(normalize(clean))
        applyDestination(preset ?: MapDestinations.custom(clean.take(48)))
    }

    // -------------------------------------------------------------- Sesli komut

    fun handleVoiceResults(results: List<String>, mode: VoiceMode) {
        // Sesli komut başlatma/giriş noktası: beklenmedik her hata (boş sonuç, ayrıştırma,
        // oynatıcı/servis vb.) burada yakalanır; uygulama çökmez, kullanıcıya uyarı gösterilir.
        runCatching {
            val top = results.firstOrNull()?.trim().orEmpty()
            if (top.isBlank()) {
                postMessage("Sesli yanıt alınamadı.")
                return
            }
            when (mode) {
                VoiceMode.DESTINATION -> {
                    val allText = normalize(results.joinToString(" "))
                    val preset = matchPreset(allText)
                    val destination = preset ?: MapDestinations.custom(cleanDestinationText(top))
                    applyDestination(destination)
                }

                VoiceMode.ASSISTANT -> handleAssistantCommand(top, results)
            }
        }.onFailure { error ->
            Log.e(TAG, "Sesli komut işlenirken hata oluştu", error)
            postMessage("Sesli komut işlenemedi. Lütfen tekrar deneyin.")
            runCatching { speech.endVoiceCapture() }
        }
    }

    private fun handleAssistantCommand(top: String, results: List<String>) {
        // 1) "Sesli Yanıtla" akışı: söylenen metin mesaj yanıtı olarak kullanılır.
        val replyTarget = pendingReplyTarget
        if (replyTarget != null) {
            pendingReplyTarget = null
            sendVoiceReply(replyTarget, top)
            return
        }

        val all = normalize((listOf(top) + results).joinToString(" "))
        val preset = matchPreset(all)

        // Müzik komutları rehberden HER ZAMAN önce gelir:
        // "Şu şarkıyı çal", "Tarkan çal", "Müzik çal", "Spotify'da ... çal", "YouTube'dan ... dinle"
        // gibi cümleler rehber aramasına / READ_CONTACTS izni istemeye asla gitmez.
        val candidateTexts = listOf(top) + results.drop(1)
        val musicRelated = candidateTexts.any { TurkishNaturalCommandParser.isMusicIntent(it) } ||
            TurkishNaturalCommandParser.isMusicIntent(all)
        val wantsMusic = musicRelated ||
            all.contains("müzik") || all.contains("muzik") ||
            all.contains("şarkı") || all.contains("sarki") ||
            all.contains("parça") || all.contains("parca") ||
            all.contains("spotify") || all.contains("youtube") || all.contains("dinle")

        // Radyo niyeti kontrolü (Radio-Browser API)
        val radioRelated = candidateTexts.any { TurkishNaturalCommandParser.isRadioIntent(it) } ||
            TurkishNaturalCommandParser.isRadioIntent(all)
        val wantsRadio = radioRelated ||
            all.contains("radyo") || all.contains("fm") || all.contains("istasyon") || all.contains("frekans")

        // 2) Rehber komutları: yalnızca "ara", "çaldır", "bağlan", "telefon et" (ve mevcut mesaj fiilleri).
        // Müzik ve radyo niyeti varsa rehber ayrıştırıcısı hiç çağrılmaz.
        val contactCommand = if (!wantsMusic && !wantsRadio) {
            candidateTexts.firstNotNullOfOrNull { TurkishNaturalCommandParser.parseContactCommand(it) }
        } else {
            null
        }
        if (contactCommand != null) {
            handleContactCommand(contactCommand)
            return
        }

        val wantsMap = all.contains("harita") || all.contains("navigasyon") ||
            all.contains("yol tarifi") || all.contains("rota") || all.contains("götür") ||
            all.contains("gotur") || Regex("(^|\\s)(git|gideyim|sür|sur)(\\s|$)").containsMatchIn(all)

        // 3) Ses seviyesi komutları (çevrimdışı da çalışır) - Yüzde desteği eklendi.
        val volumePercentMatch = Regex("(^|\\s)(sesi|sesin[iı]?)\\s*(\\d{1,3})\\s*(yap|ayarla|ol(sun)?|kullan)").find(all)
        if (volumePercentMatch != null) {
            val percent = volumePercentMatch.groupValues[3].toIntOrNull()?.coerceIn(0, 100)
            if (percent != null) {
                setMusicVolumePercent(percent)
                return
            }
        }
        if (Regex("(^|\\s)(sesi aç|sesi yükselt|ses aç|ses yükselt|sesini aç|sesini yükselt|volume up)(\\s|$)").containsMatchIn(all)) {
            adjustMusicVolume(increase = true)
            return
        }
        if (Regex("(^|\\s)(sesi kıs|sesi kapat|ses kıs|ses azalt|sesini kıs|sesini azalt|volume down)(\\s|$)").containsMatchIn(all)) {
            adjustMusicVolume(increase = false)
            return
        }
        if (Regex("(^|\\s)(sesi tam|sesi fulle|sesi kökle|sesi max|ses tam|ses full)(\\s|$)").containsMatchIn(all)) {
            setMusicVolumePercent(100)
            return
        }
        if (Regex("(^|\\s)(sesi kapat|sesi sustur|sessiz|mute)(\\s|$)").containsMatchIn(all)) {
            setMusicVolumePercent(0)
            return
        }

        // 4) Parlaklık kontrolü
        if (Regex("(^|\\s)(parlaklı[gğ]ı|parlaklik|ekran).*(artır|artir|yükselt|yukselt|aç|ac|yap)").containsMatchIn(all)) {
            adjustBrightness(increase = true)
            return
        }
        if (Regex("(^|\\s)(parlaklı[gğ]ı|parlaklik|ekran).*(azalt|kıs|kis|düşür|dusur|kapat|kıs)").containsMatchIn(all)) {
            adjustBrightness(increase = false)
            return
        }
        if (Regex("(^|\\s)(ekranı|ekrani).*(kıs|kis|kap|kapat)").containsMatchIn(all)) {
            setBrightnessPercent(0)
            return
        }

        // 5) Müzik çalma kontrolleri (çevrimdışı da çalışır).
        if (wantsMusic && (all.contains("duraklat") || all.contains("durdur") || all.contains("kapat") ||
                Regex("(^|\\s)(dur|pause)(\\s|$)").containsMatchIn(all))
        ) {
            player.pause()
            postMessage("Müzik duraklatıldı.")
            speech.speak("Müziği duraklattım.")
            return
        }
        if (wantsMusic && (all.contains("sonraki") || all.contains("ileri") || all.contains("atla") ||
                Regex("(^|\\s)(next)(\\s|$)").containsMatchIn(all))
        ) {
            player.next()
            postMessage("Sonraki parça.")
            speech.speak("Sonraki parçaya geçtim.")
            return
        }
        if (wantsMusic && (all.contains("önceki") || all.contains("onceki") || all.contains("geri") ||
                Regex("(^|\\s)(previous)(\\s|$)").containsMatchIn(all))
        ) {
            player.previous()
            postMessage("Önceki parça.")
            speech.speak("Önceki parçaya döndüm.")
            return
        }

        when {
            preset != null -> applyDestination(preset)

            wantsMap -> {
                // "git / rota / götür / navigasyon": GERÇEK Google Maps'i sağ panelde aç
                val hasMoveVerb = Regex("(^|\\s)(git|gideyim|götür|gotur|sür|sur)(\\s|$)").containsMatchIn(all)
                val spokenDestination = if (hasMoveVerb) {
                    top.trim().trim('.', ',', '!', '?', ':')
                        .replace(
                            Regex("(?i)\\b(yol tarifi|navigasyon|rota|git|gideyim|götür|gotur|beni|lütfen|lutfen|nereye)\\b"),
                            " "
                        )
                        .replace(Regex("\\s+"), " ")
                        .trim().trim('\'', '’', '-', ' ')
                } else ""
                val current = _mapNav.value.destination
                val destination = if (spokenDestination.length >= 2 && spokenDestination.lowercase(Locale("tr", "TR")) !in
                    setOf("harita", "haritayı", "haritayi", "navigasyon", "rota")
                ) {
                    MapDestinations.custom(spokenDestination.take(48))
                } else {
                    current
                }
                if (destination.externalQuery.isBlank()) {
                    // Hedef belirtilmedi: Google Maps uygulamasını sağ panelde aç
                    val launched = runCatching {
                        ExternalAppLauncher.launchPackage(
                            getApplication(),
                            "com.google.android.apps.maps",
                            currentPanelBounds()
                        )
                    }.getOrDefault(false)
                    if (launched) {
                        postMessage("Google Maps açılıyor…")
                        speech.speak("Google Maps açılıyor.")
                    } else {
                        stopVideoIfLeaving(RightContent.App(BuiltInApp.MAPS))
                        _fullscreen.value = false
                        _content.value = RightContent.App(BuiltInApp.MAPS)
                        postMessage("Harita açıldı.")
                        speech.speak("Harita açıldı.")
                    }
                } else {
                    applyDestination(destination)
                }
            }

            all.contains("kapat") || all.contains("ana ekran") || all.contains("home") -> {
                goHome()
                speech.speak("Ana ekran açıldı.")
            }

            all.contains("ayar") -> {
                openTool(RightContent.Settings)
                postMessage("Ayarlar açıldı.")
                speech.speak("Ayarlar açıldı.")
            }

            wantsMusic -> {
                val musicCommand = candidateTexts.firstNotNullOfOrNull { TurkishNaturalCommandParser.parseMusicCommand(it) }
                    ?: TurkishNaturalCommandParser.parseMusicCommand(all)
                if (musicCommand != null && musicCommand.wantsPlay) {
                    handleMusicPlayCommand(musicCommand, all)
                } else {
                    stopVideoIfLeaving(RightContent.App(BuiltInApp.MUSIC))
                    _fullscreen.value = false
                    _content.value = RightContent.App(BuiltInApp.MUSIC)
                    postMessage("Müzik açıldı.")
                    speech.speak("Müzik açıldı.")
                }
            }

            // Radyo komutları (Radio-Browser API ile canlı dünya radyoları)
            wantsRadio -> {
                val radioCommand = candidateTexts.firstNotNullOfOrNull { TurkishNaturalCommandParser.parseRadioCommand(it) }
                    ?: TurkishNaturalCommandParser.parseRadioCommand(all)
                if (radioCommand != null) {
                    handleRadioCommand(radioCommand, all)
                } else {
                    // Sadece "radyo" denmişse radyo ekranını aç
                    stopVideoIfLeaving(RightContent.App(BuiltInApp.RADIO))
                    _fullscreen.value = false
                    _content.value = RightContent.App(BuiltInApp.RADIO)
                    postMessage("Radyo açıldı.")
                    speech.speak("Radyo açıldı.")
                }
            }

            all.contains("whatsapp") || all.contains("vat sap") -> {
                openBuiltIn(BuiltInApp.WHATSAPP, getApplication<Application>())
            }

            all.contains("mesaj") -> {
                stopVideoIfLeaving(RightContent.App(BuiltInApp.MESSAGES))
                _fullscreen.value = false
                _content.value = RightContent.App(BuiltInApp.MESSAGES)
                postMessage("Mesajlar açıldı.")
                speech.speak("Mesajlar açıldı.")
            }

            all.contains("telefon") || all.contains("numara") || all.contains("arama") ||
                Regex("(^|\\s)(ara|arar mısın|call)(\\s|$)").containsMatchIn(all) -> {
                openBuiltIn(BuiltInApp.PHONE, getApplication<Application>())
            }

            all.contains("radyo") -> {
                stopVideoIfLeaving(RightContent.App(BuiltInApp.RADIO))
                _fullscreen.value = false
                _content.value = RightContent.App(BuiltInApp.RADIO)
                postMessage("Radyo açıldı.")
                speech.speak("Radyo açıldı.")
            }

            all.contains("radyoya geç") || all.contains("radyoya gec") -> {
                stopVideoIfLeaving(RightContent.App(BuiltInApp.RADIO))
                _fullscreen.value = false
                _content.value = RightContent.App(BuiltInApp.RADIO)
                val defaultStation = radio.allStations.value.firstOrNull()
                defaultStation?.let { radio.play(it) }
                postMessage("Radyo çalıyor.")
                speech.speak("Radyoya geçtim.")
            }

            all.contains("haritayı aç") || all.contains("haritayi ac") || all.contains("navigasyonu aç") -> {
                stopVideoIfLeaving(RightContent.App(BuiltInApp.MAPS))
                _fullscreen.value = false
                _content.value = RightContent.App(BuiltInApp.MAPS)
                postMessage("Harita açıldı.")
                speech.speak("Harita açıldı.")
            }

            all.contains("whatsapp") || all.contains("vat sap") -> {
                openBuiltIn(BuiltInApp.WHATSAPP, getApplication<Application>())
            }

            all.contains("whatsapp'ı aç") || all.contains("whatsapi ac") -> {
                openBuiltIn(BuiltInApp.WHATSAPP, getApplication<Application>())
            }

            all.contains("mesaj") -> {
                stopVideoIfLeaving(RightContent.App(BuiltInApp.MESSAGES))
                _fullscreen.value = false
                _content.value = RightContent.App(BuiltInApp.MESSAGES)
                postMessage("Mesajlar açıldı.")
                speech.speak("Mesajlar açıldı.")
            }

            all.contains("telefon") || all.contains("numara") || all.contains("arama") ||
                Regex("(^|\\s)(ara|arar mısın|call)(\\s|$)").containsMatchIn(all) -> {
                openBuiltIn(BuiltInApp.PHONE, getApplication<Application>())
            }

            all.contains("müziği durdur") || all.contains("muzik durdur") || all.contains("müziği kapat") -> {
                player.pause()
                postMessage("Müzik durduruldu.")
                speech.speak("Müziği durdurdum.")
            }

            all.contains("müziği devam") || all.contains("muzik devam") || all.contains("müziği çal") -> {
                player.play()
                postMessage("Müzik devam ediyor.")
                speech.speak("Müziği devam ettiriyorum.")
            }

            all.contains("uygulama") -> {
                openTool(RightContent.AllApps)
                speech.speak("Tüm uygulamalar açıldı.")
            }

            all.contains("bildirim") -> {
                openTool(RightContent.Notifications)
                speech.speak("Bildirimler açıldı.")
            }

            all.contains("park yeri") || all.contains("park yer") -> {
                openParkingScreen()
            }

            else -> {
                // Yukarıdaki araç/telefon komutlarından biri değilse: genel soru / sohbet
                // Doğrudan cihazdaki Google Asistan / Gemini uygulamasına gönder.
                postMessage("Google Asistan yanıtı getiriyor: \"$top\"")
                launchGoogleAssistantForQuery(top)
            }
        }
    }

    // ------------------------------------------- Müzik çalma (yerel öncelikli)
    //
    // "Şu şarkıyı çal", "Tarkan çal", "Müzik çal", "Spotify'da Tarkan çal",
    // "YouTube'dan ... dinle" komutları rehber aramasına değil buraya gelir.
    // 1) Açıkça Spotify / YouTube Music denmediyse önce cihazdaki yerel listede
    //    (MediaStore / seçili klasör / mevcut kuyruk) eşleşen parçayı ExoPlayer ile çalar.
    // 2) Yerelde yoksa veya açıkça Spotify / YouTube Music dendiyse
    //    MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH ile uygulamayı sağ panelde başlatır.

    private fun handleMusicPlayCommand(command: MusicCommand, normalizedAll: String) {
        // "Müziği devam" / "devam et": kuyruk varsa kaldığı yerden sürdür.
        if (Regex("(^|\\s)devam(\\s|$)").containsMatchIn(normalizedAll) &&
            player.state.value.queue.isNotEmpty()
        ) {
            stopVideoIfLeaving(RightContent.App(BuiltInApp.MUSIC))
            _fullscreen.value = false
            _content.value = RightContent.App(BuiltInApp.MUSIC)
            player.play()
            postMessage("Müzik devam ediyor.")
            speech.speak("Müziği devam ettiriyorum.")
            return
        }

        // "Spotify'da çal" / "YouTube Music'te çal" denmişse yerel listeyi atla, doğrudan uygulamayı aç.
        if (command.provider != MusicProvider.DEFAULT) {
            if (launchExternalMusicCommand(command)) return
        }

        stopVideoIfLeaving(RightContent.App(BuiltInApp.MUSIC))
        _fullscreen.value = false
        _content.value = RightContent.App(BuiltInApp.MUSIC)

        // 1) Önceden yüklenmiş yerel liste / seçili klasör kuyruğunda ara.
        val cachedMatch = findLocalTrackMatch(command.query)
        if (cachedMatch != null) {
            playLocalMatch(cachedMatch, command.query)
            return
        }

        // 2) Önbellek boşsa MediaStore (Telefon / USB / SD Kart) taranıp tekrar aranır.
        viewModelScope.launch {
            val loaded = loadAllLocalTracksForVoice()
            if (loaded.isNotEmpty()) {
                _tracksBySource.value = _tracksBySource.value + loaded
            }
            val localMatch = findLocalTrackMatch(command.query)
            if (localMatch != null) {
                playLocalMatch(localMatch, command.query)
                return@launch
            }

            // 3) Yerelde yoksa Spotify / YouTube Music'i MEDIA_PLAY_FROM_SEARCH ile başlat.
            if (command.provider == MusicProvider.DEFAULT && launchExternalMusicCommand(command)) {
                return@launch
            }

            stopVideoIfLeaving(RightContent.App(BuiltInApp.MUSIC))
            _fullscreen.value = false
            _content.value = RightContent.App(BuiltInApp.MUSIC)
            postMessage("Çalınacak parça bulunamadı. Müzik ekranından dosya veya klasör seçin.")
            speech.speak("Çalınacak parça bulamadım.")
        }
    }

    // ------------------------------------------- Radyo çalma (Radio-Browser API)
    //
    // "Kral FM aç", "TRT FM çal", "SWR3 çal", "Antenne Bayern aç", "İstanbul radyo" gibi
    // komutları Radio-Browser API'den istasyon bulup canlı yayını başlatır.

    private fun handleRadioCommand(command: RadioCommand, normalizedAll: String) {
        // Radyo ekranını aç
        stopVideoIfLeaving(RightContent.App(BuiltInApp.RADIO))
        _fullscreen.value = false
        _content.value = RightContent.App(BuiltInApp.RADIO)

        // Sorgu boşsa sadece radyo ekranını aç
        if (command.query.isBlank()) {
            postMessage("Dünya radyoları açıldı. Ülke/filtre seçin veya ara.")
            speech.speak("Dünya radyoları açıldı.")
            return
        }

        // RadioManager'ın sesli komut ile çalma fonksiyonunu kullan
        val played = radio.playByVoiceCommand(command.query)
        if (played) {
            postMessage("Radyo aranıyor: ${command.query}")
            speech.speak("${command.query} radyosu aranıyor.")
        } else {
            postMessage("Radyo bulunamadı: ${command.query}. Listeye bakabilirsin.")
            speech.speak("${command.query} radyosunu bulamadım.")
        }
    }

    private fun collectLocalTrackLists(): List<List<Track>> {
        val lists = ArrayList<List<Track>>()
        val state = player.state.value
        if (state.queue.isNotEmpty()) lists += state.queue
        for (source in MusicSource.values()) {
            val tracks = _tracksBySource.value[source].orEmpty()
            if (tracks.isNotEmpty()) lists += tracks
        }
        _tracksBySource.value.forEach { (_, tracks) ->
            if (tracks.isNotEmpty() && lists.none { it === tracks }) lists += tracks
        }
        return lists
    }

    private fun findLocalTrackMatch(query: String): Pair<List<Track>, Int>? {
        val lists = collectLocalTrackLists()
        if (query.isBlank()) {
            val state = player.state.value
            if (state.queue.isNotEmpty()) {
                return state.queue to state.currentIndex.coerceIn(state.queue.indices)
            }
            val first = lists.firstOrNull { it.isNotEmpty() } ?: return null
            return first to 0
        }

        var bestScore = 0
        var bestList: List<Track>? = null
        var bestIndex = 0
        for (list in lists) {
            list.forEachIndexed { index, track ->
                val score = TurkishNaturalCommandParser.matchScore(query, track.title, track.artist)
                if (score > bestScore) {
                    bestScore = score
                    bestList = list
                    bestIndex = index
                }
            }
        }
        val matched = bestList ?: return null
        return matched to bestIndex
    }

    private suspend fun loadAllLocalTracksForVoice(): Map<MusicSource, List<Track>> =
        withContext(Dispatchers.IO) {
            val result = LinkedHashMap<MusicSource, List<Track>>()
            for (source in MusicSource.values()) {
                result[source] = runCatching { app.musicRepository.loadTracks(source) }
                    .getOrElse { emptyList() }
            }
            result
        }

    private fun playLocalMatch(match: Pair<List<Track>, Int>, query: String) {
        val (tracks, index) = match
        if (index !in tracks.indices) return
        stopVideoIfLeaving(RightContent.App(BuiltInApp.MUSIC))
        _fullscreen.value = false
        _content.value = RightContent.App(BuiltInApp.MUSIC)
        if (app.video.state.value.isPlaying) {
            runCatching { app.video.togglePlayPause() }
        }
        app.player.playTracks(tracks, index)
        val name = tracks.getOrNull(index)?.displayName?.takeIf { it.isNotBlank() } ?: query
        postMessage("Çalınıyor: $name")
        speech.speak("$name çalıyor.")
    }

    private fun buildMediaPlayIntent(packageName: String?, query: String): Intent =
        Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (!packageName.isNullOrBlank()) setPackage(packageName)
            putExtra(SearchManager.QUERY, query)
            putExtra("query", query)
            if (query.isNotBlank()) {
                putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/audio")
            }
        }

    /**
     * `MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH` intentini güvenle başlatır.
     * Cihazda hedefi işleyecek oynatıcı yoksa (`resolveActivity == null`),
     * `ActivityNotFoundException` veya `SecurityException` oluşursa çökmez;
     * kullanıcıya Türkçe uyarı gösterir ve `false` döner.
     */
    private fun launchMediaPlayIntent(context: Context, intent: Intent, label: String): Boolean {
        return runCatching {
            val resolved = context.packageManager.resolveActivity(intent, 0)
            if (resolved == null) {
                Log.w(TAG, "$label için MEDIA_PLAY_FROM_SEARCH işleyicisi bulunamadı")
                return@runCatching false
            }
            ExternalAppLauncher.launchIntentInBounds(context, intent, currentPanelBounds())
        }.onFailure { error ->
            when (error) {
                is android.content.ActivityNotFoundException -> {
                    Log.w(TAG, "$label işleyicisi bulunamadı", error)
                    postMessage("$label bu cihazda yüklü değil veya açılamıyor.")
                }
                is SecurityException -> {
                    Log.w(TAG, "$label başlatma izni reddedildi", error)
                    postMessage("$label başlatılamadı: izin verilmedi.")
                }
                else -> Log.w(TAG, "$label başlatılamadı", error)
            }
        }.getOrDefault(false)
    }

    private fun launchExternalMusicCommand(command: MusicCommand): Boolean {
        val context = getApplication<Application>()
        val spotify = "com.spotify.music" to "Spotify"
        val youtubeMusic = "com.google.android.apps.youtube.music" to "YouTube Music"
        val candidates = when (command.provider) {
            MusicProvider.SPOTIFY -> listOf(spotify, youtubeMusic)
            MusicProvider.YOUTUBE_MUSIC -> listOf(youtubeMusic, spotify)
            MusicProvider.DEFAULT -> listOf(spotify, youtubeMusic)
        }

        for ((packageName, label) in candidates) {
            val installed = runCatching {
                ExternalAppLauncher.isPackageInstalled(context, packageName)
            }.getOrDefault(false)
            if (!installed) {
                Log.i(TAG, "$label bu cihazda yüklü değil; atlanıyor")
                continue
            }
            val intent = runCatching { buildMediaPlayIntent(packageName, command.query) }.getOrNull()
            if (intent == null) {
                Log.w(TAG, "$label için MEDIA_PLAY_FROM_SEARCH intenti oluşturulamadı")
                continue
            }
            val played = launchMediaPlayIntent(context, intent, label)
            val opened = played || runCatching {
                ExternalAppLauncher.launchPackage(context, packageName, currentPanelBounds())
            }.getOrDefault(false)
            if (opened) {
                if (player.state.value.isPlaying) player.pause()
                stopVideoIfLeaving(RightContent.External(packageName, label))
                _fullscreen.value = false
                _content.value = RightContent.External(packageName, label)
                val message = if (command.query.isNotBlank()) {
                    "$label açılıyor: \"${command.query}\""
                } else {
                    "$label açılıyor…"
                }
                postMessage(message)
                speech.speak(
                    if (command.query.isNotBlank()) "$label uygulamasında ${command.query} çalınıyor."
                    else "$label açılıyor."
                )
                return true
            }
        }

        // Hiçbiri yüklü değilse sistemin genel MEDIA_PLAY_FROM_SEARCH işleyicisi denenir.
        val genericLabel = when (command.provider) {
            MusicProvider.SPOTIFY -> "Spotify"
            MusicProvider.YOUTUBE_MUSIC -> "YouTube Music"
            MusicProvider.DEFAULT -> "Müzik uygulaması"
        }
        val genericIntent = runCatching { buildMediaPlayIntent(null, command.query) }.getOrNull()
        val genericLaunched = genericIntent != null &&
            launchMediaPlayIntent(context, genericIntent, genericLabel)
        if (genericLaunched) {
            if (player.state.value.isPlaying) player.pause()
            val fakePackage = "media-play-from-search"
            stopVideoIfLeaving(RightContent.External(fakePackage, genericLabel))
            _fullscreen.value = false
            _content.value = RightContent.External(fakePackage, genericLabel)
            val message = if (command.query.isNotBlank()) {
                "$genericLabel açılıyor: \"${command.query}\""
            } else {
                "$genericLabel açılıyor…"
            }
            postMessage(message)
            speech.speak(
                if (command.query.isNotBlank()) "${command.query} çalınıyor."
                else "Müzik uygulaması açılıyor."
            )
            return true
        }

        // Açıkça istenen oynatıcı yoksa / açılamadıysa net Türkçe uyarı ver (çökme yok).
        if (command.provider != MusicProvider.DEFAULT) {
            postMessage("$genericLabel bu cihazda yüklü değil veya açılamadı.")
            speech.speak("$genericLabel uygulamasını açamadım. Cihazda yüklü olmayabilir.")
        }
        return false
    }

    /** Genel sorular için Google Asistan / Gemini uygulamasını sorgu ile başlatır. */
    private fun launchGoogleAssistantForQuery(query: String) {
        val context = getApplication<Application>()
        val googleAppPackage = "com.google.android.googlequicksearchbox"
        val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (ExternalAppLauncher.isPackageInstalled(context, googleAppPackage)) {
                // 1) Google uygulaması (Asistan / Gemini) doğrudan
                val googleIntent = Intent(searchIntent).apply { setPackage(googleAppPackage) }
                ExternalAppLauncher.launchIntentInBounds(context, googleIntent, currentPanelBounds())
            } else {
                // 2) Google uygulaması yoksa sistemin genel web araması
                ExternalAppLauncher.launchIntentInBounds(context, searchIntent, currentPanelBounds())
            }
        }.getOrDefault(false)
        if (!launched) {
            // 3) Son çare: normal startActivity
            runCatching { context.startActivity(searchIntent) }
        }
    }

    // ------------------------------------------------------- Rehber / arama

    private fun handleContactCommand(command: ContactCommand) {
        viewModelScope.launch {
            if (!PermissionUtils.hasContactsPermission(app)) {
                postMessage("Rehber izni gerekli: Ayarlar > İzinler bölümünden Rehber iznini aç.")
                speech.speak("Rehberine erişmek için izin vermelisin.")
                return@launch
            }
            val matches = runCatching { app.contacts.findMatches(command.query) }.getOrElse { emptyList() }
            when {
                matches.isEmpty() -> {
                    val digits = command.query.filter { it.isDigit() }
                    if (digits.length >= 5) {
                        performContactAction(
                            ContactChoice(name = digits, number = digits),
                            command.action
                        )
                    } else {
                        val display = contactDisplayName(command.query)
                        postMessage("Rehberde \"$display\" bulunamadı.")
                        speech.speak("Rehberde $display bulamadım.")
                    }
                }

                matches.size == 1 -> performContactAction(matches.first(), command.action)

                else -> {
                    val display = contactDisplayName(command.query)
                    _contactPrompt.value = ContactPrompt(display, command.action, matches)
                    postMessage("Birden fazla $display bulundu. Ekrandan seç.")
                    val suffix = if (command.action == ContactAction.CALL) "arayayım" else "seçeyim"
                    speech.speak("Birden fazla $display buldum, hangisini $suffix?")
                }
            }
        }
    }

    private fun contactDisplayName(rawQuery: String): String {
        val apostrophe = rawQuery.indexOfFirst { it == '\'' || it == '’' }
        if (apostrophe > 0) return rawQuery.substring(0, apostrophe).trim()
        val candidates = ContactNameMatcher.nameCandidates(rawQuery)
        val base = candidates.lastOrNull { it.isNotBlank() } ?: rawQuery.trim()
        return base.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale("tr", "TR")) else ch.toString()
        }
    }

    fun chooseContact(choice: ContactChoice) {
        val prompt = _contactPrompt.value ?: return
        _contactPrompt.value = null
        performContactAction(choice, prompt.action)
    }

    fun dismissContactPrompt() {
        _contactPrompt.value = null
    }

    private fun performContactAction(choice: ContactChoice, action: ContactAction) {
        val context = getApplication<Application>()
        when (action) {
            ContactAction.CALL -> {
                val uri = Uri.fromParts("tel", choice.number, null)
                val canCall = PermissionUtils.hasPhonePermission(context)
                val intent = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
                val ok = runCatching {
                    ExternalAppLauncher.launchIntentInBounds(context, intent, currentPanelBounds())
                }.getOrDefault(false)
                if (ok) {
                    postMessage("${choice.name} aranıyor…")
                    speech.speak("Hemen arıyorum ${choice.name}.")
                } else {
                    postMessage("Arama başlatılamadı.")
                    speech.speak("Arama başlatılamadı.")
                }
            }

            ContactAction.MESSAGE -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${choice.number}"))
                val ok = runCatching {
                    ExternalAppLauncher.launchIntentInBounds(context, intent, currentPanelBounds())
                }.getOrDefault(false)
                if (ok) {
                    postMessage("${choice.name} için mesaj hazırlanıyor…")
                    speech.speak("${choice.name} için mesaj hazırlıyorum.")
                } else {
                    postMessage("Mesaj uygulaması açılamadı.")
                    speech.speak("Mesaj uygulaması açılamadı.")
                }
            }
        }
    }

    // ------------------------------------------------------- Mesaj sesli yanıt

    /** Mesaj satırındaki "🎤 Sesli Yanıtla" butonu. */
    fun requestVoiceReply(item: MessageItem) {
        messages.markRead(item.id)
        _replyRequests.tryEmit(item)
    }

    private fun sendVoiceReply(item: MessageItem, spokenText: String) {
        val clean = spokenText.trim().trim('.', '!', '?')
        if (clean.isBlank()) {
            postMessage("Yanıt anlaşılamadı.")
            speech.speak("Yanıtı anlayamadım. Tekrar söyler misin?")
            return
        }
        val context = getApplication<Application>()
        val targetNumber = item.sender.trim().takeIf { sender ->
            sender.count { it.isDigit() } >= 5
        }?.filter { it.isDigit() || it == '+' }.orEmpty()

        var launched = false
        if (item.kind == MessageKind.WHATSAPP && ExternalAppLauncher.isPackageInstalled(context, "com.whatsapp")) {
            val whatsAppIntent = Intent(Intent.ACTION_SEND).apply {
                setPackage("com.whatsapp")
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, clean)
            }
            launched = runCatching {
                ExternalAppLauncher.launchIntentInBounds(context, whatsAppIntent, currentPanelBounds())
            }.getOrDefault(false)
        }
        if (!launched) {
            val smsIntent = Intent(
                Intent.ACTION_SENDTO,
                Uri.parse(if (targetNumber.isNotBlank()) "smsto:$targetNumber" else "smsto:")
            ).apply {
                putExtra("sms_body", clean)
            }
            launched = runCatching {
                ExternalAppLauncher.launchIntentInBounds(context, smsIntent, currentPanelBounds())
            }.getOrDefault(false)
        }
        if (launched) {
            postMessage("Yanıt hazırlandı: ${item.sender}")
            speech.speak("Yanıtın hazırlandı. Göndermek için onaylaman yeterli.")
        } else {
            postMessage("Yanıt için mesaj uygulaması açılamadı.")
            speech.speak("Mesaj uygulamasını açamadım.")
        }
    }

    // ------------------------------------------------------------- Ses seviyesi

    private fun adjustMusicVolume(increase: Boolean) {
        val audioManager = getApplication<RMediaApp>().getSystemService(AudioManager::class.java)
        val direction = if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        runCatching { audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI) }
        val text = if (increase) "Sesi açtım." else "Sesi kıstım."
        postMessage(text)
        speech.speak(text)
    }

    /** Ses seviyesini yüzde olarak ayarla (0-100). */
    private fun setMusicVolumePercent(percent: Int) {
        val audioManager = getApplication<RMediaApp>().getSystemService(AudioManager::class.java)
        val maxVolume = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15
        val targetVolume = (maxVolume * percent / 100).coerceIn(0, maxVolume)
        runCatching { audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVolume, AudioManager.FLAG_SHOW_UI) }
        val text = when {
            percent == 0 -> "Sesi kapattım."
            percent == 100 -> "Sesi fulledim."
            else -> "Sesi %{percent} yaptım."
        }
        postMessage(text)
        speech.speak(text)
    }

    /** Ekran parlaklığını artır/azalt. */
    private fun adjustBrightness(increase: Boolean) {
        val context = getApplication<Application>()
        val contentResolver = context.contentResolver
        try {
            val currentMode = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE)
            if (currentMode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC) {
                // Otomatik moddaysa manuel mod yap
                Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            }
            val currentBrightness = Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            val step = 40 // 0-255 arası adım
            val newBrightness = if (increase) (currentBrightness + step).coerceAtMost(255) else (currentBrightness - step).coerceAtLeast(10)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, newBrightness)
            // Pencere parlaklığını da güncelle (anında etki için)
            val activity = context as? android.app.Activity
            activity?.window?.attributes?.apply {
                screenBrightness = newBrightness / 255f
            }
            activity?.window?.attributes = activity.window.attributes
            val text = if (increase) "Parlaklığı artırdım." else "Parlaklığı azalttım."
            postMessage(text)
            speech.speak(text)
        } catch (e: Exception) {
            postMessage("Parlaklık ayarlanamadı (WRITE_SETTINGS izni gerekli).")
            speech.speak("Parlaklık izni yok.")
        }
    }

    /** Ekran parlaklığını yüzde olarak ayarla (0-100). */
    private fun setBrightnessPercent(percent: Int) {
        val context = getApplication<Application>()
        val contentResolver = context.contentResolver
        try {
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            val targetBrightness = (255 * percent / 100).coerceIn(10, 255)
            Settings.System.putInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, targetBrightness)
            val activity = context as? android.app.Activity
            activity?.window?.attributes?.apply {
                screenBrightness = targetBrightness / 255f
            }
            activity?.window?.attributes = activity.window.attributes
            val text = when {
                percent == 0 -> "Ekranı kısarak kapattım."
                percent == 100 -> "Parlaklığı fulledim."
                else -> "Parlaklığı %{percent} yaptım."
            }
            postMessage(text)
            speech.speak(text)
        } catch (e: Exception) {
            postMessage("Parlaklık ayarlanamadı (WRITE_SETTINGS izni gerekli).")
            speech.speak("Parlaklık izni yok.")
        }
    }

    private fun normalize(text: String): String =
        text.lowercase(Locale("tr", "TR"))
            .replace(Regex("[\\p{Punct}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun matchPreset(text: String): MapDestination? {
        val t = normalize(text)
        if (t.isBlank()) return null
        return when {
            Regex("hava\\s*liman|havaalan|flughafen|airport").containsMatchIn(t) -> MapDestinations.custom("Havalimanı")
            t.contains("messe") || t.contains("fuar") -> MapDestinations.custom("Messe")
            t.contains("römer") || t.contains("romer") || t.contains("belediye") -> MapDestinations.custom("Römerberg")
            t.contains("benzin") || t.contains("yakıt") || t.contains("yakit") ||
                t.contains("petrol") || t.contains("istasyon") || t.contains("tankstelle") -> MapDestinations.custom("Benzin İstasyonu")

            Regex("(^|\\s)(iş|işe|işim|ofis|ofise|büro|buro|work)(\\s|$)").containsMatchIn(t) -> {
                val workAddr = _workAddress.value
                if (workAddr.isNotBlank()) MapDestinations.workAddress(workAddr) else MapDestinations.custom("İş")
            }
            Regex("(^|\\s)(ev|eve|evim|home)(\\s|$)").containsMatchIn(t) -> {
                val homeAddr = _homeAddress.value
                if (homeAddr.isNotBlank()) MapDestinations.homeAddress(homeAddr) else MapDestinations.custom("Ev")
            }
            else -> null
        }
    }

    private fun cleanDestinationText(raw: String): String {
        val stripped = raw.trim().trim('.', ',', '!', '?', ':')
            .replace(Regex("(?i)\\b(yol tarifi|navigasyon|rota|git|gideyim|götür|gotur|beni|lütfen|lutfen|nereye)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('\'', '’', '-', ' ')
        return (stripped.ifBlank { raw.trim() }).take(48)
    }

    // ------------------------------------------------------------ 6'lı kartlar

    fun assignInstalledApp(installed: InstalledApp) {
        assignSlot(externalSlot(installed.packageName, installed.label))
    }

    fun assignBuiltIn(builtIn: BuiltInApp) {
        assignSlot(builtIn.toSlot())
    }

    /** Ayarlar > Uygulamalar: seçilen kart yuvasını doğrudan değiştirir. */
    fun assignInstalledAppToSlot(installed: InstalledApp, slotIndex: Int) {
        assignSlotAt(slotIndex, externalSlot(installed.packageName, installed.label))
    }

    fun assignBuiltInToSlot(builtIn: BuiltInApp, slotIndex: Int) {
        assignSlotAt(slotIndex, builtIn.toSlot())
    }

    private fun assignSlotAt(index: Int, newSlot: AppSlot) {
        val current = _slots.value.toMutableList()
        val existingIndex = current.indexOfFirst { it.id == newSlot.id }
        if (existingIndex == index) {
            // Aynı kartta aynı uygulama: değişiklik yok.
            return
        }
        if (existingIndex >= 0) {
            postMessage("\"${newSlot.title}\" zaten ${existingIndex + 1}. kartta.")
            return
        }
        if (index !in current.indices) {
            if (current.size < 6) {
                current.add(newSlot)
                _slotWarning.value = null
                postMessage("\"${newSlot.title}\" boş karta eklendi.")
            } else {
                val removed = current[5]
                current[5] = newSlot
                val warning = "Tüm kartlar doluydu: \"${removed.title}\" yerine \"${newSlot.title}\" eklendi."
                _slotWarning.value = warning
                postMessage(warning)
            }
        } else {
            val removed = current[index]
            current[index] = newSlot
            val warning = "${index + 1}. kartta \"${removed.title}\" yerine \"${newSlot.title}\" atandı."
            _slotWarning.value = warning
            postMessage(warning)
        }
        _slots.value = current
        app.prefs.saveSlots(current)
    }

    private fun assignSlot(newSlot: AppSlot) {
        val current = _slots.value
        if (current.any { it.id == newSlot.id }) {
            postMessage("\"${newSlot.title}\" zaten soldaki kartlarda.")
            return
        }

        val updated = current.toMutableList()
        if (updated.size < 6) {
            updated.add(newSlot)
            _slotWarning.value = null
            postMessage("\"${newSlot.title}\" boş karta eklendi.")
        } else {
            val removed = updated[5]
            updated[5] = newSlot
            val warning = "Tüm kartlar doluydu: \"${removed.title}\" yerine \"${newSlot.title}\" eklendi."
            _slotWarning.value = warning
            postMessage(warning)
        }
        _slots.value = updated
        app.prefs.saveSlots(updated)
    }

    // -------------------------------------------------------------- Sesli okuma

    fun setAutoRead(enabled: Boolean) {
        _autoRead.value = enabled
        app.prefs.autoRead = enabled
        if (enabled) {
            speech.speak("Otomatik sesli okuma açıldı.")
        } else {
            speech.speak("Otomatik sesli okuma kapatıldı.")
        }
    }

    fun setSpeechRate(rate: Float) {
        val rounded = ((rate * 10f).roundToInt() / 10f).coerceIn(0.5f, 2.0f)
        _speechRate.value = rounded
        speech.setSpeechRate(rounded)
    }

    fun testSpeech() {
        speech.testVoice()
    }

    // --------------------------------------------------------- Asistan / GPS / adres

    fun setAssistantEngine(engine: AssistantEngine) {
        app.prefs.assistantEngine = engine
        _assistantEngine.value = engine
        if (engine == AssistantEngine.GOOGLE) {
            speech.speak("Google Asistan seçildi. Hey Google butonu Google Asistanı açar.")
        } else {
            speech.speak("R-Media Türkçe asistanı seçildi.")
        }
    }

    fun setVoiceAssistantMode(mode: VoiceAssistantMode) {
        app.prefs.voiceAssistantMode = mode
        _voiceAssistantMode.value = mode
        when (mode) {
            VoiceAssistantMode.HYBRID_SMART -> speech.speak("Hibrit akıllı mod seçildi. Araç komutları yerel, genel sorular Google'ya gider.")
            VoiceAssistantMode.GOOGLE_DIRECT -> speech.speak("Doğrudan Google Asistan modu seçildi. Hey Google butonu Google Asistanı açar.")
            VoiceAssistantMode.EXTERNAL_PLUGIN -> speech.speak("Harici ses eklentisi modu seçildi. Üçüncü parti asistan uygulaması tetiklenir.")
        }
    }

    fun setGpsSpeedEnabled(enabled: Boolean) {
        app.prefs.gpsSpeedEnabled = enabled
        _gpsSpeedEnabled.value = enabled
        app.speedTracker.refresh(enabled)
        postMessage(if (enabled) "GPS hız göstergesi açıldı." else "GPS hız göstergesi kapatıldı.")
    }

    fun setBackgroundTheme(theme: Int) {
        val clamped = theme.coerceIn(0, 1)
        app.prefs.backgroundTheme = clamped
        _backgroundTheme.value = clamped
        postMessage(if (clamped == 0) "Mor Dalga teması aktif." else "Orijinal Koyu Lacivert teması aktif.")
    }

    fun setHomeAddress(address: String) {
        val clean = address.trim()
        app.prefs.homeAddress = clean
        _homeAddress.value = clean
        postMessage(if (clean.isBlank()) "Kayıtlı ev adresi temizlendi." else "Ev adresi kaydedildi: $clean")
    }

    fun setWorkAddress(address: String) {
        val clean = address.trim()
        app.prefs.workAddress = clean
        _workAddress.value = clean
        postMessage(if (clean.isBlank()) "Kayıtlı iş adresi temizlendi." else "İş adresi kaydedildi: $clean")
    }

    // --------------------------------------------------- Gelen arama yönetimi

    /** CallManager'dan gelen arama durumunu günceller (RMediaScreen'den çağrılır). */
    fun updateIncomingCall(call: CallManager.IncomingCall?) {
        _incomingCall.value = call
    }

    /** Gelen aramayı cevapla: TelecomManager ile ANSWER intent gönder. */
    fun answerIncomingCall() {
        val call = _incomingCall.value ?: return
        val telecomManager = getApplication<Application>().getSystemService(android.telecom.TelecomManager::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                telecomManager?.acceptRingingCall()
            } else {
                // Eski API: ACTION_ANSWER intent (sistem uygulaması gerektirir)
                val intent = Intent("android.intent.action.ANSWER").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                getApplication<Application>().startActivity(intent)
            }
        }
        postMessage("Arama cevaplandı: ${call.contactName}")
    }

    /** Gelen aramayı reddet: TelecomManager ile REJECT. */
    fun rejectIncomingCall() {
        val call = _incomingCall.value ?: return
        val telecomManager = getApplication<Application>().getSystemService(android.telecom.TelecomManager::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                telecomManager?.endCall()
            } else {
                val intent = Intent("android.intent.action.REJECT").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                getApplication<Application>().startActivity(intent)
            }
        }
        postMessage("Arama reddedildi: ${call.contactName}")
        _incomingCall.value = null
    }

    // --------------------------------------------------- Otomatik ekran parlaklığı (Gece sürüşü)

    fun setAutoBrightnessEnabled(enabled: Boolean) {
        app.prefs.autoBrightnessEnabled = enabled
        _autoBrightnessEnabled.value = enabled
        if (enabled) {
            app.applyAutoBrightness()
            postMessage("Otomatik ekran parlaklığı açıldı (gece sürüşü modu).")
            speech.speak("Otomatik parlaklık açıldı. Gece sürüşü için uygun.")
        } else {
            app.disableAutoBrightness()
            postMessage("Otomatik ekran parlaklığı kapatıldı.")
            speech.speak("Otomatik parlaklık kapatıldı.")
        }
    }

    // --------------------------------------------------- Bluetooth otomatik başlatma

    fun setAutoLaunchOnBluetooth(enabled: Boolean) {
        app.prefs.autoLaunchOnBluetooth = enabled
        _autoLaunchOnBluetooth.value = enabled
        postMessage(if (enabled) "Araç Bluetooth'u bağlandığında R-Media otomatik açılacak." else "Araç Bluetooth otomatik başlatma kapatıldı.")
    }

    fun setAutoConnectToWifi(enabled: Boolean) {
        app.prefs.autoConnectToWifi = enabled
        _autoConnectToWifi.value = enabled
        postMessage(if (enabled) "Wi-Fi otomatik bağlanma aktif edildi." else "Wi-Fi otomatik bağlanma kapatıldı.")
    }

    fun setScreenCastEnabled(enabled: Boolean) {
        app.prefs.screenCastEnabled = enabled
        _screenCastEnabled.value = enabled
        postMessage(if (enabled) "Ekran yayınlamaya izin verildi." else "Ekran yayınlamaya izin kapatıldı.")
    }

    // --------------------------------------------------- Hızlı yanıt şablonları

    fun addQuickReplyTemplate(template: String) {
        val clean = template.trim()
        if (clean.isBlank()) return
        val current = _quickReplyTemplates.value.toMutableList()
        if (current.contains(clean)) {
            postMessage("Bu şablon zaten mevcut.")
            return
        }
        if (current.size >= 10) {
            postMessage("En fazla 10 şablon eklenebilir.")
            return
        }
        current.add(clean)
        _quickReplyTemplates.value = current
        app.prefs.saveQuickReplyTemplates(current)
        postMessage("Hızlı yanıt şablonu eklendi.")
    }

    fun removeQuickReplyTemplate(index: Int) {
        val current = _quickReplyTemplates.value.toMutableList()
        if (index in current.indices) {
            val removed = current.removeAt(index)
            _quickReplyTemplates.value = current
            app.prefs.saveQuickReplyTemplates(current)
            postMessage("\"$removed\" şablonu silindi.")
        }
    }

    fun updateQuickReplyTemplates(templates: List<String>) {
        val filtered = templates.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        _quickReplyTemplates.value = filtered
        app.prefs.saveQuickReplyTemplates(filtered)
        postMessage("Hızlı yanıt şablonları güncellendi.")
    }

    // --------------------------------------------------- Park konumu (Harita hedefi)

    /** Prefs'ten park konumunu okur ve harita hedefi olarak ayarlar. */
    fun updateParkingLocationFromPrefs() {
        val lat = app.prefs.parkingLatitude
        val lng = app.prefs.parkingLongitude
        val time = app.prefs.parkingTimestamp
        if (lat != 0.0 && lng != 0.0 && time > 0) {
            val destination = com.rmedia.dashboard.ui.screens.MapDestinations.parkingLocation(lat, lng, time)
            _parkingLocation.value = destination
            resolveParkingAddress(lat, lng)
        } else {
            _parkingLocation.value = null
            _parkingAddress.value = null
        }
    }

    /** Park konumuna git: haritayı aç ve rotayı başlat. */
    fun navigateToParkingLocation() {
        val parking = _parkingLocation.value ?: return
        applyDestination(parking, announce = true)
        speech.speak("Aracınızın park yerinde gidiyoruz.")
    }

    /** Park Yeri ekranını aç: bölünmüş ekranda da tam ekranda da tam genişlikte görünür. */
    fun openParkingScreen() {
        stopVideoIfLeaving(RightContent.Parking)
        _content.value = RightContent.Parking
        _fullscreen.value = true
    }

    /**
     * Kayıtlı park konumuna yürüme rotasını GERÇEK Google Maps'te sağ panelde açar.
     * Google Maps yüklü değilse tarayıcıdaki Google Maps yürüme rotasına düşer.
     */
    fun launchWalkingNavigationToParking(context: Context): Boolean {
        val lat = app.prefs.parkingLatitude
        val lng = app.prefs.parkingLongitude
        val parking = _parkingLocation.value
        val coords = if (lat != 0.0 && lng != 0.0) "$lat,$lng" else parking?.externalQuery.orEmpty()
        if (coords.isBlank()) {
            postMessage("Önce park konumunu kaydedin.")
            speech.speak("Önce park konumunu kaydetmelisin.")
            return false
        }

        // google.navigation:q=$lat,$lng&mode=w → gerçek Google Maps yürüme navigasyonu
        val navUri = Uri.parse("google.navigation:q=$coords&mode=w")
        val navIntent = Intent(Intent.ACTION_VIEW, navUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        val launched = runCatching {
            ExternalAppLauncher.launchIntentInBounds(context, navIntent, currentPanelBounds())
        }.getOrDefault(false)
        if (launched) {
            postMessage("Google Maps yürüme rotası sağ pencerede açılıyor…")
            speech.speak("Aracına yürüme rotası başlatılıyor.")
            return true
        }

        // Google Maps yoksa web üzerinden yürüme rotası
        val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${Uri.encode(coords)}&travelmode=walking")
        val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        }
        val webOk = runCatching {
            ExternalAppLauncher.launchIntentInBounds(context, webIntent, currentPanelBounds())
        }.getOrDefault(false)
        if (webOk) {
            postMessage("Google Maps uygulaması yok; tarayıcıda yürüme rotası açılıyor…")
            return true
        }
        postMessage("Harita uygulaması başlatılamadı.")
        speech.speak("Harita uygulaması başlatılamadı.")
        return false
    }

    /**
     * Konumu FusedLocationProviderClient + LocationManager (GPS/Network/PASSIVE son bilinen
     * ve güncel konum) ile en fazla ~1 saniyede alır, DataStore'a (prefs) kaydeder.
     */
    fun requestAndSaveParkingLocation() {
        if (_locatingLocation.value) return
        viewModelScope.launch {
            _locatingLocation.value = true
            try {
                val context = getApplication<Application>()
                if (!PermissionUtils.hasLocationPermission(context)) {
                    postMessage("Konum izni gerekli. Lütfen izin isteğini onaylayın.")
                    speech.speak("Konum izni vermelisin.")
                    return@launch
                }

                val location = readBestLocation()
                if (location != null) {
                    val lat = location.latitude
                    val lng = location.longitude
                    val time = System.currentTimeMillis()

                    app.prefs.parkingLatitude = lat
                    app.prefs.parkingLongitude = lng
                    app.prefs.parkingTimestamp = time

                    val destination = com.rmedia.dashboard.ui.screens.MapDestinations.parkingLocation(lat, lng, time)
                    _parkingLocation.value = destination
                    resolveParkingAddress(lat, lng)

                    postMessage("Park yeri kaydedildi! (${"%.5f".format(lat)}, ${"%.5f".format(lng)})")
                    speech.speak("Park yeri kaydedildi.")
                } else {
                    postMessage("GPS konumu alınamadı. Açık alanda tekrar deneyin.")
                    speech.speak("Konum alınamadı. Tekrar deneyin.")
                }
            } finally {
                _locatingLocation.value = false
            }
        }
    }

    /** Koordinatın okunabilir adresini Geocoder ile çözer (varsa). */
    private fun resolveParkingAddress(lat: Double, lng: Double) {
        viewModelScope.launch {
            val address = runCatching {
                withContext(Dispatchers.IO) {
                    if (!Geocoder.isPresent()) return@withContext null
                    @Suppress("DEPRECATION")
                    val results = Geocoder(app, Locale("tr", "TR")).getFromLocation(lat, lng, 1)
                    @Suppress("DEPRECATION")
                    results?.firstOrNull()?.getAddressLine(0)
                }
            }.getOrNull()
            _parkingAddress.value = address
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun readBestLocation(): Location? {
        val context = getApplication<Application>()
        if (!PermissionUtils.hasLocationPermission(context)) return null
        val now = System.currentTimeMillis()
        val candidates = ArrayList<Location>()

        // 1) Hızlı yol: son bilinen konumlar (Fused + LocationManager GPS/Network/PASSIVE)
        runCatching {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            awaitGmsTask(fused.lastLocation)?.let { candidates.add(it) }
        }
        runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (lm != null) {
                listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER
                ).forEach { provider ->
                    runCatching { lm.getLastKnownLocation(provider) }.getOrNull()?.let { candidates.add(it) }
                }
            }
        }

        val alreadyFresh = candidates.any { loc ->
            loc.time > 0 && now - loc.time <= 10_000L && (!loc.hasAccuracy() || loc.accuracy <= 100f)
        }
        if (!alreadyFresh) {
            // 2) Güncel konum: FusedLocationProviderClient ve LocationManager yarışı (~1 sn)
            val fresh = runCatching {
                withTimeoutOrNull(1000L) {
                    val fusedDeferred = async {
                        runCatching {
                            val fused = LocationServices.getFusedLocationProviderClient(context)
                            val cts = CancellationTokenSource()
                            val loc = awaitGmsTask(fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token))
                            cts.cancel()
                            loc
                        }.getOrNull()
                    }
                    val lmDeferred = async { readLocationManagerCurrent(context) }
                    val first = select<Location?> {
                        fusedDeferred.onAwait { it }
                        lmDeferred.onAwait { it }
                    }
                    val winner = first ?: fusedDeferred.await() ?: lmDeferred.await()
                    fusedDeferred.cancel()
                    lmDeferred.cancel()
                    winner
                }
            }.getOrNull()
            fresh?.let { candidates.add(it) }
        }

        return pickBestLocation(candidates, now)
    }

    @SuppressLint("MissingPermission")
    private suspend fun readLocationManagerCurrent(context: Context): Location? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val enabled = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        val providers = enabled.ifEmpty { listOf(LocationManager.NETWORK_PROVIDER) }
        for (provider in providers) {
            val loc = runCatching { awaitCurrentLocation(lm, provider) }.getOrNull()
            if (loc != null) return loc
        }
        return null
    }

    private suspend fun awaitCurrentLocation(manager: LocationManager, provider: String): Location? =
        suspendCancellableCoroutine { cont ->
            val signal = android.os.CancellationSignal()
            cont.invokeOnCancellation { runCatching { signal.cancel() } }
            val executor = java.util.concurrent.Executor { runnable -> runnable.run() }
            val started = runCatching {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    executor,
                    androidx.core.util.Consumer<Location> { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                )
            }.isSuccess
            if (!started && cont.isActive) cont.resume(null)
        }

    private suspend fun <T> awaitGmsTask(task: com.google.android.gms.tasks.Task<T>): T? =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { result -> if (cont.isActive) cont.resume(result) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
                .addOnCanceledListener { if (cont.isActive) cont.resume(null) }
        }

    private fun pickBestLocation(candidates: List<Location>, now: Long): Location? {
        if (candidates.isEmpty()) return null
        val fresh = candidates.filter { it.time > 0 && now - it.time <= 30_000L }
        val pool = fresh.ifEmpty { candidates }
        return pool.maxByOrNull { loc ->
            val ageSec = if (loc.time > 0) ((now - loc.time).coerceAtLeast(0L)) / 1000L else 1_000_000L
            val accuracyScore = if (loc.hasAccuracy()) (1000f - loc.accuracy.coerceAtMost(1000f)).toLong() else 0L
            accuracyScore - ageSec
        }
    }

    // --------------------------------------------------------------- Mesajlar

    fun speakMessage(item: MessageItem) {
        messages.markRead(item.id)
        speech.speak("${item.sender}: ${item.text}", flush = true)
    }

    fun markAllMessagesRead() {
        messages.markAllRead()
    }

    fun markWhatsAppMessagesRead() {
        messages.markReadWhere { it.kind == MessageKind.WHATSAPP }
    }

    fun clearMessages() {
        messages.clearAll()
        postMessage("Tüm bildirimler temizlendi.")
    }

    // ---------------------------------------------------------------- Müzik / video

    /** Telefon / USB / SD Kart kaynağındaki gerçek parçaları ve videoları yükler. */
    fun loadSource(source: MusicSource, force: Boolean = false) {
        if (!force && _tracksBySource.value.containsKey(source) && _videosBySource.value.containsKey(source)) return
        if (_loadingSource.value == source) return
        viewModelScope.launch {
            _loadingSource.value = source
            val loaded = runCatching { app.musicRepository.loadTracks(source) }.getOrElse { emptyList() }
            val loadedVideos = runCatching { app.musicRepository.loadVideos(source) }.getOrElse { emptyList() }
            val volumes = runCatching { app.musicRepository.removableVolumes() }.getOrElse { emptyList() }
            _removableVolumes.value = volumes
            _tracksBySource.value = _tracksBySource.value + (source to loaded)
            _videosBySource.value = _videosBySource.value + (source to loadedVideos)
            if (_loadingSource.value == source) _loadingSource.value = null

            val phoneReadable = PermissionUtils.hasAudioPermission(app)
            if (loaded.isEmpty() && loadedVideos.isEmpty() && (source != MusicSource.PHONE || phoneReadable)) {
                when (source) {
                    MusicSource.PHONE -> postMessage("Telefonda medya dosyası bulunamadı. Dosya veya klasör seçerek ekleyin.")
                    MusicSource.USB -> postMessage(
                        if (volumes.any { it.source == MusicSource.USB }) "USB bellekte medya dosyası yok."
                        else "Takılı USB bellek bulunamadı."
                    )
                    MusicSource.SD -> postMessage(
                        if (volumes.any { it.source == MusicSource.SD }) "SD kartta medya dosyası yok."
                        else "Takılı SD kart bulunamadı."
                    )
                }
            }
        }
    }

    /** Kaynak listesindeki [index]. parçayı çalar. */
    fun playFromSource(source: MusicSource, index: Int) {
        val list = queueFor(source)
        if (index !in list.indices) return
        if (app.video.state.value.isPlaying) app.video.togglePlayPause()
        app.player.playTracks(list, index)
    }

    /** Seçilen gerçek videoyu sağ panelde tam sığdırarak oynatır. */
    fun playVideo(videoTrack: VideoTrack) {
        if (player.state.value.isPlaying) player.pause()
        app.video.play(videoTrack)
        _fullscreen.value = false
        _content.value = RightContent.Video(videoTrack)
    }

    fun queueFor(source: MusicSource): List<Track> {
        return _tracksBySource.value[source].orEmpty()
    }

    /** Dosya seçici (OpenMultipleDocuments) ile seçilen ses/video dosyalarını çalma listesine ekler. */
    fun addFilesFromUris(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val tracks = mutableListOf<com.rmedia.dashboard.media.Track>()
            for (uri in uris) {
                // Çökme/uygulama yeniden başlatma sonrasında SAF izni kaybolmasın diye kalıcı izin al.
                // (Başarısız olursa oynatma sırasında SecurityException yine PlayerManager'da yakalanır.)
                runCatching {
                    app.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }.onFailure { Log.i(TAG, "Kalıcı dosya izni alınamadı: ${it.message}") }
                try {
                    // Metadata almak için MediaStore sorgulamaya çalış
                    val cursor = app.contentResolver.query(uri, null, null, null, null)
                    cursor?.use { c ->
                        if (c.moveToFirst()) {
                            val titleIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.TITLE)
                            val artistIdx = c.getColumnIndex(android.provider.MediaStore.Audio.Media.ARTIST)
                            val durationIdx = c.getColumnIndex(android.provider.MediaStore.Audio.Media.DURATION)
                            val displayIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.DISPLAY_NAME)
                            val mimeIdx = c.getColumnIndex(android.provider.MediaStore.MediaColumns.MIME_TYPE)

                            val title = c.getString(titleIdx)?.trim().orEmpty()
                                .ifBlank { c.getString(displayIdx)?.trim().orEmpty() }
                                .ifBlank { "Bilinmeyen parça" }
                            val artist = c.getString(artistIdx)?.trim().orEmpty()
                                .ifBlank { "Bilinmeyen sanatçı" }
                            val duration = c.getLong(durationIdx).coerceAtLeast(0L)
                            val mimeType = c.getString(mimeIdx)?.lowercase(Locale.US) ?: ""

                            val isAudio = mimeType.startsWith("audio/")
                            val isVideo = mimeType.startsWith("video/")
                            if (!isAudio && !isVideo) {
                                // MIME yoksa uzantıya bak
                                val displayName = c.getString(displayIdx) ?: ""
                                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                                val audioExts = setOf("mp3", "flac", "wav", "m4a", "ogg")
                                val videoExts = setOf("mp4", "mkv", "webm", "avi")
                                if (ext in audioExts) tracks += com.rmedia.dashboard.media.Track(
                                    id = "picker:$uri",
                                    title = title,
                                    artist = artist,
                                    album = "",
                                    durationMs = duration,
                                    uri = uri,
                                    source = MusicSource.PHONE,
                                    isDemo = false
                                )
                                else if (ext in videoExts) {
                                    tracks += com.rmedia.dashboard.media.Track(
                                        id = "picker:$uri",
                                        title = title,
                                        artist = artist,
                                        album = "",
                                        durationMs = duration,
                                        uri = uri,
                                        source = MusicSource.PHONE,
                                        isDemo = false
                                    )
                                }
                            } else {
                                tracks += com.rmedia.dashboard.media.Track(
                                    id = "picker:$uri",
                                    title = title,
                                    artist = artist,
                                    album = "",
                                    durationMs = duration,
                                    uri = uri,
                                    source = MusicSource.PHONE,
                                    isDemo = false
                                )
                            }
                        }
                    } ?: runCatching {
                        // Cursor alınamazsa basit ekleme
                        val displayName = uri.lastPathSegment ?: "Dosya"
                        val title = displayName.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: displayName
                        tracks += com.rmedia.dashboard.media.Track(
                            id = "picker:$uri",
                            title = title,
                            artist = "Bilinmeyen sanatçı",
                            album = "",
                            durationMs = 0L,
                            uri = uri,
                            source = MusicSource.PHONE,
                            isDemo = false
                        )
                    }
                } catch (e: Exception) {
                    // Hata olursa yine de basit ekle
                    val displayName = uri.lastPathSegment ?: "Dosya"
                    val title = displayName.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: displayName
                    tracks += com.rmedia.dashboard.media.Track(
                        id = "picker:$uri",
                        title = title,
                        artist = "Bilinmeyen sanatçı",
                        album = "",
                        durationMs = 0L,
                        uri = uri,
                        source = MusicSource.PHONE,
                        isDemo = false
                    )
                }
            }
            if (tracks.isNotEmpty()) {
                // Mevcut kuyruğa ekle (aynı URI'ler hariç)
                val currentQueue = app.player.state.value.queue.toMutableList()
                val existingUris = currentQueue.map { it.uri }.toSet()
                val newTracks = tracks.filter { it.uri !in existingUris }
                if (newTracks.isNotEmpty()) {
                    currentQueue.addAll(newTracks)
                    app.player.playTracks(currentQueue, currentQueue.size - newTracks.size)
                    postMessage("${newTracks.size} dosya çalma listesine eklendi.")
                } else {
                    postMessage("Seçilen dosyalar zaten listede.")
                }
            }
        }
    }

    /** Klasör seçici (OpenDocumentTree) ile seçilen klasördeki tüm ses/video dosyalarını tarar ve ekler. */
    fun addFolderFromTreeUri(treeUri: android.net.Uri) {
        // Klasör ağacı iznini kalıcı hale getir (cihaz yeniden başlasa bile erişim sürsün).
        runCatching {
            app.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }.onFailure { Log.i(TAG, "Klasör için kalıcı izin alınamadı: ${it.message}") }
        viewModelScope.launch {
            try {
                val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                val projection = arrayOf(
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                    android.provider.DocumentsContract.Document.COLUMN_SIZE
                )
                val tracks = mutableListOf<com.rmedia.dashboard.media.Track>()
                var cursor = app.contentResolver.query(childrenUri, projection, null, null, null)
                if (cursor != null) {
                    try {
                        val idIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                        val nameIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                        val mimeIdx = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                        val audioExts = setOf("mp3", "flac", "wav", "m4a", "ogg")
                        val videoExts = setOf("mp4", "mkv", "webm", "avi")
                        while (cursor.moveToNext()) {
                            val docIdStr = cursor.getString(idIdx)
                            val name = cursor.getString(nameIdx) ?: ""
                            val mime = cursor.getString(mimeIdx)?.lowercase(Locale.US) ?: ""
                            val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                            val isAudio = mime.startsWith("audio/") || ext in audioExts
                            val isVideo = mime.startsWith("video/") || ext in videoExts
                            if (isAudio || isVideo) {
                                val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docIdStr)
                                val title = name.substringBeforeLast('.').takeIf { it.isNotBlank() } ?: name
                                tracks += com.rmedia.dashboard.media.Track(
                                    id = "folder:$docIdStr",
                                    title = title,
                                    artist = "Bilinmeyen sanatçı",
                                    album = "",
                                    durationMs = 0L,
                                    uri = childUri,
                                    source = MusicSource.PHONE,
                                    isDemo = false
                                )
                            }
                        }
                    } finally {
                        cursor.close()
                    }
                }
                if (tracks.isNotEmpty()) {
                    val currentQueue = app.player.state.value.queue.toMutableList()
                    val existingUris = currentQueue.map { it.uri }.toSet()
                    val newTracks = tracks.filter { it.uri !in existingUris }
                    if (newTracks.isNotEmpty()) {
                        currentQueue.addAll(newTracks)
                        app.player.playTracks(currentQueue, currentQueue.size - newTracks.size)
                        postMessage("${newTracks.size} dosya klasörden eklendi.")
                    } else {
                        postMessage("Klasördeki dosyalar zaten listede.")
                    }
                } else {
                    postMessage("Seçilen klasörde desteklenen ses/video dosyası bulunamadı.")
                }
            } catch (e: Exception) {
                postMessage("Klasör taranamadı: ${e.message}")
            }
        }
    }

    fun dismissSlotWarning() {
        _slotWarning.value = null
    }

    /** Sistem geri tuşunun uygulama tarafından tüketilip tüketilmeyeceği. */
    fun canHandleBack(): Boolean = _fullscreen.value || _content.value !is RightContent.Home

    fun refreshRemovableVolumes() {
        viewModelScope.launch {
            _removableVolumes.value = runCatching { app.musicRepository.removableVolumes() }.getOrElse { emptyList() }
        }
    }

    // --------------------------------------------------- Güncelleme kontrolü

    /** Cihazdaki gerçek uygulama sürümü (versionName + versionCode). */
    private fun currentVersionInfo(): Pair<String, Int> {
        return runCatching {
            val packageManager = app.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(app.packageName, 0)
            }
            val name = info.versionName?.takeIf { it.isNotBlank() } ?: "1.0.0"
            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                info.versionCode
            }
            name to code
        }.getOrDefault("1.0.0" to 1)
    }

    private fun createUpdateManager(): UpdateManager {
        val (versionName, versionCode) = currentVersionInfo()
        UpdateManager.resetInstance()
        return UpdateManager.getInstance(
            context = app,
            githubOwner = "rcvs38",
            githubRepo = "-R-Media",
            currentVersionName = versionName,
            currentVersionCode = versionCode
        )
    }

    /**
     * Uygulama her açıldığında arka planda sessizce GitHub Releases'i kontrol eder.
     * Hata / "güncel" durumunda kullanıcıya hiçbir şey göstermez; yalnızca yeni sürüm
     * varsa üstteki "Yeni Sürüm Mevcut" bildirimini açar.
     */
    fun checkForUpdatesOnLaunch() {
        if (autoUpdateCheckInFlight) return
        val now = SystemClock.elapsedRealtime()
        if (lastAutoUpdateCheckAt != 0L && now - lastAutoUpdateCheckAt < AUTO_UPDATE_CHECK_INTERVAL_MS) {
            return
        }
        lastAutoUpdateCheckAt = now
        autoUpdateCheckInFlight = true
        _isManualUpdateCheck.value = false
        viewModelScope.launch {
            try {
                val result = runCatching { createUpdateManager().checkForUpdate() }.getOrNull()
                if (result is UpdateManager.UpdateResult.UpdateAvailable) {
                    val releaseVersion = result.release.versionName
                    if (releaseVersion != dismissedUpdateVersion &&
                        _updateState.value !is UpdateManager.UpdateResult.UpdateAvailable
                    ) {
                        _updateState.value = result
                        _updateError.value = null
                    }
                }
                // UpToDate veya ağ hatası: sessizce yut (kullanıcıyı rahatsız etme).
            } finally {
                autoUpdateCheckInFlight = false
            }
        }
    }

    /** GitHub Releases üzerinden manuel güncelleme kontrolü yapar. */
    fun checkForUpdates() {
        _updateState.value = null
        _updateError.value = null
        _isManualUpdateCheck.value = true
        viewModelScope.launch {
            val (versionName, _) = currentVersionInfo()
            val updateManager = createUpdateManager()
            val result = updateManager.checkForUpdate()
            _updateState.value = result
            when (result) {
                is UpdateManager.UpdateResult.Error -> {
                    if (_isManualUpdateCheck.value) {
                        _updateError.value = result.message
                        postMessage(result.message)
                    } else {
                        _updateError.value = null
                    }
                }
                is UpdateManager.UpdateResult.UpdateAvailable -> {
                    dismissedUpdateVersion = null
                    postMessage("Yeni sürüm bulundu: v${result.release.versionName}")
                }
                UpdateManager.UpdateResult.UpToDate -> {
                    postMessage("Uygulama güncel (v$versionName)")
                }
            }
        }
    }

    /** Yeni sürüm APK'sını indirip kurulumu başlatır. */
    fun downloadAndInstallUpdate(activity: Activity) {
        if (updateDownloadInFlight) return
        val release = (_updateState.value as? UpdateManager.UpdateResult.UpdateAvailable)?.release
            ?: return

        updateDownloadInFlight = true
        _updateProgress.value = 0L to 0L
        _updateError.value = null

        viewModelScope.launch {
            val updateManager = createUpdateManager()
            val result = updateManager.downloadAndPrepareInstall(release) { downloaded, total ->
                _updateProgress.value = downloaded to total
            }
            result.onSuccess { intent ->
                _updateProgress.value = null
                updateDownloadInFlight = false
                try {
                    activity.startActivity(intent)
                    postMessage("Güncelleme indirildi, kurulum başlatılıyor…")
                } catch (e: Exception) {
                    _updateError.value = "Kurulum başlatılamadı: ${e.message}"
                }
            }.onFailure { e ->
                _updateProgress.value = null
                updateDownloadInFlight = false
                _updateError.value = "İndirme hatası: ${e.message}"
            }
        }
    }

    fun dismissUpdateState() {
        (_updateState.value as? UpdateManager.UpdateResult.UpdateAvailable)?.release?.versionName?.let {
            dismissedUpdateVersion = it
        }
        _updateState.value = null
        _updateError.value = null
        _updateProgress.value = null
    }

    private companion object {
        const val TAG = "RMediaViewModel"
        const val AUTO_UPDATE_CHECK_INTERVAL_MS = 60_000L
    }
}
