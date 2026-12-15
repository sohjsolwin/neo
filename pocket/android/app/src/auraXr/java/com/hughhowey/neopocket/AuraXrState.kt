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

data class XrTabItem(
    val id: String,
    val label: String
)

data class XrCardItem(
    val kind: String,
    val id: String,
    val chId: String,
    val label: String,
    val text: String,
    val placeholder: String,
    val current: Boolean
)

data class XrDarlingItem(
    val id: String,
    val text: String,
    val date: String
)

data class XrNotesPageItem(
    val id: String,
    val label: String,
    val words: Int,
    val preview: String,
    val current: Boolean,
    val isWritingChapter: Boolean
)

data class XrNotesPlaceholderItem(
    val id: String,
    val chapterId: String,
    val chapterLabel: String,
    val text: String,
    val canOpenChapterNotes: Boolean
)

data class XrNotesDarlingItem(
    val id: String,
    val text: String
)

data class XrNotesChapterItem(
    val chapterId: String,
    val label: String,
    val preview: String
)

data class XrSideNoteItem(
    val page: String,
    val label: String,
    val preview: String
)

data class XrNotesSideState(
    val mode: String = "book",
    val title: String = "Across the book",
    val chapterId: String = "",
    val outlineNote: String = "",
    val placeholders: List<XrNotesPlaceholderItem> = emptyList(),
    val darlings: List<XrNotesDarlingItem> = emptyList(),
    val chapterNotes: List<XrNotesChapterItem> = emptyList()
)

data class XrLooseCardItem(
    val id: String,
    val text: String,
    val fallbackTitle: String,
    val heldWords: Int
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
    val showFindButton: Boolean = false,
    val pageTheme: String = "night",
    val tabs: List<XrTabItem> = emptyList(),
    val chapters: List<XrChapterItem> = emptyList(),
    val cardsTitle: String = "Cards",
    val cards: List<XrCardItem> = emptyList(),
    val notesPage: String = "book",
    val notesPages: List<XrNotesPageItem> = emptyList(),
    val notesSide: XrNotesSideState = XrNotesSideState(),
    val sideNotes: List<XrSideNoteItem> = emptyList(),
    val looseCards: List<XrLooseCardItem> = emptyList(),
    val canAddLooseCard: Boolean = false,
    val notesText: String = "",
    val stickies: List<XrStickyItem> = emptyList(),
    val darlings: List<XrDarlingItem> = emptyList(),
    val hasSelection: Boolean = false,
    val draggingText: Boolean = false,
    val searchOpen: Boolean = false,
    val menuOpen: Boolean = false
)

object AuraXrStore {
    val state = MutableStateFlow(AuraXrUiState())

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
