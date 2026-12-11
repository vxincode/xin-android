package com.example.blogadmin.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import com.example.blogadmin.core.network.toUserMessage

/** 列表底部的加载更多 / 重试。 */
@Composable
fun PagingFooter(items: LazyPagingItems<*>) {
    when (val append = items.loadState.append) {
        is LoadState.Loading -> Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            InlineLoading()
        }

        is LoadState.Error -> Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            TextButton(onClick = { items.retry() }) {
                Text(append.error.toUserMessage())
            }
        }

        else -> Unit
    }
}
