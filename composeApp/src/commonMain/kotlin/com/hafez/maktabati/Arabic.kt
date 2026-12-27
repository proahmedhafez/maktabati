package com.hafez.maktabati

private val ARABIC_DIGITS = charArrayOf('\u0660','\u0661','\u0662','\u0663','\u0664','\u0665','\u0666','\u0667','\u0668','\u0669')

fun Int.ar(): String {
    val s = this.toString()
    val sb = StringBuilder(s.length)
    for (c in s) {
        if (c in '0'..'9') sb.append(ARABIC_DIGITS[c - '0']) else sb.append(c)
    }
    return sb.toString()
}

fun Long.ar(): String = this.toInt().ar()

/** Arabic-Indic digits with the Arabic thousands separator U+066C. */
fun Int.groupedAr(): String {
    val s = this.toString()
    val sb = StringBuilder()
    for ((i, c) in s.withIndex()) {
        if (i > 0 && (s.length - i) % 3 == 0) sb.append('\u066C')
        sb.append(if (c in '0'..'9') ARABIC_DIGITS[c - '0'] else c)
    }
    return sb.toString()
}

fun percentText(percent: Int): String = percent.ar() + "\u066A"

fun booksCountLabel(n: Int): String = when {
    n <= 0 -> "لا كتب"
    n == 1 -> "كتاب واحد"
    n == 2 -> "كتابان"
    n in 3..10 -> n.ar() + " كتب"
    else -> n.ar() + " كتاب\u064Bا"
}

fun pagesCountLabel(n: Int): String = when {
    n <= 0 -> "لا صفحات"
    n == 1 -> "صفحة واحدة"
    n == 2 -> "صفحتان"
    n in 3..10 -> n.ar() + " صفحات"
    else -> n.ar() + " صفحة"
}

fun shelfCountLabel(n: Int): String = when {
    n <= 0 -> "لا رفوف"
    n == 1 -> "رف واحد"
    n == 2 -> "رفان"
    n in 3..10 -> n.ar() + " رفوف"
    else -> n.ar() + " رف\u064Bا"
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0"
    val kb = bytes / 1024.0
    if (kb < 1024.0) {
        val v = (kb * 10).toInt() / 10.0
        return v.toString() + " كيلوبايت"
    }
    val mb = kb / 1024.0
    val v = (mb * 10).toInt() / 10.0
    return v.toString() + " ميجابايت"
}

fun progressCaption(book: Book): String = when {
    book.finished -> "تم\u0651"
    !book.started -> "لم تبدأ"
    book.format == BookFormat.EPUB -> percentText(book.percent)
    else -> percentText(book.percent) + " \u00B7 صفحة " + (book.position.page + 1).ar()
}

/** Stable per-book seed so a generated cover never changes colour. */
fun coverSeedFor(title: String, author: String): Int {
    var h = 7
    val s = title.trim() + "|" + author.trim()
    for (c in s) h = (h * 31 + c.code) and 0x7fffffff
    return h
}
