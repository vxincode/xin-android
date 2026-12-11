package com.example.blogadmin.ui.posts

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.composables.icons.lucide.ArrowUpDown
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Copy
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.ExternalLink
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Pin
import com.composables.icons.lucide.RefreshCw
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Sparkles
import com.composables.icons.lucide.SquarePen
import com.composables.icons.lucide.Trash2
import com.composables.icons.lucide.Undo2
import com.composables.icons.lucide.X
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.model.PostSummary
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppChip
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppDivider
import com.example.blogadmin.ui.components.AppDropdownItem
import com.example.blogadmin.ui.components.AppDropdownMenu
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppFab
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppListItem
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.AppSheet
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.BottomTab
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalDraftsCard
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.PagingFooter
import com.example.blogadmin.ui.components.copyToClipboard
import com.example.blogadmin.ui.components.openExternally
import com.example.blogadmin.ui.nav.MainScaffold
import com.example.blogadmin.ui.nav.Route
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import kotlinx.coroutines.delay

private data class Choice(val label: String, val value: String)

private val statusOptions = listOf(
    Choice("全部", "all"),
    Choice("已发布", "published"),
    Choice("草稿", "draft"),
)

private val sortOptions = listOf(
    Choice("最新", "latest"),
    Choice("最旧", "oldest"),
    Choice("最热", "popular"),
)

private enum class Picker { Category, Sort }

