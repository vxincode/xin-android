package com.example.blogadmin.ui.moments

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.lucide.Camera
import com.composables.icons.lucide.Images
import com.composables.icons.lucide.ImagePlus
import com.composables.icons.lucide.Link2
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.X
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.core.util.formatDateTime
import com.example.blogadmin.data.MediaRepository
import com.example.blogadmin.ui.components.AppBorderlessField
import com.example.blogadmin.ui.components.AppButton
import com.example.blogadmin.ui.components.AppChip
import com.example.blogadmin.ui.components.AppDialog
import com.example.blogadmin.ui.components.AppErrorState
import com.example.blogadmin.ui.components.AppIconButton
import com.example.blogadmin.ui.components.AppLoading
import com.example.blogadmin.ui.components.AppScaffold
import com.example.blogadmin.ui.components.AppSwitch
import com.example.blogadmin.ui.components.AppTextField
import com.example.blogadmin.ui.components.AppTopBar
import com.example.blogadmin.ui.components.ButtonSize
import com.example.blogadmin.ui.components.DateTimePicker
import com.example.blogadmin.ui.components.DraftBanner
import com.example.blogadmin.ui.components.ImageSourceDialog
import com.example.blogadmin.ui.components.InlineLoading
import com.example.blogadmin.ui.components.LeaveEditorDialog
import com.example.blogadmin.ui.components.LocalToast
import com.example.blogadmin.ui.components.RemoteImage
import com.example.blogadmin.ui.components.appViewModel
import com.example.blogadmin.ui.components.newCameraUri
import com.example.blogadmin.ui.media.MediaPickerDialog
import com.example.blogadmin.ui.media.MediaPickerViewModel
import com.example.blogadmin.ui.theme.MonoSmall
import com.example.blogadmin.ui.theme.palette

private const val MAX_IMAGES = 9
private const val MAX_CONTENT = 2000

private val moodPresets = listOf("开心", "平静", "充实", "疲惫", "期待")

