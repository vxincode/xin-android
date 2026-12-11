package com.example.blogadmin

import android.app.Application
import kotlinx.coroutines.launch

class BlogAdminApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 会话从磁盘异步读出，读完之前界面显示启动页，不阻塞主线程
        container.scope.launch { container.session.load() }
    }
}
