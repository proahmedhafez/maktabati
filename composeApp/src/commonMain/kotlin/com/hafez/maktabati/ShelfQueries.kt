package com.hafez.maktabati

/**
 * Who is on a built-in shelf.
 *
 * This is the only definition. The shelf's card and the shelf itself both call it, so a card
 * that says two books and a shelf that shows none is not possible by construction: the count
 * is the size of the very list the shelf shows.
 */
fun smartShelfBooks(books: List<Book>, kind: String): List<Book> = when (kind) {
    "progress" -> books.filter { it.inProgress }.sortedByDescending { it.lastOpenedAt }
    "unread" -> books.filter { !it.started }.sortedByDescending { it.addedAt }
    "finished" -> books.filter { it.finished }.sortedByDescending { it.lastOpenedAt }
    "favorite" -> books.filter { it.favorite }.sortedByDescending { it.addedAt }
    "audio" -> books.filter { it.format == BookFormat.AUDIO }.sortedByDescending { it.addedAt }
    else -> books.sortedByDescending { it.addedAt }
}

/**
 * The books on a shelf, whether he made it or the app did.
 * A shelf he made keeps a list of its books; a built-in one is worked out from the books.
 */
fun shelfBooks(data: LibraryData, shelfId: String): List<Book> {
    val shelf = data.shelves.firstOrNull { it.id == shelfId }
    return if (shelf != null) data.books.filter { it.shelfIds.contains(shelf.id) }
    else smartShelfBooks(data.books, shelfId)
}
