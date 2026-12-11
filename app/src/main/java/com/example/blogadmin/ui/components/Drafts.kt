package com.example.blogadmin.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import java.time.Instant

/** 列表页展示的本地草稿。targetId 为 null 表示新建。 */
data class LocalDraftItem(
    val targetId: Int?,
    val title: String,
    val updatedAt: Long,
)

/** 恢复了本地草稿时的提示条。 */
@Composable
fun DraftBanner(updatedAt: Long, onDiscard: () -> Unit, modifier: Modifier = Modifier) {
    val colors = palette
    AppCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "已恢复未保存的草稿（${Instant.ofEpochMilli(updatedAt).formatDateTime()}）",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground,
                modifier = Modifier.weight(1f),
            )
            AppButton(onClick = onDiscard, text = "丢弃", variant = ButtonVariant.Ghost, size = ButtonSize.Sm)
        }
    }
}

/** 列表顶部的本地草稿入口。 */
@Composable
fun LocalDraftsCard(
    label: String,
    drafts: List<LocalDraftItem>,
    onOpen: (LocalDraftItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    AppCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
        Text(
            text = "$label ${drafts.size} 篇",
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedForeground,
        )
        drafts.forEach { draft ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(draft) }
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = Instant.ofEpochMilli(draft.updatedAt).formatDateTime(),
                    style = MonoSmall,
                    color = colors.mutedForeground,
                )
            }
        }
    }
}
