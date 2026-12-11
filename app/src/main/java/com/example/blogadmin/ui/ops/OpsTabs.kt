package com.example.blogadmin.ui.ops

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.composables.icons.lucide.DatabaseBackup
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.ScrollText
import com.example.blogadmin.core.model.LogEntry
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.core.util.formatBytes
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppChip
import com.example.blogadmin.ui.components.AppDivider
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppKeyValue
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.PagingFooter
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

private val levelOptions = listOf("all" to "全部", "info" to "信息", "warn" to "警告", "error" to "错误")
private val categoryOptions = listOf(
    "all" to "全部",
    "ops" to "运维",
    "backup" to "备份",
    "mail" to "邮件",
    "storage" to "存储",
    "access" to "访问",
)

@Composable
fun LogsTab(viewModel: OpsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = viewModel.logs.collectAsLazyPagingItems()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            levelOptions.forEach { (value, label) ->
                AppChip(
                    text = label,
                    selected = state.logLevel == value,
                    onClick = { viewModel.setLogLevel(value) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        ) {
            categoryOptions.forEach { (value, label) ->
                AppChip(
                    text = label,
                    selected = state.logCategory == value,
                    onClick = { viewModel.setLogCategory(value) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        AppDivider()

        val refresh = items.loadState.refresh
        when {
            refresh is LoadState.Loading && items.itemCount == 0 -> AppLoading(Modifier.weight(1f))
            refresh is LoadState.Error && items.itemCount == 0 -> AppErrorState(
                message = refresh.error.toUserMessage(),
                modifier = Modifier.weight(1f),
                onRetry = { items.retry() },
            )

            items.itemCount == 0 -> AppEmptyState(
                icon = Lucide.ScrollText,
                title = "没有符合条件的日志",
                modifier = Modifier.weight(1f),
            )

            else -> LazyColumn(modifier = Modifier.weight(1f)) {
                items(
                    count = items.itemCount,
                    key = { index -> items.peek(index)?.id ?: index },
                    contentType = { "log" },
                ) { index ->
                    val entry = items[index] ?: return@items
                    LogRow(entry)
                }
                item(key = "footer") { PagingFooter(items) }
            }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    val colors = palette
    val (label, tone) = when (entry.level) {
        "error" -> "错误" to BadgeTone.Destructive
        "warn" -> "警告" to BadgeTone.Warning
        else -> "信息" to BadgeTone.Neutral
    }
    Column {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppBadge(label, tone = tone)
                Text(
                    text = categoryOptions.firstOrNull { it.first == entry.category }?.second ?: entry.category,
                    style = MonoSmall,
                    color = colors.mutedForeground,
                )
                Spacer(Modifier.weight(1f))
                Text(text = entry.createdAt.formatDateTime(), style = MonoSmall, color = colors.mutedForeground)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.foreground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AppDivider()
    }
}

@Composable
fun BackupsTab(state: OpsViewModel.UiState, onCreateBackup: () -> Unit) {
    val colors = palette
    val settings = state.settings

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "settings") {
            AppCard {
                Text(
                    text = "备份策略",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.foreground,
                )
                Spacer(Modifier.height(8.dp))
                if (settings == null) {
                    Text("读取中…", style = MonoSmall, color = colors.mutedForeground)
                } else {
                    AppKeyValue("每日自动备份", if (settings.autoBackup) "已开启" else "未开启")
                    AppKeyValue("备份时间", settings.backupTime)
                    AppKeyValue("保留份数", settings.backupKeep.toString())
                    AppKeyValue("自动清理旧日志", if (settings.cleanupEnabled) "已开启" else "未开启")
                    AppKeyValue("日志保留天数", settings.logsKeepDays.toString())
                    settings.nextRunAt?.let { AppKeyValue("下次执行", it.formatDateTime()) }
                }
                Spacer(Modifier.height(12.dp))
                AppButton(
                    onClick = onCreateBackup,
                    text = "立即备份",
                    leadingIcon = Lucide.DatabaseBackup,
                    loading = state.creatingBackup,
                    enabled = !state.creatingBackup,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (state.backups.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = "还没有备份文件",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            item(key = "list") {
                AppCard(contentPadding = PaddingValues(0.dp)) {
                    state.backups.forEachIndexed { index, backup ->
                        if (index > 0) AppDivider()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = backup.name,
                                    style = MonoSmall,
                                    color = colors.foreground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = backup.createdAt.formatDateTime(),
                                    style = MonoSmall,
                                    color = colors.mutedForeground,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(text = formatBytes(backup.size), style = MonoSmall, color = colors.mutedForeground)
                        }
                    }
                }
            }
        }
    }
}
