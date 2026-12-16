package com.rmedia.dashboard.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.data.AppIconLoader
import com.rmedia.dashboard.data.InstalledApp
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary

/** Navigasyon barındaki dört kare ikonundan açılan "Tüm Uygulamalar" ekranı. */
@Composable
fun AllAppsScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    val context = LocalContext.current
    val installed by viewModel.installedApps.collectAsStateWithLifecycle()
    val loading by viewModel.appsLoading.collectAsStateWithLifecycle()
    AllAppsContent(
        installed = installed,
        loading = loading,
        dims = dims,
        onOpen = { appItem -> viewModel.openExternalApp(appItem.packageName, appItem.label, context) }
    )
}

/** Tüm uygulamalar ekranının ViewModel'siz hali; @Preview ve testlerde kullanılır. */
@Composable
internal fun AllAppsContent(
    installed: List<InstalledApp>,
    loading: Boolean,
    dims: RmDimens,
    onOpen: (InstalledApp) -> Unit
) {
    val compact = dims.compact

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        Text(
            text = "Cihazdaki kurulu uygulamalar. Dokunduğun uygulama R-Media'nın sağ panelinde açılır.",
            color = RmTextSecondary,
            fontSize = if (compact) 9.5.sp else 11.5.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )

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
                        text = "Uygulamalar yükleniyor…",
                        color = RmTextSecondary,
                        fontSize = if (compact) 10.sp else 12.sp
                    )
                }

                installed.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Açılabilir uygulama bulunamadı.",
                        color = RmTextSecondary,
                        fontSize = if (compact) 10.sp else 12.sp
                    )
                }

                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = if (compact) 82.dp else 104.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(if (compact) 7.dp else 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
                ) {
                    items(installed, key = { it.packageName }) { appItem ->
                        AllAppTile(
                            appItem = appItem,
                            compact = compact,
                            onClick = { onOpen(appItem) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AllAppTile(
    appItem: InstalledApp,
    compact: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val icon = remember(appItem.packageName) { AppIconLoader.load(context, appItem.packageName) }
    val shape = RoundedCornerShape(if (compact) 11.dp else 14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(RmPanelRaised)
            .border(1.dp, RmBorderSoft, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${appItem.label} uygulamasını aç" }
            .padding(horizontal = if (compact) 5.dp else 7.dp, vertical = if (compact) 6.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(if (compact) 31.dp else 40.dp)
                    .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(if (compact) 31.dp else 40.dp)
                    .clip(RoundedCornerShape(if (compact) 9.dp else 11.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3949AB), Color(0xFF1A237E)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                )
            }
        }
        Spacer(Modifier.height(if (compact) 4.dp else 6.dp))
        Text(
            text = appItem.label,
            color = RmTextPrimary,
            fontSize = if (compact) 8.5.sp else 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(lineHeight = if (compact) 10.sp else 13.sp)
        )
    }
}

@Suppress("unused")
private val unusedTileHint = RmTextTertiary
