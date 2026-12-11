package com.example.blogadmin.ui.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Search
import com.example.blogadmin.core.model.MediaItem
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.ui.components.AppEmptyState
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.NoAnimationDialog
import com.example.blogadmin.ui.components.PagingFooter
import com.example.blogadmin.ui.components.RemoteImage
import kotlinx.coroutines.delay

private val storageOptions = listOf("all" to "全部", "local" to "本地磁盘", "s3" to "对象存储")

/** 媒体库选图：全屏弹窗，点一张即选中。 */
@Composable
fun MediaPickerDialog(
    viewModel: MediaPickerViewModel,
    baseUrl: String,
    title: String,
    onPick: (MediaItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val items = viewModel.items.collectAsLazyPagingItems()
    var query by remember { mutableStateOf("") }
    var storage by remember { mutableStateOf("all") }

    LaunchedEffect(query) {
        delay(300)
        viewModel.setQuery(query)
    }

    NoAnimationDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AppScaffold(
            topBar = { AppTopBar(title = title, onBack = onDismiss) },
        ) { padding ->
            Column(modifier = Modifier.padding(padding).fillMaxSize()) {
                AppTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索文件名或存储键",
                    leadingIcon = Lucide.Search,
                    singleLine = true,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
                AppSegmented(
                    options = storageOptions,
                    selected = storageOptions.firstOrNull { it.first == storage } ?: storageOptions.first(),
                    label = { it.second },
                    onSelect = {
                        storage = it.first
                        viewModel.setStorage(it.first)
                    },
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
                        icon = Lucide.Image,
                        title = "没有找到符合条件的图片",
                        modifier = Modifier.weight(1f),
                    )

                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            count = items.itemCount,
                            key = { index -> items.peek(index)?.id ?: index },
                            contentType = { "media" },
                        ) { index ->
                            val item = items[index] ?: return@items
                            RemoteImage(
                                url = item.url,
                                baseUrl = baseUrl,
                                contentDescription = item.name,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onPick(item) },
                            )
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            PagingFooter(items)
                        }
                    }
                }
            }
        }
    }
}
