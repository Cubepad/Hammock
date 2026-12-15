package app.hammock

import android.content.Context
import android.content.Intent

/** Intents that open Hammock from outside: notifications and the home screen widget. */
object AppIntents {
    /** The library item to show on launch; absent or 0 opens Home. */
    const val EXTRA_ITEM_ID = "app.hammock.extra.ITEM_ID"

    /** Opens Hammock fresh, on [itemId]'s page when given, with Home behind it for back. */
    fun open(context: Context, itemId: Long? = null): Intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .apply { if (itemId != null) putExtra(EXTRA_ITEM_ID, itemId) }
}
