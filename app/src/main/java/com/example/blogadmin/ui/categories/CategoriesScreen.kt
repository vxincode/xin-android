package com.example.blogadmin.ui.categories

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.EllipsisVertical
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pencil
import com.composables.icons.lucide.Trash2
import com.example.blogadmin.core.model.Category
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
import com.example.blogadmin.ui.components.AppSheet
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.BadgeTone
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val colors = palette
    var editing by remember { mutableStateOf<Category?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { toast.show(it) }
    }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = "分类",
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
            when {
                state.loading && state.items.isEmpty() -> AppLoading(Modifier.weight(1f))
                state.error.isNotEmpty() && state.items.isEmpty() -> AppErrorState(
                    message = state.error,
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::load,
                )

                state.items.isEmpty() -> AppEmptyState(
                    icon = Lucide.Folder,
                    title = "还没有分类",
                    modifier = Modifier.weight(1f),
                )

                else -> LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.items, key = { it.id }, contentType = { "category" }) { category ->
                        CategoryCard(
                            category = category,
                            pending = state.pendingId == category.id,
                            onEdit = {
                                editing = category
                                showSheet = true
                            },
                            onDelete = { deleting = category },
                        )
                    }
                }
            }
        }
    }

    if (showSheet) {
        CategoryFormSheet(
            existing = editing,
            saving = state.saving,
            onDismiss = { showSheet = false },
            onSave = { name, slug, description, sortOrder ->
                viewModel.save(editing, name, slug, description, sortOrder)
                showSheet = false
            },
        )
    }

    deleting?.let { category ->
        AppDialog(
            title = "删除分类",
            onDismiss = { deleting = null },
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                deleting = null
                viewModel.delete(category)
            },
        ) {
            Text(
                text = "确定要删除「${category.name}」吗？该分类下的 ${category.postCount} 篇文章会变为无分类。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}

@Composable
private fun CategoryCard(
    category: Category,
    pending: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = palette
    var menuOpen by remember { mutableStateOf(false) }

    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.foreground,
                    )
                    Spacer(Modifier.weight(1f))
                    AppBadge("${category.postCount} 篇", tone = BadgeTone.Neutral)
                }
                Text(
                    text = "/${category.slug}",
                    style = MonoSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (category.description.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = category.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.foreground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (pending) {
                InlineLoading(Modifier.padding(horizontal = 10.dp))
            } else {
                Box {
                    AppIconButton(Lucide.EllipsisVertical, "更多操作", { menuOpen = true })
                    AppDropdownMenu(expanded = menuOpen, onDismiss = { menuOpen = false }) {
                        AppDropdownItem("编辑", { menuOpen = false; onEdit() }, icon = Lucide.Pencil)
                        AppDropdownItem("删除", { menuOpen = false; onDelete() }, icon = Lucide.Trash2, destructive = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFormSheet(
    existing: Category?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var slug by remember { mutableStateOf(existing?.slug.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var sortOrder by remember { mutableStateOf(existing?.sortOrder?.toString() ?: "0") }

    AppSheet(onDismiss = onDismiss, title = if (existing == null) "新增分类" else "编辑分类") {
        AppTextField(value = name, onValueChange = { name = it }, label = "名称", singleLine = true)
        Spacer(Modifier.height(12.dp))
        AppTextField(
            value = slug,
            onValueChange = { slug = it },
            label = "链接别名（slug）",
            placeholder = "留空自动生成",
            singleLine = true,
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
        AppTextField(
            value = sortOrder,
            onValueChange = { sortOrder = it.filter(Char::isDigit) },
            label = "排序（小的在前）",
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        Spacer(Modifier.height(16.dp))
        AppButton(
            onClick = { onSave(name, slug, description, sortOrder.toIntOrNull() ?: 0) },
            text = if (existing == null) "添加" else "保存",
            enabled = name.isNotBlank() && !saving,
            loading = saving,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
