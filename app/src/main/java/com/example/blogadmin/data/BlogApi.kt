package com.example.blogadmin.data

import com.example.blogadmin.core.model.AiSummaryResult
import com.example.blogadmin.core.model.BackupCreated
import com.example.blogadmin.core.model.BackupList
import com.example.blogadmin.core.model.CacheClearResult
import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.model.DashboardStats
import com.example.blogadmin.core.model.HealthProbe
import com.example.blogadmin.core.model.LogEntry
import com.example.blogadmin.core.model.LoginRequest
import com.example.blogadmin.core.model.LoginResult
import com.example.blogadmin.core.model.LinkItem
import com.example.blogadmin.core.model.MediaItem
import com.example.blogadmin.core.model.MeResult
import com.example.blogadmin.core.model.MessageItem
import com.example.blogadmin.core.model.MessageReply
import com.example.blogadmin.core.model.Moment
import com.example.blogadmin.core.model.OpsSettings
import com.example.blogadmin.core.model.Paged
import com.example.blogadmin.core.model.PostDetail
import com.example.blogadmin.core.model.PostSummary
import com.example.blogadmin.core.model.PreviewResult
import com.example.blogadmin.core.model.SiteInfo
import com.example.blogadmin.core.model.SuccessResult
import com.example.blogadmin.core.model.SystemStatus
import com.example.blogadmin.core.model.UploadResult
import com.example.blogadmin.core.network.ApiEnvelope
import kotlinx.serialization.json.JsonObject
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 后端接口。
 *
 * 返回类型是统一的响应包 `ApiEnvelope<T>`：转换器按响应包解码，
 * EnvelopeCallAdapter 负责把失败转成 ApiException，业务数据用 `requireData()` 取出。
 * 路径相对于站点根目录；真正的站点地址由 BaseUrlInterceptor 替换。
 *
 * 新建与修改的请求体用 JsonObject 手工组装：PATCH 里「没传的字段不动」，
 * 需要清空某个字段时显式写 null。
 */
interface BlogApi {

    // 公开
    @GET("api/v1/site")
    suspend fun site(): ApiEnvelope<SiteInfo>

    // 会话
    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginRequest): ApiEnvelope<LoginResult>

    @GET("api/v1/auth/me")
    suspend fun me(): ApiEnvelope<MeResult>

    @POST("api/v1/auth/logout")
    suspend fun logout(): ApiEnvelope<SuccessResult>

    // 概览
    @GET("api/v1/admin/stats")
    suspend fun stats(): ApiEnvelope<DashboardStats>

    // 文章
    @GET("api/v1/admin/posts")
    suspend fun posts(
        @Query("status") status: String?,
        @Query("category") category: String?,
        @Query("q") query: String?,
        @Query("sort") sort: String?,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
    ): ApiEnvelope<Paged<PostSummary>>

    @GET("api/v1/admin/posts/{id}")
    suspend fun post(@Path("id") id: Int): ApiEnvelope<PostDetail>

    @POST("api/v1/admin/posts")
    suspend fun createPost(@Body body: JsonObject): ApiEnvelope<PostDetail>

    @PATCH("api/v1/admin/posts/{id}")
    suspend fun updatePost(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<PostDetail>

    @DELETE("api/v1/admin/posts/{id}")
    suspend fun deletePost(@Path("id") id: Int): ApiEnvelope<SuccessResult>

    @POST("api/v1/admin/posts/{id}/summary")
    suspend fun regenerateSummary(@Path("id") id: Int): ApiEnvelope<AiSummaryResult>

    @POST("api/v1/admin/preview")
    suspend fun preview(@Body body: JsonObject): ApiEnvelope<PreviewResult>

    // 说说
    @GET("api/v1/admin/moments")
    suspend fun moments(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
    ): ApiEnvelope<Paged<Moment>>

    @POST("api/v1/admin/moments")
    suspend fun createMoment(@Body body: JsonObject): ApiEnvelope<Moment>

    @PATCH("api/v1/admin/moments/{id}")
    suspend fun updateMoment(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<Moment>

    @DELETE("api/v1/admin/moments/{id}")
    suspend fun deleteMoment(@Path("id") id: Int): ApiEnvelope<SuccessResult>

    // 分类与媒体
    @GET("api/v1/admin/categories")
    suspend fun categories(): ApiEnvelope<List<Category>>

    @GET("api/v1/admin/media")
    suspend fun media(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
        @Query("q") query: String?,
        @Query("storage") storage: String?,
    ): ApiEnvelope<Paged<MediaItem>>

    @Multipart
    @POST("api/v1/admin/upload")
    suspend fun upload(@Part file: MultipartBody.Part): ApiEnvelope<UploadResult>

    // 留言
    @GET("api/v1/admin/messages")
    suspend fun messages(
        @Query("status") status: String?,
        @Query("scope") scope: String,
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
    ): ApiEnvelope<Paged<MessageItem>>

    @PATCH("api/v1/admin/messages/{id}")
    suspend fun updateMessageStatus(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<MessageReply>

    @DELETE("api/v1/admin/messages/{id}")
    suspend fun deleteMessage(@Path("id") id: Int): ApiEnvelope<SuccessResult>

    @POST("api/v1/admin/messages/{id}/reply")
    suspend fun replyMessage(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<MessageReply>

    // 友链
    @GET("api/v1/admin/links")
    suspend fun links(@Query("status") status: String?): ApiEnvelope<List<LinkItem>>

    @POST("api/v1/admin/links")
    suspend fun createLink(@Body body: JsonObject): ApiEnvelope<LinkItem>

    @PATCH("api/v1/admin/links/{id}")
    suspend fun updateLink(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<LinkItem>

    @DELETE("api/v1/admin/links/{id}")
    suspend fun deleteLink(@Path("id") id: Int): ApiEnvelope<SuccessResult>

    // 分类
    @POST("api/v1/admin/categories")
    suspend fun createCategory(@Body body: JsonObject): ApiEnvelope<Category>

    @PATCH("api/v1/admin/categories/{id}")
    suspend fun updateCategory(@Path("id") id: Int, @Body body: JsonObject): ApiEnvelope<Category>

    @DELETE("api/v1/admin/categories/{id}")
    suspend fun deleteCategory(@Path("id") id: Int): ApiEnvelope<SuccessResult>

    // 运维与探针
    /** 公开的健康探针 */
    @GET("api/v1/health")
    suspend fun health(): ApiEnvelope<HealthProbe>

    @GET("api/v1/admin/ops/status")
    suspend fun opsStatus(): ApiEnvelope<SystemStatus>

    @GET("api/v1/admin/ops/logs")
    suspend fun opsLogs(
        @Query("page") page: Int,
        @Query("pageSize") pageSize: Int,
        @Query("category") category: String?,
        @Query("level") level: String?,
        @Query("q") query: String?,
    ): ApiEnvelope<Paged<LogEntry>>

    @GET("api/v1/admin/ops/backups")
    suspend fun backups(): ApiEnvelope<BackupList>

    @POST("api/v1/admin/ops/backups")
    suspend fun createBackup(): ApiEnvelope<BackupCreated>

    @POST("api/v1/admin/ops/cache")
    suspend fun clearCache(@Body body: JsonObject): ApiEnvelope<CacheClearResult>

    @GET("api/v1/admin/ops/settings")
    suspend fun opsSettings(): ApiEnvelope<OpsSettings>
}
