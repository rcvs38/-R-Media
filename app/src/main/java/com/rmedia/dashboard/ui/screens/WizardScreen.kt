package com.rmedia.dashboard.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rmedia.dashboard.data.WizardState
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmDimens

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
    viewModel: RMediaViewModel,
    onFinished: () -> Unit,
    onRequestPermissions: (() -> Unit),
) {
    val context = LocalContext.current
    var step by remember { mutableStateOf(WizardState.INIT) }
    var refresh by remember { mutableStateOf(0) }
    var permissionDetailKey by remember { mutableStateOf<String?>(null) }

    // Geri tuşu ile adım ilerleme: INIT -> PERMISSIONS -> COMPLETE, geri ise geri.
    // Detay sayfası açıksa önce onu kapat.
    BackHandler(enabled = true) {
        if (permissionDetailKey != null) {
            permissionDetailKey = null
        } else {
            step = when (step) {
                WizardState.PERMISSIONS -> WizardState.INIT
                WizardState.COMPLETE -> WizardState.PERMISSIONS
                WizardState.INIT -> WizardState.INIT
            }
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

    fun goBackOneStep() {
        if (permissionDetailKey != null) {
            permissionDetailKey = null
        } else {
            step = when (step) {
                WizardState.PERMISSIONS -> WizardState.INIT
                WizardState.COMPLETE -> WizardState.PERMISSIONS
                WizardState.INIT -> WizardState.INIT
            }
        }
    }

    // ------------------------------------------------------------------
    // EĞER DETAY SAYFASI AÇIKSA: sihirbaz yerine PermissionDetailPage göster.
    // ------------------------------------------------------------------
    if (permissionDetailKey != null) {
        val detail = permissionDetailKey?.let { PermissionDetail.fromKey(it) } ?: PermissionDetail.MEDIA
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF1B1035))
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            PermissionDetailPage(
                detail = detail,
                onBack = { permissionDetailKey = null },
                viewModel = viewModel,
                dims = RmDimens.Normal,
                context = context
            )
        }
        return
    }

    // ------------------------------------------------------------------
    // NORMAL SİHİRBAZ ADIMLARI
    // ------------------------------------------------------------------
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
                    // INTERAKTİF İZİN SATIRLARI (tıklanabilir kart + Switch + >)
                    WizardPermissionRow(
                        icon = "🎵",
                        label = "Müzik / Video",
                        detailKey = "MEDIA",
                        granted = PermissionUtils.hasMediaPermission(context),
                        onOpenDetail = { permissionDetailKey = "MEDIA" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasMediaPermission(context)) {
                                permissionLauncher.launch(PermissionUtils.mediaPermissions)
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "🎤",
                        label = "Mikrofon",
                        detailKey = "MICROPHONE",
                        granted = PermissionUtils.hasMicrophonePermission(context),
                        onOpenDetail = { permissionDetailKey = "MICROPHONE" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasMicrophonePermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.microphonePermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📖",
                        label = "Rehber",
                        detailKey = "CONTACTS",
                        granted = PermissionUtils.hasContactsPermission(context),
                        onOpenDetail = { permissionDetailKey = "CONTACTS" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasContactsPermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.contactsPermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📞",
                        label = "Telefon",
                        detailKey = "PHONE",
                        granted = PermissionUtils.hasPhonePermission(context),
                        onOpenDetail = { permissionDetailKey = "PHONE" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasPhonePermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.phonePermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📍",
                        label = "Konum",
                        detailKey = "LOCATION",
                        granted = PermissionUtils.hasLocationPermission(context),
                        onOpenDetail = { permissionDetailKey = "LOCATION" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasLocationPermission(context)) {
                                permissionLauncher.launch(PermissionUtils.locationPermissions)
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "🔔",
                        label = "Bildirim Erişimi",
                        detailKey = "NOTIFICATIONS",
                        granted = PermissionUtils.hasNotificationAccess(context),
                        onOpenDetail = { permissionDetailKey = "NOTIFICATIONS" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasNotificationAccess(context)) {
                                PermissionUtils.openNotificationAccess(context)
                                refresh++
                            } else if (!want) {
                                PermissionUtils.openNotificationAccess(context)
                                refresh++
                            }
                        }
                    )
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
                            onClick = { step = WizardState.COMPLETE },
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
                    // INTERAKTİF İZİN SATIRLARI (tıklanabilir kart + Switch + >)
                    WizardPermissionRow(
                        icon = "🎵",
                        label = "Müzik / Video",
                        detailKey = "MEDIA",
                        granted = PermissionUtils.hasMediaPermission(context),
                        onOpenDetail = { permissionDetailKey = "MEDIA" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasMediaPermission(context)) {
                                permissionLauncher.launch(PermissionUtils.mediaPermissions)
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "🎤",
                        label = "Mikrofon",
                        detailKey = "MICROPHONE",
                        granted = PermissionUtils.hasMicrophonePermission(context),
                        onOpenDetail = { permissionDetailKey = "MICROPHONE" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasMicrophonePermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.microphonePermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📖",
                        label = "Rehber",
                        detailKey = "CONTACTS",
                        granted = PermissionUtils.hasContactsPermission(context),
                        onOpenDetail = { permissionDetailKey = "CONTACTS" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasContactsPermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.contactsPermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📞",
                        label = "Telefon",
                        detailKey = "PHONE",
                        granted = PermissionUtils.hasPhonePermission(context),
                        onOpenDetail = { permissionDetailKey = "PHONE" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasPhonePermission(context)) {
                                permissionLauncher.launch(arrayOf(PermissionUtils.phonePermission))
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "📍",
                        label = "Konum",
                        detailKey = "LOCATION",
                        granted = PermissionUtils.hasLocationPermission(context),
                        onOpenDetail = { permissionDetailKey = "LOCATION" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasLocationPermission(context)) {
                                permissionLauncher.launch(PermissionUtils.locationPermissions)
                            } else if (!want) {
                                PermissionUtils.openAppDetailsSettings(context)
                            }
                        }
                    )
                    WizardPermissionRow(
                        icon = "🔔",
                        label = "Bildirim Erişimi",
                        detailKey = "NOTIFICATIONS",
                        granted = PermissionUtils.hasNotificationAccess(context),
                        onOpenDetail = { permissionDetailKey = "NOTIFICATIONS" },
                        onToggle = { want ->
                            if (want && !PermissionUtils.hasNotificationAccess(context)) {
                                PermissionUtils.openNotificationAccess(context)
                                refresh++
                            } else if (!want) {
                                PermissionUtils.openNotificationAccess(context)
                                refresh++
                            }
                        }
                    )

                    Spacer(Modifier.height(24.dp))
                    if (!PermissionUtils.hasNotificationAccess(context)) {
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
                        onClick = { step = WizardState.COMPLETE },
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
                        onClick = {
                            // Hiçbir koşula takılmadan wizard'ı bitir ve ana ekrana geç
                            // onFinished() -> MainActivity'de showWizard = false (anında) + completeWizard()
                            onFinished()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C4DFF)),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                    ) {
                        Text("Ana Ekrana Geç", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // ------------------------------------------------------------------
        // SOL ÜST KÖŞEDE "← Geri" BUTONU (her adımda görünür)
        // ------------------------------------------------------------------
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .clip(RoundedCornerShape(50))
                .background(Color(0xFF2A1E4E))
                .border(1.dp, Color(0xFF5C3D8F), RoundedCornerShape(50))
                .clickable(role = Role.Button) { goBackOneStep() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "← Geri",
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Sihirbazdaki interaktif izin satırı: tıklanınca detay sayfası açılır,
 * sağda Aç/Kapa Switch'i ve > oku bulunur.
 */
@Composable
private fun WizardPermissionRow(
    icon: String,
    label: String,
    detailKey: String,
    granted: Boolean,
    onOpenDetail: () -> Unit,
    onToggle: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (granted) Color(0xFF23184A) else Color(0xFF251840))
            .border(1.dp, if (granted) Color(0xFF5C3D8F) else Color(0xFF3A2A5C), shape)
            .clickable(role = Role.Button) { onOpenDetail() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, color = Color.White, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (granted) "✓ Verildi" else "• Bekliyor",
                color = if (granted) Color(0xFF6CFFB0) else Color(0xFFFFC46B),
                style = MaterialTheme.typography.bodySmall
            )
        }
        // Ana Aç/Kapa Switch'i
        Switch(
            checked = granted,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = Color(0xFF7C4DFF),
                uncheckedThumbColor = Color(0xFFB9C0DD),
                uncheckedTrackColor = Color(0xFF3A1057),
                uncheckedBorderColor = Color(0xFF5C3D8F)
            )
        )
        Spacer(Modifier.width(6.dp))
        // > ok işareti
        Text(
            text = ">",
            color = Color(0xFFB9A8E0),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}
