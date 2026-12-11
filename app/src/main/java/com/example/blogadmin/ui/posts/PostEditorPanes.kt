package com.example.blogadmin.ui.posts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.Bold
import com.composables.icons.lucide.Calendar
import com.composables.icons.lucide.Code
import com.composables.icons.lucide.FileText
import com.composables.icons.lucide.Folder
import com.composables.icons.lucide.Heading2
import com.composables.icons.lucide.Heading3
import com.composables.icons.lucide.Image
import com.composables.icons.lucide.Italic
import com.composables.icons.lucide.Link2
import com.composables.icons.lucide.List
import com.composables.icons.lucide.ListOrdered
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Pin
import com.composables.icons.lucide.Strikethrough
import com.composables.icons.lucide.Tag
import com.example.blogadmin.core.util.ContentImages
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.ui.components.AppBorderlessField
import com.example.blogadmin.ui.components.AppChip
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppSegmented
import com.example.blogadmin.ui.components.DraftBanner
import com.example.blogadmin.ui.components.HintRow
import com.example.blogadmin.ui.components.HtmlWebView
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.RemoteImage
import com.example.blogadmin.ui.theme.GeistMono
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import com.mohamedrejeb.richeditor.model.RichTextState
import com.mohamedrejeb.richeditor.ui.BasicRichTextEditor

private val h2Style = androidx.compose.ui.text.SpanStyle(fontSize = 1.5.em, fontWeight = FontWeight.Bold)
private val h3Style = androidx.compose.ui.text.SpanStyle(fontSize = 1.17.em, fontWeight = FontWeight.Bold)
private val boldStyle = androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)
private val italicStyle = androidx.compose.ui.text.SpanStyle(fontStyle = FontStyle.Italic)
private val strikeStyle = androidx.compose.ui.text.SpanStyle(textDecoration = TextDecoration.LineThrough)

