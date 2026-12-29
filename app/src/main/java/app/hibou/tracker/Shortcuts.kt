package app.hibou.tracker

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes

private const val EXTRA_SHORTCUT = "shortcut"

/** The actions on a long press of the app icon. */
enum class Shortcut(val id: String, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    ADD_SET("add_set", R.string.add_set, R.drawable.shortcut_add_set),
    URGE("urge", R.string.shortcut_urge, R.drawable.shortcut_urge),
}

/** Without addictions there is nothing to feel an urge for. */
fun Context.publishShortcuts(hasAddictions: Boolean) {
    getSystemService(ShortcutManager::class.java).dynamicShortcuts =
        Shortcut.entries.filter { it != Shortcut.URGE || hasAddictions }.map { shortcut ->
            ShortcutInfo.Builder(this, shortcut.id)
                .setShortLabel(getString(shortcut.label))
                .setIcon(Icon.createWithResource(this, shortcut.icon))
                .setIntent(shortcutIntent(shortcut))
                .build()
        }
}

/**
 * The same as the intent of the app icon apart from the extra. Otherwise the icon would open a second
 * activity over the one a shortcut has started. The flag closes a system file picker over the app.
 */
internal fun Context.shortcutIntent(shortcut: Shortcut): Intent = Intent(this, MainActivity::class.java)
    .setAction(Intent.ACTION_MAIN)
    .addCategory(Intent.CATEGORY_LAUNCHER)
    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    .putExtra(EXTRA_SHORTCUT, shortcut.id)

/** Null for an ordinary start, and for one from the recent apps, which repeats the intent of an old one. */
internal fun Intent.shortcut(): Shortcut? =
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) {
        null
    } else {
        Shortcut.entries.find { it.id == getStringExtra(EXTRA_SHORTCUT) }
    }
