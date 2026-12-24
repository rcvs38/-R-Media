package com.rmedia.dashboard.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rmedia.dashboard.data.WizardState
import com.rmedia.dashboard.system.PermissionUtils

/**
 * Akıllı Kurulum Sihirbazı (yalnızca ilk açılışta görünür).
 *
 * INIT -> karşılama ve izin listesi
 * PERMISSIONS -> eksik izinler tek tek istenir (bildirim erişimi, mikrofon, medya, konum, rehber, telefon)
 * COMPLETE -> bitti; kullanıcı ana ekrana geçer.
 *
 * "Atla" düğmesi akışı her an terk edebilir; mevcut arayüz %100 korunur.
 */
@Composable
fun WizardScreen(
    onFinished: () -> Unit,
    onRequestPermissions: (() -> Unit),
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(WizardState.INIT) }
    var refresh by remember { mutableStateOf(0) }

    // Geri tuşu ile adım ilerleme: INIT -> PERMISSIONS -> COMPLETE, geri ise geri.
    BackHandler(enabled = true) {
        step = when (step) {
            WizardState.PERMISSIONS -> WizardState.INIT
            WizardState.COMPLETE -> WizardState.PERMISSIONS
            WizardState.INIT -> WizardState.INIT
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> refresh++ }

    fun requestMissing() {
        val wanted = buildList {
            PermissionUtils.mediaPermissions.forEach { add(it) }
            add(PermissionUtils.microphonePermission)
            add(PermissionUtils.contactsPermission)
            add(PermissionUtils.phonePermission)
            PermissionUtils.locationPermissions.forEach { add(it) }
        }.filter { !PermissionUtils.hasPermission(context, it) }.toTypedArray()

        if (wanted.isNotEmpty()) permissionLauncher.launch(wanted)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1B1035))
            .padding(40.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (step) {
                WizardState.INIT -> {
                    Text(
                        "R-Media'ya Hoş Geldiniz",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        "Kurulumu tamamlamak için aşağıdaki izinlerin verilmesi önerilir. " +
                            "Tüm izinleri tek seferde isteyebilir veya atlayabilirsiniz.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFD8C7FF),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    PermissionRow("🎵", "Müzik / Video (READ_MEDIA_AUDIO, READ_MEDIA_VIDEO)")
                    PermissionRow("🎤", "Mikrofon (sesli komutlar)")
                    PermissionRow("📖", "Rehber (kişi arama)")
                    PermissionRow("📞", "Telefon (arama)")
                    PermissionRow("📍", "Konum (harita, GPS hız, park yeri)")
                    PermissionRow("🔔", "Bildirim Erişimi (mesaj okuma / hızlı yanıt)")
                    Spacer(Modifier.height(36.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Button(
                            onClick = {
                                step = WizardState.PERMISSIONS
                                requestMissing()
                                onRequestPermissions()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(180.dp).height(52.dp)
                        ) {
                            Text("İzinleri Ver", color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { step = WizardState.COMPLETE; onFinished() },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.width(140.dp).height(52.dp)
                        ) {
                            Text("Atla", color = Color(0xFFD8C7FF))
                        }
                    }
                }

                WizardState.PERMISSIONS -> {
                    Text(
                        "İzin Verme Aşaması",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(20.dp))
                    val mediaOk = PermissionUtils.hasMediaPermission(context)
                    val micOk = PermissionUtils.hasMicrophonePermission(context)
                    val contactsOk = PermissionUtils.hasContactsPermission(context)
                    val phoneOk = PermissionUtils.hasPhonePermission(context)
                    val locationOk = PermissionUtils.hasLocationPermission(context)
                    val notifOk = PermissionUtils.hasNotificationAccess(context)
                    StatusRow("Müzik / Video", mediaOk)
                    StatusRow("Mikrofon", micOk)
                    StatusRow("Rehber", contactsOk)
                    StatusRow("Telefon", phoneOk)
                    StatusRow("Konum", locationOk)
                    StatusRow("Bildirim Erişimi", notifOk)

                    Spacer(Modifier.height(24.dp))
                    if (!notifOk) {
                        Button(
                            onClick = { PermissionUtils.openNotificationAccess(context); refresh++ },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(0.6f).height(52.dp)
                        ) {
                            Text("Bildirim Erişimini Aç", color = Color.White)
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                    Button(
                        onClick = { requestMissing(); refresh++ },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(0.6f).height(52.dp)
                    ) {
                        Text("Eksik İzinleri Tekrar İste")
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { step = WizardState.COMPLETE; onFinished() },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.width(180.dp).height(52.dp)
                    ) {
                        Text("Kurulumu Bitir", color = Color(0xFFD8C7FF))
                    }
                }

                WizardState.COMPLETE -> {
                    Text(
                        "Hazır!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "R-Media kullanıma hazır. İyi sürüşler!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color(0xFFD8C7FF),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    Button(
                        onClick = onFinished,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.width(200.dp).height(52.dp)
                    ) {
                        Text("Ana Ekrana Geç", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(icon: String, label: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color(0xFFD8C7FF), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun StatusRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        Text(
            if (granted) "✓ Verildi" else "• Bekliyor",
            color = if (granted) Color(0xFF6CFFB0) else Color(0xFFFFC46B),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}
