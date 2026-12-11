package com.example.blogadmin.ui.moments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.MessagesSquare
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Pin
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Trash2
import com.example.blogadmin.core.model.Moment
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppDropdownItem
import com.example.blogadmin.ui.components.AppDropdownMenu
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppFab
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalDraftsCard
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.PagingFooter
import com.example.blogadmin.ui.components.RemoteImage
import com.example.blogadmin.ui.nav.MainScaffold
import com.example.blogadmin.ui.nav.Route
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

@Composable
fun MomentsScreen(
    viewModel: MomentsViewModel,
    onEdit: (Int) -> Unit,
    onNew: () -> Unit,
    onTabClick: (BottomTab) -> Unit,
) {
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val pendingId by viewModel.pendingId.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val toast = LocalToast.current
    val colors = palette
    var deleting by remember { mutableStateOf<Moment?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }

    MainScaffold(
        currentRoute = Route.Moments,
        onTabClick = onTabClick,
        topBar = {
            AppTopBar(
                title = "说说",
                actions = { AppIconButton(Lucide.RefreshCw, "刷新", viewModel::refresh) },
            )
        },
        floatingActionButton = {
            AppFab(Lucide.MessagesSquare, "发说说", onNew, text = "发说说")
        },
    ) { padding ->
        val refresh = items.loadState.refresh
        when {
            refresh is LoadState.Loading && items.itemCount == 0 -> AppLoading(Modifier.padding(padding))
            refresh is LoadState.Error && items.itemCount == 0 -> AppErrorState(
                message = refresh.error.toUserMessage(),
                modifier = Modifier.padding(padding),
                onRetry = { items.retry() },
            )

            items.itemCount == 0 && drafts.isEmpty() -> AppEmptyState(
                icon = Lucide.MessagesSquare,
                title = "还没有说说",
                description = "随手记一句今天的事。",
                modifier = Modifier.padding(padding),
            )

            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (drafts.isNotEmpty()) {
                    item(key = "drafts") {
                        LocalDraftsCard(
                            label = "本地草稿",
                            drafts = drafts,
                            onOpen = { draft -> onEdit(draft.targetId ?: -1) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
                items(
                    count = items.itemCount,
                    key = { index -> items.peek(index)?.id ?: index },
                    contentType = { "moment" },
                ) { index ->
                    val moment = items[index] ?: return@items
                    MomentCard(
                        moment = moment,
                        pending = pendingId == moment.id,
                        baseUrl = viewModel.baseUrl,
                        onEdit = { onEdit(moment.id) },
                        onTogglePinned = { viewModel.togglePinned(moment) },
                        onDelete = { deleting = moment },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item(key = "footer") { PagingFooter(items) }
            }
        }
    }

    deleting?.let { moment ->
        AppDialog(
            title = "删除说说",
            onDismiss = { deleting = null },
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                viewModel.delete(moment)
            },
        ) {
            Text(
                text = "确定要删除这条说说吗？该操作不可恢复。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun MomentCard(
    moment: Moment,
    pending: Boolean,
    baseUrl: String,
    onEdit: () -> Unit,
    onTogglePinned: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    var menuOpen by remember { mutableStateOf(false) }

    AppCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = moment.content,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.foreground,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(4.dp))
            if (pending) {
                InlineLoading(Modifier.padding(10.dp))
            } else {
                Box {
                    AppIconButton(Lucide.EllipsisVertical, "更多操作", { menuOpen = true })
                    AppDropdownMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                        AppDropdownItem("编辑", { menuOpen = false; onEdit() }, icon = Lucide.Pencil)
                        AppDropdownItem(
                            text = if (moment.pinned) "取消置顶" else "置顶",
                            onClick = { menuOpen = false; onTogglePinned() },
                            icon = Lucide.Pin,
                        )
                        AppDropdownItem("删除", { menuOpen = false; onDelete() }, icon = Lucide.Trash2, destructive = true)
                    }
                }
            }
        }

        if (moment.images.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                maxItemsInEachRow = 3,
            ) {
                moment.images.forEach { url ->
                    RemoteImage(
                        url = url,
                        baseUrl = baseUrl,
                        contentDescription = null,
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(6.dp)),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (moment.pinned) AppBadge("置顶", tone = BadgeTone.Outline)
            val meta = listOfNotNull(
                moment.location.takeIf { it.isNotEmpty() },
                moment.mood.takeIf { it.isNotEmpty() },
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(text = meta, style = MonoSmall, color = colors.mutedForeground)
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = moment.createdAt.formatDateTime(),
                style = MonoSmall,
                color = colors.mutedForeground,
            )
        }
    }
}
