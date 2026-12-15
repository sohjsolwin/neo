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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.xr.compose.platform.LocalSession
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Orbiter
import androidx.xr.compose.spatial.OrbiterPosition
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialBox
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SpatialAlignment
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.offset
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import androidx.xr.compose.unit.DpVolumeOffset
import androidx.xr.scenecore.scene
import kotlinx.coroutines.delay
import org.json.JSONObject

private val NeoGold = Color(0xFFC9A86A)
private val NeoGoldTint = Color(0x29C9A86A)
private val NeoRed = Color(0xFFC0392B)

private data class StudioPalette(
    val bg: Color,
    val card: Color,
    val pillBg: Color,
    val hairline: Color,
    val ink: Color,
    val muted: Color,
    val accent: Color,
    val accentTint: Color
)

private fun studioPaletteFor(pageTheme: String, oledOn: Boolean): StudioPalette = when {
    pageTheme == "light" -> StudioPalette(
        bg = Color(0xFFF5F2EC),
        card = Color(0xFFFBFAF7),
        pillBg = Color(0xF0F5F2EC),
        hairline = Color(0xFFDCD7CE),
        ink = Color(0xFF2B2926),
        muted = Color(0xFF6A665E),
        accent = Color(0xFF9C7A3C),
        accentTint = Color(0x26C9A86A)
    )
    pageTheme == "paper" -> StudioPalette(
        bg = Color(0xFF1E1E1E),
        card = Color(0xFF262524),
        pillBg = Color(0xEB1E1E1E),
        hairline = Color(0xFF33312F),
        ink = Color(0xFFDDDAD2),
        muted = Color(0xFF9A958A),
        accent = NeoGold,
        accentTint = NeoGoldTint
    )
    pageTheme == "night" && !oledOn -> StudioPalette(
        bg = Color(0xFF191919),
        card = Color(0xFF232221),
        pillBg = Color(0xEB1D1D1D),
        hairline = Color(0xFF2E2D2B),
        ink = Color(0xFFD6D2C6),
        muted = Color(0xFF918B7D),
        accent = NeoGold,
        accentTint = NeoGoldTint
    )
    else -> StudioPalette(
        bg = Color(0xFF000000),
        card = Color(0xFF0C0C0C),
        pillBg = Color(0xEB0A0A0A),
        hairline = Color(0xFF262626),
        ink = Color(0xFFE4E0D5),
        muted = Color(0xFF9A958A),
        accent = NeoGold,
        accentTint = NeoGoldTint
    )
}

