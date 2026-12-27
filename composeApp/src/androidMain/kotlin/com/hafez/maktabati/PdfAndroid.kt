package com.hafez.maktabati

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.rendering.PDFRenderer as PdfBoxRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File

class AndroidPdfEngine : PdfEngine {
    override fun open(path: String): PdfDoc? = try {
        val doc = AndroidPdfDoc(path)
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

/**
 * Pages are drawn with the platform renderer (fast, and the same engine every
 * Android PDF app uses). PDFBox is only used for the table of contents, the
 * document title and the text layer; if the platform renderer refuses a file we
 * fall back to drawing with PDFBox instead.
 */
class AndroidPdfDoc(private val path: String) : PdfDoc {

    private val descriptor: ParcelFileDescriptor? = try {
        ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
    } catch (t: Throwable) {
        null
    }

    private val renderer: PdfRenderer? = try {
        descriptor?.let { PdfRenderer(it) }
    } catch (t: Throwable) {
        null
    }

    private val pdfBox: PDDocument? = try {
        PDDocument.load(File(path))
    } catch (t: Throwable) {
        null
    }

    override val pageCount: Int
        get() = renderer?.pageCount ?: pdfBox?.numberOfPages ?: 0

    override val title: String?
        get() = try { pdfBox?.documentInformation?.title?.trim()?.ifBlank { null } } catch (t: Throwable) { null }

    override val author: String?
        get() = try { pdfBox?.documentInformation?.author?.trim()?.ifBlank { null } } catch (t: Throwable) { null }

    override fun renderPage(index: Int, widthPx: Int): ImageBitmap? {
        val targetWidth = widthPx.coerceIn(320, 1800)
        val fromPlatform = try {
            renderer?.let { renderWithPlatform(it, index, targetWidth) }
        } catch (t: Throwable) {
            null
        }
        if (fromPlatform != null) return fromPlatform
        return try {
            val document = pdfBox ?: return null
            val page = document.getPage(index)
            val widthPoints = page.mediaBox.width
            val dpi = if (widthPoints <= 0f) 150f else (targetWidth / widthPoints) * 72f
            PdfBoxRenderer(document).renderImageWithDPI(index, dpi).asImageBitmap()
        } catch (t: Throwable) {
            null
        }
    }

    private fun renderWithPlatform(renderer: PdfRenderer, index: Int, targetWidth: Int): ImageBitmap? {
        renderer.openPage(index).use { page ->
            val ratio = page.height.toFloat() / page.width.toFloat()
            val height = (targetWidth * ratio).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(targetWidth, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            val matrix = Matrix()
            matrix.setScale(targetWidth.toFloat() / page.width, height.toFloat() / page.height)
            page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            return bitmap.asImageBitmap()
        }
    }

    override fun outline(): List<TocEntry> {
        val document = pdfBox ?: return emptyList()
        val root = try { document.documentCatalog?.documentOutline } catch (t: Throwable) { null } ?: return emptyList()
        val out = mutableListOf<TocEntry>()
        walkOutline(document, root.firstChild, 0, out)
        return out
    }

    private fun walkOutline(document: PDDocument, start: PDOutlineItem?, level: Int, out: MutableList<TocEntry>) {
        var item = start
        while (item != null) {
            val label = try { item.title?.trim().orEmpty() } catch (t: Throwable) { "" }
            var pageIndex = -1
            try {
                val destination = item.destination
                if (destination is PDPageDestination) {
                    val page = destination.page
                    if (page != null) pageIndex = document.pages.indexOf(page)
                    if (pageIndex < 0) pageIndex = destination.retrievePageNumber()
                }
            } catch (t: Throwable) {
                pageIndex = -1
            }
            if (label.isNotEmpty() && pageIndex in 0 until pageCount) {
                out.add(TocEntry(label, pageIndex, level))
            }
            walkOutline(document, item.firstChild, level + 1, out)
            item = try { item.nextSibling } catch (t: Throwable) { null }
        }
    }

    override fun pageText(index: Int): String {
        return try {
            val document = pdfBox ?: return ""
            if (index !in 0 until document.numberOfPages) return ""
            val stripper = PDFTextStripper()
            stripper.startPage = index + 1
            stripper.endPage = index + 1
            stripper.getText(document).trim()
        } catch (t: Throwable) {
            ""
        }
    }

    override fun close() {
        try { renderer?.close() } catch (t: Throwable) { }
        try { descriptor?.close() } catch (t: Throwable) { }
        try { pdfBox?.close() } catch (t: Throwable) { }
    }
}
