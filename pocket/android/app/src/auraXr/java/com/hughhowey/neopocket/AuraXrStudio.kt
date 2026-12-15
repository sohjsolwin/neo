package com.hughhowey.neopocket

import android.content.ClipDescription
import android.webkit.WebView
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.toAndroidDragEvent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Orbiter
import androidx.xr.compose.spatial.OrbiterPosition
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.SpatialRow
import androidx.xr.compose.subspace.layout.SpatialArrangement
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.unit.DpVolumeOffset
import androidx.xr.scenecore.scene
import kotlinx.coroutines.delay
import org.json.JSONObject

private val OstBlack = Color(0xFF000000)
private val OstPillBg = Color(0xEB0A0A0A)
private val OstCardBg = Color(0xFF0C0C0C)
private val OstHairline = Color(0xFF262626)
private val OstInk = Color(0xFFE4E0D5)
private val OstMuted = Color(0xFF9A958A)
private val NeoGold = Color(0xFFC9A86A)
private val NeoGoldTint = Color(0x29C9A86A)
private val NeoRed = Color(0xFFC0392B)

@Composable
fun AuraXrStudio(webView: WebView) {
    val state by AuraXrStore.state.collectAsState()
    val spatialEnabled = LocalSpatialCapabilities.current.isSpatialUiEnabled
    val session = LocalSession.current

    var showChapters by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var quietOrbiter by remember { mutableStateOf(false) }
    var rightTab by remember { mutableIntStateOf(0) }

    DisposableEffect(session) {
        AuraXrStore.onRequestFullSpace = { session?.scene?.requestFullSpace() }
        onDispose {
            AuraXrStore.onRequestFullSpace = null
        }
    }

    LaunchedEffect(spatialEnabled) {
        AuraXrStore.isSpatialMode = spatialEnabled
        AuraXrStore.send("setSpatialMode", JSONObject().put("spatial", spatialEnabled).toString())
    }

    if (spatialEnabled) {
        Subspace {
            SpatialRow(
                horizontalArrangement = SpatialArrangement.spacedBy(24.dp)
            ) {
                if (state.inBook && showChapters) {
                    SpatialPanel(
                        modifier = SubspaceModifier
                            .width(320.dp)
                            .height(680.dp)
                            .movable()
                            .resizable(),
                        shape = SpatialRoundedCornerShape(CornerSize(22.dp))
                    ) {
                        ChaptersSpatialPane(
                            state = state,
                            onClose = { showChapters = false }
                        )
                    }
                }

                SpatialPanel(
                    modifier = SubspaceModifier
                        .width(880.dp)
                        .height(720.dp)
                        .movable()
                        .resizable(),
                    shape = SpatialRoundedCornerShape(CornerSize(24.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(OstBlack)
                    ) {
                        WebPanelContent(webView = webView)

                        Orbiter(
                            position = OrbiterPosition.BottomCenter(
                                OrbiterPosition.EdgeAlignment.Outside,
                                DpVolumeOffset(y = (-24).dp, z = 12.dp)
                            ),
                            shape = SpatialRoundedCornerShape(CornerSize(24.dp))
                        ) {
                            StudioOrbiterBar(
                                state = state,
                                showChapters = showChapters,
                                showNotes = showNotes,
                                quiet = quietOrbiter,
                                onToggleChapters = { showChapters = !showChapters },
                                onToggleNotes = { showNotes = !showNotes },
                                onToggleQuiet = { quietOrbiter = !quietOrbiter },
                                onHomeSpace = { session?.scene?.requestHomeSpace() }
                            )
                        }
                    }
                }

                if (state.inBook && showNotes) {
                    SpatialPanel(
                        modifier = SubspaceModifier
                            .width(360.dp)
                            .height(680.dp)
                            .movable()
                            .resizable(),
                        shape = SpatialRoundedCornerShape(CornerSize(22.dp))
                    ) {
                        NotesSpatialPane(
                            state = state,
                            activeTab = rightTab,
                            onSelectTab = { rightTab = it },
                            onClose = { showNotes = false }
                        )
                    }
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OstBlack)
        ) {
            WebPanelContent(webView = webView)
        }
    }
}

@Composable
private fun StudioOrbiterBar(
    state: AuraXrUiState,
    showChapters: Boolean,
    showNotes: Boolean,
    quiet: Boolean,
    onToggleChapters: () -> Unit,
    onToggleNotes: () -> Unit,
    onToggleQuiet: () -> Unit,
    onHomeSpace: () -> Unit
) {
    if (quiet) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(OstPillBg)
                .border(1.dp, OstHairline, RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleQuiet)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "NEO ◦",
                color = NeoGold,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp
            )
        }
        return
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(OstPillBg)
            .border(1.dp, OstHairline, RoundedCornerShape(24.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.inBook) {
            PillChip(
                label = "‹ Shelf",
                onClick = { AuraXrStore.send("backToShelf") }
            )
            PillChip(
                label = if (state.isScript) "Scenes" else "Chapters",
                active = showChapters,
                onClick = onToggleChapters
            )
            PillChip(
                label = "Outline",
                active = state.activeTab == "outline",
                onClick = {
                    val next = if (state.activeTab == "outline") "manuscript" else "outline"
                    AuraXrStore.send("switchTab", JSONObject().put("tab", next).toString())
                }
            )
            OrbiterDivider()
            if (state.wordCount.isNotEmpty()) {
                Text(
                    text = state.wordCount,
                    color = OstMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
            HoverIconChip(
                hoverLabel = "Pure Black",
                active = state.oledOn,
                onClick = { AuraXrStore.send("toggleOled") }
            ) { tint ->
                OledIcon(tint = tint)
            }
            HoverIconChip(
                hoverLabel = "Home",
                onClick = onHomeSpace
            ) { tint ->
                SpaceModeIcon(expand = false, tint = tint)
            }
            HoverIconChip(
                hoverLabel = "Quiet",
                onClick = onToggleQuiet
            ) { tint ->
                QuietIcon(tint = tint)
            }
            PillChip(
                label = "⋯",
                active = state.menuOpen,
                onClick = { AuraXrStore.send("openMore") }
            )
            OrbiterDivider()
            HoverIconChip(
                hoverLabel = "Find",
                active = state.searchOpen,
                onClick = { AuraXrStore.send("toggleSearch") }
            ) { tint ->
                SearchIcon(tint = tint)
            }
            PillChip(
                label = "Notes",
                active = showNotes,
                onClick = onToggleNotes
            )
        } else {
            Text(
                text = "NEO XR",
                color = NeoGold,
                fontSize = 12.sp,
                letterSpacing = 2.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            OrbiterDivider()
            HoverIconChip(
                hoverLabel = "Pure Black",
                active = state.oledOn,
                onClick = { AuraXrStore.send("toggleOled") }
            ) { tint ->
                OledIcon(tint = tint)
            }
            HoverIconChip(
                hoverLabel = "Home",
                onClick = onHomeSpace
            ) { tint ->
                SpaceModeIcon(expand = false, tint = tint)
            }
            HoverIconChip(
                hoverLabel = "Quiet",
                onClick = onToggleQuiet
            ) { tint ->
                QuietIcon(tint = tint)
            }
        }
    }
}

@Composable
private fun ChaptersSpatialPane(
    state: AuraXrUiState,
    onClose: () -> Unit
) {
    val listState = rememberLazyListState()
    val chaptersState by rememberUpdatedState(state.chapters)
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var targetIdx by remember { mutableStateOf<Int?>(null) }

    fun updateTarget(chId: String) {
        val visible = listState.layoutInfo.visibleItemsInfo
        val itemInfo = visible.firstOrNull { it.key == chId } ?: return
        val centerY = itemInfo.offset + itemInfo.size / 2f + dragOffsetY
        val match = visible.firstOrNull { info ->
            centerY >= info.offset && centerY <= info.offset + info.size
        } ?: visible.minByOrNull { info ->
            kotlin.math.abs((info.offset + info.size / 2f) - centerY)
        }
        if (match != null) {
            targetIdx = match.index
        }
    }

    fun finishDrag() {
        val chId = draggingId
        val to = targetIdx
        val chapters = chaptersState
        val from = if (chId != null) chapters.indexOfFirst { it.id == chId } else -1
        if (chId != null && from != -1 && to != null && from != to) {
            AuraXrStore.send(
                "reorderChapter",
                JSONObject().put("id", chId).put("toIndex", to).toString()
            )
        }
        draggingId = null
        dragOffsetY = 0f
        targetIdx = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OstBlack)
            .border(1.dp, OstHairline, RoundedCornerShape(22.dp))
    ) {
        PaneHeader(
            title = if (state.isScript) "SCENES" else "CHAPTERS",
            onClose = onClose
        )
        HorizontalDivider(color = OstHairline)

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            itemsIndexed(state.chapters, key = { _, ch -> ch.id }) { index, ch ->
                val isDragging = draggingId == ch.id
                val draggingFrom = draggingId?.let { id -> state.chapters.indexOfFirst { it.id == id } } ?: -1
                val showTopLine = !state.isScript && draggingFrom != -1 && targetIdx == index && targetIdx!! < draggingFrom
                val showBottomLine = !state.isScript && draggingFrom != -1 && targetIdx == index && targetIdx!! > draggingFrom

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isDragging) 1f else 0f)
                ) {
                    if (showTopLine) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(2.dp)
                                .background(NeoGold)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isDragging) {
                                    Modifier
                                        .graphicsLayer {
                                            translationY = dragOffsetY
                                            alpha = 0.88f
                                        }
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(1.dp, NeoGold, RoundedCornerShape(8.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .then(
                                if (!state.isScript && state.chapters.size > 1) {
                                    Modifier.pointerInput(ch.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggingId = ch.id
                                                dragOffsetY = 0f
                                                targetIdx = chaptersState.indexOfFirst { it.id == ch.id }.takeIf { it >= 0 }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                updateTarget(ch.id)
                                            },
                                            onDragEnd = { finishDrag() },
                                            onDragCancel = { finishDrag() }
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clickable {
                                AuraXrStore.send(
                                    "focusChapter",
                                    JSONObject().put("id", ch.id).toString()
                                )
                            }
                            .background(if (ch.current) OstCardBg else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(26.dp)
                                .background(if (ch.current) NeoGold else Color.Transparent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ch.label,
                                    color = if (ch.current) OstInk else OstMuted,
                                    fontSize = 13.sp,
                                    fontWeight = if (ch.current) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (ch.hasPlaceholder) {
                                    Spacer(Modifier.width(6.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(NeoRed)
                                    )
                                }
                            }
                            if (ch.title.isNotEmpty()) {
                                Text(
                                    text = ch.title,
                                    color = OstInk,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (ch.words > 0) {
                            Text(
                                text = ch.words.toString(),
                                color = OstMuted,
                                fontSize = 11.sp
                            )
                        }
                        if (!state.isScript && state.chapters.size > 1) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "⋮⋮",
                                color = if (isDragging) NeoGold else OstMuted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .pointerInput(ch.id) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggingId = ch.id
                                                dragOffsetY = 0f
                                                targetIdx = chaptersState.indexOfFirst { it.id == ch.id }.takeIf { it >= 0 }
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount
                                                updateTarget(ch.id)
                                            },
                                            onDragEnd = { finishDrag() },
                                            onDragCancel = { finishDrag() }
                                        )
                                    }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (showBottomLine) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .height(2.dp)
                                .background(NeoGold)
                        )
                    }
                }
            }
        }

        if (!state.isScript) {
            HorizontalDivider(color = OstHairline)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AuraXrStore.send("newChapter") }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ Chapter",
                    color = NeoGold,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun NotesSpatialPane(
    state: AuraXrUiState,
    activeTab: Int,
    onSelectTab: (Int) -> Unit,
    onClose: () -> Unit
) {
    var notesTabDragOver by remember { mutableStateOf(false) }
    var darlingsTabDragOver by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OstBlack)
            .border(1.dp, OstHairline, RoundedCornerShape(22.dp))
    ) {
        PaneHeader(
            title = state.bookTitle.ifEmpty { "NOTES" }.uppercase(),
            onClose = onClose
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PillChip(
                label = "Notes",
                active = activeTab == 0 || notesTabDragOver,
                onClick = { onSelectTab(0) },
                modifier = textDropModifier(
                    onHoverChange = { notesTabDragOver = it },
                    onDropText = { text, _ ->
                        onSelectTab(0)
                        AuraXrStore.send(
                            "appendNotes",
                            JSONObject().put("text", text).toString()
                        )
                    }
                )
            )
            PillChip(
                label = "To-Do (${state.stickies.size})",
                active = activeTab == 1,
                onClick = { onSelectTab(1) }
            )
            PillChip(
                label = "Darlings (${state.darlings.size})",
                active = activeTab == 2 || darlingsTabDragOver,
                onClick = { onSelectTab(2) },
                modifier = textDropModifier(
                    onHoverChange = { darlingsTabDragOver = it },
                    onDropText = { text, html ->
                        onSelectTab(2)
                        AuraXrStore.send(
                            "moveSelectionToDarlings",
                            JSONObject().put("text", text).put("html", html).toString()
                        )
                    }
                )
            )
        }
        HorizontalDivider(color = OstHairline)

        when (activeTab) {
            0 -> NotesEditorBody(state = state, modifier = Modifier.weight(1f))
            1 -> PlaceholdersBody(stickies = state.stickies, modifier = Modifier.weight(1f))
            else -> DarlingsBody(
                darlings = state.darlings,
                hasSelection = state.hasSelection,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NotesEditorBody(
    state: AuraXrUiState,
    modifier: Modifier = Modifier
) {
    var draft by remember(state.bookId) { mutableStateOf(state.notesText) }
    var focused by remember { mutableStateOf(false) }
    var dragOver by remember { mutableStateOf(false) }

    LaunchedEffect(state.notesText, focused) {
        if (!focused && state.notesText != draft) {
            draft = state.notesText
        }
    }

    LaunchedEffect(draft, state.bookId) {
        if (!state.inBook || state.bookId.isEmpty() || draft == state.notesText) return@LaunchedEffect
        delay(600)
        AuraXrStore.send("saveNotes", JSONObject().put("text", draft).toString())
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (dragOver) {
                    Modifier
                        .padding(8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeoGoldTint)
                        .border(1.dp, NeoGold, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .then(
                textDropModifier(
                    onHoverChange = { dragOver = it },
                    onDropText = { text, _ ->
                        val snippet = text.trim()
                        if (snippet.isNotEmpty()) {
                            draft = if (draft.isBlank()) snippet else "$draft\n\n$snippet"
                            AuraXrStore.send("appendNotes", JSONObject().put("text", snippet).toString())
                        }
                    }
                )
            )
    ) {
        if (dragOver) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Drop to add to Notes",
                    color = NeoGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            if (draft.isEmpty()) {
                Text(
                    text = "Book notes…",
                    color = OstMuted,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Serif
                )
            }
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = TextStyle(
                    color = OstInk,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    fontFamily = FontFamily.Serif
                ),
                cursorBrush = SolidColor(NeoGold),
                modifier = Modifier
                    .fillMaxSize()
                    .onFocusChanged { focused = it.isFocused }
            )
        }
    }
}

@Composable
private fun PlaceholdersBody(
    stickies: List<XrStickyItem>,
    modifier: Modifier = Modifier
) {
    if (stickies.isEmpty()) {
        EmptyPaneHint("No open placeholders in this book.", modifier)
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(stickies, key = { it.id }) { s ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(OstCardBg)
                    .border(1.dp, OstHairline, RoundedCornerShape(10.dp))
                    .clickable {
                        AuraXrStore.send(
                            "jumpSticky",
                            JSONObject()
                                .put("id", s.id)
                                .put("chapterId", s.chapterId)
                                .toString()
                        )
                    }
                    .padding(12.dp)
            ) {
                if (s.chapterLabel.isNotEmpty()) {
                    Text(
                        text = s.chapterLabel,
                        color = NeoGold,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = s.text.ifEmpty { "(no words yet)" },
                    color = OstInk,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
private fun DarlingsBody(
    darlings: List<XrDarlingItem>,
    hasSelection: Boolean,
    modifier: Modifier = Modifier
) {
    var dragOver by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (dragOver) {
                    Modifier
                        .padding(8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(NeoGoldTint)
                        .border(1.dp, NeoGold, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            .then(
                textDropModifier(
                    onHoverChange = { dragOver = it },
                    onDropText = { text, html ->
                        AuraXrStore.send(
                            "moveSelectionToDarlings",
                            JSONObject().put("text", text).put("html", html).toString()
                        )
                    }
                )
            )
    ) {
        if (dragOver) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Drop here to save as a Darling",
                    color = NeoGold,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        } else if (hasSelection) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(NeoGoldTint)
                    .border(1.dp, NeoGold, RoundedCornerShape(10.dp))
                    .clickable { AuraXrStore.send("darlingFromSelection") }
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ Save Selection to Darlings",
                    color = NeoGold,
                    fontSize = 13.sp
                )
            }
        }

        if (darlings.isEmpty()) {
            EmptyPaneHint(
                "Drag a passage here from the manuscript, or select text and tap Save Selection. It leaves your book but is never lost.",
                Modifier.weight(1f)
            )
            return
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(darlings, key = { it.id }) { d ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(OstCardBg)
                        .border(1.dp, OstHairline, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = d.text,
                        color = OstInk,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = d.date,
                            color = OstMuted,
                            fontSize = 11.sp
                        )
                        PillChip(
                            label = "Restore",
                            active = true,
                            onClick = {
                                AuraXrStore.send(
                                    "restoreDarling",
                                    JSONObject().put("id", d.id).toString()
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun textDropModifier(
    onHoverChange: (Boolean) -> Unit,
    onDropText: (text: String, html: String) -> Unit
): Modifier {
    val callback = remember(onHoverChange, onDropText) {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) = onHoverChange(true)
            override fun onExited(event: DragAndDropEvent) = onHoverChange(false)
            override fun onEnded(event: DragAndDropEvent) = onHoverChange(false)
            override fun onDrop(event: DragAndDropEvent): Boolean {
                onHoverChange(false)
                val clip = event.toAndroidDragEvent().clipData ?: return false
                if (clip.itemCount <= 0) return false
                val item = clip.getItemAt(0)
                val text = item.text?.toString() ?: ""
                val html = item.htmlText ?: ""
                if (text.isBlank()) return false
                onDropText(text, html)
                return true
            }
        }
    }
    return Modifier.dragAndDropTarget(
        shouldStartDragAndDrop = { event ->
            val desc = event.toAndroidDragEvent().clipDescription
            desc?.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) == true ||
                desc?.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML) == true
        },
        target = callback
    )
}

@Composable
private fun EmptyPaneHint(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = OstMuted, fontSize = 13.sp)
    }
}

@Composable
private fun PaneHeader(title: String, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = OstMuted,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "✕",
            color = OstMuted,
            fontSize = 14.sp,
            modifier = Modifier
                .clickable(onClick = onClose)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun OrbiterDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(1.dp)
            .height(18.dp)
            .background(OstHairline)
    )
}

@Composable
private fun HoverIconChip(
    hoverLabel: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val tint = if (active || hovered) NeoGold else OstInk

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (active || hovered) NeoGoldTint else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (active || hovered) NeoGold else OstHairline,
                shape = RoundedCornerShape(18.dp)
            )
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = hoverLabel }
            .animateContentSize()
            .padding(horizontal = if (hovered) 11.dp else 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon(tint)
        if (hovered) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = hoverLabel,
                color = tint,
                fontSize = 12.sp,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun OledIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val stroke = 1.6.dp.toPx()
        val r = (size.minDimension - stroke) / 2f
        drawCircle(
            color = tint,
            radius = r,
            style = Stroke(width = stroke)
        )
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            style = Fill
        )
    }
}

@Composable
private fun QuietIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val stroke = 1.5.dp.toPx()
        drawCircle(
            color = tint,
            radius = (size.minDimension - stroke) / 2f,
            style = Stroke(width = stroke)
        )
        drawCircle(
            color = tint,
            radius = 2.4.dp.toPx()
        )
    }
}

@Composable
private fun SearchIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.8.dp.toPx()
        drawCircle(
            color = tint,
            radius = 6.2f * sx,
            center = Offset(10.5f * sx, 10.5f * sy),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = tint,
            start = Offset(15.2f * sx, 15.2f * sy),
            end = Offset(20f * sx, 20f * sy),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun SpaceModeIcon(expand: Boolean, tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(
            width = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        fun pt(x: Float, y: Float) = Offset(x * sx, y * sy)

        drawLine(tint, pt(20f, 4f), pt(13.5f, 10.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)
        drawLine(tint, pt(4f, 20f), pt(10.5f, 13.5f), strokeWidth = stroke.width, cap = StrokeCap.Round)

        val head1 = Path()
        val head2 = Path()
        if (expand) {
            head1.moveTo(14.5f * sx, 4f * sy)
            head1.lineTo(20f * sx, 4f * sy)
            head1.lineTo(20f * sx, 9.5f * sy)

            head2.moveTo(9.5f * sx, 20f * sy)
            head2.lineTo(4f * sx, 20f * sy)
            head2.lineTo(4f * sx, 14.5f * sy)
        } else {
            head1.moveTo(19f * sx, 10.5f * sy)
            head1.lineTo(13.5f * sx, 10.5f * sy)
            head1.lineTo(13.5f * sx, 5f * sy)

            head2.moveTo(5f * sx, 13.5f * sy)
            head2.lineTo(10.5f * sx, 13.5f * sy)
            head2.lineTo(10.5f * sx, 19f * sy)
        }
        drawPath(head1, tint, style = stroke)
        drawPath(head2, tint, style = stroke)
    }
}

@Composable
private fun PillChip(
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (active) NeoGoldTint else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (active) NeoGold else OstHairline,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = if (active) NeoGold else OstInk,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}