@Composable
fun AuraXrStudio(webView: WebView) {
    val state by AuraXrStore.state.collectAsState()
    val isDraggingText by AuraXrStore.isDraggingText.collectAsState()
    val palette = remember(state.pageTheme, state.oledOn) {
        studioPaletteFor(state.pageTheme, state.oledOn)
    }
    val spatialEnabled = LocalSpatialCapabilities.current.isSpatialUiEnabled
    val session = LocalSession.current

    var showChapters by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var quietOrbiter by remember { mutableStateOf(false) }

    DisposableEffect(session) {
        AuraXrStore.onRequestFullSpace = { session?.scene?.requestFullSpace() }
        AuraXrStore.onRequestHomeSpace = { session?.scene?.requestHomeSpace() }
        onDispose {
            AuraXrStore.onRequestFullSpace = null
            AuraXrStore.onRequestHomeSpace = null
        }
    }

    LaunchedEffect(spatialEnabled) {
        AuraXrStore.isSpatialMode = spatialEnabled
        AuraXrStore.send("setSpatialMode", JSONObject().put("spatial", spatialEnabled).toString())
    }

    LaunchedEffect(state.inBook, state.activeTab) {
        if (!state.inBook || state.activeTab != "manuscript") {
            AuraXrStore.isDraggingText.value = false
        }
    }

    if (spatialEnabled) {
        Subspace {
            SpatialBox(alignment = SpatialAlignment.Center) {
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
                            .background(palette.bg)
                    ) {
                        WebPanelContent(webView = webView)

                        Orbiter(
                            position = OrbiterPosition.BottomCenter(
                                OrbiterPosition.EdgeAlignment.Outside,
                                DpVolumeOffset(y = (-24).dp, z = 12.dp)
                            ),
                            shape = SpatialRoundedCornerShape(CornerSize(26.dp))
                        ) {
                            StudioOrbiterBar(
                                state = state,
                                palette = palette,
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

                if (state.inBook && showChapters) {
                    SpatialPanel(
                        modifier = SubspaceModifier
                            .offset(x = (-624).dp)
                            .width(320.dp)
                            .height(680.dp)
                            .movable()
                            .resizable(),
                        shape = SpatialRoundedCornerShape(CornerSize(22.dp))
                    ) {
                        ChaptersSpatialPane(
                            state = state,
                            palette = palette,
                            onClose = { showChapters = false }
                        )
                    }
                }

                if (state.inBook && isDraggingText) {
                    SpatialPanel(
                        modifier = SubspaceModifier
                            .offset(x = 624.dp)
                            .width(320.dp)
                            .height(360.dp),
                        shape = SpatialRoundedCornerShape(CornerSize(22.dp))
                    ) {
                        DropDockPanel(
                            palette = palette,
                            modifier = Modifier.onGloballyPositioned {
                                AuraXrStore.onDropDockReady?.invoke()
                            }
                        )
                    }
                } else if (state.inBook && showNotes) {
                    SpatialPanel(
                        modifier = SubspaceModifier
                            .offset(x = 644.dp)
                            .width(360.dp)
                            .height(680.dp)
                            .movable()
                            .resizable(),
                        shape = SpatialRoundedCornerShape(CornerSize(22.dp))
                    ) {
                        SideSpatialPane(
                            state = state,
                            palette = palette,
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
                .background(palette.bg)
        ) {
            WebPanelContent(webView = webView)
        }
    }
}

@Composable
private fun StudioOrbiterBar(
    state: AuraXrUiState,
    palette: StudioPalette,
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
                .background(palette.pillBg)
                .border(1.dp, palette.hairline, RoundedCornerShape(20.dp))
                .clickable(onClick = onToggleQuiet)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text(
                text = "NEO ◦",
                color = palette.accent,
                fontSize = 12.sp,
                letterSpacing = 1.5.sp
            )
        }
        return
    }

    val barTabs = remember(state.tabs) {
        state.tabs.ifEmpty {
            listOf(
                XrTabItem("manuscript", "Manuscript"),
                XrTabItem("notes", "Notes"),
                XrTabItem("outline", "Outline"),
                XrTabItem("darlings", "Darlings")
            )
        }
    }

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(26.dp))
            .background(palette.pillBg)
            .border(1.dp, palette.hairline, RoundedCornerShape(26.dp))
            .padding(horizontal = 14.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (state.inBook) {
            OrbiterIconButton(
                hoverLabel = if (state.isScript) "Scenes" else "Chapters",
                palette = palette,
                active = showChapters,
                onClick = onToggleChapters
            ) { tint ->
                MenuLinesIcon(tint = tint)
            }
            OrbiterTabChip(
                label = "‹ Shelf",
                palette = palette,
                onClick = { AuraXrStore.send("backToShelf") }
            )
            Spacer(Modifier.width(4.dp))
            barTabs.forEach { tab ->
                OrbiterTabChip(
                    label = tab.label,
                    palette = palette,
                    active = state.activeTab == tab.id,
                    onClick = {
                        AuraXrStore.send("switchTab", JSONObject().put("tab", tab.id).toString())
                    }
                )
            }
            if (state.goalText.isNotEmpty() || state.wordCount.isNotEmpty()) {
                Spacer(Modifier.width(10.dp))
            }
            if (state.goalText.isNotEmpty()) {
                OrbiterCounter(
                    text = state.goalText,
                    palette = palette,
                    onClick = { AuraXrStore.send("openStats") }
                )
            }
            if (state.wordCount.isNotEmpty()) {
                OrbiterCounter(
                    text = state.wordCount,
                    palette = palette,
                    onClick = { AuraXrStore.send("cycleWordCount") }
                )
            }
            Spacer(Modifier.width(4.dp))
            if (state.showFindButton) {
                OrbiterIconButton(
                    hoverLabel = "Find",
                    palette = palette,
                    active = state.searchOpen,
                    onClick = { AuraXrStore.send("toggleSearch") }
                ) { tint ->
                    SearchIcon(tint = tint)
                }
            }
            OrbiterIconButton(
                hoverLabel = "Notes & Comments",
                palette = palette,
                active = showNotes,
                onClick = onToggleNotes
            ) { tint ->
                PencilIcon(tint = tint)
            }
            OrbiterIconButton(
                hoverLabel = "More",
                palette = palette,
                active = state.menuOpen,
                onClick = { AuraXrStore.send("openMore") }
            ) { tint ->
                MoreDotsIcon(tint = tint)
            }
            OrbiterIconButton(
                hoverLabel = "Focus",
                palette = palette,
                onClick = onToggleQuiet
            ) { tint ->
                QuietIcon(tint = tint)
            }
        } else {
            Text(
                text = "NEO XR",
                color = palette.accent,
                fontSize = 12.sp,
                letterSpacing = 2.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Spacer(Modifier.width(4.dp))
            OrbiterIconButton(
                hoverLabel = "Pure Black",
                palette = palette,
                active = state.oledOn,
                onClick = { AuraXrStore.send("toggleOled") }
            ) { tint ->
                OledIcon(tint = tint)
            }
            OrbiterIconButton(
                hoverLabel = "Home",
                palette = palette,
                onClick = onHomeSpace
            ) { tint ->
                SpaceModeIcon(expand = false, tint = tint)
            }
            OrbiterIconButton(
                hoverLabel = "Focus",
                palette = palette,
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
    palette: StudioPalette,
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
            .background(palette.bg)
            .border(1.dp, palette.hairline, RoundedCornerShape(22.dp))
    ) {
        PaneHeader(
            title = if (state.isScript) "SCENES" else "CHAPTERS",
            palette = palette,
            onClose = onClose
        )
        HorizontalDivider(color = palette.hairline)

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
                                .background(palette.accent)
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
                                        .border(1.dp, palette.accent, RoundedCornerShape(8.dp))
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
                            .background(if (ch.current) palette.card else Color.Transparent)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(26.dp)
                                .background(if (ch.current) palette.accent else Color.Transparent)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = ch.label,
                                    color = if (ch.current) palette.ink else palette.muted,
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
                                    color = palette.ink,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (ch.words > 0) {
                            Text(
                                text = ch.words.toString(),
                                color = palette.muted,
                                fontSize = 11.sp
                            )
                        }
                        if (!state.isScript && state.chapters.size > 1) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "⋮⋮",
                                color = if (isDragging) palette.accent else palette.muted,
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
                                .background(palette.accent)
                        )
                    }
                }
            }
        }

        if (!state.isScript) {
            HorizontalDivider(color = palette.hairline)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { AuraXrStore.send("newChapter") }
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+ Chapter",
                    color = palette.accent,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun DropDockPanel(
    palette: StudioPalette,
    modifier: Modifier = Modifier
) {
    var notesHover by remember { mutableStateOf(false) }
    var darlingsHover by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
            .border(1.dp, palette.accent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DropZoneTile(
            title = "Drop to Notes",
            subtitle = "Copy passage into book notes",
            hovered = notesHover,
            palette = palette,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    textDropModifier(
                        onHoverChange = { notesHover = it },
                        onDropText = { text, _ ->
                            AuraXrStore.send("appendNotes", JSONObject().put("text", text).toString())
                        }
                    )
                )
        )
        DropZoneTile(
            title = "Drop to Darlings",
            subtitle = "Set aside without losing a word",
            hovered = darlingsHover,
            palette = palette,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(
                    textDropModifier(
                        onHoverChange = { darlingsHover = it },
                        onDropText = { text, html ->
                            AuraXrStore.send(
                                "moveSelectionToDarlings",
                                JSONObject().put("text", text).put("html", html).toString()
                            )
                        }
                    )
                )
        )
    }
}

@Composable
private fun DropZoneTile(
    title: String,
    subtitle: String,
    hovered: Boolean,
    palette: StudioPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (hovered) palette.accentTint else palette.card)
            .border(
                width = if (hovered) 2.dp else 1.dp,
                color = if (hovered) palette.accent else palette.accent.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            )
            .animateContentSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            color = palette.accent,
            fontSize = if (hovered) 15.sp else 14.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            color = palette.muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun SideSpatialPane(
    state: AuraXrUiState,
    palette: StudioPalette,
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.bg)
            .border(1.dp, palette.hairline, RoundedCornerShape(22.dp))
    ) {
        PaneHeader(
            title = "NOTES & COMMENTS",
            palette = palette,
            onClose = onClose
        )
        HorizontalDivider(color = palette.hairline)

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.cards.isNotEmpty()) {
                item(key = "cards-title") {
                    Text(
                        text = state.cardsTitle.uppercase(),
                        color = palette.muted,
                        fontSize = 11.sp,
                        letterSpacing = 1.6.sp,
                        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
                    )
                }
                items(
                    items = state.cards,
                    key = { "${it.kind}:${it.chId}:${it.id}" }
                ) { card ->
                    SideCardItem(card = card, palette = palette)
                }
            }

            item(key = "stickies-title") {
                Text(
                    text = "NOTES & COMMENTS",
                    color = palette.muted,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.padding(top = if (state.cards.isNotEmpty()) 10.dp else 2.dp, bottom = 2.dp)
                )
            }

            if (state.stickies.isEmpty()) {
                item(key = "stickies-empty") {
                    Text(
                        text = "No notes yet.\n\nHit Ctrl+Shift+X while writing to drop a placeholder — a “come back to this” mark that never breaks your flow.",
                        color = palette.muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            } else {
                items(state.stickies, key = { it.id }) { s ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.card)
                            .border(1.dp, palette.hairline, RoundedCornerShape(10.dp))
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.chapterLabel.ifEmpty { "Note" },
                                color = palette.accent,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "✓",
                                color = palette.muted,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        AuraXrStore.send(
                                            "resolveSticky",
                                            JSONObject().put("id", s.id).toString()
                                        )
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s.text.ifEmpty { "(no words yet)" },
                            color = palette.ink,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SideCardItem(
    card: XrCardItem,
    palette: StudioPalette
) {
    var draft by remember(card.kind, card.chId, card.id) { mutableStateOf(card.text) }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(card.text, focused) {
        if (!focused && card.text != draft) {
            draft = card.text
        }
    }

    LaunchedEffect(draft, card.kind, card.chId, card.id) {
        if (draft == card.text) return@LaunchedEffect
        delay(500)
        AuraXrStore.send(
            "saveCardNote",
            JSONObject()
                .put("kind", card.kind)
                .put("id", card.id)
                .put("chId", card.chId)
                .put("text", draft)
                .toString()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.card)
            .border(
                width = 1.dp,
                color = if (card.current || focused) palette.accent else palette.hairline,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(10.dp)
    ) {
        Text(
            text = card.label.uppercase(),
            color = if (card.current) palette.accent else palette.ink,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    AuraXrStore.send(
                        "focusCard",
                        JSONObject()
                            .put("kind", card.kind)
                            .put("id", card.id)
                            .put("chId", card.chId)
                            .toString()
                    )
                }
        )
        Spacer(Modifier.height(4.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            if (draft.isEmpty()) {
                Text(
                    text = card.placeholder,
                    color = palette.muted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Serif
                )
            }
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = TextStyle(
                    color = palette.ink,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontFamily = FontFamily.Serif
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused }
            )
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
            override fun onEnded(event: DragAndDropEvent) {
                onHoverChange(false)
                AuraXrStore.isDraggingText.value = false
            }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                onHoverChange(false)
                AuraXrStore.isDraggingText.value = false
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
private fun PaneHeader(title: String, palette: StudioPalette, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = palette.muted,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "✕",
            color = palette.muted,
            fontSize = 14.sp,
            modifier = Modifier
                .clickable(onClick = onClose)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun OrbiterCounter(
    text: String,
    palette: StudioPalette,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (hovered) palette.accentTint else Color.Transparent)
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            color = if (hovered) palette.ink else palette.muted,
            fontSize = 12.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun OrbiterTabChip(
    label: String,
    palette: StudioPalette,
    active: Boolean = false,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    active -> palette.ink.copy(alpha = 0.11f)
                    hovered -> palette.ink.copy(alpha = 0.06f)
                    else -> Color.Transparent
                }
            )
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = when {
                active -> palette.ink
                hovered -> palette.ink.copy(alpha = 0.92f)
                else -> palette.muted
            },
            fontSize = 13.sp,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun OrbiterIconButton(
    hoverLabel: String,
    palette: StudioPalette,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (Color) -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val tint = when {
        active -> palette.accent
        hovered -> palette.ink
        else -> palette.ink.copy(alpha = 0.78f)
    }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .size(width = 34.dp, height = 30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    active -> palette.accentTint
                    hovered -> palette.ink.copy(alpha = 0.08f)
                    else -> Color.Transparent
                }
            )
            .hoverable(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .semantics { contentDescription = hoverLabel },
        contentAlignment = Alignment.Center
    ) {
        icon(tint)
        if (hovered) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = IntOffset(0, -with(density) { 36.dp.roundToPx() }),
                properties = PopupProperties(focusable = false, clippingEnabled = false)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.pillBg)
                        .border(1.dp, palette.hairline, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = hoverLabel,
                        color = palette.ink,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuLinesIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = 1.7.dp.toPx()
        listOf(6f, 12f, 18f).forEach { y ->
            drawLine(
                color = tint,
                start = Offset(4f * sx, y * sy),
                end = Offset(20f * sx, y * sy),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun PencilIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val sx = size.width / 24f
        val sy = size.height / 24f
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val p = Path().apply {
            moveTo(16.5f * sx, 3.5f * sy)
            lineTo(20.5f * sx, 7.5f * sy)
            lineTo(8.5f * sx, 19.5f * sy)
            lineTo(3.5f * sx, 20.5f * sy)
            lineTo(4.5f * sx, 15.5f * sy)
            close()
        }
        drawPath(p, color = tint, style = stroke)
    }
}

@Composable
private fun MoreDotsIcon(tint: Color) {
    Canvas(modifier = Modifier.size(15.dp)) {
        val r = 1.4.dp.toPx()
        val cy = size.height / 2f
        listOf(0.24f, 0.5f, 0.76f).forEach { fx ->
            drawCircle(
                color = tint,
                radius = r,
                center = Offset(size.width * fx, cy)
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
