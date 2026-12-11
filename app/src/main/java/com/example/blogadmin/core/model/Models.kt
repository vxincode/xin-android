@file:UseSerializers(InstantSerializer::class)

package com.example.blogadmin.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

@Serializable
enum class PostStatus {
    @SerialName("draft")
    Draft,

    @SerialName("published")
    Published;

    /** 传给接口时用的字符串 */
    val wire: String get() = name.lowercase()
}

@Serializable
data class TagLite(val id: Int, val name: String, val slug: String)

@Serializable
data class CategoryLite(val id: Int, val name: String, val slug: String)

@Serializable
data class TocItem(val id: String, val text: String, val level: Int)

/** 文章列表项：不含正文。 */
@Serializable
data class PostSummary(
    val id: Int,
    val title: String,
    val slug: String,
    val excerpt: String = "",
    val cover: String = "",
    val categoryId: Int? = null,
    val status: PostStatus,
    val pinned: Boolean = false,
    val views: Int = 0,
    val wordCount: Int = 0,
    val readingTime: Int = 1,
    val aiSummary: String = "",
    val aiSummaryModel: String = "",
    val aiSummaryAt: Instant? = null,
    val publishedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val category: CategoryLite? = null,
    val tags: List<TagLite> = emptyList(),
)

/** 文章详情：比列表项多正文、渲染后的 HTML 与目录。 */
@Serializable
data class PostDetail(
    val id: Int,
    val title: String,
    val slug: String,
    val excerpt: String = "",
    val cover: String = "",
    val categoryId: Int? = null,
    val status: PostStatus,
    val pinned: Boolean = false,
    val views: Int = 0,
    val wordCount: Int = 0,
    val readingTime: Int = 1,
    val aiSummary: String = "",
    val aiSummaryModel: String = "",
    val aiSummaryAt: Instant? = null,
    val publishedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val category: CategoryLite? = null,
    val tags: List<TagLite> = emptyList(),
    val content: String,
    val contentHtml: String,
    val toc: List<TocItem> = emptyList(),
)

@Serializable
data class Moment(
    val id: Int,
    val content: String,
    val images: List<String> = emptyList(),
    val location: String = "",
    val mood: String = "",
    val pinned: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Serializable
data class Category(
    val id: Int,
    val name: String,
    val slug: String,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val postCount: Int = 0,
)

@Serializable
data class MediaItem(
    val id: Int,
    val key: String,
    val url: String,
    val name: String = "",
    val mime: String = "",
    val size: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    /** local | s3 */
    val storage: String = "local",
    val createdAt: Instant,
)

@Serializable
data class UploadResult(
    val id: Int,
    val url: String,
    val key: String,
    val name: String,
    val size: Int,
    val width: Int,
    val height: Int,
)

@Serializable
data class Pagination(
    val page: Int,
    val pageSize: Int,
    val total: Int,
    val totalPages: Int,
)

@Serializable
data class Paged<T>(
    val items: List<T>,
    val pagination: Pagination,
)

/** Markdown 预览结果：与正式渲染使用同一条管线。 */
@Serializable
data class PreviewResult(
    val html: String,
    val toc: List<TocItem> = emptyList(),
    val wordCount: Int,
    val readingTime: Int,
    val excerpt: String = "",
)

@Serializable
data class UserInfo(
    val id: Int,
    val username: String,
    val displayName: String = "",
    val role: String = "admin",
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    /** 移动端请求长期会话：服务端据此签发更长的有效期 */
    val rememberMe: Boolean = true,
)

@Serializable
data class LoginResult(val token: String, val expiresIn: Long, val user: UserInfo)

@Serializable
data class MeResult(val user: UserInfo)

/** 公开的站点资料，登录页只用到名称与头像。 */
@Serializable
data class SiteInfo(
    val name: String = "",
    val avatar: String = "",
)

@Serializable
data class SuccessResult(val success: Boolean = true)

@Serializable
data class AiSummaryResult(
    val aiSummary: String = "",
    val aiSummaryModel: String = "",
    val aiSummaryAt: Instant? = null,
)

@Serializable
data class DashboardStats(
    val posts: PostCounts,
    val moments: MomentCounts,
    val messages: MessageCounts,
    val links: LinkCounts,
    val views: Int,
    val recentPosts: List<RecentPost> = emptyList(),
    val recentMessages: List<RecentMessage> = emptyList(),
) {
    @Serializable
    data class PostCounts(val total: Int, val published: Int, val draft: Int)

    @Serializable
    data class MomentCounts(val total: Int)

    @Serializable
    data class MessageCounts(val total: Int, val pending: Int)

    @Serializable
    data class LinkCounts(val total: Int, val pending: Int)

    @Serializable
    data class RecentPost(
        val id: Int,
        val title: String,
        val slug: String,
        val status: PostStatus,
        val views: Int,
        val publishedAt: Instant? = null,
        val updatedAt: Instant,
    )

    @Serializable
    data class RecentMessage(
        val id: Int,
        val nickname: String,
        val content: String,
        val status: String,
        val postId: Int? = null,
        val createdAt: Instant,
    )
}
