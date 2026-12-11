package com.example.blogadmin.ui.messages

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import com.example.blogadmin.core.model.MessageItem
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.PagingFooter
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

private data class Choice(val label: String, val value: String)

private val statusOptions = listOf(
    Choice("全部", "all"),
    Choice("待审核", "pending"),
    Choice("已通过", "approved"),
    Choice("垃圾", "spam"),
)

private val scopeOptions = listOf(
    Choice("全部", "all"),
    Choice("留言板", "guestbook"),
)

@Composable
fun MessagesScreen(
    viewModel: MessagesViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val toast = LocalToast.current
    val colors = palette
    var replying by remember { mutableStateOf<MessageItem?>(null) }
    var deleting by remember { mutableStateOf<MessageItem?>(null) }
    var replyText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }

    AppScaffold(
        topBar = { AppTopBar(title = "留言", onBack = onBack) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            AppSegmented(
                options = statusOptions,
                selected = statusOptions.firstOrNull { it.value == state.status } ?: statusOptions.first(),
                label = { it.label },
                onSelect = { viewModel.setStatus(it.value) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            AppSegmented(
                options = scopeOptions,
                selected = scopeOptions.firstOrNull { it.value == state.scope } ?: scopeOptions.first(),
                label = { it.label },
                onSelect = { viewModel.setScope(it.value) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))

            val refresh = items.loadState.refresh
            when {
                refresh is LoadState.Loading && items.itemCount == 0 -> AppLoading(Modifier.weight(1f))
                refresh is LoadState.Error && items.itemCount == 0 -> AppErrorState(
                    message = refresh.error.toUserMessage(),
                    modifier = Modifier.weight(1f),
                    onRetry = { items.retry() },
                )

                items.itemCount == 0 -> AppEmptyState(
                    icon = Lucide.MessageSquare,
                    title = "没有符合条件的留言",
                    modifier = Modifier.weight(1f),
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        count = items.itemCount,
                        key = { index -> items.peek(index)?.id ?: index },
                        contentType = { "message" },
                    ) { index ->
                        val message = items[index] ?: return@items
                        MessageCard(
                            message = message,
                            pending = state.pendingId == message.id,
                            onApprove = { viewModel.approve(message) },
                            onSpam = { viewModel.markSpam(message) },
                            onReply = {
                                replyText = ""
                                replying = message
                            },
                            onDelete = { deleting = message },
                        )
                    }
                    item(key = "footer") { PagingFooter(items) }
                }
            }
        }
    }

    replying?.let { message ->
        AppDialog(
            title = "回复 ${message.nickname}",
            onDismiss = { replying = null },
            confirmText = "发送",
            onConfirm = {
                if (replyText.isNotBlank()) viewModel.reply(message, replyText.trim())
                replying = null
            },
        ) {
            AppTextField(
                value = replyText,
                onValueChange = { replyText = it },
                placeholder = "回复内容…",
                singleLine = false,
                minLines = 4,
            )
        }
    }

    deleting?.let { message ->
        AppDialog(
            title = "删除留言",
            onDismiss = { deleting = null },
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                viewModel.delete(message)
            },
        ) {
            Text(
                text = "确定要删除 ${message.nickname} 的这条留言吗？回复也会一并删除。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun MessageCard(
    message: MessageItem,
    pending: Boolean,
    onApprove: () -> Unit,
    onSpam: () -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = palette
    AppCard {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.muted),
            ) {
                Text(
                    text = message.nickname.take(1).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.foreground,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = message.nickname,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground,
                    )
                    Spacer(Modifier.width(8.dp))
                    AppBadge(
                        text = when (message.status) {
                            "pending" -> "待审核"
                            "spam" -> "垃圾"
                            else -> "已通过"
                        },
                        tone = when (message.status) {
                            "pending" -> BadgeTone.Warning
                            "spam" -> BadgeTone.Destructive
                            else -> BadgeTone.Success
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = message.createdAt.formatDateTime(),
                        style = MonoSmall,
                        color = colors.mutedForeground,
                    )
                }
                if (message.postId != null) {
                    Text(text = "文章评论 #${message.postId}", style = MonoSmall, color = colors.mutedForeground)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.foreground,
                )
                if (message.email.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(text = message.email, style = MonoSmall, color = colors.mutedForeground)
                }
            }
        }

        if (message.replies.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            message.replies.forEach { reply ->
                Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .height(if (reply.content.length > 40) 52.dp else 28.dp)
                            .background(colors.border),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = reply.nickname,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.foreground,
                            )
                            if (reply.isAdmin) {
                                Spacer(Modifier.width(6.dp))
                                AppBadge("管理员", tone = BadgeTone.Outline)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = reply.createdAt.formatDateTime(),
                                style = MonoSmall,
                                color = colors.mutedForeground,
                            )
                        }
                        Text(
                            text = reply.content,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.foreground,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        if (pending) {
            InlineLoading()
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (message.status != "approved") {
                    AppButton(onClick = onApprove, text = "通过", size = ButtonSize.Sm)
                }
                if (message.status != "spam") {
                    AppButton(
                        onClick = onSpam,
                        text = "标记垃圾",
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Sm,
                    )
                }
                AppButton(
                    onClick = onReply,
                    text = "回复",
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                )
                Spacer(Modifier.weight(1f))
                AppButton(
                    onClick = onDelete,
                    text = "删除",
                    variant = ButtonVariant.Ghost,
                    size = ButtonSize.Sm,
                )
            }
        }
    }
}
