package com.hughhowey.neopocket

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
    fun syncState(call: PluginCall) {
        val chaptersArr: JSArray? = call.getArray("chapters")
        val stickiesArr: JSArray? = call.getArray("stickies")
        val darlingsArr: JSArray? = call.getArray("darlings")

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
            pageTheme = call.getString("pageTheme", "night") ?: "night",
            chapters = chapters,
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
