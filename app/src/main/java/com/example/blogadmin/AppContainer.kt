package com.example.blogadmin

import android.content.Context
import com.example.blogadmin.core.draft.DraftStore
import com.example.blogadmin.core.network.ApiClient
import com.example.blogadmin.core.session.SessionStore
import com.example.blogadmin.core.util.ImageCompressor
import com.example.blogadmin.data.AuthRepository
import com.example.blogadmin.data.CategoryRepository
import com.example.blogadmin.data.LinkRepository
import com.example.blogadmin.data.MediaRepository
import com.example.blogadmin.data.MessageRepository
import com.example.blogadmin.data.MomentRepository
import com.example.blogadmin.data.OpsRepository
import com.example.blogadmin.data.PostRepository
import com.example.blogadmin.data.StatsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * 手工依赖容器：应用里只有这一处创建各个单例。
 * 项目规模不大，没有引入 Hilt，省掉注解处理器与额外的构建配置。
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    /** 应用级作用域：启动时的会话载入等不依赖界面的任务。 */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val session = SessionStore(appContext)
    val drafts = DraftStore(appContext)

    private val apiClient = ApiClient(
        session = session,
        onUnauthorized = session::onUnauthorized,
        enableLogging = BuildConfig.DEBUG,
    )
    private val api = apiClient.api

    private val images = ImageCompressor(appContext)

    val authRepository = AuthRepository(api, session)
    val postRepository = PostRepository(api)
    val momentRepository = MomentRepository(api)
    val mediaRepository = MediaRepository(api, images)
    val statsRepository = StatsRepository(api)
    val opsRepository = OpsRepository(api)
    val messageRepository = MessageRepository(api)
    val linkRepository = LinkRepository(api)
    val categoryRepository = CategoryRepository(api)

    /** 预览用的排版样式，从 assets 读一次后常驻内存。 */
    val typesetCss: String by lazy {
        appContext.assets.open("typeset.css").bufferedReader().use { it.readText() }
    }
}
