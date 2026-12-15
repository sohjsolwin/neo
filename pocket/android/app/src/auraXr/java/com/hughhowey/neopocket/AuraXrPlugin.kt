package com.hughhowey.neopocket

import android.content.ClipData
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.DragEvent
import android.view.View
import android.widget.TextView
import com.getcapacitor.JSArray
import com.getcapacitor.JSObject
import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import org.json.JSONObject

@CapacitorPlugin(name = "AuraXr")
class AuraXrPlugin : Plugin() {
    @PluginMethod
    fun isXr(call: PluginCall) {
        val out = JSObject()
        out.put("supported", true)
        out.put("spatial", AuraXrStore.isSpatialMode)
        call.resolve(out)
    }

    @PluginMethod
    fun requestFullSpace(call: PluginCall) {
        activity?.runOnUiThread {
            AuraXrStore.onRequestFullSpace?.invoke()
        }
        call.resolve(JSObject())
    }

    @PluginMethod
    fun requestHomeSpace(call: PluginCall) {
        activity?.runOnUiThread {
            AuraXrStore.onRequestHomeSpace?.invoke()
        }
        call.resolve(JSObject())
    }

    @PluginMethod
    fun setDraggingText(call: PluginCall) {
        AuraXrStore.isDraggingText.value = call.getBoolean("dragging", false) == true
        call.resolve(JSObject())
    }

