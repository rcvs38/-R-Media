package com.rmedia.dashboard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rmedia.dashboard.notifications.MessageItem
import com.rmedia.dashboard.notifications.MessageKind
import com.rmedia.dashboard.system.PermissionUtils
import com.rmedia.dashboard.ui.RMediaViewModel
import com.rmedia.dashboard.ui.theme.RmAccent
import com.rmedia.dashboard.ui.theme.RmBorder
import com.rmedia.dashboard.ui.theme.RmBorderSoft
import com.rmedia.dashboard.ui.theme.RmDimens
import com.rmedia.dashboard.ui.theme.RmGreen
import com.rmedia.dashboard.ui.theme.RmPanelRaised
import com.rmedia.dashboard.ui.theme.RmPanelSoft
import com.rmedia.dashboard.ui.theme.RmTextPrimary
import com.rmedia.dashboard.ui.theme.RmTextSecondary
import com.rmedia.dashboard.ui.theme.RmTextTertiary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Mesajlar (SMS + WhatsApp + Telegram) ekranı. [whatsAppOnly] true ise yalnızca WhatsApp mesajları. */
@Composable
fun MessagesScreen(
    viewModel: RMediaViewModel,
    dims: RmDimens,
    whatsAppOnly: Boolean
) {
    val allMessages by viewModel.messages.messages.collectAsStateWithLifecycle()
    val hasAccess = rememberNotificationAccess()
    val templates by viewModel.quickReplyTemplates.collectAsStateWithLifecycle()
    MessagesContent(
        messages = allMessages,
        whatsAppOnly = whatsAppOnly,
        hasAccess = hasAccess,
        dims = dims,
        onMarkAllRead = {
            if (whatsAppOnly) viewModel.markWhatsAppMessagesRead() else viewModel.markAllMessagesRead()
        },
        onClear = viewModel::clearMessages,
        onMarkRead = { id -> viewModel.messages.markRead(id) },
        onSpeak = { item -> viewModel.speakMessage(item) },
        onReply = { item -> viewModel.requestVoiceReply(item) },
        onQuickReply = { item, template ->
            viewModel.pendingReplyTarget = item
            viewModel.handleVoiceResults(listOf(template), com.rmedia.dashboard.data.VoiceMode.ASSISTANT)
        },
        quickReplyTemplates = templates
    )
}

/** Mesaj ekranının ViewModel'siz hali; @Preview ve testlerde kullanılır. */
@Composable
internal fun MessagesContent(
    messages: List<MessageItem>,
    whatsAppOnly: Boolean,
    hasAccess: Boolean,
    dims: RmDimens,
    onMarkAllRead: () -> Unit,
    onClear: () -> Unit,
    onMarkRead: (String) -> Unit,
    onSpeak: (MessageItem) -> Unit,
    onReply: (MessageItem) -> Unit = {},
    onQuickReply: ((MessageItem, String) -> Unit)? = null,
    quickReplyTemplates: List<String> = emptyList()
) {
    val compact = dims.compact
    val list = if (whatsAppOnly) messages.filter { it.kind == MessageKind.WHATSAPP } else messages
    val unread = list.count { !it.read }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(dims.contentPadding),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        if (!hasAccess) {
            NotificationAccessBanner(compact = compact)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (unread > 0) "$unread okunmamış · ${list.size} mesaj" else "${list.size} mesaj",
                color = RmTextSecondary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = FontWeight.Medium,
                style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp),
                modifier = Modifier.weight(1f)
            )
            if (unread > 0) {
                SmallTextAction(
                    text = "Okundu Say",
                    compact = compact,
                    onClick = onMarkAllRead
                )
                Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            }
            if (list.isNotEmpty()) {
                SmallTextAction(
                    text = "Temizle",
                    compact = compact,
                    danger = true,
                    onClick = onClear
                )
            }
        }

        if (list.isEmpty()) {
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
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = RmTextTertiary,
                        modifier = Modifier.size(if (compact) 28.dp else 36.dp)
                    )
                    Spacer(Modifier.height(if (compact) 6.dp else 10.dp))
                    Text(
                        text = if (whatsAppOnly) "Henüz WhatsApp mesajı yok" else "Henüz mesaj yok",
                        color = RmTextPrimary,
                        fontSize = if (compact) 12.sp else 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Gelen WhatsApp, Telegram ve SMS bildirimleri burada listelenir ve Türkçe sesli okunur.",
                        color = RmTextTertiary,
                        fontSize = if (compact) 9.5.sp else 11.sp,
                        style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
                contentPadding = PaddingValues(bottom = 2.dp)
            ) {
                items(list, key = { it.id }) { item ->
                    MessageRow(
                        item = item,
                        compact = compact,
                        onMarkRead = { onMarkRead(item.id) },
                        onSpeak = { onSpeak(item) },
                        onReply = { onReply(item) },
                        onQuickReply = { template -> onQuickReply?.invoke(item, template) },
                        quickReplyTemplates = quickReplyTemplates
                    )
                }
            }
        }
    }
}

