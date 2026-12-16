package com.rmedia.dashboard.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.rmedia.dashboard.data.AppSlot
import com.rmedia.dashboard.data.BuiltInApp
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.data.RightContent
import com.rmedia.dashboard.data.toSlot
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.components.SlotIcon
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import java.util.Locale

/**
 * Sol 2x3 kartlardan birine uzun basınca açılan "Uygulama Seç / Değiştir" ekranı.
 * Cihazdaki tüm başlatılabilir uygulamalar gerçek ikon ve adlarıyla listelenir;
 * dokunulan uygulama basılan kart yuvasına atanır ve DataStore'a kalıcı yazılır.
 */
@Composable
fun AppPickerScreen(
    viewModel: RMediaViewModel,
    picker: RightContent.AppPicker,
    dims: RmDimens
) {
    val installed by viewModel.installedApps.collectAsStateWithLifecycle()
    val loading by viewModel.appsLoading.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    AppPickerContent(
        slotIndex = picker.slotIndex,
        currentSlot = slots.getOrNull(picker.slotIndex),
        installed = installed,
        loading = loading,
        dims = dims,
        onPickBuiltIn = viewModel::chooseBuiltInForPicker,
        onPickInstalled = viewModel::chooseAppForPicker,
        onCancel = viewModel::closeAppPicker
    )
}

@Composable
internal fun AppPickerContent(
    slotIndex: Int,
    currentSlot: AppSlot?,
    installed: List<InstalledApp>,
    loading: Boolean,
    dims: RmDimens,
    onPickBuiltIn: (BuiltInApp) -> Unit,
    onPickInstalled: (InstalledApp) -> Unit,
    onCancel: () -> Unit
) {
    val compact = dims.compact
    var query by rememberSaveable { mutableStateOf("") }

    val filtered = remember(installed, query) {
        val q = query.trim().lowercase(Locale("tr", "TR"))
        if (q.isEmpty()) installed else installed.filter {
            it.label.lowercase(Locale("tr", "TR")).contains(q) ||
                it.packageName.lowercase(Locale.US).contains(q)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${slotIndex + 1}. karta uygulama seç",
                    color = Color.White,
                    fontSize = if (compact) 12.sp else 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(lineHeight = if (compact) 15.sp else 18.sp)
                )
                Text(
                    text = if (currentSlot != null) {
                        "Şu an: ${currentSlot.title} · Bir uygulamaya dokun, bu kart hemen değişsin."
                    } else {
                        "Boş kart · Bir uygulamaya dokun, bu karta atansın."
                    },
                    color = RmTextSecondary,
                    fontSize = if (compact) 9.sp else 11.sp,
                    style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(RmPanelRaised)
                    .border(1.dp, RmBorder, RoundedCornerShape(50))
                    .clickable(role = Role.Button, onClick = onCancel)
                    .padding(horizontal = if (compact) 11.dp else 15.dp, vertical = if (compact) 5.dp else 7.dp)
            ) {
                Text(
                    text = "Vazgeç",
                    color = RmTextPrimary,
                    fontSize = if (compact) 10.sp else 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Arama kutusu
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
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compact) 28.dp else 34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(RmPanelSoft)
                        .border(1.dp, RmBorder, RoundedCornerShape(50))
                        .padding(horizontal = if (compact) 9.dp else 12.dp),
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
                }
            }
        )

        // Gömülü uygulamalar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "R-Media:",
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
                        .clickable(role = Role.Button) { onPickBuiltIn(builtIn) }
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

        // Kurulu uygulamalar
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
                        PickerAppRow(appItem = appItem, compact = compact) { onPickInstalled(appItem) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerAppRow(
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
            .semantics { contentDescription = "${appItem.label} uygulamasını bu karta ata" }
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
                    .background(Brush.linearGradient(listOf(Color(0xFF3949AB), Color(0xFF1A237E)))),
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
