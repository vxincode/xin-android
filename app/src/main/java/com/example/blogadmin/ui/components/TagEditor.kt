package com.example.blogadmin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.example.blogadmin.ui.theme.palette

/** 标签输入：回车或逗号提交成 chip，最多 10 个。 */
@Composable
fun TagEditor(
    tags: List<String>,
    input: String,
    onInputChange: (String) -> Unit,
    onCommit: () -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    androidx.compose.foundation.layout.Column(modifier) {
        if (tags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 10.dp),
            ) {
                tags.forEach { tag ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.secondary)
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Text(tag, style = MaterialTheme.typography.labelMedium, color = colors.secondaryForeground)
                        AppIconButton(
                            icon = Lucide.X,
                            contentDescription = "移除标签 $tag",
                            onClick = { onRemove(tag) },
                            size = 24.dp,
                            iconSize = 12.dp,
                            tint = colors.mutedForeground,
                        )
                    }
                }
            }
        }
        AppTextField(
            value = input,
            onValueChange = onInputChange,
            placeholder = "输入后回车或逗号分隔，最多 10 个",
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onCommit() }),
        )
    }
}

/** 小图标 + 文字的弱化说明行。 */
@Composable
fun HintRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = colors.mutedForeground)
        Text(text = text, style = MaterialTheme.typography.labelMedium, color = colors.mutedForeground)
    }
}
