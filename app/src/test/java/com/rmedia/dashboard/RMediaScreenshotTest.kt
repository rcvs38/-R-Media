package com.rmedia.dashboard

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.ui.RMediaScreen
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.screens.MapDestinations
import com.rmedia.dashboard.ui.theme.RMediaTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Robolectric (JVM) üzerinde tüm ekranları gerçek Compose render'ı ile açar,
 * çökme olmadığını doğrular ve ekran görüntülerini app/build/screenshots altına kaydeder.
 * Çalıştırma: gradlew.bat testDebugUnitTest --tests "com.rmedia.dashboard.RMediaScreenshotTest"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class RMediaScreenshotTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String) {
        composeRule.waitForIdle()
        var bitmap: Bitmap? = null
        composeRule.runOnUiThread {
            val view = composeRule.activity.window.decorView
            val width = view.width.takeIf { it > 0 } ?: return@runOnUiThread
            val height = view.height.takeIf { it > 0 } ?: return@runOnUiThread
            val shot = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(shot)
            view.draw(canvas)
            bitmap = shot
        }
        val shot = bitmap ?: error("Ekran görüntüsü alınamadı: $name")
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { out ->
            shot.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h720dp-land-mdpi")
    fun captureTabletScreens() {
        val vm = RMediaViewModel(ApplicationProvider.getApplicationContext())
        composeRule.setContent {
            RMediaTheme { RMediaScreen(viewModel = vm) }
        }
        composeRule.waitForIdle()
        capture("01_maps_default")

        vm.selectMapDestination(MapDestinations.airport)
        capture("01b_maps_airport")
        vm.selectMapDestination(MapDestinations.defaultDestination)

        vm.openBuiltIn(BuiltInApp.MUSIC)
        capture("02_music")

        vm.openBuiltIn(BuiltInApp.MESSAGES)
        capture("03_messages")

        vm.openBuiltIn(BuiltInApp.WHATSAPP)
        capture("04_whatsapp")

        vm.openBuiltIn(BuiltInApp.RADIO)
        capture("05_radio")

        vm.openBuiltIn(BuiltInApp.PHONE)
        capture("06_phone")

        vm.onRailNotifications()
        capture("07_notifications")

        vm.onRailAllApps()
        capture("08_allapps")

        vm.onRailSettings()
        capture("09_settings_apps")

        composeRule.onNodeWithText("Sesli Okuma").performClick()
        capture("10_settings_speech")

        composeRule.onNodeWithText("İzinler").performClick()
        capture("11_settings_permissions")

        vm.goHome()
        capture("12_home_empty")
    }

    @Test
    @Config(qualifiers = "w892dp-h411dp-land-mdpi")
    fun captureCompactScreens() {
        val vm = RMediaViewModel(ApplicationProvider.getApplicationContext())
        composeRule.setContent {
            RMediaTheme { RMediaScreen(viewModel = vm) }
        }
        composeRule.waitForIdle()
        capture("c01_maps_default_compact")

        vm.openBuiltIn(BuiltInApp.MUSIC)
        capture("c02_music_compact")

        vm.openBuiltIn(BuiltInApp.MESSAGES)
        capture("c03_messages_compact")

        vm.onRailSettings()
        capture("c04_settings_compact")
    }
}
