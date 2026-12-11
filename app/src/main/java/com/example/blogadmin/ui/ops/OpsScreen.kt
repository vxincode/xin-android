package com.example.blogadmin.ui.ops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.RefreshCw
import com.example.blogadmin.core.model.HealthProbe
import com.example.blogadmin.core.model.SystemStatus
import com.example.blogadmin.core.util.formatBytes
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.core.util.formatDuration
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppDivider
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppKeyValue
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.StatusDot
import com.example.blogadmin.ui.nav.MainScaffold
import com.example.blogadmin.ui.nav.Route
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

private val tableNames = mapOf(
    "users" to "用户",
    "categories" to "分类",
    "posts" to "文章",
    "tags" to "标签",
    "post_tags" to "文章标签",
    "moments" to "说说",
    "messages" to "留言",
    "links" to "友链",
    "site_settings" to "站点设置",
    "media" to "媒体",
    "logs" to "日志",
)

private val cacheScopes = listOf(
    Triple("site", "站点缓存", "首页与分类等页面缓存"),
    Triple("dedupe", "去重与限流", "浏览去重、登录与留言限流计数"),
    Triple("all", "全部缓存", "保留登录会话，不会把任何人踢下线"),
)

@Composable
fun OpsScreen(
    viewModel: OpsViewModel,
    onTabClick: (BottomTab) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val colors = palette
    var confirmClear by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }

    MainScaffold(
        currentRoute = Route.Ops,
        onTabClick = onTabClick,
        topBar = {
            AppTopBar(
                title = "运维",
                subtitle = state.status?.let { "检查于 ${it.checkedAt.formatDateTime()}" },
                actions = {
                    AppIconButton(Lucide.RefreshCw, "刷新", viewModel::load, enabled = !state.loading)
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            AppSegmented(
                options = OpsTab.entries.toList(),
                selected = state.tab,
                label = {
                    when (it) {
                        OpsTab.Status -> "状态"
                        OpsTab.Logs -> "日志"
                        OpsTab.Backups -> "备份"
                    }
                },
                onSelect = viewModel::setTab,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )

            when (state.tab) {
                OpsTab.Status -> StatusTab(
                    state = state,
                    onClearCache = { confirmClear = it },
                    onRetry = viewModel::load,
                )

                OpsTab.Logs -> LogsTab(viewModel = viewModel)
                OpsTab.Backups -> BackupsTab(state = state, onCreateBackup = viewModel::createBackup)
            }
        }
    }

    confirmClear?.let { scope ->
        val label = cacheScopes.firstOrNull { it.first == scope }?.second ?: scope
        AppDialog(
            title = "清理$label",
            onDismiss = { confirmClear = null },
            confirmText = "清理",
            destructive = true,
            onConfirm = {
                confirmClear = null
                viewModel.clearCache(scope)
            },
        ) {
            Text(
                text = "登录会话不会被删除，但被清理的缓存需要重新生成。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun StatusTab(
    state: OpsViewModel.UiState,
    onClearCache: (String) -> Unit,
    onRetry: () -> Unit,
) {
    val status = state.status
    when {
        state.loading && status == null -> AppLoading()
        status == null -> AppErrorState(state.error.ifEmpty { "读取系统状态失败" }, onRetry = onRetry)
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "probe") {
                ProbeCard(state.probe, state.probeLatencyMs, state.probeError)
            }
            item(key = "app") {
                StatusCard("应用", status.app.ok, status.app.detail) {
                    AppKeyValue("版本", status.app.version)
                    AppKeyValue("Node", status.app.node)
                    AppKeyValue("平台", status.app.platform)
                    AppKeyValue("运行时长", formatDuration(status.app.uptimeSeconds))
                    AppKeyValue("内存 RSS", formatBytes(status.app.memory.rss))
                    AppKeyValue(
                        label = "堆内存",
                        value = "${formatBytes(status.app.memory.heapUsed)} / ${formatBytes(status.app.memory.heapTotal)}",
                    )
                }
            }
            item(key = "database") {
                StatusCard("数据库", status.database.ok, status.database.detail) {
                    AppKeyValue("延迟", "${status.database.latencyMs} ms")
                    AppKeyValue("库大小", formatBytes(status.database.sizeBytes))
                    status.database.tables.forEach { (table, count) ->
                        AppKeyValue(tableNames[table] ?: table, count.toString())
                    }
                }
            }
            item(key = "redis") {
                StatusCard("Redis", status.redis.ok, status.redis.detail) {
                    AppKeyValue("延迟", "${status.redis.latencyMs} ms")
                    AppKeyValue("键数量", status.redis.keys.toString())
                    AppKeyValue("内存占用", formatBytes(status.redis.memoryBytes))
                }
            }
            item(key = "storage") {
                StatusCard("存储", status.storage.ok, status.storage.detail) {
                    AppKeyValue("当前驱动", if (status.storage.driver == "s3") "对象存储" else "本地磁盘")
                    AppKeyValue("上传目录", "${status.storage.local.files} 个文件")
                    AppKeyValue("上传目录体积", formatBytes(status.storage.local.bytes))
                    AppKeyValue("媒体库", "${status.storage.media.count} 个文件")
                    AppKeyValue("媒体库体积", formatBytes(status.storage.media.bytes))
                }
            }
            item(key = "logs") {
                StatusCard("日志", status.logs.ok, status.logs.detail) {
                    AppKeyValue("日志条数", status.logs.count.toString())
                }
            }
            item(key = "backups") {
                StatusCard("备份", status.backups.ok, status.backups.detail) {
                    AppKeyValue("备份份数", status.backups.count.toString())
                    AppKeyValue("占用空间", formatBytes(status.backups.bytes))
                }
            }
            item(key = "cache") {
                AppCard {
                    Text(
                        text = "缓存",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.foreground,
                    )
                    Spacer(Modifier.height(4.dp))
                    cacheScopes.forEach { (scope, label, hint) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(label, style = MaterialTheme.typography.bodyMedium, color = palette.foreground)
                                Text(hint, style = MonoSmall, color = palette.mutedForeground)
                            }
                            Spacer(Modifier.width(8.dp))
                            if (state.clearing == scope) {
                                InlineLoading(Modifier.padding(horizontal = 12.dp))
                            } else {
                                AppButton(
                                    onClick = { onClearCache(scope) },
                                    text = "清理",
                                    variant = ButtonVariant.Outline,
                                    size = ButtonSize.Sm,
                                    enabled = state.clearing == null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 公开探针：手机到服务器的往返耗时，以及应用、数据库、Redis 三项检查。 */
@Composable
private fun ProbeCard(probe: HealthProbe?, latencyMs: Long, error: String) {
    val colors = palette
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "探针",
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground,
                modifier = Modifier.weight(1f),
            )
            if (probe != null) {
                Text("往返 ${latencyMs} ms", style = MonoSmall, color = colors.mutedForeground)
                Spacer(Modifier.width(8.dp))
            }
            StatusDot(ok = probe?.status == "ok")
            Spacer(Modifier.width(6.dp))
            Text(
                text = when (probe?.status) {
                    "ok" -> "正常"
                    "degraded" -> "降级"
                    else -> "不可用"
                },
                style = MonoSmall,
                color = if (probe?.status == "ok") colors.success else colors.destructive,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (probe == null) {
            Text(
                text = error.ifEmpty { "探针不可用" },
                style = MonoSmall,
                color = colors.destructive,
            )
        } else {
            AppDivider()
            ProbeRow("应用", probe.checks.app.ok, probe.checks.app.latencyMs, probe.checks.app.detail)
            ProbeRow("数据库", probe.checks.database.ok, probe.checks.database.latencyMs, probe.checks.database.detail)
            ProbeRow("Redis", probe.checks.redis.ok, probe.checks.redis.latencyMs, probe.checks.redis.detail)
        }
    }
}

@Composable
private fun ProbeRow(name: String, ok: Boolean, latencyMs: Long, detail: String) {
    val colors = palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        StatusDot(ok = ok)
        Spacer(Modifier.width(8.dp))
        Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.foreground)
        Spacer(Modifier.weight(1f))
        Text(
            text = detail.ifEmpty { "${latencyMs} ms" },
            style = MonoSmall,
            color = colors.mutedForeground,
            maxLines = 1,
        )
    }
}

@Composable
private fun StatusCard(
    title: String,
    ok: Boolean,
    detail: String,
    rows: @Composable ColumnScope.() -> Unit,
) {
    val colors = palette
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground,
                modifier = Modifier.weight(1f),
            )
            StatusDot(ok = ok)
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (ok) "正常" else "异常",
                style = MonoSmall,
                color = if (ok) colors.success else colors.destructive,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(text = detail, style = MonoSmall, color = colors.mutedForeground)
        Spacer(Modifier.height(8.dp))
        AppDivider()
        Spacer(Modifier.height(4.dp))
        rows()
    }
}
