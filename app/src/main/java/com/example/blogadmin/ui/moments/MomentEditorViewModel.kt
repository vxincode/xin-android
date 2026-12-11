package com.example.blogadmin.ui.moments

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.blogadmin.core.draft.Draft
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.draft.MomentDraftPayload
import com.example.blogadmin.core.model.Moment
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.toUserMessage
import com.example.blogadmin.data.MediaRepository
import com.example.blogadmin.data.MomentRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/**
 * 说说的创建 / 更新请求体。
 *
 * 发布时间为 null 时整个字段都不传：后端的 `createdAt` 只接受字符串或缺省，
 * 传 `null` 会被参数校验拦下（新建时服务端会取当前时间，更新时不改动）。
 */
internal fun buildMomentBody(
    content: String,
    images: List<String>,
    location: String,
    mood: String,
    pinned: Boolean,
    createdAt: Instant?,
): JsonObject = buildJsonObject {
    put("content", content)
    put("images", JsonArray(images.map { JsonPrimitive(it) }))
    put("location", location)
    put("mood", mood)
    put("pinned", pinned)
    if (createdAt != null) put("createdAt", createdAt.toString())
}

class MomentEditorViewModel(
    private val momentId: Int,
    private val moments: MomentRepository,
    private val media: MediaRepository,
    private val drafts: DraftStore,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val loadError: String = "",
        val content: String = "",
        val images: List<String> = emptyList(),
        val location: String = "",
        val mood: String = "",
        val pinned: Boolean = false,
        val createdAt: Instant? = null,
        /** 有未提交的改动：用来决定是否写草稿、离开时是否提醒 */
        val dirty: Boolean = false,
        val saving: Boolean = false,
        val uploading: Boolean = false,
        /** 恢复了本地草稿时，草稿的保存时间 */
        val restoredDraftAt: Long? = null,
    )

    sealed interface Event {
        data class Message(val text: String) : Event

        /** 保存成功，界面可以返回列表 */
        data object Saved : Event
    }

    val isNew: Boolean = momentId < 0

    private val draftKey = if (isNew) "moment:new" else "moment:$momentId"
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** 载入时看到的服务端版本：判断草稿是否过期、发布时间是否改过。 */
    private var original: Moment? = null
    private var draftJob: Job? = null

    init {
        load()
    }

    /** 载入服务端内容；有新鲜的本地草稿时恢复草稿。 */
    fun load() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, loadError = "") }
            val draft = drafts.get(draftKey)
            val restored = draft?.let { decodeDraft(it) }
            val empty = UiState(loading = false)

            if (isNew) {
                _state.value = if (restored != null) {
                    empty.applyPayload(restored).copy(restoredDraftAt = draft?.updatedAt, dirty = true)
                } else {
                    empty
                }
                return@launch
            }

            attempt { moments.get(momentId) }
                .onSuccess { moment ->
                    original = moment
                    val serverPayload = moment.toPayload()
                    // 草稿只在服务端版本没变过、且内容确实不同时才恢复
                    val fresh = draft != null && draft.baseUpdatedAt == moment.updatedAt.toString()
                    if (fresh && restored != null && restored != serverPayload) {
                        _state.value = empty.applyPayload(restored)
                            .copy(restoredDraftAt = draft?.updatedAt, dirty = true)
                    } else {
                        if (draft != null) drafts.remove(draftKey)
                        _state.value = empty.applyPayload(serverPayload)
                    }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, loadError = error.toUserMessage()) }
                }
        }
    }

    /** 丢弃本地草稿，回到服务端版本（新建则回到空白）。 */
    fun discardDraft() {
        viewModelScope.launch {
            drafts.remove(draftKey)
            val moment = original
            _state.value = if (moment != null) {
                UiState(loading = false).applyPayload(moment.toPayload())
            } else {
                UiState(loading = false)
            }
        }
    }

    fun onContentChange(value: String) = edit { it.copy(content = value) }

    fun onLocationChange(value: String) = edit { it.copy(location = value) }

    fun onMoodChange(value: String) = edit { it.copy(mood = value) }

    fun onPinnedChange(value: Boolean) = edit { it.copy(pinned = value) }

    fun onCreatedAtChange(value: Instant?) = edit { it.copy(createdAt = value) }

    fun removeImage(url: String) = edit { it.copy(images = it.images - url) }

    /** 依次上传选中的图片；超过 9 张的部分直接忽略。 */
    fun addImages(uris: List<Uri>) {
        val room = MAX_IMAGES - _state.value.images.size
        if (room <= 0) {
            _events.trySend(Event.Message("最多 $MAX_IMAGES 张图片"))
            return
        }
        if (_state.value.uploading) return

        viewModelScope.launch {
            _state.update { it.copy(uploading = true) }
            var failed = 0
            uris.take(room).forEach { uri ->
                attempt { media.upload(uri) }
                    .onSuccess { result ->
                        _state.update { it.copy(images = it.images + result.url, dirty = true) }
                    }
                    .onFailure { error ->
                        failed += 1
                        _events.send(Event.Message("图片上传失败：${error.toUserMessage()}"))
                    }
            }
            _state.update { it.copy(uploading = false) }
            if (failed == 0) _events.send(Event.Message("图片已上传"))
            scheduleDraftSave()
        }
    }

    /** 用地址添加一张图片（http(s) 地址或站内路径）。 */
    fun addImageUrl(raw: String) {
        val url = raw.trim()
        if (url.isEmpty()) return
        val valid = (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("/")) &&
            url.length <= 300
        if (!valid) {
            _events.trySend(Event.Message("请填写 http(s) 开头的地址或站内路径"))
            return
        }
        if (_state.value.images.size >= MAX_IMAGES) {
            _events.trySend(Event.Message("最多 $MAX_IMAGES 张图片"))
            return
        }
        if (_state.value.images.contains(url)) {
            _events.trySend(Event.Message("这张图片已经在列表里"))
            return
        }
        edit { it.copy(images = it.images + url) }
    }

    fun save() {
        val current = _state.value
        if (current.saving) return
        val problem = validate(current)
        if (problem != null) {
            _events.trySend(Event.Message(problem))
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val body = buildBody(current)
            attempt { if (isNew) moments.create(body) else moments.update(momentId, body) }
                .onSuccess { saved ->
                    original = saved
                    _state.update {
                        it.copy(
                            saving = false,
                            dirty = false,
                            restoredDraftAt = null,
                            createdAt = saved.createdAt,
                        )
                    }
                    drafts.removeAsync(draftKey)
                    _events.send(Event.Message(if (isNew) "说说已发布" else "说说已更新"))
                    _events.send(Event.Saved)
                }
                .onFailure { error ->
                    _state.update { it.copy(saving = false) }
                    _events.send(Event.Message("保存失败：${error.toUserMessage()}"))
                }
        }
    }

    /** 离开编辑器前把未提交的改动写进本地草稿（不等待落盘）。 */
    fun saveDraftNow() {
        val current = _state.value
        if (!current.dirty || current.saving) return
        drafts.putAsync(
            Draft(
                key = draftKey,
                type = "moment",
                targetId = momentId.takeIf { it >= 0 },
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

    private fun validate(state: UiState): String? = when {
        state.content.isBlank() -> "请填写内容"
        state.content.trim().length > 2000 -> "内容不能超过 2000 字"
        state.images.size > MAX_IMAGES -> "最多 $MAX_IMAGES 张图片"
        state.location.trim().length > 60 -> "位置不能超过 60 字"
        state.mood.trim().length > 20 -> "心情不能超过 20 字"
        else -> null
    }

    /**
     * 请求体。发布时间只在有值、且（新建或用户改过）时才传：
     * 没选时间就不传，由服务端取当前时间；没改过也不传，保留服务端已有的值。
     * 注意不能传 null —— 后端的 createdAt 只接受字符串或不传。
     */
    private fun buildBody(state: UiState): JsonObject {
        val createdAt = state.createdAt?.takeIf { isNew || it != original?.createdAt }
        return buildMomentBody(
            content = state.content.trim(),
            images = state.images,
            location = state.location.trim(),
            mood = state.mood.trim(),
            pinned = state.pinned,
            createdAt = createdAt,
        )
    }

    private fun decodeDraft(draft: Draft): MomentDraftPayload? =
        runCatching { json.decodeFromString<MomentDraftPayload>(draft.payload) }.getOrNull()

    private fun Moment.toPayload() = MomentDraftPayload(
        content = content,
        images = images,
        location = location,
        mood = mood,
        pinned = pinned,
        createdAt = createdAt.toString(),
    )

    private fun UiState.toPayload() = MomentDraftPayload(
        content = content,
        images = images,
        location = location,
        mood = mood,
        pinned = pinned,
        createdAt = createdAt?.toString(),
    )

    private fun UiState.applyPayload(payload: MomentDraftPayload) = copy(
        content = payload.content,
        images = payload.images,
        location = payload.location,
        mood = payload.mood,
        pinned = payload.pinned,
        createdAt = payload.createdAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
    )

    private companion object {
        const val MAX_IMAGES = 9
    }
}
