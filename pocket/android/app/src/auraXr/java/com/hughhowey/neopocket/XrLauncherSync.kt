package com.hughhowey.neopocket

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager

internal object XrLauncherSync {
    private const val FEATURE_XR_API_SPATIAL = "android.software.xr.api.spatial"
    private const val ALIAS_CLASS = "com.hughhowey.neopocket.NeoXrLauncher"

    fun isXrDevice(context: Context): Boolean =
        context.packageManager.hasSystemFeature(FEATURE_XR_API_SPATIAL)

    fun sync(context: Context) {
        val pm = context.packageManager
        val component = ComponentName(context.packageName, ALIAS_CLASS)
        val current = pm.getComponentEnabledSetting(component)
        if (isXrDevice(context)) {
            if (current != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        } else {
            if (current != PackageManager.COMPONENT_ENABLED_STATE_DISABLED &&
                current != PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            ) {
                pm.setComponentEnabledSetting(
                    component,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}

class NeoXrApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        XrLauncherSync.sync(this)
    }
}

class XrLauncherSyncReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            XrLauncherSync.sync(context)
        }
    }
}
