package com.example.blogadmin.data

import com.example.blogadmin.core.model.Category
import com.example.blogadmin.core.model.LinkItem
import com.example.blogadmin.core.network.requireData
import kotlinx.serialization.json.JsonObject

/** 友链：列表、审核、新增、编辑、删除。 */
class LinkRepository(private val api: BlogApi) {

    /** status：all | pending | approved | rejected */
    suspend fun list(status: String): List<LinkItem> = api.links(status.takeIf { it != "all" }).requireData()

    suspend fun create(body: JsonObject): LinkItem = api.createLink(body).requireData()

    suspend fun update(id: Int, body: JsonObject): LinkItem = api.updateLink(id, body).requireData()

    suspend fun delete(id: Int) {
        api.deleteLink(id).requireData()
    }
}

/** 分类：列表、新增、编辑、删除（删除后文章的分类会变为空）。 */
class CategoryRepository(private val api: BlogApi) {

    suspend fun list(): List<Category> = api.categories().requireData()

    suspend fun create(body: JsonObject): Category = api.createCategory(body).requireData()

    suspend fun update(id: Int, body: JsonObject): Category = api.updateCategory(id, body).requireData()

    suspend fun delete(id: Int) {
        api.deleteCategory(id).requireData()
    }
}
