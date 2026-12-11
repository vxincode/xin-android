package com.example.blogadmin.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.blogadmin.ui.theme.palette

/** 对应博客 shadcn/ui 按钮的几种变体。 */
enum class ButtonVariant { Default, Secondary, Outline, Ghost, Destructive }

enum class ButtonSize { Default, Sm, Lg, Icon }

private val buttonShape = RoundedCornerShape(6.dp)

/**
 * 博客风格的按钮：细边框、6dp 圆角、14sp 中等字重。
 * 高度与内边距对齐 shadcn/ui：h-9 / h-8 / h-10。
 */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    variant: ButtonVariant = ButtonVariant.Default,
    size: ButtonSize = ButtonSize.Default,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val colors = palette
    val interactive = enabled && !loading
    // 禁用时用灰底灰字：标签始终清晰可读，不靠整体半透明（那样黑底白字会糊成一片）
    val background = when {
        !interactive -> when (variant) {
            ButtonVariant.Outline, ButtonVariant.Ghost -> Color.Transparent
            else -> colors.muted
        }

        variant == ButtonVariant.Default -> colors.primary
        variant == ButtonVariant.Secondary -> colors.secondary
        variant == ButtonVariant.Outline -> colors.background
        variant == ButtonVariant.Ghost -> Color.Transparent
        else -> colors.destructive
    }
    val foreground = when {
        !interactive -> colors.mutedForeground
        variant == ButtonVariant.Default -> colors.primaryForeground
        variant == ButtonVariant.Secondary -> colors.secondaryForeground
        variant == ButtonVariant.Outline || variant == ButtonVariant.Ghost -> colors.foreground
        else -> colors.destructiveForeground
    }
    val borderColor = when {
        variant == ButtonVariant.Outline -> colors.border
        !interactive && variant == ButtonVariant.Destructive -> colors.border
        else -> Color.Transparent
    }

    val height = when (size) {
        ButtonSize.Default, ButtonSize.Icon -> 36.dp
        ButtonSize.Sm -> 32.dp
        ButtonSize.Lg -> 40.dp
    }
    val horizontalPadding = when (size) {
        ButtonSize.Default -> 16.dp
        ButtonSize.Sm -> 12.dp
        ButtonSize.Lg -> 24.dp
        ButtonSize.Icon -> 0.dp
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(height)
            .defaultMinSize(minWidth = height)
            .clip(buttonShape)
            .background(
                if (pressed && variant == ButtonVariant.Ghost && interactive) colors.muted else background,
            )
            .border(1.dp, borderColor, buttonShape)
            .clickable(
                enabled = interactive,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = horizontalPadding),
        ) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = foreground,
                )

                leadingIcon != null -> Icon(leadingIcon, null, Modifier.size(16.dp), tint = foreground)
            }
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = foreground,
                    maxLines = 1,
                )
            }
            if (trailingIcon != null && !loading) {
                Icon(trailingIcon, null, Modifier.size(16.dp), tint = foreground)
            }
        }
    }
}

/** 纯图标按钮（ghost）：顶栏、列表行尾与工具栏都用它。 */
@Composable
fun AppIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    enabled: Boolean = true,
    tint: Color = palette.foreground,
    selected: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(size)
            .clip(buttonShape)
            .background(
                when {
                    selected -> palette.muted
                    pressed -> palette.muted
                    else -> Color.Transparent
                },
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
        )
    }
}

/** 悬浮按钮：12dp 圆角的主色方块，可带文字。 */
@Composable
fun AppFab(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
) {
    val colors = palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.primary)
            .clickable(onClick = onClick)
            .padding(horizontal = if (text == null) 14.dp else 18.dp),
    ) {
        Icon(icon, contentDescription, Modifier.size(20.dp), tint = colors.primaryForeground)
        if (text != null) {
            Text(text, style = MaterialTheme.typography.labelLarge, color = colors.primaryForeground)
        }
    }
}
