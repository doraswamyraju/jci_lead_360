package com.jci2027.lead360.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reactive app-wide event bus mirroring iOS NotificationCenter broadcasts
 * (e.g., "ChapterLogoUpdated", "LeaderPhotoUpdated").
 */
object AppEventBus {
    private val _chapterLogoVersion = MutableStateFlow(0L)
    val chapterLogoVersion: StateFlow<Long> = _chapterLogoVersion.asStateFlow()

    private val _leaderPhotoVersion = MutableStateFlow(0L)
    val leaderPhotoVersion: StateFlow<Long> = _leaderPhotoVersion.asStateFlow()

    fun notifyChapterLogoUpdated() {
        _chapterLogoVersion.value = System.currentTimeMillis()
    }

    fun notifyLeaderPhotoUpdated() {
        _leaderPhotoVersion.value = System.currentTimeMillis()
    }
}
