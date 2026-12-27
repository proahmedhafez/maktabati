package com.hafez.maktabati

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import org.apache.pdfbox.rendering.PDFRenderer
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File

class DesktopPdfEngine : PdfEngine {
    override fun open(path: String): PdfDoc? = try {
        val doc = DesktopPdfDoc(path)
        if (doc.pageCount <= 0) {
            doc.close()
            null
        } else {
            doc
        }
    } catch (t: Throwable) {
        null
    }
}

class DesktopPdfDoc(private val path: String) : PdfDoc {

    private val document: PDDocument? = try {
        PDDocument.load(File(path))
    } catch (t: Throwable) {
        null
    }

    override val pageCount: Int get() = document?.numberOfPages ?: 0

    override val title: String?
        get() = try { document?.documentInformation?.title?.trim()?.ifBlank { null } } catch (t: Throwable) { null }

    override val author: String?
        get() = try { document?.documentInformation?.author?.trim()?.ifBlank { null } } catch (t: Throwable) { null }

    override fun renderPage(index: Int, widthPx: Int): ImageBitmap? {
        val doc = document ?: return null
        return try {
            val page = doc.getPage(index)
            val widthPoints = page.mediaBox.width
            val dpi = if (widthPoints <= 0f) 150f else (widthPx.coerceIn(320, 1800) / widthPoints) * 72f
            PDFRenderer(doc).renderImageWithDPI(index, dpi).toComposeImageBitmap()
        } catch (t: Throwable) {
            null
        }
    }

    override fun outline(): List<TocEntry> {
        val doc = document ?: return emptyList()
        val root = try { doc.documentCatalog?.documentOutline } catch (t: Throwable) { null } ?: return emptyList()
        val out = mutableListOf<TocEntry>()
        walk(doc, root.firstChild, 0, out)
        return out
    }

    private fun walk(doc: PDDocument, start: PDOutlineItem?, level: Int, out: MutableList<TocEntry>) {
        var item = start
        while (item != null) {
            val label = try { item.title?.trim().orEmpty() } catch (t: Throwable) { "" }
            var pageIndex = -1
            try {
                val destination = item.destination
                if (destination is PDPageDestination) {
                    val page = destination.page
                    if (page != null) pageIndex = doc.pages.indexOf(page)
                    if (pageIndex < 0) pageIndex = destination.retrievePageNumber()
                }
            } catch (t: Throwable) {
                pageIndex = -1
            }
            if (label.isNotEmpty() && pageIndex in 0 until pageCount) out.add(TocEntry(label, pageIndex, level))
            walk(doc, item.firstChild, level + 1, out)
            item = try { item.nextSibling } catch (t: Throwable) { null }
        }
    }

    override fun pageText(index: Int): String {
        return try {
            val doc = document ?: return ""
            if (index !in 0 until doc.numberOfPages) return ""
            val stripper = PDFTextStripper()
            stripper.startPage = index + 1
            stripper.endPage = index + 1
            stripper.getText(doc).trim()
        } catch (t: Throwable) {
            ""
        }
    }

    override fun close() {
        try { document?.close() } catch (t: Throwable) { }
    }
}
