package com.jinatra.wishplay.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Each theme has its own launcher entry; only the chosen one is switched on. */
object LauncherIcon {
    fun apply(context: Context, family: ThemeFamily) {
        val manager = context.packageManager
        // The new entry goes on first, so the app never drops out of the launcher.
        (listOf(family) + (ThemeFamily.entries - family)).forEach { entry ->
            val name = ComponentName(context.packageName, "com.jinatra.wishplay.Icon${entry.label}")
            val wanted = if (entry == family) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val current = manager.getComponentEnabledSetting(name)
            val unchanged = current == wanted || (current == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT &&
                (entry == ThemeFamily.BLACK) == (entry == family))
            if (!unchanged) manager.setComponentEnabledSetting(name, wanted, PackageManager.DONT_KILL_APP)
        }
    }
}
