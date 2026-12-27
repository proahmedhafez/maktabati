package com.hafez.maktabati

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

sealed class EpubBlock {
    data class Heading(val text: AnnotatedString, val level: Int) : EpubBlock()
    data class Paragraph(val text: AnnotatedString) : EpubBlock()
    data class Quote(val text: AnnotatedString) : EpubBlock()
    data class Bullet(val text: AnnotatedString, val marker: String) : EpubBlock()
    data class Rule(val id: Int = 0) : EpubBlock()
}

class EpubChapter(val title: String, val blocks: List<EpubBlock>)

class EpubBook(
    val title: String,
    val author: String,
    val chapters: List<EpubChapter>,
    val toc: List<TocEntry>,
    val coverBytes: ByteArray?
)

private val BLOCK_TAGS = setOf(
    "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "blockquote",
    "table", "tr", "section", "article", "figure", "hr", "pre"
)

private fun localName(raw: String): String = raw.substringAfter(':').lowercase()

object EpubParser {

    fun parse(bytes: ByteArray): EpubBook? {
        val entries = unzip(bytes)
        if (entries.isEmpty()) return null
        val files = mutableMapOf<String, ByteArray>()
        for ((k, v) in entries) files[k.removePrefix("/")] = v
        val lower = mutableMapOf<String, String>()
        for (k in files.keys) lower.putIfAbsent(k.lowercase(), k)

        fun read(path: String): ByteArray? {
            files[path]?.let { return it }
            val real = lower[path.lowercase()] ?: return null
            return files[real]
        }

        fun readText(path: String): String? = read(path)?.decodeToString()

        var opfPath: String? = null
        val containerText = readText("META-INF/container.xml")
        if (containerText != null) {
            val root = parseXml(containerText)
            val rootFile = root.descendants("rootfile").firstOrNull()
            opfPath = rootFile?.attr("full-path")
        }
        if (opfPath == null) {
            opfPath = files.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
        }
        val opf = opfPath ?: return null
        val opfText = readText(opf) ?: return null
        val opfDir = dirOf(opf)
        val opfRoot = parseXml(opfText)

        val metadata = opfRoot.descendants("metadata").firstOrNull() ?: opfRoot
        var title = ""
        var author = ""
        for (node in metadata.children) {
            when (localName(node.name)) {
                "title" -> if (title.isBlank()) title = node.textContent().trim()
                "creator" -> if (author.isBlank()) author = node.textContent().trim()
            }
        }

        val manifest = mutableMapOf<String, XmlNode>()
        val manifestNode = opfRoot.descendants("manifest").firstOrNull()
        if (manifestNode != null) {
            for (item in manifestNode.childrenNamed("item")) {
                val id = item.attr("id") ?: continue
                manifest[id] = item
            }
        }

        var coverBytes: ByteArray? = null
        var coverHref: String? = null
        for (item in manifest.values) {
            val props = item.attr("properties") ?: ""
            if (props.split(' ').any { it.equals("cover-image", ignoreCase = true) }) {
                coverHref = item.attr("href")
                break
            }
        }
        if (coverHref == null) {
            var coverId: String? = null
            for (meta in opfRoot.descendants("meta")) {
                if ((meta.attr("name") ?: "").equals("cover", ignoreCase = true)) coverId = meta.attr("content")
            }
            if (coverId != null) coverHref = manifest[coverId]?.attr("href")
        }
        if (coverHref == null) {
            coverHref = manifest.values.firstOrNull {
                val href = it.attr("href") ?: ""
                val type = it.attr("media-type") ?: ""
                type.startsWith("image/") && href.contains("cover", ignoreCase = true)
            }?.attr("href")
        }
        if (coverHref != null) coverBytes = read(resolvePath(opfDir, coverHref))

        val spineNode = opfRoot.descendants("spine").firstOrNull()
        val spineIds = mutableListOf<String>()
        if (spineNode != null) {
            for (ref in spineNode.childrenNamed("itemref")) {
                val idref = ref.attr("idref") ?: continue
                spineIds.add(idref)
            }
        }

        val tocLabels = mutableMapOf<String, String>()
        var navPath: String? = null
        for (item in manifest.values) {
            val props = item.attr("properties") ?: ""
            if (props.split(' ').any { it.equals("nav", ignoreCase = true) }) {
                navPath = item.attr("href")
                break
            }
        }
        var ncxPath: String? = null
        val tocId = spineNode?.attr("toc")
        if (tocId != null) ncxPath = manifest[tocId]?.attr("href")
        if (ncxPath == null) {
            ncxPath = manifest.values.firstOrNull {
                (it.attr("media-type") ?: "").contains("ncx", ignoreCase = true)
            }?.attr("href")
        }

        // Build chapters in spine order, skipping documents that render nothing.
        val chapterFiles = mutableListOf<String>()
        val chapterTitles = mutableListOf<String>()
        val chapters = mutableListOf<EpubChapter>()
        val spineToChapter = mutableMapOf<Int, Int>()
        spineIds.forEachIndexed { spineIndex, id ->
            val item = manifest[id] ?: return@forEachIndexed
            val href = item.attr("href") ?: return@forEachIndexed
            val path = resolvePath(opfDir, href)
            val text = readText(path) ?: return@forEachIndexed
            val blocks = parseXhtmlBlocks(text)
            if (blocks.isEmpty()) return@forEachIndexed
            val heading = blocks.filterIsInstance<EpubBlock.Heading>().firstOrNull()
            val guess = heading?.text?.text?.trim().orEmpty()
            spineToChapter[spineIndex] = chapters.size
            chapterFiles.add(path)
            chapterTitles.add(guess)
            chapters.add(EpubChapter(guess, blocks))
        }
        if (chapters.isEmpty()) return null

        val tocEntries = mutableListOf<TocEntry>()
        fun chapterIndexOf(href: String): Int {
            val target = resolvePath(opfDir, href)
            val idx = chapterFiles.indexOfFirst { it.equals(target, ignoreCase = true) }
            return idx
        }
        if (navPath != null) {
            val navText = readText(resolvePath(opfDir, navPath!!))
            if (navText != null) {
                val navRoot = parseXml(navText)
                val navs = navRoot.descendants("nav")
                val tocNav = navs.firstOrNull { (it.attr("epub:type") ?: it.attr("type") ?: "").contains("toc", ignoreCase = true) }
                    ?: navs.firstOrNull()
                val ol = tocNav?.descendants("ol")?.firstOrNull()
                if (ol != null) walkNavList(ol, 0, tocEntries, ::chapterIndexOf)
            }
        }
        if (tocEntries.isEmpty() && ncxPath != null) {
            val ncxText = readText(resolvePath(opfDir, ncxPath!!))
            if (ncxText != null) {
                val ncxRoot = parseXml(ncxText)
                val navMap = ncxRoot.descendants("navMap").firstOrNull()
                if (navMap != null) walkNavPoints(navMap, 0, tocEntries, ::chapterIndexOf)
            }
        }
        if (tocEntries.isEmpty()) {
            chapters.forEachIndexed { index, chapter ->
                val label = chapter.title.ifBlank { "الفصل " + (index + 1).ar() }
                tocEntries.add(TocEntry(label, index, 0))
            }
        }

        // Fill chapter titles from the table of contents when the document itself had no heading.
        val titled = chapters.mapIndexed { index, chapter ->
            val fromToc = tocEntries.firstOrNull { it.page == index }?.title
            val name = chapter.title.ifBlank { fromToc.orEmpty() }
            EpubChapter(name, chapter.blocks)
        }

        return EpubBook(
            title = title,
            author = author,
            chapters = titled,
            toc = tocEntries,
            coverBytes = coverBytes
        )
    }

