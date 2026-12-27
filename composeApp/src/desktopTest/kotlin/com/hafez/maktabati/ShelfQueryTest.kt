package com.hafez.maktabati

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The shelves screen once showed a card that counted two books over a shelf that opened empty.
 * These tests hold the two sides together: a card's count is the size of the very list the
 * shelf shows, for every shelf, including the built-in ones and an empty library.
 */
class ShelfQueryTest {

    private fun book(
        id: String,
        page: Int = 0,
        total: Int = 10,
        lastOpened: Long = 0L,
        addedAt: Long = 0L,
        format: BookFormat = BookFormat.PDF,
        favorite: Boolean = false,
        shelfIds: List<String> = emptyList()
    ) = Book(
        id = id,
        title = "كتاب " + id,
        author = "مؤلف " + id,
        format = format,
        fileName = id + ".pdf",
        totalPages = total,
        position = ReadingPosition(page = page, updatedAt = lastOpened),
        addedAt = addedAt,
        lastOpenedAt = lastOpened,
        favorite = favorite,
        shelfIds = shelfIds
    )

    /** One book in progress, one never opened, one finished, and a shelf he made with two of them. */
    private fun fixture(): LibraryData {
        val inProgress = book("p", page = 3, total = 10, lastOpened = 500L, addedAt = 100L, shelfIds = listOf("s1"))
        val unread = book("u", page = 0, total = 10, lastOpened = 0L, addedAt = 200L)
        val finished = book("f", page = 9, total = 10, lastOpened = 400L, addedAt = 300L, shelfIds = listOf("s1"))
        return LibraryData(
            books = listOf(inProgress, unread, finished),
            shelves = listOf(Shelf(id = "s1", name = "رفّي"))
        )
    }

    private fun ids(books: List<Book>) = books.map { it.id }

    @Test
    fun eachBuiltInShelfHoldsExactlyTheBooksThatBelongToIt() {
        val data = fixture()
        assertEquals(listOf("p"), ids(smartShelfBooks(data.books, "progress")))
        assertEquals(listOf("u"), ids(smartShelfBooks(data.books, "unread")))
        assertEquals(listOf("f"), ids(smartShelfBooks(data.books, "finished")))
        assertEquals(emptyList(), ids(smartShelfBooks(data.books, "favorite")))
        assertEquals(emptyList(), ids(smartShelfBooks(data.books, "audio")))
    }

    @Test
    fun theThreeStagesPartitionTheLibraryWithNoOverlap() {
        val books = fixture().books
        val progress = smartShelfBooks(books, "progress")
        val unread = smartShelfBooks(books, "unread")
        val finished = smartShelfBooks(books, "finished")
        assertEquals(books.size, progress.size + unread.size + finished.size)
        val all = ids(progress) + ids(unread) + ids(finished)
        assertEquals(all.size, all.toSet().size, "a book must not be on two stages at once")
    }

    @Test
    fun aCardsCountIsTheSizeOfTheShelfItOpens() {
        val data = fixture()
        val cards = shelfCards(data)
        assertTrue(cards.isNotEmpty())
        for (card in cards) {
            val detail = shelfBooks(data, card.key)
            assertEquals(
                ids(card.books), ids(detail),
                "card " + card.key + " counts " + card.books.size + " but its shelf shows " + detail.size
            )
            assertEquals(card.books.size, detail.size)
        }
    }

    @Test
    fun aShelfHeMadeKeepsItsOwnBooks() {
        val data = fixture()
        val card = shelfCards(data).first { it.key == "s1" }
        assertEquals(2, card.books.size)
        assertEquals(listOf("p", "f"), ids(shelfBooks(data, "s1")))
        assertEquals("رفّي", card.title)
    }

    @Test
    fun anEmptyLibraryHasFourShelvesAndEveryOneOfThemIsEmpty() {
        val data = LibraryData()
        val cards = shelfCards(data)
        assertEquals(4, cards.size, "no audio card without an audio book")
        for (card in cards) {
            assertEquals(0, card.books.size)
            assertEquals(0, shelfBooks(data, card.key).size)
        }
        assertEquals(4, shelfCardCount(data))
    }

    @Test
    fun anAudioBookAddsTheAudioShelfAndOnlyThatShelf() {
        val audio = book("a", total = 0, format = BookFormat.AUDIO)
        val data = LibraryData(books = listOf(audio))
        val cards = shelfCards(data)
        assertEquals(5, cards.size)
        assertEquals(listOf("a"), ids(shelfBooks(data, "audio")))
        assertEquals(listOf("a"), ids(shelfBooks(data, "unread")))
        assertEquals(emptyList(), ids(shelfBooks(data, "progress")))
        for (card in cards) {
            assertEquals(ids(card.books), ids(shelfBooks(data, card.key)))
        }
    }

    @Test
    fun aShelfWithNoBooksStillOpensToNothingAndSaysSo() {
        val data = LibraryData(
            books = listOf(book("x")),
            shelves = listOf(Shelf(id = "empty", name = "فاضي"))
        )
        val card = shelfCards(data).first { it.key == "empty" }
        assertEquals(0, card.books.size)
        assertEquals(0, shelfBooks(data, "empty").size)
    }
}
