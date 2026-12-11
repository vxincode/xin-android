package com.example.blogadmin.core.draft

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.concurrent.Executors

private val Context.draftDataStore: DataStore<Preferences> by preferencesDataStore(name = "drafts")

/**
 * 本地草稿：写了一半、还没提交到服务端的内容。
 *
 * key 形如 "post:new" / "post:42" / "moment:new" / "moment:7"。
 * baseUpdatedAt 是载入时看到的服务端更新时间，用来判断草稿是否已经过期。
 */
@Serializable
data class Draft(
    val key: String,
    val type: String,
    val targetId: Int? = null,
    val baseUpdatedAt: String? = null,
    val payload: String,
    val updatedAt: Long,
)

/**
 * 草稿数量很少（每个文章、说说最多一条），直接用 DataStore 存一份 JSON 列表，
 * 省掉 Room 与注解处理器。
 */
class DraftStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    /** 单线程写盘：离开编辑器时写入的草稿不依赖 ViewModel 的生命周期。 */
    private val scope = CoroutineScope(
        SupervisorJob() + Executors.newSingleThreadExecutor().asCoroutineDispatcher(),
    )

    val drafts: Flow<List<Draft>> = context.draftDataStore.data
        .map { prefs -> decode(prefs[DRAFTS]) }
        .catch { error -> if (error is IOException) emit(emptyList()) else throw error }

    suspend fun get(key: String): Draft? = drafts.first().firstOrNull { it.key == key }

    suspend fun put(draft: Draft) {
        context.draftDataStore.edit { prefs ->
            val current = decode(prefs[DRAFTS]).filterNot { it.key == draft.key }
            prefs[DRAFTS] = encode(current + draft)
        }
    }

    suspend fun remove(key: String) {
        context.draftDataStore.edit { prefs ->
            prefs[DRAFTS] = encode(decode(prefs[DRAFTS]).filterNot { it.key == key })
        }
    }

    suspend fun clear() {
        context.draftDataStore.edit { it.remove(DRAFTS) }
    }

    /** 不等待写盘完成：用于编辑器里防抖保存、离开页面时立刻落盘。 */
    fun putAsync(draft: Draft) {
        scope.launch { put(draft) }
    }

    fun removeAsync(key: String) {
        scope.launch { remove(key) }
    }

    private fun decode(raw: String?): List<Draft> =
        raw?.let { runCatching { json.decodeFromString<List<Draft>>(it) }.getOrNull() }.orEmpty()

    private fun encode(list: List<Draft>): String = json.encodeToString(list)

    private companion object {
        val DRAFTS = stringPreferencesKey("drafts")
    }
}