    private fun walkNavList(
        ol: XmlNode,
        level: Int,
        out: MutableList<TocEntry>,
        chapterIndexOf: (String) -> Int
    ) {
        for (li in ol.childrenNamed("li")) {
            val anchor = li.child("a") ?: li.descendants("a").firstOrNull()
            val label = anchor?.textContent()?.let { cleanInline(it) }.orEmpty()
            val href = anchor?.attr("href")
            if (label.isNotBlank() && href != null) {
                val index = chapterIndexOf(href)
                if (index >= 0) out.add(TocEntry(label, index, level))
            }
            val sub = li.child("ol") ?: li.childrenNamed("ol").firstOrNull()
            if (sub != null) walkNavList(sub, level + 1, out, chapterIndexOf)
        }
    }

    private fun walkNavPoints(
        parent: XmlNode,
        level: Int,
        out: MutableList<TocEntry>,
        chapterIndexOf: (String) -> Int
    ) {
        for (point in parent.childrenNamed("navPoint")) {
            val label = point.child("navLabel")?.child("text")?.textContent()?.let { cleanInline(it) }.orEmpty()
            val src = point.child("content")?.attr("src")
            if (label.isNotBlank() && src != null) {
                val index = chapterIndexOf(src)
                if (index >= 0) out.add(TocEntry(label, index, level))
            }
            walkNavPoints(point, level + 1, out, chapterIndexOf)
        }
    }

    fun parseXhtmlBlocks(source: String): List<EpubBlock> {
        val root = parseXml(source)
        val body = root.descendants("body").firstOrNull() ?: root
        val out = mutableListOf<EpubBlock>()
        walkBlocks(body, out)
        return out
    }

