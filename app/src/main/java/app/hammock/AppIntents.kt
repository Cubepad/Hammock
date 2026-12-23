package app.hammock

import android.content.Context
import android.content.Intent

/** What Hammock was opened for, when it wasn't simply opened. */
sealed interface Arrival {
    /** A library item's page, from a notification or the widget. */
    data class Item(val id: Long) : Arrival

    /** Words or a link another app shared, or text selected in it. */
    data class Shared(val text: String?, val subject: String?) : Arrival

    /** The app icon's Search shortcut. */
    data object Search : Arrival

    /** The app icon's "Pick for me" shortcut. */
    data object Pick : Arrival
}

/** Intents that open Hammock from outside: notifications, the widget, app shortcuts and shares. */
object AppIntents {
    /** The library item to show on launch; absent or 0 opens Home. */
    const val EXTRA_ITEM_ID = "app.hammock.extra.ITEM_ID"

    // Named in res/xml/shortcuts.xml too.
    const val ACTION_SEARCH = "app.hammock.action.SEARCH"
    const val ACTION_PICK = "app.hammock.action.PICK"

    /** Other apps can share any amount of text; a title is always near the start. */
    private const val MAX_SHARED = 2_000

    /** Opens Hammock fresh, on [itemId]'s page when given, with Home behind it for back. */
    fun open(context: Context, itemId: Long? = null): Intent = Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        .apply { if (itemId != null) putExtra(EXTRA_ITEM_ID, itemId) }

    /** What [intent] asks for, or null for a plain launch. */
    fun read(intent: Intent): Arrival? = when (intent.action) {
        Intent.ACTION_SEND -> Arrival.Shared(
            text = intent.words(Intent.EXTRA_TEXT),
            subject = intent.words(Intent.EXTRA_SUBJECT) ?: intent.words(Intent.EXTRA_TITLE)
        )

        Intent.ACTION_PROCESS_TEXT -> Arrival.Shared(intent.words(Intent.EXTRA_PROCESS_TEXT), subject = null)

        ACTION_SEARCH -> Arrival.Search

        ACTION_PICK -> Arrival.Pick

        else -> intent.getLongExtra(EXTRA_ITEM_ID, 0L).takeIf { it > 0L }?.let(Arrival::Item)
    }

    private fun Intent.words(extra: String): String? =
        getCharSequenceExtra(extra)?.toString()?.take(MAX_SHARED)?.takeIf(String::isNotBlank)
}
