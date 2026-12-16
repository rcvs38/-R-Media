package com.rmedia.dashboard.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EditLocation
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalParking
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.R
import com.rmedia.dashboard.data.AppPreferences
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.ui.RMediaViewModel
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Park Yeri Ekranı:
 * - "Şu Anki Konumu Park Yeri Kaydet": GPS konumunu alır ve DataStore'a kaydeder
 * - "Aracıma Yürü (Google Maps)": Kayıtlı park konumuna yürüme rotasıyla Google Maps açar (sağ panelde)
 */
@Composable
fun ParkingScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens,
    onNavigateToParking: () -> Unit,
    modifier: Modifier = Modifier,
    useGlassTheme: Boolean = false
) {
    val context = LocalContext.current
    val compact = dims.compact

    val parkingDestination by viewModel.parkingLocation.collectAsStateWithLifecycle()
    val parkingAddress by viewModel.parkingAddress.collectAsStateWithLifecycle()
    val hasParking = parkingDestination != null

    // Konum izni launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            viewModel.requestAndSaveParkingLocation()
        } else {
            viewModel.postMessage("Konum izni verilmedi. Park yeri kaydedilemedi.")
        }
    }

    // Ekrana girildiğinde konum izni yoksa hemen izin iste (tek sefer)
    LaunchedEffect(Unit) {
        if (!PermissionUtils.hasLocationPermission(context) && !viewModel.parkingPermissionAutoRequested) {
            viewModel.parkingPermissionAutoRequested = true
            locationPermissionLauncher.launch(PermissionUtils.locationPermissions)
        }
    }

    // Konum alma durumu ViewModel'den gelir (başarılı/başarısız her durumda sıfırlanır)
    val gettingLocation by viewModel.locatingLocation.collectAsStateWithLifecycle()
    val locationSaved = hasParking && !gettingLocation

    val panelBg = if (useGlassTheme) RmPanel else RmPanel
    val panelBorder = if (useGlassTheme) RmBorder else RmBorder

    // Park konumunu GERÇEK Google Maps yürüme navigasyonu ile açma (sağ panelde)
    fun openWalkingNavigationToParking() {
        viewModel.launchWalkingNavigationToParking(context)
    }

    // Custom panel background
    val shape = RoundedCornerShape(dims.panelCorner)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(shape)
            .background(panelBg)
            .border(1.dp, panelBorder, shape)
            .padding(dims.contentPadding)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Başlık
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 64.dp else 88.dp)
                        .clip(RoundedCornerShape(if (compact) 16.dp else 22.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E3A2A), Color(0xFF0F2A1A)),
                                start = androidx.compose.ui.geometry.Offset.Zero,
                                end = androidx.compose.ui.geometry.Offset.Infinite
                            )
                        )
                        .border(2.dp, Color(0xFF7FE8D0).copy(alpha = 0.6f), RoundedCornerShape(if (compact) 16.dp else 22.dp))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalParking,
                        contentDescription = null,
                        tint = Color(0xFF7FE8D0),
                        modifier = Modifier.size(if (compact) 32.dp else 44.dp)
                    )
                }
                Spacer(Modifier.height(if (compact) 10.dp else 16.dp))
                Text(
                    text = "Park Yeri Yönetimi",
                    color = Color.White,
                    fontSize = if (compact) 20.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(lineHeight = if (compact) 26.sp else 34.sp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Aracınızı park ettiğiniz konumu kaydedin ve yürüyüş rotasıyla geri dönün",
                    color = RmTextSecondary,
                    fontSize = if (compact) 11.sp else 13.sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp)
                )
            }

            Spacer(Modifier.height(if (compact) 8.dp else 12.dp))

            // Buton 1: Şu Anki Konumu Park Yeri Kaydet
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 56.dp else 72.dp)
                        .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF2E7D32), Color(0xFF1B5E20)),
                                start = androidx.compose.ui.geometry.Offset(0f, 0f),
                                end = androidx.compose.ui.geometry.Offset.Infinite
                            )
                        )
                        .border(1.dp, RmGreen.copy(alpha = 0.5f), RoundedCornerShape(if (compact) 14.dp else 18.dp))
                        .clickable(
                            enabled = !gettingLocation,
                            role = Role.Button,
                            onClick = {
                                if (!gettingLocation) {
                                    if (PermissionUtils.hasLocationPermission(context)) {
                                        viewModel.requestAndSaveParkingLocation()
                                    } else {
                                        locationPermissionLauncher.launch(PermissionUtils.locationPermissions)
                                    }
                                }
                            }
                        )
                        .semantics { contentDescription = "Şu anki konumu park yeri olarak kaydet" }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (compact) 16.dp else 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (compact) 36.dp else 44.dp)
                                    .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                                    .background(Color(0xFF1B5E20))
                            ) {
                                if (gettingLocation) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                                    )
                                } else if (locationSaved) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.MyLocation,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                                    )
                                }
                            }
                            Column(
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = if (gettingLocation) {
                                        "Konum alınıyor…"
                                    } else if (locationSaved) {
                                        "Park yeri kaydedildi!"
                                    } else {
                                        "📍 Şu Anki Konumu Park Yeri Kaydet"
                                    },
                                    color = Color.White,
                                    fontSize = if (compact) 14.sp else 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (gettingLocation) {
                                        "GPS sinyali bekleniyor, lütfen bekleyin…"
                                    } else if (locationSaved) {
                                        "Konum DataStore'a başarıyla yazıldı."
                                    } else {
                                        "Cihazın anlık GPS konumunu alıp DataStore'a kaydeder"
                                    },
                                    color = Color(0xFFB9F5D3),
                                    fontSize = if (compact) 10.sp else 11.5.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        if (!gettingLocation && !locationSaved) {
                            Icon(
                                imageVector = Icons.Rounded.EditLocation,
                                contentDescription = null,
                                tint = Color(0xFFB9F5D3),
                                modifier = Modifier.size(if (compact) 22.dp else 28.dp).padding(end = if (compact) 4.dp else 8.dp)
                            )
                        }
                    }
                }

                // Buton 2: Aracıma Yürü (Google Maps)
                if (hasParking) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 56.dp else 72.dp)
                            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0288D1), Color(0xFF01579B)),
                                    start = androidx.compose.ui.geometry.Offset(0f, 0f),
                                    end = androidx.compose.ui.geometry.Offset.Infinite
                                )
                            )
                            .border(1.dp, RmAccent.copy(alpha = 0.5f), RoundedCornerShape(if (compact) 14.dp else 18.dp))
                            .clickable(role = Role.Button) { openWalkingNavigationToParking() }
                            .semantics { contentDescription = "Kayıtlı park konumuna yürüme rotasıyla Google Maps aç" }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (compact) 16.dp else 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (compact) 36.dp else 44.dp)
                                        .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                                        .background(Color(0xFF01579B))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsWalk,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = "🚶 Aracıma Yürü (Google Maps)",
                                        color = Color.White,
                                        fontSize = if (compact) 14.sp else 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Kayıtlı park konumuna yürüyüş rotasıyla Google Maps'i sağ pencerede aç",
                                        color = Color(0xFFB3E5FC),
                                        fontSize = if (compact) 10.sp else 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.Map,
                                contentDescription = null,
                                tint = Color(0xFFB3E5FC),
                                modifier = Modifier.size(if (compact) 22.dp else 28.dp).padding(end = if (compact) 4.dp else 8.dp)
                            )
                        }
                    }
                } else {
                    // Park konumu yoksa devre dışı buton
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (compact) 56.dp else 72.dp)
                            .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
                            .background(Color(0xFF2A2D45))
                            .border(1.dp, Color(0xFF5C6BC0).copy(alpha = 0.3f), RoundedCornerShape(if (compact) 14.dp else 18.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = if (compact) 16.dp else 24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(if (compact) 36.dp else 44.dp)
                                        .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                                        .background(Color(0xFF1A1D35))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DirectionsWalk,
                                        contentDescription = null,
                                        tint = Color(0xFF8E96B8),
                                        modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                                    )
                                }
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = "🚶 Aracıma Yürü (Google Maps)",
                                        color = RmTextTertiary,
                                        fontSize = if (compact) 14.sp else 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "Önce park konumunu kaydedin",
                                        color = RmTextTertiary.copy(alpha = 0.7f),
                                        fontSize = if (compact) 10.sp else 11.5.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Kayıtlı park konumu bilgisi
                if (hasParking) {
                    val parking = parkingDestination!!
                    // externalQuery format: "lat,lng"
                    val coords = parking.externalQuery.split(",")
                    val latStr = if (coords.size > 0) coords[0] else "0"
                    val lngStr = if (coords.size > 1) coords[1] else "0"
                    val timeStr = parking.traffic.replace("Park edildi: ", "")
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(if (compact) 10.dp else 12.dp))
                            .background(Color(0xFF1E3A2A))
                            .border(1.dp, Color(0xFF7FE8D0).copy(alpha = 0.4f), RoundedCornerShape(if (compact) 10.dp else 12.dp))
                            .padding(if (compact) 12.dp else 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "🅿️ Kayıtlı Park Konumu",
                                    color = Color(0xFF7FE8D0),
                                    fontSize = if (compact) 11.5.sp else 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = timeStr,
                                    color = RmTextSecondary,
                                    fontSize = if (compact) 10.sp else 11.5.sp
                                )
                            }
                            Text(
                                text = "Enlem: $latStr  Boylam: $lngStr",
                                color = RmTextPrimary,
                                fontSize = if (compact) 10.5.sp else 12.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            )
                            val address = parkingAddress
                            if (!address.isNullOrBlank()) {
                                Text(
                                    text = "📍 $address",
                                    color = Color(0xFFB9F5D3),
                                    fontSize = if (compact) 10.sp else 11.5.sp,
                                    style = TextStyle(lineHeight = if (compact) 13.sp else 15.sp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
