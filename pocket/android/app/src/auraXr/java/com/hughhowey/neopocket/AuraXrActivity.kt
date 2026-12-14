package com.hughhowey.neopocket

import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONObject

class AuraXrActivity : MainActivity() {
    private val hasSpatialXr: Boolean
        get() = packageManager.hasSystemFeature("android.software.xr.api.spatial")

    override fun onCreate(savedInstanceState: Bundle?) {
        val spatialXr = hasSpatialXr
        if (spatialXr) {
            registerPlugin(AuraXrPlugin::class.java)
        }
        super.onCreate(savedInstanceState)
        if (!spatialXr) return

        paintBehindThePage(Color.BLACK)

        AuraXrStore.dispatchCommand = { action, payloadJson ->
            runOnUiThread {
                val web = bridge?.webView ?: return@runOnUiThread
                val js = "window.auraXrCommand && window.auraXrCommand(" +
                    JSONObject.quote(action) + "," +
                    JSONObject.quote(payloadJson) + ")"
                web.evaluateJavascript(js, null)
            }
        }

        val web = bridge?.webView ?: return
        (web.parent as? ViewGroup)?.removeView(web)
        setContent {
            AuraXrStudio(webView = web)
        }
    }

    override fun onDestroy() {
        AuraXrStore.dispatchCommand = null
        super.onDestroy()
    }
}

@Composable
internal fun WebPanelContent(webView: WebView) {
    AndroidView(
        factory = {
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView
        },
        onRelease = { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        },
        modifier = Modifier.fillMaxSize()
    )
}
