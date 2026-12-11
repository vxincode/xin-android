package com.example.blogadmin.data

import android.net.Uri
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.example.blogadmin.core.model.MediaItem
import com.example.blogadmin.core.model.UploadResult
import com.example.blogadmin.core.network.requireData
import com.example.blogadmin.core.util.ImageCompressor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody

class MediaRepository(private val api: BlogApi, private val compressor: ImageCompressor) {

    /** 媒体库列表。storage 为 all | local | s3。 */
    fun media(query: String, storage: String): Flow<PagingData<MediaItem>> = Pager(
        config = PagingConfig(
            pageSize = PAGE_SIZE,
            initialLoadSize = PAGE_SIZE,
            prefetchDistance = 6,
            enablePlaceholders = false,
        ),
    ) {
        ApiPagingSource { page, size ->
            api.media(
                page = page,
                pageSize = size,
                query = query.takeIf { it.isNotBlank() },
                storage = storage.takeIf { it != "all" },
            ).requireData()
        }
    }.flow

    /** 压缩 / 转换后上传，返回后端登记的媒体记录。 */
    suspend fun upload(uri: Uri): UploadResult = withContext(Dispatchers.IO) {
        val prepared = compressor.prepare(uri)
        try {
            val body = prepared.file.asRequestBody(prepared.mime.toMediaType())
            api.upload(MultipartBody.Part.createFormData("file", prepared.file.name, body)).requireData()
        } finally {
            prepared.file.delete()
        }
    }

    /** 上传前的原始文件名，用作图片的替代文字。 */
    suspend fun displayName(uri: Uri): String? = withContext(Dispatchers.IO) {
        compressor.displayName(uri)
    }

    companion object {
        const val PAGE_SIZE = 24
    }
}