/** Bildirim erişimi durumunu ekrana dönüldüğünde tazeleyen küçük yardımcı. */
@Composable
fun rememberNotificationAccess(): Boolean {
    val context = LocalContext.current
    var hasAccess by remember { mutableStateOf(PermissionUtils.hasNotificationAccess(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = PermissionUtils.hasNotificationAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return hasAccess
}

@Composable
fun NotificationAccessBanner(compact: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (compact) 10.dp else 13.dp))
            .background(Color(0xFF2A2238))
            .border(1.dp, Color(0xFF4C3A5C), RoundedCornerShape(if (compact) 10.dp else 13.dp))
            .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 5.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.NotificationsActive,
            contentDescription = null,
            tint = Color(0xFFFFD54F),
            modifier = Modifier.size(if (compact) 15.dp else 18.dp)
        )
        Spacer(Modifier.width(if (compact) 6.dp else 8.dp))
        Text(
            text = "Bildirim erişimi kapalı. WhatsApp, Telegram ve SMS'i otomatik okumak için aç.",
            color = Color(0xFFFFE2B8),
            fontSize = if (compact) 9.5.sp else 11.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp),
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(RmAccent)
                .clickable(role = Role.Button) { PermissionUtils.openNotificationAccess(context) }
                .padding(horizontal = if (compact) 10.dp else 13.dp, vertical = if (compact) 4.dp else 6.dp)
        ) {
            Text(
                text = "Aç",
                color = Color.White,
                fontSize = if (compact) 10.sp else 11.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SmallTextAction(
    text: String,
    compact: Boolean,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (danger) Color(0xFF331C2A) else RmPanelRaised)
            .border(1.dp, if (danger) Color(0xFF5A2A3D) else RmBorder, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = if (compact) 8.dp else 11.dp, vertical = if (compact) 3.dp else 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (danger) Color(0xFFFF8FA3) else RmTextPrimary,
            fontSize = if (compact) 9.5.sp else 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp)
        )
    }
}

