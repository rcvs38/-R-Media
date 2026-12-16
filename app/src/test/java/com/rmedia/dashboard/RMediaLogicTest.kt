package com.rmedia.dashboard

import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.VoiceMode
import com.rmedia.dashboard.notifications.MessageChannels
import com.rmedia.dashboard.notifications.MessageKind
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.screens.MapDestinations
import com.rmedia.dashboard.ui.theme.RmDimens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * ViewModel ve mesaj deposu iş kurallarının JVM (Robolectric) testleri.
 * Çalıştırma: gradlew.bat testDebugUnitTest
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RMediaLogicTest {

    private lateinit var app: RMediaApp
    private lateinit var vm: RMediaViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.prefs.saveSlots(app.prefs.defaultSlots())
        vm = RMediaViewModel(app)
    }

    // ------------------------------------------------------------ 6'lı kartlar

    @Test
    fun defaultSlots_matchDesignOrder() {
        assertEquals(
            listOf(
                BuiltInApp.MUSIC, BuiltInApp.MAPS, BuiltInApp.PHONE,
                BuiltInApp.MESSAGES, BuiltInApp.RADIO, BuiltInApp.WHATSAPP
            ),
            vm.slots.value.map { it.builtin }
        )
        assertEquals(RightContent.App(BuiltInApp.MAPS), vm.content.value)
        assertEquals("hbf", vm.mapNav.value.destination.key)
        assertEquals("Frankfurt Hbf", vm.mapNav.value.destination.title)
    }

    @Test
    fun assigningWhenSixSlotsFull_replacesLastSlotAndShowsWarning() {
        val before = vm.slots.value
        assertEquals(6, before.size)

        vm.assignInstalledApp(InstalledApp("com.spotify.music", "Spotify"))

        val after = vm.slots.value
        assertEquals(6, after.size)
        assertEquals("com.spotify.music", after[5].packageName)
        assertEquals("Spotify", after[5].title)
        // İlk beş kart korunur, yalnızca index 5 (WhatsApp) değişir.
        assertEquals(before.take(5), after.take(5))
        assertNull(after.firstOrNull { it.builtin == BuiltInApp.WHATSAPP })
        val warning = vm.slotWarning.value
        assertNotNull(warning)
        assertTrue(warning!!.contains("Spotify"))
        assertTrue(warning.contains("WhatsApp"))

        // Kalıcılık: yeni ViewModel aynı sırayı okur.
        val reloaded = app.prefs.loadSlots()
        assertEquals("com.spotify.music", reloaded[5].packageName)

        // Gömülü uygulama tekrar eklenince yine son kart değişir; uyarı kapatılabilir.
        vm.assignBuiltIn(BuiltInApp.WHATSAPP)
        assertEquals(BuiltInApp.WHATSAPP, vm.slots.value[5].builtin)
        assertTrue(vm.slotWarning.value!!.contains("WhatsApp"))
        vm.dismissSlotWarning()
        assertNull(vm.slotWarning.value)
    }

    @Test
    fun assigningSameAppTwice_isRejectedWithoutChangingSlots() {
        val before = vm.slots.value
        vm.assignBuiltIn(BuiltInApp.MUSIC)
        assertEquals(before, vm.slots.value)
        assertEquals(6, vm.slots.value.size)
        assertEquals(1, vm.slots.value.count { it.builtin == BuiltInApp.MUSIC })
        // Zaten var olan uygulama için "dolu kart" uyarısı gösterilmez.
        assertNull(vm.slotWarning.value)
    }

    // --------------------------------------------------------- Sesli hedef arama

    @Test
    fun voiceDestination_matchesAllPresetsAndCustomTarget() {
        val cases = mapOf(
            "Ev" to "home",
            "Eve git" to "home",
            "İş" to "work",
            "İşe git lütfen" to "work",
            "Havalimanı" to "airport",
            "Havalimanına git" to "airport",
            "Messe" to "messe",
            "Römerberg'e git" to "romerberg",
            "Benzin istasyonu" to "fuel",
            "benzin" to "fuel"
        )
        for ((spoken, expectedKey) in cases) {
            vm.handleVoiceResults(listOf(spoken), VoiceMode.DESTINATION)
            assertEquals("'$spoken' → $expectedKey", expectedKey, vm.mapNav.value.destination.key)
            assertEquals(RightContent.App(BuiltInApp.MAPS), vm.content.value)
        }

        vm.openBuiltIn(BuiltInApp.MUSIC)
        vm.handleVoiceResults(listOf("Frankfurt Hayvanat Bahçesi"), VoiceMode.DESTINATION)
        val custom = vm.mapNav.value.destination
        assertEquals("custom", custom.key)
        assertTrue(custom.isCustom)
        assertTrue(custom.title.contains("Frankfurt Hayvanat Bahçesi"))
        assertEquals(RightContent.App(BuiltInApp.MAPS), vm.content.value)
    }

    @Test
    fun manualDestination_matchesPresetOrCreatesCustom() {
        vm.applyManualDestination("Havalimanı")
        assertEquals(MapDestinations.airport, vm.mapNav.value.destination)
        vm.applyManualDestination("  Main Tower  ")
        assertEquals("Main Tower", vm.mapNav.value.destination.title)
        assertTrue(vm.mapNav.value.destination.isCustom)
    }

    // ----------------------------------------------------------- Sesli asistan

    @Test
    fun assistantCommands_openRequestedScreens() {
        vm.handleVoiceResults(listOf("müzik aç"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.MUSIC), vm.content.value)

        vm.handleVoiceResults(listOf("WhatsApp'ı aç"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.WHATSAPP), vm.content.value)

        vm.handleVoiceResults(listOf("ayarları aç"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.Settings, vm.content.value)

        vm.handleVoiceResults(listOf("haritayı aç"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.MAPS), vm.content.value)

        vm.handleVoiceResults(listOf("radyo"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.RADIO), vm.content.value)

        vm.handleVoiceResults(listOf("mesajlar"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.MESSAGES), vm.content.value)

        vm.handleVoiceResults(listOf("Ev"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.App(BuiltInApp.MAPS), vm.content.value)
        assertEquals("home", vm.mapNav.value.destination.key)

        vm.handleVoiceResults(listOf("ana ekran"), VoiceMode.ASSISTANT)
        assertEquals(RightContent.Home, vm.content.value)
    }

    // ------------------------------------------------------------ Navigasyon

    @Test
    fun backAndClose_behaveAsDesigned() {
        vm.openBuiltIn(BuiltInApp.MUSIC)
        assertEquals(RightContent.App(BuiltInApp.MUSIC), vm.content.value)

        vm.onRailSettings()
        assertEquals(RightContent.Settings, vm.content.value)
        vm.navigateBack()
        assertEquals(RightContent.App(BuiltInApp.MUSIC), vm.content.value)

        vm.toggleFullscreen()
        assertTrue(vm.fullscreen.value)
        assertTrue(vm.handleSystemBack())
        assertFalse(vm.fullscreen.value)
        assertTrue(vm.handleSystemBack())
        assertEquals(RightContent.Home, vm.content.value)
        assertFalse(vm.canHandleBack())

        vm.openBuiltIn(BuiltInApp.RADIO)
        vm.closeContent()
        assertEquals(RightContent.Home, vm.content.value)
    }

    // -------------------------------------------------------------- Mesajlar

    @Test
    fun incomingMessage_isStoredOnce_markedRead_andCleared() {
        app.messages.clearAll()
        assertTrue(app.messages.messages.value.isEmpty())

        val now = System.currentTimeMillis()
        assertTrue(
            app.messages.addIncoming(
                packageName = "com.whatsapp",
                appLabel = "WhatsApp",
                sender = "Anne",
                text = "Akşam yemeğe geliyor musun?",
                timestamp = now,
                id = "test-1"
            )
        )
        assertFalse(
            app.messages.addIncoming("com.whatsapp", "WhatsApp", "Anne", "tekrar", now, "test-1")
        )
        val stored = app.messages.messages.value.single()
        assertEquals("Anne", stored.sender)
        assertEquals("test-1", stored.id)
        assertFalse(stored.read)
        assertEquals(1, app.messages.messages.value.count { !it.read })

        vm.markAllMessagesRead()
        assertTrue(app.messages.messages.value.all { it.read })

        vm.clearMessages()
        assertTrue(app.messages.messages.value.isEmpty())
    }

    @Test
    fun messagingChannels_classifyKnownPackages() {
        assertTrue(MessageChannels.isWhatsApp("com.whatsapp"))
        assertTrue(MessageChannels.isWhatsApp("com.whatsapp.w4b"))
        assertTrue(MessageChannels.isTelegram("org.telegram.messenger"))
        assertTrue(MessageChannels.isSms("com.google.android.apps.messaging"))
        assertFalse(MessageChannels.isMessagingPackage("com.android.chrome"))
    }

    @Test
    fun whatsAppOnlyFilter_keepsOnlyWhatsAppMessages() {
        app.messages.clearAll()
        val now = System.currentTimeMillis()
        app.messages.addIncoming("com.whatsapp", "WhatsApp", "Anne", "merhaba", now, "w1")
        app.messages.addIncoming("org.telegram.messenger", "Telegram", "Ali", "selam", now, "t1")
        app.messages.addIncoming("com.google.android.apps.messaging", "Mesajlar", "Kargo", "paket", now, "s1")

        val all = app.messages.messages.value
        assertEquals(3, all.size)
        val whatsApp = all.filter { it.kind == MessageKind.WHATSAPP }
        assertEquals(1, whatsApp.size)
        assertEquals("Anne", whatsApp.single().sender)
    }

    @Test
    fun dimens_switchToCompactOnSmallScreens() {
        assertFalse(RmDimens.forSize(1280.dp, 720.dp).compact)
        assertTrue(RmDimens.forSize(892.dp, 411.dp).compact)
        assertTrue(RmDimens.forSize(700.dp, 800.dp).compact)
    }

    @Test
    fun updateVersionComparison_detectsNewerAndIgnoresSameOrOlder() {
        assertTrue(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("1.0.1", "1.0.0"))
        assertTrue(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("v1.1.0", "1.0.9"))
        assertTrue(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("1.10.0", "1.9.9"))
        assertFalse(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("1.0.1", "1.0.1"))
        assertFalse(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("v1.0.0", "1.0.0"))
        assertFalse(com.rmedia.dashboard.system.UpdateManager.isNewerVersion("1.0.0", "1.0.1"))
        assertEquals(0, com.rmedia.dashboard.system.UpdateManager.compareVersionNames("1.0.1-debug", "v1.0.1"))
    }
}
