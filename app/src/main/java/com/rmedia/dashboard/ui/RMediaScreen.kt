package com.rmedia.dashboard.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Vibrator
import android.os.VibrationEffect
import android.speech.RecognizerIntent
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.R
import com.rmedia.dashboard.data.AppPreferences
import com.rmedia.dashboard.data.AssistantEngine
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.VoiceAssistantMode
import com.rmedia.dashboard.data.VoiceMode
import com.rmedia.dashboard.speech.VoiceRecognizer
import com.rmedia.dashboard.system.CallManager
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.system.UpdateManager
import com.rmedia.dashboard.ui.components.ContactPromptOverlay
import com.rmedia.dashboard.ui.components.IncomingCallOverlay
import com.rmedia.dashboard.ui.components.LeftPanel
import com.rmedia.dashboard.ui.components.NavRail
import com.rmedia.dashboard.ui.components.RightPane
import com.rmedia.dashboard.ui.components.StatusStrip
import com.rmedia.dashboard.ui.components.UpdateBanner
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBg
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RMediaScreen(viewModel: RMediaViewModel) {
    val context = LocalContext.current
    val content by viewModel.content.collectAsStateWithLifecycle()
    val fullscreen by viewModel.fullscreen.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val messages by viewModel.messages.messages.collectAsStateWithLifecycle()
    val playerState by viewModel.player.state.collectAsStateWithLifecycle()
    val gpsSpeedEnabled by viewModel.gpsSpeedEnabled.collectAsStateWithLifecycle()
    val speedKmh by viewModel.speedKmh.collectAsStateWithLifecycle()
    val contactPrompt by viewModel.contactPrompt.collectAsStateWithLifecycle()
    val assistantEngine by viewModel.assistantEngine.collectAsStateWithLifecycle()
    val voiceAssistantMode by viewModel.voiceAssistantMode.collectAsStateWithLifecycle()
    
    // Arka plan teması tercihi (DataStore'dan)
    val bgTheme by viewModel.backgroundTheme.collectAsStateWithLifecycle()
    
    // Split-screen / çoklu pencere modu
    val isMultiWindow by viewModel.isMultiWindowMode.collectAsStateWithLifecycle()

    // Otomatik güncelleme bildirimi durumu
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val updateProgress by viewModel.updateProgress.collectAsStateWithLifecycle()
    val updateError by viewModel.updateError.collectAsStateWithLifecycle()
    val hostActivity = remember(context) { context.findActivity() }

    val unreadCount = messages.count { !it.read }

    // --------------------------------------------------- Gelen arama durumu
    val incomingCall by viewModel.incomingCall.collectAsStateWithLifecycle()

    // ------------------------------------------------------------- Geri tuşu
    BackHandler(enabled = fullscreen || content !is RightContent.Home) {
        viewModel.handleSystemBack()
    }

    // --------------------------------------------------- Sesli komut / asistan
    var pendingVoiceMode by remember { mutableStateOf(VoiceMode.DESTINATION) }
    var showManualDialog by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }

    // Google SpeechRecognizer (çevrimiçi + çevrimdışı yedekli Türkçe tanıma)
    val voiceRecognizer = remember { VoiceRecognizer(context) }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { voiceRecognizer.destroy() }
            runCatching { viewModel.speech.endVoiceCapture() }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.speech.endVoiceCapture()
        if (result.resultCode == Activity.RESULT_OK) {
            val results = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!results.isNullOrEmpty()) {
                viewModel.handleVoiceResults(results, pendingVoiceMode)
            } else {
                if (pendingVoiceMode == VoiceMode.ASSISTANT) viewModel.pendingReplyTarget = null
                viewModel.postMessage("Sesli yanıt alınamadı.")
            }
        } else {
            if (pendingVoiceMode == VoiceMode.ASSISTANT) {
                viewModel.pendingReplyTarget = null
                viewModel.postMessage("Sesli komut tamamlanamadı. Tekrar deneyebilirsin.")
            }
        }
    }

    fun promptFor(mode: VoiceMode): String =
        if (mode == VoiceMode.ASSISTANT) "Dinliyorum... (Örn: Ahmet'i ara, Eve git, Sesi kıs, Müziği aç, Whatsapp aç)"
        else "Nereye gitmek istiyorsun? (Örn: 'Eve git', 'İşe git', 'Ahmet'i ara')"

    fun interactWithIntent(intent: Intent): Boolean =
        runCatching {
            context.startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)

    fun launchSystemSpeech(mode: VoiceMode): Boolean {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            // Google Maps kalitesinde Türkçe prompt
            val promptText = when (mode) {
                VoiceMode.DESTINATION -> "Nereye gitmek istiyorsun? (Örn: 'Eve git', 'İşe git', 'Ahmet'i ara')"
                VoiceMode.ASSISTANT -> "Dinliyorum... (Örn: Ahmet'i ara, Eve git, Sesi kıs, Müziği aç, Whatsapp aç)"
            }
            putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
            // Ek parametreler için
            putExtra("android.speech.extra.GET_AUDIO_FORMAT", "audio/AMR_WB")
            putExtra("android.speech.extra.GET_AUDIO", true)
        }
        return runCatching { speechLauncher.launch(intent) }.isSuccess
    }

    fun startRecognizer(mode: VoiceMode) {
        // Dinleme başlarken müziği kıs (duck) ve Bluetooth araç mikrofonu bağlıysa SCO aç.
        viewModel.speech.beginVoiceCapture()
        val callbacks = object : VoiceRecognizer.Callbacks {
            override fun onResults(results: List<String>, resultMode: VoiceMode) {
                viewModel.speech.endVoiceCapture()
                viewModel.handleVoiceResults(results, resultMode)
            }

            override fun onFailure(reason: String, failedMode: VoiceMode) {
                viewModel.speech.endVoiceCapture()
                if (failedMode == VoiceMode.DESTINATION) {
                    viewModel.postMessage("Sesle arama kullanılamadı ($reason). Hedefi yazabilirsin.")
                    showManualDialog = true
                } else {
                    viewModel.pendingReplyTarget = null
                    viewModel.postMessage("Seni duyamadım ($reason). Tekrar deneyebilirsin.")
                    viewModel.speech.speak("Seni duyamadım. Tekrar söyler misin?")
                }
            }
        }
        val started = voiceRecognizer.isAvailable() &&
            voiceRecognizer.start(mode, promptFor(mode), callbacks)
        if (started) return

        // SpeechRecognizer servisi yoksa sistemin tanıma aktivitesine düş.
        if (launchSystemSpeech(mode)) return

        viewModel.speech.endVoiceCapture()
        if (mode == VoiceMode.DESTINATION) {
            showManualDialog = true
        } else {
            viewModel.pendingReplyTarget = null
            viewModel.postMessage("Sesli komut başlatılamadı. Mikrofon iznini ve Google uygulamasını kontrol et.")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            // "Hey Google" ve pembe mikrofon aynı Google sistem ses tanıma penceresini kullanır
            viewModel.pendingVoiceMode = pendingVoiceMode
            if (!launchSystemSpeech(pendingVoiceMode)) {
                startRecognizer(pendingVoiceMode)
            }
        } else {
            viewModel.postMessage("Sesli komut için mikrofon izni gerekli.")
        }
    }

    /** Gerçek Google Asistan: ACTION_VOICE_COMMAND; olmazsa ACTION_ASSIST. */
    fun launchGoogleAssistant(): Boolean {
        if (interactWithIntent(Intent(Intent.ACTION_VOICE_COMMAND))) return true
        return interactWithIntent(Intent(Intent.ACTION_ASSIST))
    }

    /** Harici ses eklentisi (AutoVoice/Toppal vb.) başlat. */
    fun launchExternalVoicePlugin(): Boolean {
        // RecognizerIntent.ACTION_WEB_SEARCH veya sistem varsayılan asistanını tetikle
        val intent = Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return interactWithIntent(intent)
    }

    fun startVoice(mode: VoiceMode, preferGoogle: Boolean = true) {
        pendingVoiceMode = mode
        viewModel.pendingVoiceMode = mode
        
        // HER İKİ BUTON İÇİN TEK VE KUSURSUZ GOOGLE SES TANIMA SİSTEMİ
        // "Hey Google" ve pembe mikrofon butonu AYNI Google sistem ses tanıma penceresini açar
        
        if (PermissionUtils.hasMicrophonePermission(context)) {
            // Google'ın resmi ses tanıma penceresini aç
            val started = launchSystemSpeech(mode)
            if (!started) {
                // Sistem penceresi açılamazsa fallback
                viewModel.postMessage("Google ses tanıma başlatılamadı. Lütfen Google uygulamasını kontrol edin.")
                startRecognizer(mode)
            }
        } else {
            micPermissionLauncher.launch(PermissionUtils.microphonePermission)
        }
    }

    // Mesaj satırındaki "🎤 Sesli Yanıtla" isteği: mikrofonu aç ve söyleneni yanıt olarak kullan.
    LaunchedEffect(Unit) {
        viewModel.replyRequests.collect { item ->
            viewModel.pendingReplyTarget = item
            startVoice(VoiceMode.ASSISTANT, preferGoogle = false)
        }
    }

    // ------------------------------------------------------------- Olay yazısı
    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            toast = message
        }
    }
    val currentToast = toast
    LaunchedEffect(currentToast) {
        if (currentToast != null) {
            delay(2800L)
            if (toast == currentToast) toast = null
        }
    }

    // ------------------------------------------------------------- Ana yerleşim
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout)
    ) {
        val dims = RmDimens.forSize(maxWidth, maxHeight)

        // Arka plan görseli (Mor Dalga) + Cam katmanı
        val bgPainter: Painter = painterResource(id = R.drawable.bg_mor)
        val useMorWave = (bgTheme == AppPreferences.BG_THEME_MOR_WAVE)
        
        // Split-screen / çoklu pencere modu YA DA ekran genişliği < 600.dp ise
        // R-Media KESİNLİKLE yan yana 2 sütun çizmez; sadece LeftPanel (veya iç ekran) tam genişlik gösterir.
        val isNarrowOrMultiWindow = isMultiWindow || maxWidth < 600.dp
        
        // R-Media iç ekranları (Müzik, Ayarlar, Bildirimler, Mesajlar, Tüm Uygulamalar, Uygulama Seçici, Video, Park Yeri)
        // Bu ekranlar LeftPanel'in YERİNE (sol yarım ekranın %100'ünü kaplayacak şekilde) açılır.
        // Radyo (RADIO) özel durumu: dar ekranda (< 600.dp) iç ekran gibi davranır (tam genişlik),
        // geniş ekranda (≥ 600.dp) RightPane'de yan panel olarak açılır (LeftPanel gizlenmez).
        val currentContent = content
        val isRadio = currentContent is RightContent.App && currentContent.app == BuiltInApp.RADIO
        val isInternalScreen = when {
            isRadio && !isNarrowOrMultiWindow -> false // Geniş ekranda Radyo RightPane'de (LeftPanel yanında)
            isRadio && isNarrowOrMultiWindow -> true  // Dar ekranda Radyo tam genişlik (iç ekran gibi)
            currentContent is RightContent.App -> currentContent.app != BuiltInApp.MAPS && currentContent.app != BuiltInApp.WHATSAPP && currentContent.app != BuiltInApp.PHONE && currentContent.app != BuiltInApp.RADIO
            currentContent is RightContent.Settings -> true
            currentContent is RightContent.Notifications -> true
            currentContent is RightContent.AllApps -> true
            currentContent is RightContent.AppPicker -> true
            currentContent is RightContent.Video -> true
            currentContent is RightContent.Parking -> true
            currentContent is RightContent.Home -> false
            currentContent is RightContent.External -> false // Harici uygulamalar gerçek uygulama olarak açılacak (FLAG_ACTIVITY_LAUNCH_ADJACENT ile)
            else -> false
        }
        
        Box(modifier = Modifier.fillMaxSize()) {
            // En alt katman: Mor Dalga arka plan (varsayılan) veya orijinal koyu lacivert
            if (useMorWave) {
                androidx.compose.foundation.Image(
                    painter = bgPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Hafif yarı saydam koyu cam katmanı (okunabilirlik için)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x400B0D18))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(RmBg)
                )
            }

            // NavRail her zaman solda (LeftPanel/InternalScreen'in solunda)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(dims.outer),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dims.gap)
            ) {
                NavRail(
                    content = content,
                    unreadCount = unreadCount,
                    dims = dims,
                    onHome = viewModel::goHome,
                    onAllApps = viewModel::onRailAllApps,
                    onAssistant = { startVoice(VoiceMode.ASSISTANT, preferGoogle = true) },
                    onNotifications = viewModel::onRailNotifications,
                    onSettings = viewModel::onRailSettings,
                    onMic = {
                        viewModel.pendingReplyTarget = null
                        startVoice(VoiceMode.ASSISTANT, preferGoogle = false)
                    },
                    onParking = viewModel::openParkingScreen
                )

                // ---------------------------------------------------------
                // YERLEŞİM MANTIĞI:
                // 1. isNarrowOrMultiWindow (split-screen YA DA genişlik < 900.dp):
                //    - SADECE LeftPanel (veya iç ekran) TAM GENİŞLİKTE (weight 1f)
                //    - RightPane / yan yana bölme YOK
                //    - İç ekran açıldığında LeftPanel'in YERİNE geçer (tam genişlik)
                // 2. Geniş ekran (>= 900.dp, split-screen DEĞİL):
                //    - Yan yana: %35 LeftPanel (veya iç ekran) + %65 RightPane
                // ---------------------------------------------------------
                
                if (isNarrowOrMultiWindow) {
                    // DAR EKRAN / SPLIT-SCREEN: Sadece LeftPanel VEYA İç Ekran TAM GENİŞLİK
                    if (isInternalScreen) {
                        // R-Media iç ekranı: LeftPanel'in yerinde TAM GENİŞLİKTE açılır
                        // RightPane KULLANILMAZ - iç ekran LeftPanel'i değiştirir
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dims.gap)
                        ) {
                            RightPane(
                                viewModel = viewModel,
                                content = content,
                                fullscreenPanel = true, // İç ekran tam genişlik olduğu için fullscreenPanel=true
                                dims = dims,
                                onBoundsChanged = { rect -> viewModel.updatePanelBounds(rect, fullscreenPanel = true) },
                                onVoiceSearch = { startVoice(VoiceMode.DESTINATION) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                useGlassTheme = useMorWave
                            )
                        }
                    } else {
                        // Ana görünüm (6 kartlı LeftPanel): TAM GENİŞLİK
                        LeftPanel(
                            slots = slots,
                            content = content,
                            playerState = playerState,
                            dims = dims,
                            onSlotClick = { slot -> viewModel.openSlot(slot, context) },
                            onSlotLongClick = { _, index -> 
                                val vibrator = context.getSystemService(Vibrator::class.java)
                                vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                                viewModel.openAppPicker(index) 
                            },
                            onPrevious = { viewModel.player.previous() },
                            onPlayPause = { viewModel.player.togglePlayPause() },
                            onNext = { viewModel.player.next() },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            useGlassTheme = useMorWave,
                            showSpeed = gpsSpeedEnabled,
                            speedKmh = speedKmh
                        )
                    }
                } else {
                    // GENİŞ EKRAN (>= 900.dp, split-screen DEĞİL): Yan yana %35 LeftPanel + %65 RightPane
                    // Sol taraf: LeftPanel VEYA İç Ekran (%35)
                    if (isInternalScreen) {
                        // İç ekran sol panelin yerinde %35 genişlikte
                        Column(
                            modifier = Modifier
                                .weight(0.35f)
                                .fillMaxHeight(),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dims.gap)
                        ) {
                            RightPane(
                                viewModel = viewModel,
                                content = content,
                                fullscreenPanel = false,
                                dims = dims,
                                onBoundsChanged = { rect -> viewModel.updatePanelBounds(rect, fullscreenPanel = false) },
                                onVoiceSearch = { startVoice(VoiceMode.DESTINATION) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                useGlassTheme = useMorWave
                            )
                        }
                    } else {
                        // Normal LeftPanel %35
                        LeftPanel(
                            slots = slots,
                            content = content,
                            playerState = playerState,
                            dims = dims,
                            onSlotClick = { slot -> viewModel.openSlot(slot, context) },
                            onSlotLongClick = { _, index -> 
                                val vibrator = context.getSystemService(Vibrator::class.java)
                                vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
                                viewModel.openAppPicker(index) 
                            },
                            onPrevious = { viewModel.player.previous() },
                            onPlayPause = { viewModel.player.togglePlayPause() },
                            onNext = { viewModel.player.next() },
                            modifier = Modifier
                                .weight(0.35f)
                                .fillMaxHeight(),
                            useGlassTheme = useMorWave,
                            showSpeed = gpsSpeedEnabled,
                            speedKmh = speedKmh
                        )
                    }
                    
                    // Sağ taraf: RightPane (%65)
                    Column(
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight(),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(dims.gap)
                    ) {
                        RightPane(
                            viewModel = viewModel,
                            content = content,
                            fullscreenPanel = false,
                            dims = dims,
                            onBoundsChanged = { rect -> viewModel.updatePanelBounds(rect, fullscreenPanel = false) },
                            onVoiceSearch = { startVoice(VoiceMode.DESTINATION) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            useGlassTheme = useMorWave
                        )
                    }
                }
            }

            // ---------------------------------------------------- Tam ekran kaplama (split-screen'de gizli)
            if (fullscreen && content !is RightContent.Home && !isMultiWindow) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(dims.outer)
                ) {
                    RightPane(
                        viewModel = viewModel,
                        content = content,
                        fullscreenPanel = true,
                        dims = dims,
                        onBoundsChanged = { rect -> viewModel.updatePanelBounds(rect, fullscreenPanel = true) },
                        onVoiceSearch = { startVoice(VoiceMode.DESTINATION) },
                        modifier = Modifier.fillMaxSize(),
                        useGlassTheme = useMorWave
                    )
                }
            }

            // ------------------------------------------- Otomatik güncelleme bildirimi
            val activeUpdate = updateState
            if (activeUpdate is UpdateManager.UpdateResult.UpdateAvailable) {
                UpdateBanner(
                    release = activeUpdate.release,
                    progress = updateProgress,
                    error = updateError,
                    compact = dims.compact,
                    onUpdate = {
                        val activity = hostActivity
                        if (activity != null) {
                            viewModel.downloadAndInstallUpdate(activity)
                        } else {
                            viewModel.postMessage("Güncelleme başlatılamadı: etkin pencere bulunamadı.")
                        }
                    },
                    onDismiss = viewModel::dismissUpdateState,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = dims.outer + if (dims.compact) 2.dp else 4.dp,
                            start = if (dims.compact) 12.dp else 20.dp,
                            end = if (dims.compact) 12.dp else 20.dp
                        )
                )
            }

            // ------------------------------------------------------ Toast bildirimi
            if (toast != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = dims.statusHeight + dims.outer + dims.gap + if (dims.compact) 10.dp else 16.dp,
                            start = 20.dp,
                            end = 20.dp
                        )
                        .widthIn(max = 560.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xF21B2040))
                        .border(1.dp, RmAccent.copy(alpha = 0.75f), RoundedCornerShape(50))
                        .padding(horizontal = 18.dp, vertical = if (dims.compact) 7.dp else 10.dp)
                ) {
                    Text(
                        text = toast.orEmpty(),
                        color = RmTextPrimary,
                        fontSize = if (dims.compact) 11.sp else 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        style = TextStyle(lineHeight = if (dims.compact) 14.sp else 17.sp)
                    )
                }
            }
        }
    }

    // ------------------------------------------------- Gelen arama ekranı (tam ekran overlay)
    val activeIncomingCall = incomingCall
    if (activeIncomingCall != null) {
        IncomingCallOverlay(
            call = activeIncomingCall,
            onAnswer = viewModel::answerIncomingCall,
            onReject = viewModel::rejectIncomingCall
        )
    }

    // ------------------------------------------------- Rehber çoklu eşleşme kartları
    val activeContactPrompt = contactPrompt
    if (activeContactPrompt != null) {
        Dialog(
            onDismissRequest = viewModel::dismissContactPrompt,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            ContactPromptOverlay(
                prompt = activeContactPrompt,
                onChoose = viewModel::chooseContact,
                onDismiss = viewModel::dismissContactPrompt
            )
        }
    }

    // ------------------------------------------------- Manuel hedef penceresi
    if (showManualDialog) {
        var destination by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            containerColor = RmPanelRaised,
            titleContentColor = Color.White,
            textContentColor = RmTextPrimary,
            title = {
                Text(
                    text = "Sesle arama kullanılamıyor",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Cihazda Türkçe konuşma tanıma hizmeti bulunamadı (Google uygulaması ve mikrofon izni gerekir). Hedefi yazarak aramaya devam edebilirsin.",
                        fontSize = 13.sp,
                        color = Color(0xFFB7BEDD),
                        style = TextStyle(lineHeight = 18.sp)
                    )
                    androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 12.dp))
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        singleLine = true,
                        label = { Text("Hedef") },
                        placeholder = { Text("Örn. Frankfurt Hbf, Ev, Havalimanı") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (destination.isNotBlank()) {
                            showManualDialog = false
                            viewModel.applyManualDestination(destination)
                        }
                    }
                ) {
                    Text("Git", color = RmAccent, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("Vazgeç", color = Color(0xFFB7BEDD))
                }
            }
        )
    }
}

/** İç içe Context sarmalayıcılarından çağıran Activity'yi bulur. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
