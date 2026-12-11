@file:UseSerializers(InstantSerializer::class)

package com.example.blogadmin.core.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 顶层留言或评论；回复挂在 replies 里。 */
@Serializable
data class MessageItem(
    val id: Int,
    val postId: Int? = null,
    val parentId: Int? = null,
    val nickname: String,
    val email: String = "",
    val website: String = "",
    val avatar: String = "",
    val content: String,
    val isAdmin: Boolean = false,
    /** pending | approved | spam */
    val status: String,
    val createdAt: Instant,
    val replies: List<MessageReply> = emptyList(),
)

@Serializable
data class MessageReply(
    val id: Int,
    val postId: Int? = null,
    val parentId: Int? = null,
    val nickname: String,
    val email: String = "",
    val website: String = "",
    val avatar: String = "",
    val content: String,
    val isAdmin: Boolean = false,
    val status: String,
    val createdAt: Instant,
)

@Serializable
data class LinkItem(
    val id: Int,
    val name: String,
    val url: String,
    val avatar: String = "",
    val description: String = "",
    val category: String = "",
    val sortOrder: Int = 0,
    /** pending | approved | rejected */
    val status: String,
    val createdAt: Instant,
)
