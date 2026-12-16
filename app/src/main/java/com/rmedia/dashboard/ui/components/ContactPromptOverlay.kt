package com.rmedia.dashboard.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rmedia.dashboard.data.ContactAction
import com.rmedia.dashboard.data.ContactChoice
import com.rmedia.dashboard.data.ContactPrompt
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import java.util.Locale

/**
 * Rehberde birden fazla eşleşme bulunduğunda ("Birden fazla Ahmet buldum, hangisini arayayım?")
 * ekranın tamamını kaplayan büyük seçim kartları. Kart seçilince arama / mesaj eylemi başlatılır.
 */
@Composable
fun ContactPromptOverlay(
    prompt: ContactPrompt,
    onChoose: (ContactChoice) -> Unit,
    onDismiss: () -> Unit
) {
    val question = if (prompt.action == ContactAction.CALL) "Kimi arayayım?" else "Kime yazayım?"
    val actionLabel = if (prompt.action == ContactAction.CALL) "Ara" else "Yaz"
    val actionEmoji = if (prompt.action == ContactAction.CALL) "📞" else "✉️"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9070914))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .widthIn(max = 620.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(RmPanelRaised)
                .border(1.dp, RmAccent.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "\"${prompt.query}\" için ${prompt.choices.size} kişi bulundu",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(lineHeight = 24.sp)
                    )
                    Text(
                        text = question,
                        color = RmTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0F1225))
                        .border(1.dp, RmBorder, RoundedCornerShape(50))
                        .clickable(role = Role.Button, onClick = onDismiss)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Vazgeç",
                        color = RmTextPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                prompt.choices.forEach { choice ->
                    ContactChoiceCard(
                        choice = choice,
                        actionLabel = "$actionEmoji $actionLabel",
                        onClick = { onChoose(choice) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactChoiceCard(
    choice: ContactChoice,
    actionLabel: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val initial = choice.name.trim().take(1).uppercase(Locale("tr", "TR")).ifBlank { "?" }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF1B2144))
            .border(1.dp, RmBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "${choice.name} kişisini seç" }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFFE91E63), Color(0xFF7B1FA2)))),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = choice.name,
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = 21.sp)
            )
            Text(
                text = choice.number,
                color = RmTextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = 17.sp)
            )
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xFFE91E63), Color(0xFFB0186B))))
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = actionLabel,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Suppress("unused")
private val unusedTertiary = RmTextTertiary
