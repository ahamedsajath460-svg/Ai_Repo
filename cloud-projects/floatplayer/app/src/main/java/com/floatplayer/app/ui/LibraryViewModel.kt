package com.floatplayer.app.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.floatplayer.app.data.VideoItem
import com.floatplayer.app.data.VideoRepository
import kotlinx.coroutines.launch

class LibraryViewModel(app: Application) : AndroidViewModel(app) {
    var videos by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set

    fun refresh() {
        if (loading) return
        loading = true
        viewModelScope.launch {
            videos = VideoRepository.loadAll(getApplication())
            loading = false
            loaded = true
        }
    }
}
