package com.example.blogadmin.ui.posts

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.draft.Draft
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.draft.PostDraftPayload
import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.model.PostDetail
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.core.util.ContentImage
import com.example.blogadmin.data.MediaRepository
import com.example.blogadmin.data.PostRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/** 编辑器的三种模式：富文本、Markdown 源码、服务端预览。 */
enum class EditorMode { Rich, Source, Preview }

class PostEditorViewModel(
    private val postId: Int,
    private val posts: PostRepository,
    private val media: MediaRepository,
    private val drafts: DraftStore,
    val typesetCss: String,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val loadError: String = "",
        val title: String = "",
        val slug: String = "",
        val excerpt: String = "",
        val cover: String = "",
        val categoryId: Int? = null,
        val tags: List<String> = emptyList(),
        val tagInput: String = "",
        /** Markdown 源文：富文本模式下由编辑器同步过来 */
        val content: String = "",
        /** 富文本模式下的图片占位表：占位文字「〔图片 N〕」里的 N 是这张表的下标 */
        val images: List<ContentImage> = emptyList(),
        val mode: EditorMode = EditorMode.Rich,
        val pinned: Boolean = false,
        val publishedAt: Instant? = null,
        val categories: List<Category> = emptyList(),
        /** 有未提交的改动：用来决定是否写草稿、离开时是否提醒 */
        val dirty: Boolean = false,
        val saving: Boolean = false,
        val uploading: Boolean = false,
        val previewLoading: Boolean = false,
        val previewHtml: String = "",
        val wordCount: Int = 0,
        val readingTime: Int = 0,
        val tocSize: Int = 0,
        /** 服务端保存的 AI 摘要及其模型（local 表示本地兜底） */
        val aiSummary: String = "",
        val aiSummaryModel: String = "",
        /** 恢复了本地草稿时，草稿的保存时间 */
        val restoredDraftAt: Long? = null,
    )

    sealed interface Event {
        data class Message(val text: String) : Event

        /** 保存成功，界面可以返回列表 */
        data object Saved : Event

        /** 服务端版本在别处被改过，询问覆盖还是重新载入 */
        data object Conflict : Event

        /** 上传或选中的图片：在光标处插入 Markdown */
        data class InsertImage(val name: String, val url: String) : Event
    }

    val isNew: Boolean = postId < 0

    private val draftKey = if (isNew) "post:new" else "post:$postId"
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** 载入时看到的服务端版本：判断草稿是否过期、保存时是否已被别人改过。 */
    private var original: PostDetail? = null
    private var pendingPublish: Boolean? = null
    private var pendingContent: String? = null

    private var draftJob: Job? = null
    private var previewJob: Job? = null

    init {
        load()
    }

    /** 载入分类与服务端内容；有新鲜的本地草稿时恢复草稿。 */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, loadError = "") }
            val categories = attempt { posts.categories() }.getOrElse { emptyList() }
            val draft = drafts.get(draftKey)
            val restored = draft?.let { decodeDraft(it) }
            val empty = UiState(loading = false, categories = categories)

            if (isNew) {
                _state.value = if (restored != null) {
                    empty.applyPayload(restored).copy(restoredDraftAt = draft?.updatedAt, dirty = true)
                } else {
                    empty
                }
                return@launch
            }

            attempt { posts.get(postId) }
                .onSuccess { post ->
                    original = post
                    val serverPayload = post.toPayload()
                    // 草稿只在服务端版本没变过、且内容确实不同时才恢复
                    val fresh = draft != null && draft.baseUpdatedAt == post.updatedAt.toString()
                    val base = empty.copy(aiSummary = post.aiSummary, aiSummaryModel = post.aiSummaryModel)
                    if (fresh && restored != null && restored != serverPayload) {
                        _state.value = base.applyPayload(restored)
                            .copy(restoredDraftAt = draft?.updatedAt, dirty = true)
                    } else {
                        if (draft != null) drafts.remove(draftKey)
                        _state.value = base.applyPayload(serverPayload)
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, loadError = error.toUserMessage()) }
                }
        }
    }

    /** 丢弃本地草稿，回到服务端版本（新建文章则回到空白）。 */
    fun discardDraft() {
        viewModelScope.launch {
            drafts.remove(draftKey)
            val categories = _state.value.categories
            val post = original
            // 先置为载入中：界面据此把新的正文重新灌进编辑器
            _state.update { it.copy(loading = true) }
            _state.value = if (post != null) {
                UiState(loading = false, categories = categories).applyPayload(post.toPayload())
            } else {
                UiState(loading = false, categories = categories)
            }
        }
    }

    /** 冲突时选择「重新载入」：丢掉本地改动，拉最新的服务端版本。 */
    fun reload() {
        viewModelScope.launch {
            drafts.remove(draftKey)
            original = null
            load()
        }
    }

    fun onTitleChange(value: String) = edit { it.copy(title = value) }

    fun onSlugChange(value: String) = edit { it.copy(slug = value) }

    fun onExcerptChange(value: String) = edit { it.copy(excerpt = value) }

    fun onCoverChange(value: String) = edit { it.copy(cover = value) }

    fun onCategoryChange(value: Int?) = edit { it.copy(categoryId = value) }

    fun onPinnedChange(value: Boolean) = edit { it.copy(pinned = value) }

    fun onPublishedAtChange(value: Instant?) = edit { it.copy(publishedAt = value) }

    /** 正文变化：富文本模式下由编辑器同步 Markdown 过来，源码模式下直接输入。 */
    fun onContentChange(value: String) {
        if (value == _state.value.content) return
        edit { it.copy(content = value) }
    }

    /** 富文本模式：记录正文里的图片占位表（把 Markdown 灌进编辑器时由界面调用）。 */
    fun setContentImages(images: List<ContentImage>) {
        _state.update { it.copy(images = images) }
    }

    /** 富文本模式：新插入一张图片，返回它的占位下标。 */
    fun addContentImage(name: String, url: String): Int {
        val index = _state.value.images.size
        _state.update { it.copy(images = it.images + ContentImage.markdown(name, url)) }
        return index
    }

    fun onTagInputChange(value: String) {
        val parts = value.split(',', '，')
        if (parts.size > 1) {
            parts.drop(1).forEach { commitTag(it) }
            _state.update { it.copy(tagInput = parts.first()) }
            return
        }
        _state.update { it.copy(tagInput = value) }
    }

    fun commitTag(raw: String) {
        val value = raw.trim().removeSuffix(",").removeSuffix("，").trim()
        if (value.isEmpty()) return
        _state.update { current ->
            if (current.tags.contains(value) || current.tags.size >= MAX_TAGS) {
                current
            } else {
                current.copy(tags = current.tags + value, tagInput = "", dirty = true)
            }
        }
        scheduleDraftSave()
    }

    fun removeTag(tag: String) = edit { it.copy(tags = it.tags - tag) }

    /** 切换模式。进入预览时请求服务端渲染。 */
    fun setMode(mode: EditorMode) {
        _state.update { it.copy(mode = mode) }
        if (mode == EditorMode.Preview) schedulePreview()
    }

    /** 上传一张图片，并通知界面在光标处插入。 */
    fun insertImage(uri: Uri) {
        if (_state.value.uploading) return
        viewModelScope.launch {
            _state.update { it.copy(uploading = true) }
            val name = media.displayName(uri)
            attempt { media.upload(uri) }
                .onSuccess { result ->
                    _state.update { it.copy(uploading = false) }
                    _events.send(Event.InsertImage(name ?: result.name, result.url))
                }
                .onFailure { error ->
                    _state.update { it.copy(uploading = false) }
                    _events.send(Event.Message("图片上传失败：${error.toUserMessage()}"))
                }
        }
    }

    /** 插入媒体库里已有的图片。 */
    fun insertMedia(url: String, name: String) {
        _events.trySend(Event.InsertImage(name, url))
    }

    fun uploadCover(uri: Uri) {
        if (_state.value.uploading) return
        viewModelScope.launch {
            _state.update { it.copy(uploading = true) }
            attempt { media.upload(uri) }
                .onSuccess { result ->
                    _state.update { it.copy(uploading = false, cover = result.url, dirty = true) }
                    scheduleDraftSave()
                    _events.send(Event.Message("封面已上传"))
                }
                .onFailure { error ->
                    _state.update { it.copy(uploading = false) }
                    _events.send(Event.Message("封面上传失败：${error.toUserMessage()}"))
                }
        }
    }

    fun pickCover(url: String) = edit { it.copy(cover = url) }

    /** 手动重新生成 AI 摘要（同步返回，可能要等几秒到几十秒）。 */
    fun regenerateSummary() {
        if (isNew || _state.value.saving) return
        viewModelScope.launch {
            attempt { posts.regenerateSummary(postId) }
                .onSuccess { result ->
                    _state.update {
                        it.copy(aiSummary = result.aiSummary, aiSummaryModel = result.aiSummaryModel)
                    }
                    _events.send(Event.Message(summaryMessage(result.aiSummaryModel)))
                }
                .onFailure { _events.send(Event.Message(it.toUserMessage())) }
        }
    }

    /**
     * 保存。publish 为 true 表示「保存并发布」，false 表示「存为草稿」。
     * content 由界面传入富文本编辑器当前的 Markdown；不传则用状态里的内容。
     * 编辑已有文章时，保存前先比对服务端的更新时间，避免覆盖别的设备上的改动。
     */
    fun save(publish: Boolean, content: String? = null, force: Boolean = false) {
        val current = _state.value
        if (current.saving) return
        val problem = validate(current)
        if (problem != null) {
            _events.trySend(Event.Message(problem))
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(saving = true) }

            if (!isNew && !force) {
                val latest = attempt { posts.get(postId) }.getOrNull()
                val known = original
                if (latest != null && known != null && latest.updatedAt != known.updatedAt) {
                    _state.update { it.copy(saving = false) }
                    pendingPublish = publish
                    pendingContent = content
                    _events.send(Event.Conflict)
                    return@launch
                }
            }

            val body = buildBody(publish, content ?: _state.value.content)
            attempt { if (isNew) posts.create(body) else posts.update(postId, body) }
                .onSuccess { saved ->
                    original = saved
                    _state.update {
                        it.copy(
                            saving = false,
                            dirty = false,
                            restoredDraftAt = null,
                            publishedAt = saved.publishedAt ?: it.publishedAt,
                        )
                    }
                    drafts.removeAsync(draftKey)
                    _events.send(Event.Message(if (publish) "文章已发布" else "文章已保存"))
                    _events.send(Event.Saved)
                }
                .onFailure { error ->
                    _state.update { it.copy(saving = false) }
                    _events.send(Event.Message("保存失败：${error.toUserMessage()}"))
                }
        }
    }

    /** 冲突时选择「覆盖」：用本地内容再保存一次。 */
    fun confirmOverwrite() {
        val publish = pendingPublish ?: return
        val content = pendingContent
        pendingPublish = null
        pendingContent = null
        save(publish, content, force = true)
    }

    /** 离开编辑器前把未提交的改动写进本地草稿（不等待落盘）。 */
    fun saveDraftNow() {
        val current = _state.value
        if (!current.dirty || current.saving) return
        drafts.putAsync(
            Draft(
                key = draftKey,
                type = "post",
                targetId = postId.takeIf { it >= 0 },
                baseUpdatedAt = original?.updatedAt?.toString(),
                payload = json.encodeToString(current.toPayload()),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    private fun edit(block: (UiState) -> UiState) {
        _state.update { block(it.copy(dirty = true)) }
        scheduleDraftSave()
    }

    private fun scheduleDraftSave() {
        draftJob?.cancel()
        draftJob = viewModelScope.launch {
            delay(800)
            saveDraftNow()
        }
    }

    private fun schedulePreview() {
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            delay(300)
            val content = _state.value.content
            _state.update { it.copy(previewLoading = true) }
            attempt { posts.preview(content) }
                .onSuccess { result ->
                    _state.update {
                        it.copy(
                            previewLoading = false,
                            previewHtml = result.html,
                            wordCount = result.wordCount,
                            readingTime = result.readingTime,
                            tocSize = result.toc.size,
                        )
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(previewLoading = false) }
                    _events.send(Event.Message("预览失败：${error.toUserMessage()}"))
                }
        }
    }

    private fun validate(state: UiState): String? = when {
        state.title.isBlank() -> "请填写标题"
        state.title.trim().length > 200 -> "标题不能超过 200 字"
        state.slug.trim().length > 120 -> "链接别名不能超过 120 字"
        state.excerpt.trim().length > 500 -> "摘要不能超过 500 字"
        state.cover.trim().length > 300 -> "封面地址不能超过 300 字"
        state.tags.size > MAX_TAGS -> "最多 $MAX_TAGS 个标签"
        state.tags.any { it.length > 40 } -> "单个标签不能超过 40 字"
        else -> null
    }

    /**
     * 请求体。标签是整体替换，所以总是回传全部标签；
     * 发布时间只在新建或用户改过时才传，没改就不传，保留服务端已有的值。
     */
    private fun buildBody(publish: Boolean, content: String): JsonObject {
        val current = _state.value
        val status = if (publish) PostStatus.Published else PostStatus.Draft
        return buildJsonObject {
            put("title", current.title.trim())
            put("slug", current.slug.trim())
            put("excerpt", current.excerpt.trim())
            put("cover", current.cover.trim())
            put("categoryId", current.categoryId?.let { JsonPrimitive(it) } ?: JsonNull)
            put("tags", JsonArray(current.tags.map { JsonPrimitive(it) }))
            put("content", content)
            put("pinned", current.pinned)
            put("status", status.wire)
            if (isNew || current.publishedAt != original?.publishedAt) {
                put("publishedAt", current.publishedAt?.let { JsonPrimitive(it.toString()) } ?: JsonNull)
            }
        }
    }

    private fun decodeDraft(draft: Draft): PostDraftPayload? =
        runCatching { json.decodeFromString<PostDraftPayload>(draft.payload) }.getOrNull()

    private fun PostDetail.toPayload() = PostDraftPayload(
        title = title,
        slug = slug,
        excerpt = excerpt,
        cover = cover,
        categoryId = categoryId,
        tags = tags.map { it.name },
        content = content,
        pinned = pinned,
        publishedAt = publishedAt?.toString(),
    )

    private fun UiState.toPayload() = PostDraftPayload(
        title = title,
        slug = slug,
        excerpt = excerpt,
        cover = cover,
        categoryId = categoryId,
        tags = tags,
        content = content,
        pinned = pinned,
        publishedAt = publishedAt?.toString(),
    )

    private fun UiState.applyPayload(payload: PostDraftPayload) = copy(
        title = payload.title,
        slug = payload.slug,
        excerpt = payload.excerpt,
        cover = payload.cover,
        categoryId = payload.categoryId,
        tags = payload.tags,
        content = payload.content,
        // 含代码块、表格或 HTML 的文章先用源码模式打开，避免富文本重写这些结构
        mode = if (payload.content.needsSourceMode()) EditorMode.Source else EditorMode.Rich,
        pinned = payload.pinned,
        publishedAt = payload.publishedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    )

    private companion object {
        const val MAX_TAGS = 10
    }
}

/** 这些结构富文本编辑器不能表达，默认用源码模式打开。 */
internal fun String.needsSourceMode(): Boolean =
    contains("```") || contains("<table") || contains("| ---") || contains("<details")
