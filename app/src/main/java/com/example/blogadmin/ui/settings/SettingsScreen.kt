package com.example.blogadmin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Globe
import com.composables.icons.lucide.KeyRound
import com.composables.icons.lucide.Link2
import com.composables.icons.lucide.LogOut
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessageSquare
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppDivider
import com.example.blogadmin.ui.components.AppListItem
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.nav.MainScaffold
import com.example.blogadmin.ui.nav.Route
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import java.time.Instant

private enum class Confirm { ClearDrafts, Logout }

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onLoggedOut: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenLinks: () -> Unit,
    onOpenCategories: () -> Unit,
    onTabClick: (BottomTab) -> Unit,
) {
    val draftCount by viewModel.draftCount.collectAsStateWithLifecycle()
    val pendingMessages by viewModel.pendingMessages.collectAsStateWithLifecycle()
    val pendingLinks by viewModel.pendingLinks.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val colors = palette
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    val user = viewModel.user

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }
    LaunchedEffect(Unit) {
        viewModel.loggedOut.collect { onLoggedOut() }
    }

    MainScaffold(
        currentRoute = Route.Settings,
        onTabClick = onTabClick,
        topBar = { AppTopBar(title = "我的") },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "account") {
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val initial = (user?.displayName?.ifBlank { user.username } ?: "?").take(1).uppercase()
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(colors.muted),
                        ) {
                            Text(initial, style = MaterialTheme.typography.titleMedium, color = colors.foreground)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user?.displayName?.ifBlank { user.username } ?: "未登录",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.foreground,
                            )
                            Text(
                                text = user?.let { "@${it.username}" } ?: "",
                                style = MonoSmall,
                                color = colors.mutedForeground,
                            )
                        }
                        if (user != null) AppBadge(user.role, tone = BadgeTone.Outline)
                    }
                }
            }

            item(key = "manage") {
                AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    AppListItem(
                        title = "留言审核",
                        subtitle = if (pendingMessages > 0) "$pendingMessages 条待审核" else "留言与评论",
                        icon = Lucide.MessageSquare,
                        onClick = onOpenMessages,
                        trailing = {
                            if (pendingMessages > 0) AppBadge("$pendingMessages", tone = BadgeTone.Warning)
                        },
                    )
                    AppDivider()
                    AppListItem(
                        title = "友链",
                        subtitle = if (pendingLinks > 0) "$pendingLinks 条待审核" else "申请、编辑与排序",
                        icon = Lucide.Link2,
                        onClick = onOpenLinks,
                        trailing = {
                            if (pendingLinks > 0) AppBadge("$pendingLinks", tone = BadgeTone.Warning)
                        },
                    )
                    AppDivider()
                    AppListItem(
                        title = "分类",
                        subtitle = "新增、编辑与删除",
                        icon = Lucide.Folder,
                        onClick = onOpenCategories,
                    )
                }
            }

            item(key = "site") {
                AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                    AppListItem(
                        title = "站点",
                        subtitle = viewModel.baseUrl,
                        icon = Lucide.Globe,
                    )
                    AppDivider()
                    AppListItem(
                        title = "登录有效期",
                        subtitle = viewModel.expiresAt
                            .takeIf { it > 0 }
                            ?.let { "至 ${Instant.ofEpochMilli(it).formatDateTime()}" }
                            ?: "—",
                        icon = Lucide.KeyRound,
                    )
                    AppDivider()
                    AppListItem(
                        title = "本地草稿",
                        subtitle = "$draftCount 篇未提交",
                        icon = Lucide.FileText,
                        trailing = {
                            AppButton(
                                onClick = { confirm = Confirm.ClearDrafts },
                                text = "清理",
                                variant = ButtonVariant.Outline,
                                size = ButtonSize.Sm,
                                enabled = draftCount > 0,
                            )
                        },
                    )
                }
            }

            item(key = "logout") {
                AppButton(
                    onClick = { confirm = Confirm.Logout },
                    text = "退出登录",
                    leadingIcon = Lucide.LogOut,
                    variant = ButtonVariant.Outline,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item(key = "about") {
                Text(
                    text = "XIN ${BuildConfig.VERSION_NAME}",
                    style = MonoSmall,
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }

    when (confirm) {
        Confirm.ClearDrafts -> AppDialog(
            title = "清理本地草稿",
            onDismiss = { confirm = null },
            confirmText = "清理",
            destructive = true,
            onConfirm = {
                confirm = null
                viewModel.clearDrafts()
            },
        ) {
            Text(
                text = "确定要删除全部本地草稿吗？未提交的内容将无法恢复。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }

        Confirm.Logout -> AppDialog(
            title = "退出登录",
            onDismiss = { confirm = null },
            confirmText = "退出",
            destructive = true,
            onConfirm = {
                confirm = null
                viewModel.logout()
            },
        ) {
            Text(
                text = "退出后需要重新输入密码。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }

        null -> Unit
    }
}
