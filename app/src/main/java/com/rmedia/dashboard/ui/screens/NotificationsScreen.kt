package com.rmedia.dashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.notifications.MessageItem
import com.rmedia.dashboard.notifications.MessageKind
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary

/**
 * Bildirimler ekranı: NotificationListenerService'in yakaladığı tüm mesajlar,
 * okunma durumları ve tek dokunuşla Türkçe sesli okuma.
 */
@Composable
fun NotificationsScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens
) {
    val messages by viewModel.messages.messages.collectAsStateWithLifecycle()
    val hasAccess = rememberNotificationAccess()
    NotificationsContent(
        messages = messages,
        hasAccess = hasAccess,
        dims = dims,
        onMarkAllRead = viewModel::markAllMessagesRead,
        onClear = viewModel::clearMessages,
        onMarkRead = { id -> viewModel.messages.markRead(id) },
        onSpeak = { item -> viewModel.speakMessage(item) },
        onReply = { item -> viewModel.requestVoiceReply(item) }
    )
}

/** Bildirimler ekranının ViewModel'siz hali; @Preview ve testlerde kullanılır. */
@Composable
internal fun NotificationsContent(
    messages: List<MessageItem>,
    hasAccess: Boolean,
    dims: RmDimens,
    onMarkAllRead: () -> Unit,
    onClear: () -> Unit,
    onMarkRead: (String) -> Unit,
    onSpeak: (MessageItem) -> Unit,
    onReply: (MessageItem) -> Unit = {}
) {
    val compact = dims.compact
    val unread = messages.count { !it.read }

    val whatsAppCount = messages.count { it.kind == MessageKind.WHATSAPP }
    val telegramCount = messages.count { it.kind == MessageKind.TELEGRAM }
    val smsCount = messages.count { it.kind == MessageKind.SMS }
    val otherCount = messages.count { it.kind == MessageKind.OTHER }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        if (!hasAccess) {
            NotificationAccessBanner(compact = compact)
        }

        // Kanal özetleri
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            ChannelSummary("WhatsApp", whatsAppCount, Color(0xFF25D366), compact, Modifier.weight(1f))
            ChannelSummary("Telegram", telegramCount, Color(0xFF2AABEE), compact, Modifier.weight(1f))
            ChannelSummary("SMS", smsCount, Color(0xFF7C8CFF), compact, Modifier.weight(1f))
            if (!compact) {
                ChannelSummary("Diğer", otherCount, Color(0xFF9AA3C7), compact, Modifier.weight(1f))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (unread > 0) "$unread okunmamış bildirim" else "Tüm bildirimler okundu",
                color = RmTextSecondary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp),
                modifier = Modifier.weight(1f)
            )
            if (unread > 0) {
                SmallTextAction(
                    text = "Tümünü Okundu Say",
                    compact = compact,
                    onClick = onMarkAllRead
                )
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            }
            if (messages.isNotEmpty()) {
                SmallTextAction(
                    text = "Temizle",
                    compact = compact,
                    danger = true,
                    onClick = onClear
                )
            }
        }

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (compact) 12.dp else 15.dp))
                    .background(RmPanelSoft)
                    .border(1.dp, RmBorderSoft, RoundedCornerShape(if (compact) 12.dp else 15.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(18.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = RmTextTertiary,
                        modifier = Modifier.size(if (compact) 28.dp else 36.dp)
                    )
                    Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
                    Text(
                        text = "Bildirim yok",
                        color = RmTextPrimary,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "WhatsApp, Telegram ve SMS bildirimleri geldiğinde burada birikir.",
                        color = RmTextTertiary,
                        fontSize = if (compact) 9.5.sp else 11.sp
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                contentPadding = PaddingValues(bottom = 2.dp)
            ) {
                items(messages, key = { it.id }) { item ->
                    MessageRow(
                        item = item,
                        compact = compact,
                        onMarkRead = { onMarkRead(item.id) },
                        onSpeak = { onSpeak(item) },
                        onReply = { onReply(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelSummary(
    label: String,
    count: Int,
    color: Color,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(if (compact) 10.dp else 13.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(RmPanelSoft)
            .border(1.dp, RmBorderSoft, shape)
            .padding(horizontal = if (compact) 6.dp else 9.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 6.dp else 8.dp)
                .clip(RoundedCornerShape(50))
                .background(color)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        Column {
            Text(
                text = count.toString(),
                color = Color.White,
                fontSize = if (compact) 12.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(lineHeight = if (compact) 14.sp else 18.sp)
            )
            Text(
                text = label,
                color = RmTextTertiary,
                fontSize = if (compact) 7.5.sp else 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                style = TextStyle(lineHeight = if (compact) 9.sp else 11.sp)
            )
        }
    }
}
