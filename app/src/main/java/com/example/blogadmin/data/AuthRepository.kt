package com.example.blogadmin.data

import com.example.blogadmin.core.model.LoginRequest
import com.example.blogadmin.core.model.SiteInfo
import com.example.blogadmin.core.network.attempt
import com.example.blogadmin.core.network.requireData
import com.example.blogadmin.core.session.SessionStore

class AuthRepository(private val api: BlogApi, private val session: SessionStore) {

    /** 读取公开的站点资料，用来在登录页显示站点名称。 */
    suspend fun site(): SiteInfo = api.site().requireData()

    suspend fun login(username: String, password: String) {
        val result = api.login(LoginRequest(username, password)).requireData()
        session.signIn(result)
    }

    /**
     * 退出登录。接口调用只是尽力而为：后端的登出接口目前只认 Cookie，
     * 真正生效的是清掉本地保存的 token。
     */
    suspend fun logout() {
        attempt { api.logout() }
        session.signOut()
    }
}
