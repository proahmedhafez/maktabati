package com.hafez.maktabati

import androidx.compose.ui.geometry.Rect

/**
 * Where the cover that was just tapped sits on screen, in window coordinates.
 * The reader reads it on open so it can grow out of that exact spot.
 */
object CoverRectHolder {
    var rect: Rect? = null
    /** Live rect per book, kept current by the cards themselves. The row can re-sort
     *  between the tap and the close (opening a book bumps it), so the close must look
     *  up where the book sits NOW, not where it sat when it was tapped. */
    val rects: MutableMap<String, Rect> = mutableMapOf()
}

/**
 * Harness-only. The desktop window used for recordings does not receive synthetic drag or
 * wheel events, so a row-scroll recording is driven from here instead of a real gesture.
 * Never set in a shipped build.
 */
// Recording aid only: the desktop capture window receives clicks but not drags,
// so pull-to-refresh cannot be driven by a real gesture there.
/**
 * Which cards have already been seen on screen. A card that was already there when the row
 * first composed starts fully visible; only genuinely new arrivals animate in. Gating
 * visibility on an entrance animation risks a cancelled animation leaving a book invisible,
 * and an invisible book on a shelf is an unreachable book.
 */
object SettleTracker {
    private val seen = mutableSetOf<String>()

    fun isNew(id: String): Boolean = seen.add(id)
}
