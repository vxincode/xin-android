package com.example.blogadmin.core.session

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.blogadmin.BuildConfig
import com.example.blogadmin.core.model.LoginResult
import com.example.blogadmin.core.model.UserInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.Executors

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/** 当前会话。 */
data class SessionState(
    val token: String = "",
    /** 过期时间（毫秒时间戳），由登录时返回的 expiresIn 算出 */
    val expiresAt: Long = 0L,
    val user: UserInfo? = null,
) {
    val isLoggedIn: Boolean get() = token.isNotEmpty() && expiresAt > System.currentTimeMillis()
}

class SessionStore(private val context: Context) {

    /** 专用客户端：站点地址内置在应用里（BuildConfig.SITE_URL），登录页不需要填写。 */
    val baseUrl: String = BuildConfig.SITE_URL

    private val cipher = TokenCipher()
    private val json = Json { ignoreUnknownKeys = true }

    /** 单线程写盘，保证多次写入按发生顺序落盘。 */
    private val persistScope = CoroutineScope(
        SupervisorJob() + Executors.newSingleThreadExecutor().asCoroutineDispatcher(),
    )

    private val _state = MutableStateFlow<SessionState?>(null)

    /** null 表示磁盘上的会话还没读出来，界面此时显示启动页。 */
    val state: StateFlow<SessionState?> = _state.asStateFlow()

    /** 拦截器需要同步读取：载入完成前按未登录处理。 */
    val snapshot: SessionState get() = _state.value ?: SessionState()

    private val _expired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** 登录失效或主动退出时发出，根界面收到后回到登录页。 */
    val expired: SharedFlow<Unit> = _expired.asSharedFlow()

    /** 应用启动时调用一次：把磁盘上的会话读进内存。 */
    suspend fun load() {
        val prefs = runCatching { context.sessionDataStore.data.first() }.getOrNull()
        if (prefs == null) {
            _state.value = SessionState()
            return
        }
        val token = prefs[TOKEN]?.let { cipher.open(it) }.orEmpty()
        val user = prefs[USER]?.let { raw -> runCatching { json.decodeFromString<UserInfo>(raw) }.getOrNull() }
        _state.value = SessionState(
            token = token,
            expiresAt = prefs[EXPIRES_AT] ?: 0L,
            user = user,
        )
    }

    fun signIn(result: LoginResult) {
        _state.value = SessionState(
            token = result.token,
            expiresAt = System.currentTimeMillis() + result.expiresIn * 1000,
            user = result.user,
        )
        persist()
    }

    fun signOut() {
        _state.value = snapshot.copy(token = "", expiresAt = 0L, user = null)
        persist()
    }

    /** 收到 401：清掉本地会话并通知界面。 */
    fun onUnauthorized() {
        signOut()
        _expired.tryEmit(Unit)
    }

    private fun persist() {
        val current = snapshot
        persistScope.launch {
            context.sessionDataStore.edit { prefs ->
                prefs[EXPIRES_AT] = current.expiresAt
                val user = current.user
                if (user != null) prefs[USER] = json.encodeToString(user) else prefs.remove(USER)
                if (current.token.isNotEmpty()) {
                    prefs[TOKEN] = cipher.seal(current.token)
                } else {
                    prefs.remove(TOKEN)
                }
            }
        }
    }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER = stringPreferencesKey("user")
    }
}
