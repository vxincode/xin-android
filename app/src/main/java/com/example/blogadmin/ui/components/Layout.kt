package com.example.blogadmin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.ChevronLeft
import com.composables.icons.lucide.Lucide
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

/** 页面骨架：背景与前景取博客的语义色，顶栏 / 底栏 / 悬浮按钮都由调用方提供。 */
@Composable
fun AppScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    floatingActionButton: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        containerColor = palette.background,
        contentColor = palette.foreground,
        topBar = { topBar?.invoke() },
        bottomBar = { bottomBar?.invoke() },
        floatingActionButton = { floatingActionButton?.invoke() },
        content = content,
    )
}

/** 顶栏：无底色、左返回、标题居左、右侧动作按钮，底部一条细分隔线。 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = palette
    Column(modifier.fillMaxWidth().background(colors.background).statusBarsPadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 8.dp),
        ) {
            if (onBack != null) {
                AppIconButton(Lucide.ChevronLeft, "返回", onBack)
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.foreground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MonoSmall,
                        color = colors.mutedForeground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = actions,
            )
        }
        AppDivider()
    }
}

data class BottomTab(val route: String, val label: String, val icon: ImageVector)

/** 底栏：没有 Material 的胶囊指示器，选中项用前景色、未选中用弱化色。 */
@Composable
fun AppBottomBar(
    tabs: List<BottomTab>,
    currentRoute: String,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    Column(modifier.fillMaxWidth().background(colors.background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().height(56.dp),
        ) {
            tabs.forEach { tab ->
                val active = tab.route == currentRoute
                val tint = if (active) colors.foreground else colors.mutedForeground
                val interactionSource = remember(tab) { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        // 整格负责点击；按下底色由里面那块圆角区域自己画，不用全局的
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = { onSelect(tab) },
                        ),
                ) {
                    // 按下底色：圆角方块，图标和文字四周留出内边距，不贴着图标
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (pressed) colors.muted else Color.Transparent)
                            .padding(horizontal = 16.dp, vertical = 5.dp),
                    ) {
                        Icon(tab.icon, tab.label, Modifier.size(20.dp), tint = tint)
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = tint)
                    }
                }
            }
        }
    }
}

@Composable
fun AppDivider(modifier: Modifier = Modifier, color: Color = palette.line) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

/** 卡片：细边框、8dp 圆角、卡片底色（rounded-lg border bg-card）。 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.card)
            .border(1.dp, palette.border, shape)
            // 点击放在裁剪之后：按下底色才会跟着圆角走
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

enum class BadgeTone { Neutral, Success, Destructive, Warning, Outline }

/** 小标签：状态、分类、置顶标记等。 */
@Composable
fun AppBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: BadgeTone = BadgeTone.Neutral,
) {
    val colors = palette
    val background = when (tone) {
        BadgeTone.Neutral -> colors.secondary
        BadgeTone.Success -> colors.success.copy(alpha = 0.12f)
        BadgeTone.Destructive -> colors.destructive.copy(alpha = 0.12f)
        BadgeTone.Warning -> colors.warning.copy(alpha = 0.14f)
        BadgeTone.Outline -> Color.Transparent
    }
    val foreground = when (tone) {
        BadgeTone.Neutral -> colors.secondaryForeground
        BadgeTone.Success -> colors.success
        BadgeTone.Destructive -> colors.destructive
        BadgeTone.Warning -> colors.warning
        BadgeTone.Outline -> colors.mutedForeground
    }
    val shape = RoundedCornerShape(6.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        modifier = modifier
            .clip(shape)
            .background(background)
            .then(if (tone == BadgeTone.Outline) Modifier.border(1.dp, colors.border, shape) else Modifier)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** 状态点：正常为绿色，异常为红色。 */
@Composable
fun StatusDot(ok: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (ok) palette.success else palette.destructive),
    )
}

/** 键值行：左侧弱化标签，右侧等宽数值（运维信息、详情页）。 */
@Composable
fun AppKeyValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = palette.foreground,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(vertical = 5.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.mutedForeground,
            modifier = Modifier.weight(1f),
        )
        Text(text = value, style = MonoSmall, color = valueColor, maxLines = 1)
    }
}

/** 列表行：图标 + 标题 / 副标题 + 右侧内容。 */
@Composable
fun AppListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = colors.mutedForeground)
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.foreground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MonoSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

/** 区块标题。 */
@Composable
fun AppSectionTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = palette.foreground,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}