@Composable
fun MomentEditorScreen(
    viewModel: MomentEditorViewModel,
    mediaRepository: MediaRepository,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val toast = LocalToast.current
    val context = LocalContext.current
    val colors = palette

    var showSourcePicker by remember { mutableStateOf(false) }
    var showMediaPicker by remember { mutableStateOf(false) }
    var showUrlDialog by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }
    var urlInput by rememberSaveable { mutableStateOf("") }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is MomentEditorViewModel.Event.Message -> toast.show(event.text)
                MomentEditorViewModel.Event.Saved -> onBack()
            }
        }
    }

    val pickImages = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_IMAGES),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.addImages(uris)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) cameraUri?.let { viewModel.addImages(listOf(it)) }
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

    val leave: () -> Unit = {
        viewModel.saveDraftNow()
        onBack()
    }

    BackHandler(enabled = state.dirty) { showLeaveConfirm = true }

    AppScaffold(
        topBar = {
            AppTopBar(
                title = if (viewModel.isNew) "发说说" else "编辑说说",
                onBack = { if (state.dirty) showLeaveConfirm = true else leave() },
                actions = {
                    AppButton(
                        onClick = viewModel::save,
                        text = if (viewModel.isNew) "发布" else "保存",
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

                else -> Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                ) {
                    state.restoredDraftAt?.let { restoredAt ->
                        DraftBanner(updatedAt = restoredAt, onDiscard = viewModel::discardDraft)
                    }

                    AppBorderlessField(
                        value = state.content,
                        onValueChange = viewModel::onContentChange,
                        placeholder = "今天想说点什么…",
                        minLines = 6,
                    )
                    Text(
                        text = "${state.content.length} / $MAX_CONTENT",
                        style = MonoSmall,
                        color = if (state.content.length > MAX_CONTENT) colors.destructive else colors.mutedForeground,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // 图片
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "图片 ${state.images.size} / $MAX_IMAGES",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.uploading) InlineLoading()
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.images.forEach { url ->
                            ImageThumb(
                                url = url,
                                onRemove = { viewModel.removeImage(url) },
                            )
                        }
                        if (state.images.size < MAX_IMAGES) {
                            AddImageTile(onClick = { showSourcePicker = true })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppChip(
                            text = "相册",
                            icon = Lucide.ImagePlus,
                            selected = false,
                            onClick = {
                                pickImages.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        AppChip(text = "拍照", icon = Lucide.Camera, selected = false, onClick = startCamera)
                        AppChip(text = "链接", icon = Lucide.Link2, selected = false, onClick = { showUrlDialog = true })
                    }

                    // 位置与心情
                    AppTextField(
                        value = state.location,
                        onValueChange = viewModel::onLocationChange,
                        label = "位置",
                        placeholder = "例如：上海",
                    )
                    AppTextField(
                        value = state.mood,
                        onValueChange = viewModel::onMoodChange,
                        label = "心情",
                        placeholder = "例如：开心",
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        moodPresets.forEach { preset ->
                            AppChip(
                                text = preset,
                                selected = state.mood == preset,
                                onClick = { viewModel.onMoodChange(preset) },
                            )
                        }
                    }

                    // 置顶与发布时间
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "置顶",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.foreground,
                            modifier = Modifier.weight(1f),
                        )
                        AppSwitch(checked = state.pinned, onCheckedChange = viewModel::onPinnedChange)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "发布时间：${state.createdAt.formatDateTime()}",
                            style = MonoSmall,
                            color = colors.mutedForeground,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            onClick = { showDatePicker = true },
                            text = "设置",
                            variant = com.example.blogadmin.ui.components.ButtonVariant.Ghost,
                            size = ButtonSize.Sm,
                        )
                        if (state.createdAt != null) {
                            AppButton(
                                onClick = { viewModel.onCreatedAtChange(null) },
                                text = "清除",
                                variant = com.example.blogadmin.ui.components.ButtonVariant.Ghost,
                                size = ButtonSize.Sm,
                            )
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (showSourcePicker) {
        ImageSourceDialog(
            onAlbum = {
                showSourcePicker = false
                pickImages.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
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
            title = "选择说说图片",
            onPick = { item ->
                showMediaPicker = false
                viewModel.addImageUrl(item.url)
            },
            onDismiss = { showMediaPicker = false },
        )
    }

    if (showUrlDialog) {
        AppDialog(
            title = "用地址添加图片",
            onDismiss = { showUrlDialog = false },
            confirmText = "添加",
            onConfirm = {
                viewModel.addImageUrl(urlInput)
                urlInput = ""
                showUrlDialog = false
            },
        ) {
            AppTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                placeholder = "https://… 或 /api/uploads/…",
                singleLine = true,
            )
        }
    }

    if (showDatePicker) {
        DateTimePicker(
            initial = state.createdAt,
            onConfirm = {
                viewModel.onCreatedAtChange(it)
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
}

@Composable
private fun ImageThumb(url: String, onRemove: () -> Unit) {
    val colors = palette
    Box(modifier = Modifier.size(96.dp)) {
        RemoteImage(
            url = url,
            baseUrl = BuildConfig.SITE_URL,
            contentDescription = null,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)),
        )
        AppIconButton(
            icon = Lucide.X,
            contentDescription = "移除图片",
            onClick = onRemove,
            size = 24.dp,
            iconSize = 14.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(colors.card, CircleShape)
                .border(1.dp, colors.border, CircleShape),
        )
    }
}

@Composable
private fun AddImageTile(onClick: () -> Unit) {
    val colors = palette
    val shape = RoundedCornerShape(6.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(96.dp)
            .clip(shape)
            .border(1.dp, colors.border, shape)
            .clickable(onClick = onClick),
    ) {
        Icon(Lucide.Images, "添加图片", Modifier.size(20.dp), tint = colors.mutedForeground)
    }
}
