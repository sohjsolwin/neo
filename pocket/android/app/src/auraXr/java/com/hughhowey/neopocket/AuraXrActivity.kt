package com.hughhowey.neopocket

import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.xr.compose.platform.LocalSpatialCapabilities
import androidx.xr.compose.spatial.Subspace
import androidx.xr.compose.subspace.SpatialPanel
import androidx.xr.compose.subspace.layout.SpatialRoundedCornerShape
import androidx.xr.compose.subspace.layout.SubspaceModifier
import androidx.xr.compose.subspace.layout.height
import androidx.xr.compose.subspace.layout.movable
import androidx.xr.compose.subspace.layout.resizable
import androidx.xr.compose.subspace.layout.width
import org.json.JSONObject

class AuraXrActivity : MainActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        registerPlugin(AuraXrPlugin::class.java)
        super.onCreate(savedInstanceState)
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
            AuraXrRoot(webView = web)
        }
    }

    override fun onDestroy() {
        AuraXrStore.dispatchCommand = null
        super.onDestroy()
    }
}

@Composable
private fun AuraXrRoot(webView: WebView) {
    val spatialEnabled = LocalSpatialCapabilities.current.isSpatialUiEnabled
    if (spatialEnabled) {
        Subspace {
            SpatialPanel(
                modifier = SubspaceModifier
                    .width(920.dp)
                    .height(720.dp)
                    .movable()
                    .resizable(),
                shape = SpatialRoundedCornerShape(CornerSize(24.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ComposeColor.Black)
                ) {
                    WebPanelContent(webView = webView)
                }
            }
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeColor.Black)
        ) {
            WebPanelContent(webView = webView)
        }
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
