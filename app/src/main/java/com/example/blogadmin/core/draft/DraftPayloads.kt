package com.example.blogadmin.core.draft

import kotlinx.serialization.Serializable

/** 文章编辑器的表单内容，存在草稿里。 */
@Serializable
data class PostDraftPayload(
    val title: String = "",
    val slug: String = "",
    val excerpt: String = "",
    val cover: String = "",
    val categoryId: Int? = null,
    val tags: List<String> = emptyList(),
    val content: String = "",
    val pinned: Boolean = false,
    val publishedAt: String? = null,
)

/** 说说编辑器的表单内容，存在草稿里。 */
@Serializable
data class MomentDraftPayload(
    val content: String = "",
    val images: List<String> = emptyList(),
    val location: String = "",
    val mood: String = "",
    val pinned: Boolean = false,
    val createdAt: String? = null,
)