    private fun walkBlocks(node: XmlNode, out: MutableList<EpubBlock>) {
        for (child in node.children) {
            val tag = localName(child.name)
            when (tag) {
                "h1", "h2", "h3", "h4", "h5", "h6" -> {
                    val text = inlineText(child)
                    if (text.text.isNotBlank()) out.add(EpubBlock.Heading(text, tag.substring(1).toIntOrNull() ?: 1))
                }
                "p" -> {
                    val text = inlineText(child)
                    if (text.text.isNotBlank()) out.add(EpubBlock.Paragraph(text))
                }
                "blockquote" -> {
                    val text = inlineText(child)
                    if (text.text.isNotBlank()) out.add(EpubBlock.Quote(text))
                }
                "li" -> {
                    val text = inlineText(child)
                    if (text.text.isNotBlank()) out.add(EpubBlock.Bullet(text, "\u2022"))
                }
                "hr" -> out.add(EpubBlock.Rule())
                "br", "img", "image", "svg", "script", "style", "head", "title", "meta", "link" -> {}
                "ul", "ol", "table", "tbody", "thead", "tr", "section", "article", "div", "main",
                "figure", "figcaption", "header", "footer", "nav", "aside", "dl", "dd", "dt" -> {
                    val hasBlocks = child.children.any { BLOCK_TAGS.contains(localName(it.name)) }
                    if (hasBlocks) walkBlocks(child, out) else {
                        val text = inlineText(child)
                        if (text.text.isNotBlank()) out.add(EpubBlock.Paragraph(text))
                    }
                }
                else -> {
                    val hasBlocks = child.children.any { BLOCK_TAGS.contains(localName(it.name)) }
                    if (hasBlocks) walkBlocks(child, out) else {
                        val text = inlineText(child)
                        if (text.text.isNotBlank()) out.add(EpubBlock.Paragraph(text))
                    }
                }
            }
        }
    }

    private fun inlineText(node: XmlNode): AnnotatedString = buildAnnotatedString {
        appendInline(node, this, false, false)
    }

    private fun appendInline(
        node: XmlNode,
        builder: AnnotatedString.Builder,
        bold: Boolean,
        italic: Boolean
    ) {
        if (node.text.isNotEmpty()) {
            val cleaned = normalizeSpace(node.text)
            if (cleaned.isNotEmpty()) {
                builder.withStyle(
                    SpanStyle(
                        fontWeight = if (bold) FontWeight.SemiBold else null,
                        fontStyle = if (italic) FontStyle.Italic else null
                    )
                ) { builder.append(cleaned) }
            }
        }
        for (child in node.children) {
            when (localName(child.name)) {
                "br" -> builder.append("\n")
                "strong", "b" -> appendInline(child, builder, true, italic)
                "em", "i" -> appendInline(child, builder, bold, true)
                "script", "style" -> {}
                else -> appendInline(child, builder, bold, italic)
            }
        }
    }
}

fun normalizeSpace(value: String): String {
    val sb = StringBuilder(value.length)
    var lastSpace = false
    for (c in value) {
        if (c == ' ' || c == '\n' || c == '\t' || c == '\r' || c == '\u00A0') {
            if (!lastSpace) sb.append(' ')
            lastSpace = true
        } else {
            sb.append(c)
            lastSpace = false
        }
    }
    return sb.toString()
}

fun cleanInline(value: String): String = normalizeSpace(value).trim()

object TxtParser {
    fun parse(bytes: ByteArray): EpubBook? {
        var text = bytes.decodeToString()
        if (text.startsWith("\uFEFF")) text = text.drop(1)
        if (text.isBlank()) return null
        val paragraphs = text.split(Regex("\\n\\s*\\n"))
        val blocks = mutableListOf<EpubBlock>()
        for (p in paragraphs) {
            val clean = p.replace("\r", "").trim()
            if (clean.isEmpty()) continue
            blocks.add(EpubBlock.Paragraph(AnnotatedString(normalizeSpace(clean).trim())))
        }
        if (blocks.isEmpty()) return null
        // Long text files are split into pseudo chapters of about 120 paragraphs for navigation.
        val chunkSize = 120
        val chapters = mutableListOf<EpubChapter>()
        var index = 0
        var part = 1
        while (index < blocks.size) {
            val end = minOf(index + chunkSize, blocks.size)
            chapters.add(EpubChapter("الجزء " + part.ar(), blocks.subList(index, end).toList()))
            index = end
            part++
        }
        val toc = chapters.mapIndexed { i, c -> TocEntry(c.title, i, 0) }
        return EpubBook("", "", chapters, toc, null)
    }
}
