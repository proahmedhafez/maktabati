package com.hafez.maktabati

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EbookPathTest {

    @Test
    fun firstLevelStripsTheHallOnly() {
        assertEquals(
            "القرن 02 هـ",
            relativeDirName("History & Biography/القرن 02 هـ", "History & Biography")
        )
    }

    @Test
    fun secondLevelDoesNotRepeatTheSegmentItStandsIn() {
        // This is the shipped defect: the old code stripped only the hall, so the path came
        // back as "History & Biography/القرن 02 هـ/القرن 02 هـ/الحسن البصري" and 404'd.
        val rel = relativeDirName(
            "History & Biography/القرن 02 هـ/الحسن البصري",
            "History & Biography/القرن 02 هـ"
        )
        assertEquals("الحسن البصري", rel)
        val built = "History & Biography/القرن 02 هـ" + "/" + rel
        assertEquals("History & Biography/القرن 02 هـ/الحسن البصري", built)
        assertTrue(!built.contains("القرن 02 هـ/القرن 02 هـ"))
    }

    @Test
    fun englishAuthorFolderKeepsItsComma() {
        assertEquals(
            "Jefferson, Thomas",
            relativeDirName("History & Biography/Jefferson, Thomas", "History & Biography")
        )
    }

    @Test
    fun unknownPrefixFallsBackToTheWholePath() {
        assertEquals("a/b", relativeDirName("a/b", "other"))
    }

    @Test
    fun trailingSlashesAreIgnored() {
        assertEquals("x", relativeDirName("/h/x/", "/h/"))
    }
}

class CountFormatTest {

    @Test
    fun countsCarryOneSeparatorStyle() {
        assertEquals("٦١٢", 612.groupedAr())
        assertEquals("١١٬٤٩٩", 11499.groupedAr())
        assertEquals("٨٤٬٠٥٨", 84058.groupedAr())
        assertEquals("١٩٬٣٨٦", 19386.groupedAr())
    }

    @Test
    fun noGroupingBelowAThousand() {
        assertEquals("١", 1.groupedAr())
        assertEquals("٩٩٩", 999.groupedAr())
        assertEquals("١٬٠٠٠", 1000.groupedAr())
    }
}

class MetadataMatchTest {

    private fun cand(title: String, vararg authors: String, cover: String = "123") =
        MatchCandidate(title, authors.toList(), cover)

    @Test
    fun diacriticsAndLetterFormsDoNotBlockAMatch() {
        val m = MetadataMatch.decide("مقدمة ابن خلدون", "", cand("مقدّمة ابن خلدون"))
        assertEquals("مقدّمة ابن خلدون", m?.title)
    }

    @Test
    fun aSubtitleTailIsNotADifferentBook() {
        val m = MetadataMatch.decide("البداية والنهاية", "", cand("البداية والنهاية : في التاريخ"))
        assertEquals("البداية والنهاية : في التاريخ", m?.title)
    }

    @Test
    fun aDifferentTitleIsNeverAMatch() {
        assertNull(MetadataMatch.decide("البداية والنهاية", "", cand("البداية والنهاية في التاريخ الإسلامي")))
        assertNull(MetadataMatch.decide("مقدمة ابن خلدون", "", cand("مختصر مقدمة ابن خلدون")))
        assertNull(MetadataMatch.decide("الأيام", "", cand("الأغاني")))
    }

    @Test
    fun aTranslatedAuthorDoesNotVetoAnExactTitle() {
        // Arabic book, Latin record: the title is exact, so the cover may be taken, but the
        // author stays the one the book carries.
        val m = MetadataMatch.decide("مقدمة ابن خلدون", "ابن خلدون", cand("مقدمة ابن خلدون", "Ibn Khaldūn"))
        assertEquals("ابن خلدون", m?.author)
        assertEquals("123", m?.coverId)
    }

    @Test
    fun aDisagreeingAuthorInTheSameScriptVetoesTheMatch() {
        assertNull(MetadataMatch.decide("الأيام", "طه حسين", cand("الأيام", "عباس محمود العقاد")))
    }

    @Test
    fun anAgreeingAuthorIsTakenFromTheRecord() {
        val m = MetadataMatch.decide("الأيام", "طه حسين", cand("الأيام", "طه حسين"))
        assertEquals("طه حسين", m?.author)
    }

    @Test
    fun anEmptyBookAuthorTakesTheRecordAuthor() {
        val m = MetadataMatch.decide("كليلة ودمنة", "", cand("كليلة ودمنة", "ابن المقفع"))
        assertEquals("ابن المقفع", m?.author)
    }

    @Test
    fun normalisationReducesTheSameTitleToOneForm() {
        assertEquals(
            MetadataMatch.normalizeForMatch("الْبِدَايَةُ وَالنِّهَايَة"),
            MetadataMatch.normalizeForMatch("البدايه والنهايه")
        )
    }

    @Test
    fun aTitleAloneIsNotEnoughWhenSeveralWorksShareIt() {
        // The same title can be two different books: a children's book about the Declaration
        // is not the Declaration. With no author of its own, the book stays unmatched.
        val candidates = listOf(
            cand("The Declaration of Independence", "Lora Polack Oberle"),
            cand("The Declaration of Independence", "Thomas Jefferson")
        )
        assertNull(MetadataMatch.pickMatch("The Declaration of Independence", "", candidates))
    }

    @Test
    fun aTitleAloneIsEnoughWhenEveryRecordNamesTheSameAuthor() {
        val candidates = listOf(
            cand("الأيام", "Ṭāhā Ḥusayn", cover = "11"),
            cand("الأيام", "Ṭāhā Ḥusayn", cover = "12")
        )
        assertEquals("11", MetadataMatch.pickMatch("الأيام", "", candidates)?.coverId)
    }

    @Test
    fun aSingleRecordIsEnoughWithNoAuthor() {
        val candidates = listOf(cand("الأيام", "Ṭāhā Ḥusayn", cover = "7"))
        assertEquals("7", MetadataMatch.pickMatch("الأيام", "", candidates)?.coverId)
    }

    @Test
    fun aBookWithItsOwnAuthorUsesTheAgreeingRecord() {
        val candidates = listOf(
            cand("الأيام", "عباس محمود العقاد"),
            cand("الأيام", "طه حسين", cover = "9")
        )
        assertEquals("9", MetadataMatch.pickMatch("الأيام", "طه حسين", candidates)?.coverId)
    }
}

class CoverClassifyTest {

    @Test
    fun aFlatSaturatedCoverIsGutenbergsOwnArt() {
        // Measured: generated art scores 0.59 to 0.68, a real scan 0.01 to 0.33.
        assertTrue(autoGeneratedFromSamples(highSaturation = 67, total = 100))
        assertTrue(autoGeneratedFromSamples(highSaturation = 59, total = 100))
    }

    @Test
    fun aPaperTonedCoverIsARealScan() {
        assertTrue(!autoGeneratedFromSamples(highSaturation = 33, total = 100))
        assertTrue(!autoGeneratedFromSamples(highSaturation = 2, total = 100))
    }

    @Test
    fun exactlyHalfIsNotEnough() {
        assertTrue(!autoGeneratedFromSamples(highSaturation = 50, total = 100))
    }

    @Test
    fun nothingSampledIsNeverAutoGenerated() {
        assertTrue(!autoGeneratedFromSamples(highSaturation = 0, total = 0))
    }
}
