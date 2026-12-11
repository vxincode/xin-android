package com.example.blogadmin.ui.media

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.example.blogadmin.core.model.MediaItem
import com.example.blogadmin.data.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest

class MediaPickerViewModel(private val media: MediaRepository) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _storage = MutableStateFlow("all")

    val items: Flow<PagingData<MediaItem>> = combine(_query, _storage) { query, storage ->
        query to storage
    }
        .flatMapLatest { (query, storage) -> media.media(query, storage) }
        .cachedIn(viewModelScope)

    fun setQuery(query: String) {
        _query.value = query
    }

    fun setStorage(storage: String) {
        _storage.value = storage
    }
}