    @PluginMethod
    fun startTextDrag(call: PluginCall) {
        val text = call.getString("text", "") ?: ""
        val html = call.getString("html", "") ?: ""
        if (text.isBlank()) {
            call.resolve(JSObject().put("started", false))
            return
        }
        activity?.runOnUiThread {
            val web = bridge?.webView
            if (web == null) {
                AuraXrStore.isDraggingText.value = false
                call.resolve(JSObject().put("started", false))
                return@runOnUiThread
            }
            val act = activity
            val density = act.resources.displayMetrics.density
            val preview = TextView(act).apply {
                this.text = text.trim().replace(Regex("\\s+"), " ")
                setTextColor(Color.parseColor("#E4E0D5"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = (220f * density).toInt()
                setPadding(
                    (12f * density).toInt(),
                    (7f * density).toInt(),
                    (12f * density).toInt(),
                    (7f * density).toInt()
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 14f * density
                    setColor(Color.parseColor("#EB141414"))
                    setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#C9A86A"))
                }
            }
            preview.measure(
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            preview.layout(0, 0, preview.measuredWidth, preview.measuredHeight)

            val clip = ClipData.newHtmlText("neo-selection", text, html.ifBlank { text })
            val shadow = View.DragShadowBuilder(preview)
            var launched = false
            var timeoutRunnable: Runnable? = null

            fun launchDrag() {
                if (launched) return
                launched = true
                AuraXrStore.onDropDockReady = null
                timeoutRunnable?.let { web.removeCallbacks(it) }
                val decor = act.window?.decorView
                decor?.setOnDragListener { _, event ->
                    when (event.action) {
                        DragEvent.ACTION_DRAG_STARTED -> true
                        DragEvent.ACTION_DRAG_ENDED -> {
                            AuraXrStore.isDraggingText.value = false
                            decor.setOnDragListener(null)
                            false
                        }
                        else -> false
                    }
                }
                val started = web.startDragAndDrop(clip, shadow, null, View.DRAG_FLAG_GLOBAL)
                if (!started) {
                    AuraXrStore.isDraggingText.value = false
                    decor?.setOnDragListener(null)
                }
                call.resolve(JSObject().put("started", started))
            }

            val fallback = Runnable { launchDrag() }
            timeoutRunnable = fallback
            AuraXrStore.onDropDockReady = {
                web.post { launchDrag() }
            }
            AuraXrStore.isDraggingText.value = true
            // Fallback if DropDockPanel is already positioned or delayed in layout.
            web.postDelayed(fallback, 180L)
        }
    }

    @PluginMethod
    fun syncState(call: PluginCall) {
        val tabsArr: JSArray? = call.getArray("tabs")
        val chaptersArr: JSArray? = call.getArray("chapters")
        val cardsArr: JSArray? = call.getArray("cards")
        val stickiesArr: JSArray? = call.getArray("stickies")
        val darlingsArr: JSArray? = call.getArray("darlings")

        val tabs = ArrayList<XrTabItem>()
        if (tabsArr != null) {
            for (i in 0 until tabsArr.length()) {
                val o: JSONObject = tabsArr.optJSONObject(i) ?: continue
                tabs.add(
                    XrTabItem(
                        id = o.optString("id", ""),
                        label = o.optString("label", "")
                    )
                )
            }
        }

        val chapters = ArrayList<XrChapterItem>()
        if (chaptersArr != null) {
            for (i in 0 until chaptersArr.length()) {
                val o: JSONObject = chaptersArr.optJSONObject(i) ?: continue
                chapters.add(
                    XrChapterItem(
                        id = o.optString("id", ""),
                        label = o.optString("label", ""),
                        title = o.optString("title", ""),
                        words = o.optInt("words", 0),
                        current = o.optBoolean("current", false),
                        hasPlaceholder = o.optBoolean("hasPlaceholder", false)
                    )
                )
            }
        }

        val cards = ArrayList<XrCardItem>()
        if (cardsArr != null) {
            for (i in 0 until cardsArr.length()) {
                val o: JSONObject = cardsArr.optJSONObject(i) ?: continue
                cards.add(
                    XrCardItem(
                        kind = o.optString("kind", ""),
                        id = o.optString("id", ""),
                        chId = o.optString("chId", ""),
                        label = o.optString("label", ""),
                        text = o.optString("text", ""),
                        placeholder = o.optString("placeholder", ""),
                        current = o.optBoolean("current", false)
                    )
                )
            }
        }

        val stickies = ArrayList<XrStickyItem>()
        if (stickiesArr != null) {
            for (i in 0 until stickiesArr.length()) {
                val o: JSONObject = stickiesArr.optJSONObject(i) ?: continue
                stickies.add(
                    XrStickyItem(
                        id = o.optString("id", ""),
                        chapterId = o.optString("chapterId", ""),
                        chapterLabel = o.optString("chapterLabel", ""),
                        text = o.optString("text", "")
                    )
                )
            }
        }

        val darlings = ArrayList<XrDarlingItem>()
        if (darlingsArr != null) {
            for (i in 0 until darlingsArr.length()) {
                val o: JSONObject = darlingsArr.optJSONObject(i) ?: continue
                darlings.add(
                    XrDarlingItem(
                        id = o.optString("id", ""),
                        text = o.optString("text", ""),
                        date = o.optString("date", "")
                    )
                )
            }
        }

        AuraXrStore.state.value = AuraXrUiState(
            inBook = call.getBoolean("inBook", false) == true,
            bookId = call.getString("bookId", "") ?: "",
            bookTitle = call.getString("bookTitle", "") ?: "",
            isScript = call.getBoolean("isScript", false) == true,
            activeTab = call.getString("activeTab", "manuscript") ?: "manuscript",
            wordCount = call.getString("wordCount", "") ?: "",
            goalText = call.getString("goalText", "") ?: "",
            oledOn = call.getBoolean("oledOn", true) == true,
            showFindButton = call.getBoolean("showFindButton", false) == true,
            pageTheme = call.getString("pageTheme", "night") ?: "night",
            tabs = tabs,
            chapters = chapters,
            cardsTitle = call.getString("cardsTitle", "Cards") ?: "Cards",
            cards = cards,
            notesText = call.getString("notesText", "") ?: "",
            stickies = stickies,
            darlings = darlings,
            hasSelection = call.getBoolean("hasSelection", false) == true,
            searchOpen = call.getBoolean("searchOpen", false) == true,
            menuOpen = call.getBoolean("menuOpen", false) == true
        )

        call.resolve(JSObject())
    }
}
