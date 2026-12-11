package com.example.blogadmin.ui.links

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Link2
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Trash2
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.core.model.LinkItem
import com.example.blogadmin.ui.components.AppBadge
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppCard
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppDropdownItem
import com.example.blogadmin.ui.components.AppDropdownMenu
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.AppSheet
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.RemoteImage
import com.example.blogadmin.ui.components.openExternally
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import androidx.compose.ui.platform.LocalContext

private data class Choice(val label: String, val value: String)

private val statusOptions = listOf(
    Choice("全部", "all"),
    Choice("待审核", "pending"),
    Choice("已通过", "approved"),
    Choice("已拒绝", "rejected"),
)

@Composable
fun LinksScreen(
    viewModel: LinksViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val context = LocalContext.current
    val colors = palette
    var editing by remember { mutableStateOf<LinkItem?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<LinkItem?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = "友链",
                onBack = onBack,
                actions = {
                    AppButton(
                        onClick = {
                            editing = null
                            showSheet = true
                        },
                        text = "新增",
                        size = ButtonSize.Sm,
                    )
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            AppSegmented(
                options = statusOptions,
                selected = statusOptions.firstOrNull { it.value == state.status } ?: statusOptions.first(),
                label = { it.label },
                onSelect = { viewModel.setStatus(it.value) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            when {
                state.loading && state.items.isEmpty() -> AppLoading(Modifier.weight(1f))
                state.error.isNotEmpty() && state.items.isEmpty() -> AppErrorState(
                    message = state.error,
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::load,
                )

                state.items.isEmpty() -> AppEmptyState(
                    icon = Lucide.Link2,
                    title = "没有符合条件的友链",
                    modifier = Modifier.weight(1f),
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.items, key = { it.id }, contentType = { "link" }) { link ->
                        LinkCard(
                            link = link,
                            pending = state.pendingId == link.id,
                            onEdit = {
                                editing = link
                                showSheet = true
                            },
                            onApprove = { viewModel.approve(link) },
                            onReject = { viewModel.reject(link) },
                            onDelete = { deleting = link },
                            onOpen = { openExternally(context, link.url) },
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        LinkFormSheet(
            existing = editing,
            saving = state.saving,
            onDismiss = { showSheet = false },
            onSave = { name, url, description, category, avatar, sortOrder ->
                viewModel.save(editing, name, url, description, category, avatar, sortOrder)
                showSheet = false
            },
        )
    }

    deleting?.let { link ->
        AppDialog(
            title = "删除友链",
            onDismiss = { deleting = null },
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                viewModel.delete(link)
            },
        ) {
            Text(
                text = "确定要删除「${link.name}」吗？该操作不可恢复。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun LinkCard(
    link: LinkItem,
    pending: Boolean,
    onEdit: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
) {
    val colors = palette
    var menuOpen by remember { mutableStateOf(false) }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (link.avatar.isNotEmpty()) {
                RemoteImage(
                    url = link.avatar,
                    baseUrl = BuildConfig.SITE_URL,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(colors.muted),
                ) {
                    Text(
                        text = link.name.take(1).uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.foreground,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = link.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    AppBadge(
                        text = when (link.status) {
                            "pending" -> "待审核"
                            "rejected" -> "已拒绝"
                            else -> "已通过"
                        },
                        tone = when (link.status) {
                            "pending" -> BadgeTone.Warning
                            "rejected" -> BadgeTone.Destructive
                            else -> BadgeTone.Success
                        },
                    )
                }
                Text(
                    text = link.url,
                    style = MonoSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (pending) {
                InlineLoading(Modifier.padding(horizontal = 10.dp))
            } else {
                Box {
                    AppIconButton(Lucide.EllipsisVertical, "更多操作", { menuOpen = true })
                    AppDropdownMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                        AppDropdownItem("编辑", { menuOpen = false; onEdit() }, icon = Lucide.Pencil)
                        AppDropdownItem("打开网站", { menuOpen = false; onOpen() }, icon = Lucide.Link2)
                        if (link.status != "approved") {
                            AppDropdownItem("通过", { menuOpen = false; onApprove() }, icon = Lucide.Link2)
                        }
                        if (link.status != "rejected") {
                            AppDropdownItem("拒绝", { menuOpen = false; onReject() })
                        }
                        AppDropdownItem("删除", { menuOpen = false; onDelete() }, icon = Lucide.Trash2, destructive = true)
                    }
                }
            }
        }
        if (link.description.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = link.description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.foreground,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (link.category.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            AppBadge(link.category, tone = BadgeTone.Outline)
        }
    }
}

@Composable
private fun LinkFormSheet(
    existing: LinkItem?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Int) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var url by remember { mutableStateOf(existing?.url.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category.orEmpty()) }
    var avatar by remember { mutableStateOf(existing?.avatar.orEmpty()) }
    var sortOrder by remember { mutableStateOf(existing?.sortOrder?.toString() ?: "0") }

    AppSheet(onDismiss = onDismiss, title = if (existing == null) "新增友链" else "编辑友链") {
        AppTextField(value = name, onValueChange = { name = it }, label = "名称", singleLine = true)
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = url,
            onValueChange = { url = it },
            label = "网址",
            placeholder = "https://",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = description,
            onValueChange = { description = it },
            label = "描述",
            singleLine = false,
            minLines = 2,
        )
        Spacer(Modifier.height(12.dp))
        AppTextField(value = category, onValueChange = { category = it }, label = "分类", singleLine = true)
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = avatar,
            onValueChange = { avatar = it },
            label = "头像地址",
            placeholder = "https://… 或 /api/uploads/…",
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = sortOrder,
            onValueChange = { sortOrder = it.filter(Char::isDigit) },
            label = "排序（小的在前）",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(Modifier.height(16.dp))
        AppButton(
            onClick = {
                onSave(name, url, description, category, avatar, sortOrder.toIntOrNull() ?: 0)
            },
            text = if (existing == null) "添加" else "保存",
            enabled = name.isNotBlank() && url.isNotBlank() && !saving,
            loading = saving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
