package com.rmedia.dashboard.data;

import android.content.Context;
import androidx.datastore.core.DataStore;
import androidx.datastore.preferences.core.MutablePreferences;
import androidx.datastore.preferences.core.PreferenceDataStoreFactory;
import androidx.datastore.preferences.core.Preferences;
import androidx.datastore.preferences.core.booleanPreferencesKey;
import androidx.datastore.preferences.core.doublePreferencesKey;
import androidx.datastore.preferences.core.edit;
import androidx.datastore.preferences.core.emptyPreferences;
import androidx.datastore.preferences.core.floatPreferencesKey;
import androidx.datastore.preferences.core.intPreferencesKey;
import androidx.datastore.preferences.core.longPreferencesKey;
import androidx.datastore.preferences.core.stringPreferencesKey;
import androidx.datastore.preferences.preferencesDataStoreFile;
import kotlinx.coroutines.CoroutineScope;
import kotlinx.coroutines.Dispatchers;
import kotlinx.coroutines.SupervisorJob;
import kotlinx.coroutines.flow.first;
import kotlinx.coroutines.flow.StateFlow;
import kotlinx.coroutines.launch;
import kotlinx.coroutines.runBlocking;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * R-Media kalıcı tercihleri: soldaki 6 kart, Türkçe sesli okuma/asistan ayarları,
 * kayıtlı Ev/İş adresleri ve GPS hız göstergesi.
 * 
 * Jetpack DataStore (Preferences) kullanılır; küçük veri kümesi açılışta belleğe okunur,
 * böylece arayüz senkron okuyabilir ve her değişiklik anında diske yazılır. Güncelleme
 * sonrasında tüm ayarlar korunur. Eski SharedPreferences verisi ilk açılışta otomatik taşınır.
 */
import com.rmedia.dashboard.data.VoiceAssistantMode;

/** Wizard state tracking enum: INIT -> PERMISSIONS -> COMPLETE */
enum class WizardState {
    INIT, // First launch state
    PERMISSIONS, // Requesting permissions
    COMPLETE // Wizard completed
}

class AppPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val dataStore = sharedDataStore(appContext)

    @Volatile
    private var cache: Preferences

    /** Wizard state tracking: INIT -> PERMISSIONS -> COMPLETE */
    var wizardState: WizardState = WizardState.INIT
        set(value) {
            field = value
            update { it[KEY_WIZARD_STATE] = value.name }
        }

    init {
        val legacy = appContext.getSharedPreferences("rmedia_prefs", Context.MODE_PRIVATE)
        cache = runBlocking {
            var current = runCatching { dataStore.data.first() }.getOrElse { emptyPreferences() }
            if (!current.contains(KEY_SLOTS) && legacy.contains(KEY_SLOTS.name)) {
                runCatching {
                    dataStore.edit { edit ->
                        legacy.getString(KEY_SLOTS.name, null)?.let { edit[KEY_SLOTS] = it }
                        if (legacy.contains(KEY_AUTO_READ.name)) {
                            edit[KEY_AUTO_READ] = legacy.getBoolean(KEY_AUTO_READ.name, true)
                        }
                        if (legacy.contains(KEY_SPEECH_RATE.name)) {
                            edit[KEY_SPEECH_RATE] = legacy.getFloat(KEY_SPEECH_RATE.name, DEFAULT_SPEECH_RATE)
                        }
                    }
                }
                current = runCatching { dataStore.data.first() }.getOrElse { emptyPreferences() }
            }

            // İlk yükleme: hiç slot yoksa izin akışına başla; aksi halde INIT (başlatıcı ekran).
            if (!current.contains(KEY_SLOTS)) {
                wizardState = WizardState.PERMISSIONS
            }
            current
        }
    }

    private fun update(transform: (MutablePreferences) -> Unit) {
        val mutable = cache.toMutablePreferences()
        transform(mutable)
        cache = mutable.toPreferences()
        storeScope.launch {
            runCatching { dataStore.edit { edit -> transform(edit) } }
        }
    }

    // ---------------------------------------------------------------- Kartlar

    fun loadSlots(): List<AppSlot> {
        val raw = cache[KEY_SLOTS] ?: return defaultSlots()
        return runCatching { decodeSlots(raw) }.getOrElse { defaultSlots() }
    }

    fun saveSlots(slots: List<AppSlot>) {
        val encoded = encodeSlots(slots)
        update { it[KEY_SLOTS] = encoded }
    }

    fun defaultSlots(): List<AppSlot> = BuiltInApp.entries.map { it.toSlot() }

    private fun encodeSlots(slots: List<AppSlot>): String {
        val array = JSONArray()
        slots.forEach { slot ->
            array.put(
                JSONObject().apply {
                    put("id", slot.id)
                    slot.builtin?.let { put("builtin", it.name) }
                    slot.packageName?.let { put("packageName", it) }
                    put("title", slot.title)
                    put("startArgb", slot.startArgb)
                    put("endArgb", slot.endArgb)
                }
            )
        }
        return array.toString()
    }

    private fun decodeSlots(raw: String): List<AppSlot> {
        val array = JSONArray(raw)
        val result = ArrayList<AppSlot>(6)
        for (i in 0 until array.length()) {
            if (result.size >= 6) break
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val builtin = BuiltInApp.fromSlotId(id)
            if (builtin != null) {
                result += builtin.toSlot()
                continue
            }
            val pkg = obj.optString("packageName").takeIf { it.isNotBlank() } ?: continue
            val title = obj.optString("title").takeIf { it.isNotBlank() } ?: pkg
            val start = obj.optLong("startArgb", 0L).takeIf { it != 0L }
                ?: externalGradientFor(pkg).first
            val end = obj.optLong("endArgb", 0L).takeIf { it != 0L }
                ?: externalGradientFor(pkg).second
            result += AppSlot(
                id = id.ifBlank { "pkg:$pkg" },
                title = title,
                builtin = null,
                packageName = pkg,
                startArgb = start,
                endArgb = end
            )
        }
        return result
    }

    // ------------------------------------------------------- Sesli okuma (TTS)

    var autoRead: Boolean
        get() = cache[KEY_AUTO_READ] ?: true
        set(value) = update { it[KEY_AUTO_READ] = value }

    /** Doğal insan tonu için varsayılan hız 0.98f, kullanıcı 0.5x-2.0x arasında değiştirebilir. */
    var speechRate: Float
        get() = (cache[KEY_SPEECH_RATE] ?: DEFAULT_SPEECH_RATE).coerceIn(0.5f, 2.0f)
        set(value) = update { it[KEY_SPEECH_RATE] = value.coerceIn(0.5f, 2.0f) }

    // ------------------------------------------------------------- Asistan

    var assistantEngine: AssistantEngine
        get() = AssistantEngine.fromName(cache[KEY_ASSISTANT_ENGINE])
        set(value) = update { it[KEY_ASSISTANT_ENGINE] = value.name }

    var gpsSpeedEnabled: Boolean
        get() = cache[KEY_GPS_SPEED] ?: false
        set(value) = update { it[KEY_GPS_SPEED] = value }

    // --------------------------------------------------- Kayıtlı Ev / İş adresleri

    var homeAddress: String
        get() = cache[KEY_HOME_ADDRESS] ?: ""
        set(value) = update { it[KEY_HOME_ADDRESS] = value.trim() }

    var workAddress: String
        get() = cache[KEY_WORK_ADDRESS] ?: ""
        set(value) = update { it[KEY_WORK_ADDRESS] = value.trim() }

    // -------------------------------------------- Araç Bluetooth ve Gece Sürüşü

    /** Aracın Bluetooth'u bağlandığında R-Media'yı otomatik aç. */
    var autoLaunchOnBluetooth: Boolean
        get() = cache[KEY_AUTO_LAUNCH_BT] ?: false
        set(value) = update { it[KEY_AUTO_LAUNCH_BT] = value }

    /** Gece sürüşünde ekran parlaklığını otomatik ayarla (sistem izni gerektirir). */
    var autoBrightnessEnabled: Boolean
        get() = cache[KEY_AUTO_BRIGHTNESS] ?: false
        set(value) = update { it[KEY_AUTO_BRIGHTNESS] = value }

    // -------------------------------------------------------- Park Yeri Hafızası

    /** Son park konumu enlem (Bluetooth ayrıldığında kaydedilir). */
    var parkingLatitude: Double
        get() = cache[KEY_PARKING_LAT] ?: 0.0
        set(value) = update { it[KEY_PARKING_LAT] = value }

    /** Son park konumu boylam. */
    var parkingLongitude: Double
        get() = cache[KEY_PARKING_LNG] ?: 0.0
        set(value) = update { it[KEY_PARKING_LNG] = value }

    /** Park konumu zaman damgası. */
    var parkingTimestamp: Long
        get() = cache[KEY_PARKING_TIME] ?: 0L
        set(value) = update { it[KEY_PARKING_TIME] = value }

    // --------------------------------------------------------- Arka Plan Teması

    /** Arka plan teması: 0 = Mor Dalga (varsayılan), 1 = Orijinal Koyu Lacivert */
    var backgroundTheme: Int
        get() = cache[KEY_BG_THEME] ?: BG_THEME_MOR_WAVE
        set(value) = update { it[KEY_BG_THEME] = value.coerceIn(0, 1) }

    // ---------------------------------------------------- Sesli Asistan Modu

    /** Sesli asistan modu: HYBRID_SMART (varsayılan), GOOGLE_DIRECT, EXTERNAL_PLUGIN */
    var voiceAssistantMode: VoiceAssistantMode
        get() = VoiceAssistantMode.fromName(cache[KEY_VOICE_ASSISTANT_MODE])
        set(value) = update { it[KEY_VOICE_ASSISTANT_MODE] = value.name }

    // ---------------------------------------------------- Hızlı Yanıt Şablonları

    /** Sürüş sırasında tek dokunuşla gönderilecek hazır Türkçe yanıtlar. */
    val quickReplyTemplates: List<String>
        get() = runCatching {
            val raw: String? = cache[KEY_QUICK_REPLIES]
            if (raw.isNullOrBlank()) return@runCatching defaultQuickReplies()
            val array = JSONArray(raw)
            val result = ArrayList<String>(array.length())
            for (i in 0 until array.length()) {
                result.add(array.getString(i))
            }
            result
        }.getOrElse { defaultQuickReplies() }

    fun saveQuickReplyTemplates(templates: List<String>) {
        val array = JSONArray(templates)
        update { it[KEY_QUICK_REPLIES] = array.toString() }
    }

    private fun defaultQuickReplies(): List<String> = listOf(
        "Araç kullanıyorum, birazdan dönerim",
        "Yoldayım, geliyorum",
        "Tamam",
        "Anlaşıldı, görüşürüz",
        "Şu an meşgulüm, daha sonra ararım"
    )

    companion object {
        const val DEFAULT_SPEECH_RATE = 0.98f
        const val BG_THEME_MOR_WAVE = 0
        const val BG_THEME_ORIGINAL_DARK = 1

        val KEY_SLOTS = stringPreferencesKey("slots_v1")
        val KEY_AUTO_READ = booleanPreferencesKey("tts_auto_read")
        val KEY_SPEECH_RATE = floatPreferencesKey("tts_speech_rate")
        val KEY_ASSISTANT_ENGINE = stringPreferencesKey("assistant_engine")
        val KEY_GPS_SPEED = booleanPreferencesKey("gps_speed_enabled")
        val KEY_HOME_ADDRESS = stringPreferencesKey("home_address")
        val KEY_WORK_ADDRESS = stringPreferencesKey("work_address")
        val KEY_AUTO_LAUNCH_BT = booleanPreferencesKey("auto_launch_on_bluetooth")
        val KEY_AUTO_BRIGHTNESS = booleanPreferencesKey("auto_brightness_enabled")
        val KEY_PARKING_LAT = doublePreferencesKey("parking_latitude")
        val KEY_PARKING_LNG = doublePreferencesKey("parking_longitude")
        val KEY_PARKING_TIME = longPreferencesKey("parking_timestamp")
        val KEY_QUICK_REPLIES = stringPreferencesKey("quick_reply_templates")
        val KEY_BG_THEME = intPreferencesKey("bg_theme")
        val KEY_VOICE_ASSISTANT_MODE = stringPreferencesKey("voice_assistant_mode")
        val KEY_WIZARD_STATE = stringPreferencesKey("wizard_state")

        /** Aynı süreçte tek DataStore örneği: aynı dosyaya ikinci bir DataStore açılamaz. */
        val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        @Volatile
        private var sharedStore: DataStore<Preferences>? = null

        fun sharedDataStore(context: Context): DataStore<Preferences> {
            sharedStore?.let { return it }
            return synchronized(this) {
                sharedStore ?: PreferenceDataStoreFactory.create(scope = storeScope) {
                    context.preferencesDataStoreFile("rmedia_settings")
                }.also { sharedStore = it }
            }
        }
    }
}