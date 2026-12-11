package com.example.blogadmin.ui.posts

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.Check
import com.composables.icons.lucide.Lucide
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.core.util.ContentImage
import com.example.blogadmin.core.util.ContentImages
import com.example.blogadmin.data.MediaRepository
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppListItem
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.AppSheet
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.ButtonVariant
import com.example.blogadmin.ui.components.DateTimePicker
import com.example.blogadmin.ui.components.ImageSourceDialog
import com.example.blogadmin.ui.components.LeaveEditorDialog
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.RemoteImage
import com.example.blogadmin.ui.components.TagEditor
import com.example.blogadmin.ui.components.appViewModel
import com.example.blogadmin.ui.components.newCameraUri
import com.example.blogadmin.ui.media.MediaPickerDialog
import com.example.blogadmin.ui.media.MediaPickerViewModel
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette
import com.mohamedrejeb.richeditor.model.rememberRichTextState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** 元信息面板。 */
enum class MetaSheet { Category, Tags, Summary, Cover }

private enum class ImageTarget { Content, Cover }

@Composable
fun PostEditorScreen(
    viewModel: PostEditorViewModel,
    mediaRepository: MediaRepository,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val richState = rememberRichTextState()
    // 上一次同步给 ViewModel 的富文本，用来区分「灌入内容」与「用户编辑」
    val baseline = remember { mutableStateOf<AnnotatedString?>(null) }
    val toast = LocalToast.current
    val context = LocalContext.current
    val colors = palette

    var sheet by remember { mutableStateOf<MetaSheet?>(null) }
    var imageTarget by remember { mutableStateOf(ImageTarget.Content) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showMediaPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var showConflict by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkText by rememberSaveable { mutableStateOf("") }
    var linkUrl by rememberSaveable { mutableStateOf("") }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    // 载入完成后把 Markdown 灌进富文本编辑器（图片换成占位文字，见 ContentImages）
    LaunchedEffect(state.loading) {
        if (state.loading) return@LaunchedEffect
        val (text, images) = ContentImages.tokenize(state.content)
        richState.setMarkdown(text)
        viewModel.setContentImages(images)
        baseline.value = richState.annotatedString
    }

    // 编辑器配色跟随主题
    LaunchedEffect(colors) {
        richState.config.linkColor = colors.foreground
        richState.config.codeSpanColor = colors.foreground
        richState.config.codeSpanBackgroundColor = colors.muted
        richState.config.codeSpanStrokeColor = colors.border
    }

    // 富文本变化：防抖后把 Markdown 同步给 ViewModel（草稿与保存都用它）
    LaunchedEffect(Unit) {
        snapshotFlow { richState.annotatedString }
            .collectLatest { current ->
                if (current == baseline.value) return@collectLatest
                baseline.value = current
                delay(700)
                if (viewModel.state.value.mode == EditorMode.Rich) {
                    viewModel.onContentChange(ContentImages.restore(richState.toMarkdown(), viewModel.state.value.images))
                }
            }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is PostEditorViewModel.Event.Message -> toast.show(event.text)
                PostEditorViewModel.Event.Saved -> onBack()
                PostEditorViewModel.Event.Conflict -> showConflict = true
                is PostEditorViewModel.Event.InsertImage -> {
                    if (viewModel.state.value.mode == EditorMode.Rich) {
                        // 富文本编辑器不支持图片：插入占位文字，导出时还原成 Markdown
                        val index = viewModel.addContentImage(event.name, event.url)
                        richState.insertMarkdownAfterSelection("\n${ContentImages.token(index)}\n")
                    } else {
                        val snippet = ContentImage.markdown(event.name, event.url).raw
                        viewModel.onContentChange("${viewModel.state.value.content}\n\n$snippet\n")
                    }
                }
            }
        }
    }

    val handleImage: (Uri) -> Unit = { uri ->
        when (imageTarget) {
            ImageTarget.Content -> viewModel.insertImage(uri)
            ImageTarget.Cover -> viewModel.uploadCover(uri)
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(handleImage)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) cameraUri?.let(handleImage)
    }
    val startCamera: () -> Unit = {
        val uri = runCatching { newCameraUri(context) }.getOrNull()
        if (uri == null) {
            toast.show("无法创建照片文件")
        } else {
            cameraUri = uri
            runCatching { takePhoto.launch(uri) }
                .onFailure { toast.show("无法打开相机") }
        }
    }

    val switchMode: (EditorMode) -> Unit = { mode ->
        val current = viewModel.state.value.mode
        when {
            current == EditorMode.Rich && mode != EditorMode.Rich ->
                viewModel.onContentChange(ContentImages.restore(richState.toMarkdown(), viewModel.state.value.images))

            mode == EditorMode.Rich && current != EditorMode.Rich -> {
                val (text, images) = ContentImages.tokenize(viewModel.state.value.content)
                richState.setMarkdown(text)
                viewModel.setContentImages(images)
                baseline.value = richState.annotatedString
            }
        }
        viewModel.setMode(mode)
    }

    val currentContent: () -> String = {
        if (viewModel.state.value.mode == EditorMode.Rich) {
            ContentImages.restore(richState.toMarkdown(), viewModel.state.value.images)
        } else {
            viewModel.state.value.content
        }
    }

    val leave: () -> Unit = {
        viewModel.saveDraftNow()
        onBack()
    }

    BackHandler(enabled = state.dirty) { showLeaveConfirm = true }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = if (viewModel.isNew) "写文章" else "编辑文章",
                onBack = { if (state.dirty) showLeaveConfirm = true else leave() },
                actions = {
                    AppButton(
                        onClick = { viewModel.save(false, currentContent()) },
                        text = "草稿",
                        variant = ButtonVariant.Ghost,
                        size = ButtonSize.Sm,
                        enabled = !state.saving && !state.loading,
                    )
                    Spacer(Modifier.size(4.dp))
                    AppButton(
                        onClick = { viewModel.save(true, currentContent()) },
                        text = "发布",
                        size = ButtonSize.Sm,
                        enabled = !state.saving && !state.loading,
                        loading = state.saving,
                    )
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize().imePadding()) {
            when {
                state.loading -> AppLoading(Modifier.weight(1f))
                state.loadError.isNotEmpty() -> AppErrorState(
                    message = state.loadError,
                    modifier = Modifier.weight(1f),
                    onRetry = viewModel::load,
                )

                state.mode == EditorMode.Preview -> PreviewPane(
                    state = state,
                    css = viewModel.typesetCss,
                    baseUrl = BuildConfig.SITE_URL,
                    onModeChange = switchMode,
                    modifier = Modifier.weight(1f),
                )

                else -> EditorPane(
                    state = state,
                    viewModel = viewModel,
                    richState = richState,
                    baseUrl = BuildConfig.SITE_URL,
                    onModeChange = switchMode,
                    onOpenSheet = { sheet = it },
                    onPickImage = {
                        imageTarget = ImageTarget.Content
                        showSourcePicker = true
                    },
                    onPickLink = { showLinkDialog = true },
                    onTogglePinned = { viewModel.onPinnedChange(!state.pinned) },
                    onPickDate = { showDatePicker = true },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    // ---------- 元信息面板 ----------
    when (sheet) {
        MetaSheet.Category -> AppSheet(onDismiss = { sheet = null }, title = "分类") {
            val options = listOf<Pair<Int?, String>>(null to "无分类") +
                state.categories.map { it.id to it.name }
            options.forEach { (id, name) ->
                val selected = id == state.categoryId
                AppListItem(
                    title = name,
                    onClick = {
                        viewModel.onCategoryChange(id)
                        sheet = null
                    },
                    trailing = if (selected) {
                        { Icon(Lucide.Check, null, Modifier.size(16.dp), tint = colors.foreground) }
                    } else {
                        null
                    },
                )
            }
        }

        MetaSheet.Tags -> AppSheet(onDismiss = { sheet = null }, title = "标签") {
            TagEditor(
                tags = state.tags,
                input = state.tagInput,
                onInputChange = viewModel::onTagInputChange,
                onCommit = { viewModel.commitTag(state.tagInput) },
                onRemove = viewModel::removeTag,
            )
        }

        MetaSheet.Summary -> AppSheet(onDismiss = { sheet = null }, title = "摘要与链接") {
            AppTextField(
                value = state.excerpt,
                onValueChange = viewModel::onExcerptChange,
                label = "摘要",
                placeholder = "留空则自动从正文提取",
                singleLine = false,
                minLines = 3,
            )
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = state.slug,
                onValueChange = viewModel::onSlugChange,
                label = "链接别名（slug）",
                placeholder = "留空自动生成",
            )
            if (!viewModel.isNew) {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "AI 摘要",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.aiSummary.ifBlank { "还没有生成" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.aiSummary.isBlank()) colors.mutedForeground else colors.foreground,
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppButton(
                        onClick = viewModel::regenerateSummary,
                        text = "重新生成",
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Sm,
                        enabled = !state.saving,
                    )
                    Spacer(Modifier.width(8.dp))
                    if (state.aiSummaryModel.isNotEmpty()) {
                        Text(
                            text = if (state.aiSummaryModel == "local") "当前为本地摘要" else "模型 ${state.aiSummaryModel}",
                            style = MonoSmall,
                            color = colors.mutedForeground,
                        )
                    }
                }
            }
        }

        MetaSheet.Cover -> AppSheet(onDismiss = { sheet = null }, title = "封面") {
            AppTextField(
                value = state.cover,
                onValueChange = viewModel::onCoverChange,
                placeholder = "图片地址，或点下方上传",
                singleLine = true,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    onClick = {
                        imageTarget = ImageTarget.Cover
                        showSourcePicker = true
                    },
                    text = "上传或选择",
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                    enabled = !state.uploading,
                )
                if (state.cover.isNotEmpty()) {
                    AppButton(
                        onClick = { viewModel.onCoverChange("") },
                        text = "清除",
                        variant = ButtonVariant.Ghost,
                        size = ButtonSize.Sm,
                    )
                }
            }
            if (state.cover.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                RemoteImage(
                    url = state.cover,
                    baseUrl = BuildConfig.SITE_URL,
                    contentDescription = "封面预览",
                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(6.dp)),
                )
            }
        }

        null -> Unit
    }

    // ---------- 图片、链接、时间 ----------
    if (showSourcePicker) {
        ImageSourceDialog(
            onAlbum = {
                showSourcePicker = false
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onCamera = {
                showSourcePicker = false
                startCamera()
            },
            onLibrary = {
                showSourcePicker = false
                showMediaPicker = true
            },
            onDismiss = { showSourcePicker = false },
        )
    }

    if (showMediaPicker) {
        val pickerViewModel = appViewModel(key = "media-picker") { MediaPickerViewModel(mediaRepository) }
        MediaPickerDialog(
            viewModel = pickerViewModel,
            baseUrl = BuildConfig.SITE_URL,
            title = if (imageTarget == ImageTarget.Cover) "选择封面" else "从媒体库插入图片",
            onPick = { item ->
                showMediaPicker = false
                when (imageTarget) {
                    ImageTarget.Content -> viewModel.insertMedia(item.url, item.name.ifBlank { item.key })
                    ImageTarget.Cover -> viewModel.pickCover(item.url)
                }
            },
            onDismiss = { showMediaPicker = false },
        )
    }

    if (showLinkDialog) {
        AppDialog(
            title = "插入链接",
            onDismiss = { showLinkDialog = false },
            confirmText = "插入",
            onConfirm = {
                val url = linkUrl.trim()
                if (url.isNotEmpty()) {
                    if (richState.selection.collapsed) {
                        richState.addLink(text = linkText.ifBlank { url }, url = url)
                    } else {
                        richState.addLinkToSelection(url)
                    }
                }
                linkText = ""
                linkUrl = ""
                showLinkDialog = false
            },
        ) {
            if (richState.selection.collapsed) {
                AppTextField(
                    value = linkText,
                    onValueChange = { linkText = it },
                    label = "文字",
                    singleLine = true,
                )
                Spacer(Modifier.height(10.dp))
            } else {
                Text(
                    text = "将给选中的文字加上链接。",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedForeground,
                )
                Spacer(Modifier.height(10.dp))
            }
            AppTextField(
                value = linkUrl,
                onValueChange = { linkUrl = it },
                label = "链接",
                placeholder = "https://",
                singleLine = true,
            )
        }
    }

    if (showDatePicker) {
        DateTimePicker(
            initial = state.publishedAt,
            onConfirm = {
                viewModel.onPublishedAtChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    if (showLeaveConfirm) {
        LeaveEditorDialog(
            onLeave = {
                showLeaveConfirm = false
                leave()
            },
            onDismiss = { showLeaveConfirm = false },
        )
    }

    if (showConflict) {
        AppDialog(
            title = "文章已被修改",
            onDismiss = { showConflict = false },
            confirmText = "覆盖",
            onConfirm = {
                showConflict = false
                viewModel.confirmOverwrite()
            },
            dismissText = "重新载入",
            onSecondary = {
                showConflict = false
                viewModel.reload()
            },
        ) {
            Text(
                text = "这篇文章在别处被修改过。覆盖会丢掉对方的改动，重新载入会丢掉你在这里的改动。",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
            )
        }
    }
}
