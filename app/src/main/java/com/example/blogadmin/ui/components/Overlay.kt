package com.example.blogadmin.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.example.blogadmin.ui.theme.palette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 不带窗口动画的对话框：系统对话框默认有淡入缩放，这里关掉。 */
@Composable
fun NoAnimationDialog(
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        LaunchedEffect(window) { window?.setWindowAnimations(0) }
        content()
    }
}

/** 对话框：12dp 圆角、细边框，底部右对齐的按钮。 */
@Composable
fun AppDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String? = null,
    onConfirm: (() -> Unit)? = null,
    destructive: Boolean = false,
    dismissText: String = "取消",
    /** 次要按钮的回调；不传时等同于关闭对话框 */
    onSecondary: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val colors = palette
    val shape = RoundedCornerShape(12.dp)
    NoAnimationDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.card)
                .border(1.dp, colors.border, shape)
                .padding(20.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = colors.foreground)
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxWidth(), content = content)
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppButton(
                    onClick = onSecondary ?: onDismiss,
                    text = dismissText,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                )
                if (confirmText != null && onConfirm != null) {
                    AppButton(
                        onClick = onConfirm,
                        text = confirmText,
                        variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Default,
                        size = ButtonSize.Sm,
                    )
                }
            }
        }
    }
}

/** 底部面板：用于筛选、选择与二次确认。直接出现，没有滑入动画。 */
@Composable
fun AppSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = palette
    val shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    val noRipple = remember { MutableInteractionSource() }

    NoAnimationDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(modifier = modifier.fillMaxSize()) {
            // 半透明遮罩：点击关闭
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.32f))
                    .clickable(interactionSource = noRipple, indication = null, onClick = onDismiss),
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.card)
                    .border(1.dp, colors.border, shape)
                    // 吞掉面板上的点击，避免穿透到遮罩
                    .clickable(interactionSource = noRipple, indication = null, onClick = {})
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(colors.border),
                )
                if (title != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.foreground,
                    )
                }
                Spacer(Modifier.height(12.dp))
                content()
            }
        }
    }
}

/** 菜单定位：与锚点右对齐；下方放不下时改到上方。 */
private object MenuPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = (anchorBounds.right - popupContentSize.width)
            .coerceIn(0, maxOf(0, windowSize.width - popupContentSize.width))
        val below = anchorBounds.bottom + 4
        val above = anchorBounds.top - popupContentSize.height - 4
        val y = if (below + popupContentSize.height <= windowSize.height) below else maxOf(above, 0)
        return IntOffset(x, y)
    }
}

/** 下拉菜单：卡片底色 + 细边框，直接出现，没有缩放动画。 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val shape = RoundedCornerShape(8.dp)
    Popup(
        popupPositionProvider = MenuPositionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 180.dp, max = 280.dp)
                .clip(shape)
                .background(palette.card)
                .border(1.dp, palette.border, shape)
                .padding(vertical = 4.dp),
            content = content,
        )
    }
}

@Composable
fun AppDropdownItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    destructive: Boolean = false,
) {
    val colors = palette
    val tint = if (destructive) colors.destructive else colors.foreground
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (destructive) tint else colors.mutedForeground,
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = tint)
    }
}

/** 轻量提示：屏幕底部的一条主色文字条，停留后直接消失。 */
@Stable
class ToastHostState(private val scope: CoroutineScope) {
    var message by mutableStateOf<String?>(null)
        private set

    private var job: Job? = null

    /**
     * 显示一条提示，到时间自动消失；新的提示会顶掉上一条。
     *
     * 计时挂在应用根节点的 [scope] 上，不依赖调用方：调用方通常随页面一起销毁
     * （比如保存成功后立刻返回列表），挂在它上面提示就永远留在屏幕上了。
     */
    fun show(text: String, durationMs: Long = 2600) {
        job?.cancel()
        message = text
        job = scope.launch {
            delay(durationMs)
            message = null
        }
    }
}

val LocalToast = staticCompositionLocalOf<ToastHostState> {
    error("没有提供 ToastHostState")
}

@Composable
fun AppToastHost(state: ToastHostState, modifier: Modifier = Modifier) {
    val text = state.message ?: return
    val colors = palette
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 80.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.primaryForeground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(colors.primary)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
fun AppLoading(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            modifier = Modifier.size(22.dp),
            strokeWidth = 2.dp,
            color = palette.mutedForeground,
        )
    }
}

@Composable
fun AppEmptyState(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val colors = palette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxSize().padding(32.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Icon(icon, null, Modifier.size(28.dp), tint = colors.mutedForeground)
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = colors.foreground)
        if (description != null) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

@Composable
fun AppErrorState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize().padding(32.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.destructive,
            textAlign = TextAlign.Center,
        )
        if (onRetry != null) {
            AppButton(onClick = onRetry, text = "重试", variant = ButtonVariant.Outline, size = ButtonSize.Sm)
        }
    }
}

/** 行内的加载指示：用于按钮旁、列表底部。 */
@Composable
fun InlineLoading(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier = modifier.size(16.dp),
        strokeWidth = 2.dp,
        color = palette.mutedForeground,
    )
}
