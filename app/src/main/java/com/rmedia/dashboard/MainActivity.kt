package com.rmedia.dashboard

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rmedia.dashboard.data.WizardState
import com.rmedia.dashboard.ui.RMediaScreen
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.screens.WizardScreen
import com.rmedia.dashboard.ui.theme.RMediaTheme
import com.rmedia.dashboard.system.PermissionUtils

class MainActivity : ComponentActivity() {

    private val viewModel: RMediaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Otomatik yatay (landscape) yönlendirme.
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        // Ekranı her zaman açık tut (araç içi kullanım).
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Kesme (punch-hole) alanına da arka plan çizilsin; içerik RMediaScreen'de
            // displayCutout dolgusuyla güvenli alanda tutulur.
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        applyImmersiveFullscreen()

        // İlk başlangıçta multi-window durumunu bildir
        viewModel.setMultiWindowMode(isInMultiWindowMode)

        setContent {
            RMediaTheme {
                val context = LocalContext.current
                val wizardState = viewModel.prefs.wizardState
                val restartWizard by viewModel.wizardRestart.collectAsStateWithLifecycle()

                // Ekran geçişi için doğrudan MainActivity seviyesinde state.
                // İlk değer; "Ana Ekrana Geç" gibi butonlarda hemen false yapılır.
                var showWizard by remember { mutableStateOf(wizardState != WizardState.COMPLETE) }

                // Sihirbaz yeniden başlatıldığında (restartWizard true olunca) anında geri sihirbaza dön.
                LaunchedEffect(restartWizard) {
                    if (restartWizard) {
                        showWizard = true
                    }
                }

                if (showWizard) {
                    WizardScreen(
                        viewModel = viewModel,
                        onFinished = {
                            // İlk satırda: ekranda anında R-Media Ana Dashboard açılsın
                            showWizard = false
                            // Arka planda DataStore'a kalıcı COMPLETE yaz
                            viewModel.completeWizard()
                        },
                        onRequestPermissions = {
                            showWizard = false
                            viewModel.completeWizard()
                        }
                    )
                } else {
                    RMediaScreen(viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Uygulamaya geri dönüldüğünde de (örn. uzun süre sonra) sessiz kontrol yap.
        viewModel.checkForUpdatesOnLaunch()
    }

    // Uygulamaya geri dönüldüğünde de (örn. uzun süre sonra) sessiz kontrol yap.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }

    /** Split-screen / çoklu pencere modu değişikliğinde ViewModel'i güncelle. */
    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean) {
        super.onMultiWindowModeChanged(isInMultiWindowMode)
        viewModel.setMultiWindowMode(isInMultiWindowMode)
    }

    /** Edge-to-edge tam ekran: sistem çubuklarını gizler, kenardan kaydırmayla geçici gösterir. */
    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}