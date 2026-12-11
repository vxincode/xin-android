package com.example.blogadmin.ui.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.ChevronRight
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.SquarePen
import com.example.blogadmin.core.model.DashboardStats
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDivider
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppFab
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppSectionTitle
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.StatusDot
import com.example.blogadmin.ui.nav.MainScaffold
import com.example.blogadmin.ui.nav.Route
import com.example.blogadmin.ui.theme.GeistMono
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenPost: (Int) -> Unit,
    onNewPost: () -> Unit,
    onNewMoment: () -> Unit,
    onOpenOps: () -> Unit,
    onOpenMessages: () -> Unit,
    onTabClick: (BottomTab) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = palette

    MainScaffold(
        currentRoute = Route.Dashboard,
        onTabClick = onTabClick,
        topBar = {
            AppTopBar(
                title = "概览",
                actions = {
                    AppIconButton(Lucide.RefreshCw, "刷新", viewModel::load, enabled = !state.loading)
                },
            )
        },
        floatingActionButton = {
            AppFab(Lucide.SquarePen, "写文章", onNewPost)
        },
    ) { padding ->
        val stats = state.stats
        when {
            state.loading && stats == null -> AppLoading(Modifier.padding(padding))
            stats == null -> AppErrorState(
                message = state.error.ifEmpty { "加载失败" },
                modifier = Modifier.padding(padding),
                onRetry = viewModel::load,
            )

            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            title = "文章",
                            value = stats.posts.total.toString(),
                            hint = "已发布 ${stats.posts.published} · 草稿 ${stats.posts.draft}",
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            title = "说说",
                            value = stats.moments.total.toString(),
                            hint = "累计 ${stats.moments.total} 条",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard(
                            title = "总浏览",
                            value = stats.views.toString(),
                            hint = "全部文章合计",
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            title = "待处理",
                            value = (stats.messages.pending + stats.links.pending).toString(),
                            hint = "留言 ${stats.messages.pending} · 友链 ${stats.links.pending}",
                            onClick = onOpenMessages,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item {
                    ProbeCard(state = state, onClick = onOpenOps)
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppButton(
                            onClick = onNewPost,
                            text = "写文章",
                            leadingIcon = Lucide.SquarePen,
                            variant = ButtonVariant.Outline,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            onClick = onNewMoment,
                            text = "发说说",
                            leadingIcon = Lucide.MessagesSquare,
                            variant = ButtonVariant.Outline,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                item { AppSectionTitle("最近更新") }

                if (stats.recentPosts.isEmpty()) {
                    item {
                        Text(
                            text = "还没有文章",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                        )
                    }
                } else {
                    item {
                        AppCard(contentPadding = PaddingValues(0.dp)) {
                            stats.recentPosts.forEachIndexed { index, post ->
                                if (index > 0) AppDivider()
                                RecentPostRow(post = post, onClick = { onOpenPost(post.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    hint: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = palette
    AppCard(modifier = modifier, onClick = onClick) {
        Text(text = title, style = MaterialTheme.typography.labelMedium, color = colors.mutedForeground)
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = GeistMono),
            color = colors.foreground,
        )
        Spacer(Modifier.height(4.dp))
        Text(text = hint, style = MonoSmall, color = colors.mutedForeground)
    }
}

/** 探针摘要：应用、数据库、Redis 是否正常，以及手机到服务器的往返耗时。 */
@Composable
private fun ProbeCard(
    state: DashboardViewModel.UiState,
    onClick: () -> Unit,
) {
    val colors = palette
    val probe = state.probe
    AppCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "探针",
                style = MaterialTheme.typography.titleSmall,
                color = colors.foreground,
                modifier = Modifier.weight(1f),
            )
            if (probe != null) {
                Text(
                    text = "${state.probeLatencyMs} ms",
                    style = MonoSmall,
                    color = colors.mutedForeground,
                )
                Spacer(Modifier.width(8.dp))
            }
            StatusDot(ok = probe != null && probe.status == "ok")
            Spacer(Modifier.width(4.dp))
            Icon(Lucide.ChevronRight, null, Modifier.size(16.dp), tint = colors.mutedForeground)
        }
        Spacer(Modifier.height(10.dp))
        if (probe == null) {
            Text(
                text = state.probeError.ifEmpty { "探针不可用" },
                style = MonoSmall,
                color = colors.destructive,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ProbeItem("应用", probe.checks.app.ok, probe.checks.app.latencyMs)
                ProbeItem("数据库", probe.checks.database.ok, probe.checks.database.latencyMs)
                ProbeItem("Redis", probe.checks.redis.ok, probe.checks.redis.latencyMs)
            }
        }
    }
}

@Composable
private fun ProbeItem(name: String, ok: Boolean, latencyMs: Long) {
    val colors = palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(ok = ok)
        Spacer(Modifier.width(6.dp))
        Text(text = name, style = MaterialTheme.typography.labelMedium, color = colors.foreground)
        Spacer(Modifier.width(6.dp))
        Text(text = "${latencyMs}ms", style = MonoSmall, color = colors.mutedForeground)
    }
}

@Composable
private fun RecentPostRow(post: DashboardStats.RecentPost, onClick: () -> Unit) {
    val colors = palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = post.title,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${post.views} 浏览 · ${(post.publishedAt ?: post.updatedAt).formatDateTime()}",
                style = MonoSmall,
                color = colors.mutedForeground,
            )
        }
        Spacer(Modifier.width(8.dp))
        AppBadge(
            text = if (post.status == PostStatus.Published) "已发布" else "草稿",
            tone = if (post.status == PostStatus.Published) BadgeTone.Success else BadgeTone.Neutral,
        )
    }
}