/** 写作区：标题、元信息 chips、模式切换，以及富文本 / 源码编辑器。 */
@Composable
fun EditorPane(
    state: PostEditorViewModel.UiState,
    viewModel: PostEditorViewModel,
    richState: RichTextState,
    baseUrl: String,
    onModeChange: (EditorMode) -> Unit,
    onOpenSheet: (MetaSheet) -> Unit,
    onPickImage: () -> Unit,
    onPickLink: () -> Unit,
    onTogglePinned: () -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        state.restoredDraftAt?.let { restoredAt ->
            DraftBanner(
                updatedAt = restoredAt,
                onDiscard = viewModel::discardDraft,
                modifier = Modifier.padding(top = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(12.dp))
        AppBorderlessField(
            value = state.title,
            onValueChange = viewModel::onTitleChange,
            placeholder = "标题",
            textStyle = MaterialTheme.typography.headlineSmall,
            singleLine = true,
        )

        Spacer(Modifier.height(10.dp))
        MetaChips(
            state = state,
            onOpenSheet = onOpenSheet,
            onTogglePinned = onTogglePinned,
            onPickDate = onPickDate,
        )

        Spacer(Modifier.height(14.dp))
        AppSegmented(
            options = EditorMode.entries.toList(),
            selected = state.mode,
            label = {
                when (it) {
                    EditorMode.Rich -> "富文本"
                    EditorMode.Source -> "源码"
                    EditorMode.Preview -> "预览"
                }
            },
            onSelect = onModeChange,
        )
        Spacer(Modifier.height(10.dp))

        when (state.mode) {
            EditorMode.Rich -> {
                RichToolbar(
                    richState = richState,
                    enabled = !state.uploading && !state.saving,
                    onImage = onPickImage,
                    onLink = onPickLink,
                )
                if (state.uploading) {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        InlineLoading()
                        Spacer(Modifier.height(0.dp))
                        Text(
                            text = "  图片上传中…",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                BasicRichTextEditor(
                    state = richState,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = colors.foreground,
                        lineHeight = 28.sp,
                    ),
                    cursorBrush = SolidColor(colors.foreground),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp),
                    decorationBox = { inner ->
                        Box {
                            if (richState.annotatedString.text.isEmpty()) {
                                Text(
                                    text = "开始写正文…",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.mutedForeground,
                                )
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(10.dp))
                HintRow(
                    icon = Lucide.Code,
                    text = "图片在正文里显示为「〔图片 N〕」，保存时自动还原；代码块、表格等结构请切到「源码」编辑。",
                )
            }

            EditorMode.Source -> {
                AppBorderlessField(
                    value = state.content,
                    onValueChange = viewModel::onContentChange,
                    placeholder = "用 Markdown 写正文…",
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = GeistMono,
                        lineHeight = 24.sp,
                    ),
                    minLines = 18,
                )
            }

            EditorMode.Preview -> Unit
        }

        // 正文里的图片：富文本编辑器本身画不出来（见 ContentImages），这里给出缩略图
        val images = remember(state.content) { ContentImages.extract(state.content) }
        if (images.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text(
                text = "正文图片 · ${images.size} 张",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            ) {
                images.forEach { image ->
                    RemoteImage(
                        url = image.url,
                        baseUrl = baseUrl,
                        contentDescription = null,
                        modifier = Modifier.size(96.dp).clip(RoundedCornerShape(6.dp)),
                    )
                }
            }
        }
        Spacer(Modifier.height(64.dp))
    }
}

/** 预览：服务端渲染的 HTML，与线上排版一致。 */
@Composable
fun PreviewPane(
    state: PostEditorViewModel.UiState,
    css: String,
    baseUrl: String,
    onModeChange: (EditorMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = palette
    Column(modifier = modifier.fillMaxSize()) {
        AppSegmented(
            options = EditorMode.entries.toList(),
            selected = state.mode,
            label = {
                when (it) {
                    EditorMode.Rich -> "富文本"
                    EditorMode.Source -> "源码"
                    EditorMode.Preview -> "预览"
                }
            },
            onSelect = onModeChange,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            Text(
                text = "字数 ${state.wordCount} · 约 ${state.readingTime} 分钟 · 目录 ${state.tocSize} 节",
                style = MonoSmall,
                color = colors.mutedForeground,
                modifier = Modifier.weight(1f),
            )
            if (state.previewLoading) InlineLoading()
        }
        HtmlWebView(
            html = state.previewHtml,
            css = css,
            baseUrl = baseUrl,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 富文本工具栏：标题、粗斜体、删除线、行内代码、列表、链接、图片。 */
@Composable
private fun RichToolbar(
    richState: RichTextState,
    enabled: Boolean,
    onImage: () -> Unit,
    onLink: () -> Unit,
) {
    val current = richState.currentSpanStyle
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        AppIconButton(
            icon = Lucide.Heading2,
            contentDescription = "二级标题",
            onClick = { richState.toggleSpanStyle(h2Style) },
            enabled = enabled,
            selected = current.fontSize == h2Style.fontSize && current.fontWeight == FontWeight.Bold,
        )
        AppIconButton(
            icon = Lucide.Heading3,
            contentDescription = "三级标题",
            onClick = { richState.toggleSpanStyle(h3Style) },
            enabled = enabled,
            selected = current.fontSize == h3Style.fontSize && current.fontWeight == FontWeight.Bold,
        )
        AppIconButton(
            icon = Lucide.Bold,
            contentDescription = "粗体",
            onClick = { richState.toggleSpanStyle(boldStyle) },
            enabled = enabled,
            selected = current.fontWeight == FontWeight.Bold,
        )
        AppIconButton(
            icon = Lucide.Italic,
            contentDescription = "斜体",
            onClick = { richState.toggleSpanStyle(italicStyle) },
            enabled = enabled,
            selected = current.fontStyle == FontStyle.Italic,
        )
        AppIconButton(
            icon = Lucide.Strikethrough,
            contentDescription = "删除线",
            onClick = { richState.toggleSpanStyle(strikeStyle) },
            enabled = enabled,
            selected = current.textDecoration == TextDecoration.LineThrough,
        )
        AppIconButton(
            icon = Lucide.Code,
            contentDescription = "行内代码",
            onClick = { richState.toggleCodeSpan() },
            enabled = enabled,
            selected = richState.isCodeSpan,
        )
        AppIconButton(
            icon = Lucide.List,
            contentDescription = "无序列表",
            onClick = { richState.toggleUnorderedList() },
            enabled = enabled,
            selected = richState.isUnorderedList,
        )
        AppIconButton(
            icon = Lucide.ListOrdered,
            contentDescription = "有序列表",
            onClick = { richState.toggleOrderedList() },
            enabled = enabled,
            selected = richState.isOrderedList,
        )
        AppIconButton(
            icon = Lucide.Link2,
            contentDescription = "链接",
            onClick = onLink,
            enabled = enabled,
        )
        AppIconButton(
            icon = Lucide.Image,
            contentDescription = "图片",
            onClick = onImage,
            enabled = enabled,
        )
    }
}

/** 元信息：分类、标签、摘要、封面、发布时间、置顶。 */
@Composable
private fun MetaChips(
    state: PostEditorViewModel.UiState,
    onOpenSheet: (MetaSheet) -> Unit,
    onTogglePinned: () -> Unit,
    onPickDate: () -> Unit,
) {
    val category = state.categories.firstOrNull { it.id == state.categoryId }
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
    ) {
        AppChip(
            text = category?.name ?: "分类",
            icon = Lucide.Folder,
            selected = category != null,
            onClick = { onOpenSheet(MetaSheet.Category) },
        )
        AppChip(
            text = if (state.tags.isEmpty()) "标签" else "${state.tags.size} 个标签",
            icon = Lucide.Tag,
            selected = state.tags.isNotEmpty(),
            onClick = { onOpenSheet(MetaSheet.Tags) },
        )
        AppChip(
            text = "摘要",
            icon = Lucide.FileText,
            selected = state.excerpt.isNotEmpty(),
            onClick = { onOpenSheet(MetaSheet.Summary) },
        )
        AppChip(
            text = "封面",
            icon = Lucide.Image,
            selected = state.cover.isNotEmpty(),
            onClick = { onOpenSheet(MetaSheet.Cover) },
        )
        AppChip(
            text = state.publishedAt?.formatDateTime() ?: "发布时间",
            icon = Lucide.Calendar,
            selected = state.publishedAt != null,
            onClick = onPickDate,
        )
        AppChip(
            text = "置顶",
            icon = Lucide.Pin,
            selected = state.pinned,
            onClick = onTogglePinned,
        )
    }
}

/** 写作区里的小图标按钮统一尺寸。 */
@Composable
fun EditorIconSpacer() {
    Spacer(Modifier.size(4.dp))
}

/** 给 ColumnScope 用的空内容占位。 */
@Composable
fun ColumnScope.EmptySlot() {
    Spacer(Modifier.height(0.dp))
}
