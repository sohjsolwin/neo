package com.hughhowey.neopocket

import kotlinx.coroutines.flow.MutableStateFlow

data class XrChapterItem(
    val id: String,
    val label: String,
    val title: String,
    val words: Int,
    val current: Boolean,
    val hasPlaceholder: Boolean
)

data class XrStickyItem(
    val id: String,
    val chapterId: String,
    val chapterLabel: String,
    val text: String
)

data class XrDarlingItem(
    val id: String,
    val text: String,
    val date: String
)

data class AuraXrUiState(
    val inBook: Boolean = false,
    val bookId: String = "",
    val bookTitle: String = "",
    val isScript: Boolean = false,
    val activeTab: String = "manuscript",
    val wordCount: String = "",
    val goalText: String = "",
    val oledOn: Boolean = true,
    val pageTheme: String = "night",
    val chapters: List<XrChapterItem> = emptyList(),
    val notesText: String = "",
    val stickies: List<XrStickyItem> = emptyList(),
    val darlings: List<XrDarlingItem> = emptyList(),
    val hasSelection: Boolean = false,
    val searchOpen: Boolean = false,
    val menuOpen: Boolean = false
)

object AuraXrStore {
    val state = MutableStateFlow(AuraXrUiState())
    val isDraggingText = MutableStateFlow(false)

    @Volatile
    var isSpatialMode: Boolean = false

    @Volatile
    var onRequestFullSpace: (() -> Unit)? = null

    @Volatile
    var onRequestHomeSpace: (() -> Unit)? = null

    @Volatile
    var dispatchCommand: ((action: String, payloadJson: String) -> Unit)? = null

    fun send(action: String, payloadJson: String = "{}") {
        dispatchCommand?.invoke(action, payloadJson)
    }
}
