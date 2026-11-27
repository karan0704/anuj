package com.karan.anuj.icon

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.karan.anuj.core.ui.theme.AnujPalette
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The pictures the app can have on the phone's home screen: the first one,
 * and one in each colour set's gradient. Each is an activity-alias in the
 * manifest, named after [alias]; exactly one of them is switched on.
 *
 * @property palette the colour set the icon is drawn in; null for the first icon
 */
enum class AppIcon(val alias: String, val palette: AnujPalette?) {
    CLASSIC("Classic", null),
    OCEAN("Ocean", AnujPalette.TEAL),
    INDIGO("Indigo", AnujPalette.IVORY),
    BERRY("Berry", AnujPalette.CHAMPAGNE_ROSE),
    FOREST("Forest", AnujPalette.SAGE_STONE),
    VIOLET("Violet", AnujPalette.SOFT_LAVENDER),
    SUNSET("Sunset", AnujPalette.WARM_MOCHA),
    SKY("Sky", AnujPalette.MISTY_BLUE),
    CORAL("Coral", AnujPalette.PEACH_DUSK),
}

/**
 * Switches the home-screen icon by switching which alias is on. The
 * launcher may take a few seconds to show the new picture, and some
 * launchers move the icon to the end of the home screen.
 */
@Singleton
class AppIconSwitcher @Inject constructor(@ApplicationContext private val context: Context) {

    private fun component(icon: AppIcon) = ComponentName(context.packageName, "$ALIAS_PACKAGE.${icon.alias}")

    /** The icon in use: the alias switched on, or the first one when none has been changed yet. */
    fun current(): AppIcon = AppIcon.entries.firstOrNull { icon ->
        when (context.packageManager.getComponentEnabledSetting(component(icon))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == AppIcon.CLASSIC
            else -> false
        }
    } ?: AppIcon.CLASSIC

    /** Turns [icon]'s alias on first and the others off after, so the app always has one way in from the home screen. */
    fun use(icon: AppIcon) {
        val manager = context.packageManager
        manager.setComponentEnabledSetting(component(icon), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        AppIcon.entries.filter { it != icon }.forEach { other ->
            manager.setComponentEnabledSetting(component(other), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
    }

    private companion object {
        /** The aliases' class names start with the app's code package, which stays the same in every build. */
        const val ALIAS_PACKAGE = "com.karan.anuj.icon"
    }
}