@Composable
fun MessageRow(
    item: MessageItem,
    compact: Boolean,
    onMarkRead: () -> Unit,
    onSpeak: () -> Unit,
    showKindChip: Boolean = true,
    onReply: () -> Unit = {},
    onQuickReply: ((String) -> Unit)? = null,
    quickReplyTemplates: List<String> = emptyList()
) {
    val shape = RoundedCornerShape(if (compact) 12.dp else 15.dp)
    val accent = kindColor(item.kind)
    val unread = !item.read

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (unread) RmPanelRaised else RmPanelSoft)
            .border(
                width = 1.dp,
                color = if (unread) accent.copy(alpha = 0.42f) else RmBorderSoft,
                shape = shape
            )
            .clickable(role = Role.Button, onClick = onMarkRead)
            .padding(
                horizontal = if (compact) 8.dp else 11.dp,
                vertical = if (compact) 6.dp else 9.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Gönderen avatarı
        Box(
            modifier = Modifier
                .size(if (compact) 32.dp else 42.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(accent, accent.copy(alpha = 0.55f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = item.sender.trim().take(1).uppercase(Locale("tr", "TR")).ifBlank { "?" },
                color = Color.White,
                fontSize = if (compact) 13.sp else 17.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(lineHeight = if (compact) 16.sp else 20.sp)
            )
            if (unread) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(if (compact) 8.dp else 10.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD54F))
                        .border(1.5.dp, RmPanelRaised, CircleShape)
                )
            }
        }
        Spacer(Modifier.width(if (compact) 8.dp else 11.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.sender,
                    color = if (unread) Color.White else RmTextPrimary,
                    fontSize = if (compact) 11.5.sp else 13.5.sp,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(lineHeight = if (compact) 14.sp else 17.sp),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showKindChip) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = kindLabel(item),
                        color = accent,
                        fontSize = if (compact) 8.sp else 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = relativeTime(item.timestamp),
                    color = RmTextTertiary,
                    fontSize = if (compact) 8.5.sp else 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    style = TextStyle(lineHeight = 12.sp)
                )
            }
            Spacer(Modifier.height(if (compact) 1.dp else 3.dp))
            Text(
                text = item.text,
                color = if (unread) RmTextPrimary else RmTextSecondary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = if (unread) FontWeight.Medium else FontWeight.Normal,
                maxLines = if (compact) 2 else 3,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(lineHeight = if (compact) 13.sp else 16.sp)
            )
        }

        Spacer(Modifier.width(if (compact) 7.dp else 10.dp))

        // "🔊 Tekrar Oku" ve "🎤 Sesli Yanıtla" butonları
        Column(
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            MessageActionPill(
                emoji = "🔊",
                label = "Tekrar Oku",
                compact = compact,
                accent = RmAccent,
                labelColor = Color(0xFFFFB3CC),
                description = "${item.sender} mesajını tekrar sesli oku",
                onClick = onSpeak
            )
            MessageActionPill(
                emoji = "🎤",
                label = "Sesli Yanıtla",
                compact = compact,
                accent = Color(0xFF25D366),
                labelColor = Color(0xFF9DF2B8),
                description = "${item.sender} mesajına sesli yanıt ver",
                onClick = onReply
            )
        }

        // Hızlı yanıt şablonları (sadece ilk 3'ü göster, kompaktta 2)
        if (quickReplyTemplates.isNotEmpty()) {
            Spacer(Modifier.height(if (compact) 6.dp else 8.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                quickReplyTemplates.take(if (compact) 2 else 3).forEach { template ->
                    QuickReplyChip(
                        text = template,
                        compact = compact,
                        onClick = { onQuickReply?.invoke(template) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageActionPill(
    emoji: String,
    label: String,
    compact: Boolean,
    accent: Color,
    labelColor: Color,
    description: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = emoji,
            fontSize = if (compact) 10.sp else 12.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 15.sp)
        )
        if (!compact) {
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                color = labelColor,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                style = TextStyle(lineHeight = 13.sp)
            )
        }
    }
}

@Composable
private fun QuickReplyChip(
    text: String,
    compact: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(Color(0xFF25D366).copy(alpha = 0.16f))
            .border(1.dp, Color(0xFF25D366).copy(alpha = 0.55f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Hızlı yanıt: $text" }
            .padding(
                horizontal = if (compact) 8.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "⚡",
            fontSize = if (compact) 10.sp else 11.sp,
            style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp)
        )
        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
        Text(
            text = text,
            color = Color(0xFF25D366),
            fontSize = if (compact) 9.5.sp else 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(lineHeight = if (compact) 12.sp else 14.sp)
        )
    }
}

fun kindColor(kind: MessageKind): Color = when (kind) {
    MessageKind.WHATSAPP -> Color(0xFF25D366)
    MessageKind.TELEGRAM -> Color(0xFF2AABEE)
    MessageKind.SMS -> Color(0xFF7C8CFF)
    MessageKind.OTHER -> Color(0xFF9AA3C7)
}

private fun kindLabel(item: MessageItem): String = when (item.kind) {
    MessageKind.WHATSAPP -> "WhatsApp"
    MessageKind.TELEGRAM -> "Telegram"
    MessageKind.SMS -> "SMS"
    MessageKind.OTHER -> item.appLabel
}

fun relativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1L -> "az önce"
        minutes < 60L -> "$minutes dk önce"
        minutes < 24L * 60L -> "${minutes / 60L} sa önce"
        else -> DateTimeFormatter.ofPattern("d MMM HH:mm", Locale("tr", "TR"))
            .withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(timestamp))
    }
}