@Composable
fun PostsScreen(
    viewModel: PostsViewModel,
    onEdit: (Int) -> Unit,
    onNew: () -> Unit,
    onTabClick: (BottomTab) -> Unit,
) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val pendingId by viewModel.pendingId.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val toast = LocalToast.current
    val context = LocalContext.current
    val colors = palette

    var query by rememberSaveable { mutableStateOf(filter.query) }
    var deleting by remember { mutableStateOf<PostSummary?>(null) }
    var picker by remember { mutableStateOf<Picker?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }
    // 搜索请求交给服务端，输入停下来再发
    LaunchedEffect(query) {
        delay(300)
        viewModel.setQuery(query)
    }

    val categoryChoices = remember(categories) {
        listOf(Choice("全部分类", "")) + categories.map { Choice(it.name, it.slug) }
    }
    val categoryLabel = categoryChoices.firstOrNull { it.value == (filter.categorySlug ?: "") }?.label
        ?: "全部分类"
    val sortLabel = sortOptions.firstOrNull { it.value == filter.sort }?.label ?: "最新"

    MainScaffold(
        currentRoute = Route.Posts,
        onTabClick = onTabClick,
        topBar = {
            AppTopBar(
                title = "文章",
                actions = {
                    AppIconButton(Lucide.RefreshCw, "刷新", viewModel::refresh)
                },
            )
        },
        floatingActionButton = {
            AppFab(Lucide.SquarePen, "写文章", onNew, text = "写文章")
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索标题或内容…",
                    leadingIcon = Lucide.Search,
                    singleLine = true,
                    trailing = if (query.isNotEmpty()) {
                        {
                            AppIconButton(
                                icon = Lucide.X,
                                contentDescription = "清除",
                                onClick = { query = "" },
                                size = 24.dp,
                                iconSize = 14.dp,
                                tint = colors.mutedForeground,
                            )
                        }
                    } else {
                        null
                    },
                )
                AppSegmented(
                    options = statusOptions,
                    selected = statusOptions.firstOrNull { it.value == filter.status } ?: statusOptions.first(),
                    label = { it.label },
                    onSelect = { viewModel.setStatus(it.value) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppChip(
                        text = categoryLabel,
                        icon = Lucide.Folder,
                        selected = !filter.categorySlug.isNullOrEmpty(),
                        onClick = { picker = Picker.Category },
                    )
                    AppChip(
                        text = sortLabel,
                        icon = Lucide.ArrowUpDown,
                        selected = filter.sort != "latest",
                        onClick = { picker = Picker.Sort },
                    )
                }
            }
            AppDivider()

            val refresh = items.loadState.refresh
            when {
                refresh is LoadState.Loading && items.itemCount == 0 -> AppLoading(Modifier.weight(1f))
                refresh is LoadState.Error && items.itemCount == 0 -> AppErrorState(
                    message = refresh.error.toUserMessage(),
                    modifier = Modifier.weight(1f),
                    onRetry = { items.retry() },
                )

                items.itemCount == 0 && drafts.isEmpty() -> AppEmptyState(
                    icon = Lucide.FileText,
                    title = "没有找到符合条件的文章",
                    description = "换个筛选条件，或者写一篇新的。",
                    modifier = Modifier.weight(1f),
                    action = {
                        AppChip(text = "写文章", icon = Lucide.SquarePen, selected = true, onClick = onNew)
                    },
                )

                else -> LazyColumn(modifier = Modifier.weight(1f)) {
                    if (drafts.isNotEmpty()) {
                        item(key = "drafts") {
                            LocalDraftsCard(
                                label = "本地草稿",
                                drafts = drafts,
                                onOpen = { draft -> onEdit(draft.targetId ?: -1) },
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                    }
                    items(
                        count = items.itemCount,
                        key = { index -> items.peek(index)?.id ?: index },
                        contentType = { "post" },
                    ) { index ->
                        val post = items[index] ?: return@items
                        PostRow(
                            post = post,
                            pending = pendingId == post.id,
                            onEdit = { onEdit(post.id) },
                            onToggleStatus = { viewModel.toggleStatus(post) },
                            onTogglePinned = { viewModel.togglePinned(post) },
                            onSummary = { viewModel.regenerateSummary(post) },
                            onCopyLink = {
                                copyToClipboard(context, "文章链接", "${viewModel.baseUrl}/blog/${post.slug}")
                            },
                            onOpen = { openExternally(context, "${viewModel.baseUrl}/blog/${post.slug}") },
                            onDelete = { deleting = post },
                        )
                    }
                    item(key = "footer") { PagingFooter(items) }
                }
            }
        }
    }

    when (picker) {
        Picker.Category -> AppSheet(onDismiss = { picker = null }, title = "分类") {
            categoryChoices.forEach { choice ->
                val selected = choice.value == (filter.categorySlug ?: "")
                AppListItem(
                    title = choice.label,
                    onClick = {
                        viewModel.setCategory(choice.value.ifEmpty { null })
                        picker = null
                    },
                    trailing = if (selected) {
                        { Icon(Lucide.Check, null, Modifier.size(16.dp), tint = colors.foreground) }
                    } else {
                        null
                    },
                )
            }
        }

        Picker.Sort -> AppSheet(onDismiss = { picker = null }, title = "排序") {
            sortOptions.forEach { choice ->
                val selected = choice.value == filter.sort
                AppListItem(
                    title = choice.label,
                    onClick = {
                        viewModel.setSort(choice.value)
                        picker = null
                    },
                    trailing = if (selected) {
                        { Icon(Lucide.Check, null, Modifier.size(16.dp), tint = colors.foreground) }
                    } else {
                        null
                    },
                )
            }
        }

        null -> Unit
    }

    deleting?.let { post ->
        AppDialog(
            title = "删除文章",
            onDismiss = { deleting = null },
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                viewModel.delete(post)
            },
        ) {
            Text(
                text = "确定要删除《${post.title}》吗？该操作不可恢复。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun PostRow(
    post: PostSummary,
    pending: Boolean,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onTogglePinned: () -> Unit,
    onSummary: () -> Unit,
    onCopyLink: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = palette
    val published = post.status == PostStatus.Published
    var menuOpen by remember { mutableStateOf(false) }

    Column {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEdit)
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = post.title,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = colors.foreground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "/${post.slug} · ${post.category?.name ?: "无分类"}",
                    style = MonoSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppBadge(
                        text = if (published) "已发布" else "草稿",
                        tone = if (published) BadgeTone.Success else BadgeTone.Neutral,
                    )
                    if (post.pinned) AppBadge("置顶", tone = BadgeTone.Outline)
                    Text(
                        text = "${post.views} 浏览 · ${(post.publishedAt ?: post.updatedAt).formatDateTime()}",
                        style = MonoSmall,
                        color = colors.mutedForeground,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            if (pending) {
                InlineLoading(Modifier.padding(10.dp))
            } else {
                Box {
                    AppIconButton(Lucide.EllipsisVertical, "更多操作", { menuOpen = true })
                    AppDropdownMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                        AppDropdownItem("编辑", { menuOpen = false; onEdit() }, icon = Lucide.Pencil)
                        AppDropdownItem(
                            text = if (published) "撤回为草稿" else "发布",
                            onClick = { menuOpen = false; onToggleStatus() },
                            icon = if (published) Lucide.Undo2 else Lucide.SquarePen,
                        )
                        AppDropdownItem(
                            text = if (post.pinned) "取消置顶" else "置顶",
                            onClick = { menuOpen = false; onTogglePinned() },
                            icon = Lucide.Pin,
                        )
                        AppDropdownItem("重新生成 AI 摘要", { menuOpen = false; onSummary() }, icon = Lucide.Sparkles)
                        if (published) {
                            AppDropdownItem("复制链接", { menuOpen = false; onCopyLink() }, icon = Lucide.Copy)
                            AppDropdownItem("在浏览器打开", { menuOpen = false; onOpen() }, icon = Lucide.ExternalLink)
                        }
                        AppDivider()
                        AppDropdownItem("删除", { menuOpen = false; onDelete() }, icon = Lucide.Trash2, destructive = true)
                    }
                }
            }
        }
        AppDivider()
    }
}
