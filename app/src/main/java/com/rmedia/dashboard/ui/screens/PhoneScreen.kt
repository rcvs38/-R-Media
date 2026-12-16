package com.rmedia.dashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.system.ExternalAppLauncher
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary

private data class DialKey(val digit: String, val letters: String = "")

private val dialKeys = listOf(
    DialKey("1"), DialKey("2", "ABC"), DialKey("3", "DEF"),
    DialKey("4", "GHI"), DialKey("5", "JKL"), DialKey("6", "MNO"),
    DialKey("7", "PQRS"), DialKey("8", "TUV"), DialKey("9", "WXYZ"),
    DialKey("*"), DialKey("0", "+"), DialKey("#")
)

private const val MAX_DIAL_LENGTH = 20

@Composable
fun PhoneScreen(dims: RmDimens) {
    val compact = dims.compact
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf("") }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 14.dp)
    ) {
        // ---------------------------------------------- Sol: ekran + arama
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(if (compact) 14.dp else 18.dp))
                .background(RmPanelSoft)
                .border(1.dp, RmBorderSoft, RoundedCornerShape(if (compact) 14.dp else 18.dp))
                .padding(if (compact) 10.dp else 15.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "NUMARA",
                    color = RmTextTertiary,
                    fontSize = if (compact) 8.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.height(if (compact) 4.dp else 7.dp))
                Text(
                    text = number.ifEmpty { "Numara tuşla" },
                    color = if (number.isEmpty()) RmTextTertiary else Color.White,
                    fontSize = if (compact) 20.sp else 27.sp,
                    fontWeight = if (number.isEmpty()) FontWeight.Medium else FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    letterSpacing = if (number.isEmpty()) 0.sp else 1.sp,
                    style = TextStyle(lineHeight = if (compact) 25.sp else 34.sp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 7.dp else 10.dp)
            ) {
                if (number.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(if (compact) 38.dp else 46.dp)
                            .clip(CircleShape)
                            .background(RmPanelRaised)
                            .border(1.dp, RmBorder, CircleShape)
                            .clickable(role = Role.Button) {
                                number = number.dropLast(1)
                            }
                            .semantics { contentDescription = "Son rakamı sil" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backspace,
                            contentDescription = null,
                            tint = RmTextSecondary,
                            modifier = Modifier.size(if (compact) 18.dp else 22.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 38.dp else 46.dp)
                        .then(
                            if (number.isNotEmpty()) {
                                Modifier.shadow(
                                    elevation = if (compact) 6.dp else 9.dp,
                                    shape = RoundedCornerShape(50),
                                    ambientColor = Color(0xFF2E7D32).copy(alpha = 0.6f),
                                    spotColor = Color(0xFF43A047).copy(alpha = 0.5f)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (number.isNotEmpty()) {
                                Brush.verticalGradient(listOf(Color(0xFF43A047), Color(0xFF2E7D32)))
                            } else {
                                Brush.verticalGradient(listOf(RmPanelRaised, RmPanelRaised))
                            }
                        )
                        .border(
                            1.dp,
                            if (number.isNotEmpty()) Color.White.copy(alpha = 0.35f) else RmBorder,
                            RoundedCornerShape(50)
                        )
                        .clickable(role = Role.Button) {
                            if (number.isNotEmpty()) {
                                if (!ExternalAppLauncher.openDialer(context, number)) {
                                    // Sistem tuş takımı yoksa numara panoya kopyalanır.
                                    val clipboard = context.getSystemService(android.content.ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Telefon", number))
                                }
                            }
                        }
                        .semantics { contentDescription = "Numarayı ara" },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = null,
                            tint = if (number.isNotEmpty()) Color.White else RmTextTertiary,
                            modifier = Modifier.size(if (compact) 17.dp else 20.dp)
                        )
                        Spacer(Modifier.width(if (compact) 5.dp else 7.dp))
                        Text(
                            text = "Ara",
                            color = if (number.isNotEmpty()) Color.White else RmTextTertiary,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // ------------------------------------------------- Sağ: tuş takımı
        Column(
            modifier = Modifier
                .weight(1.05f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
        ) {
            for (row in 0 until 4) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 7.dp)
                ) {
                    for (col in 0 until 3) {
                        val key = dialKeys[row * 3 + col]
                        DialKeyButton(
                            key = key,
                            compact = compact,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onClick = {
                                if (number.length < MAX_DIAL_LENGTH) {
                                    number += key.digit
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DialKeyButton(
    key: DialKey,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF222848), RmPanelRaised)
                )
            )
            .border(1.dp, RmBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = key.digit },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = key.digit,
            color = Color.White,
            fontSize = if (compact) 17.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(lineHeight = if (compact) 19.sp else 25.sp)
        )
        if (key.letters.isNotEmpty()) {
            Text(
                text = key.letters,
                color = RmTextTertiary,
                fontSize = if (compact) 6.5.sp else 8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = if (compact) 0.8.sp else 1.2.sp,
                maxLines = 1,
                style = TextStyle(lineHeight = if (compact) 8.sp else 10.sp)
            )
        }
    }
}
