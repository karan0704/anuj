package com.karan.anuj.feature.task.notes

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.karan.anuj.core.domain.note.NoteText
import java.io.File

/**
 * A note sent to another app as a picture or a PDF, for apps (a chat, an
 * email) where its look matters or plain text will not do. The file is
 * written to a folder in the cache that holds only the latest one, so
 * nothing piles up.
 */
object NoteExport {

    /** Must match the `cache-path` of the app's file provider. */
    private const val FOLDER = "shared"
    private const val AUTHORITY_SUFFIX = ".files"

    private const val PICTURE_WIDTH = 1080
    private const val PICTURE_MARGIN = 72f
    private const val PICTURE_TITLE = 60f
    private const val PICTURE_TEXT = 42f
    private const val GAP_UNDER_TITLE = 36f

    /** An A4 page in PDF points, with its margins and type sizes. */
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val PAGE_MARGIN = 48f
    private const val PAGE_TITLE = 20f
    private const val PAGE_TEXT = 12f

    private const val INK = 0xFF1F1F1F.toInt()

    /**
     * Shares the note drawn as a picture on its own colour.
     *
     * @param background the note's colour as an ARGB value
     */
    fun sharePicture(context: Context, title: String, text: String, background: Int) {
        val width = PICTURE_WIDTH
        val inner = (width - PICTURE_MARGIN * 2).toInt()
        val titleLayout = layoutOrNull(title, inner, PICTURE_TITLE, bold = true)
        val textLayout = layout(NoteText.preview(text), inner, PICTURE_TEXT, bold = false)
        val titleHeight = titleLayout?.height?.toFloat()?.plus(GAP_UNDER_TITLE) ?: 0f
        val height = (PICTURE_MARGIN * 2 + titleHeight + textLayout.height).toInt()

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(background)
        canvas.translate(PICTURE_MARGIN, PICTURE_MARGIN)
        titleLayout?.let {
            it.draw(canvas)
            canvas.translate(0f, titleHeight)
        }
        textLayout.draw(canvas)

        val file = freshFile(context, "note.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        share(context, file, "image/png")
    }

    /** Shares the note as a PDF of A4 pages, the text running on from page to page. */
    fun sharePdf(context: Context, title: String, text: String) {
        val inner = (PAGE_WIDTH - PAGE_MARGIN * 2).toInt()
        val titleLayout = layoutOrNull(title, inner, PAGE_TITLE, bold = true)
        val textLayout = layout(NoteText.preview(text), inner, PAGE_TEXT, bold = false)
        val document = PdfDocument()
        val usable = PAGE_HEIGHT - PAGE_MARGIN * 2

        var line = 0
        var pageNumber = 1
        do {
            val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            val canvas = page.canvas
            canvas.translate(PAGE_MARGIN, PAGE_MARGIN)
            var room = usable
            if (pageNumber == 1 && titleLayout != null) {
                titleLayout.draw(canvas)
                val used = titleLayout.height + GAP_UNDER_TITLE / 2
                canvas.translate(0f, used)
                room -= used
            }
            /** The lines that fit on this page are drawn by moving the whole text up and cutting it to the page. */
            val firstTop = textLayout.getLineTop(line)
            var last = line
            while (last < textLayout.lineCount && textLayout.getLineBottom(last) - firstTop <= room) last++
            if (last == line && line < textLayout.lineCount) last = line + 1
            canvas.save()
            canvas.clipRect(0f, 0f, inner.toFloat(), (textLayout.getLineTop(last.coerceAtMost(textLayout.lineCount)) - firstTop).toFloat())
            canvas.translate(0f, -firstTop.toFloat())
            textLayout.draw(canvas)
            canvas.restore()
            document.finishPage(page)
            line = last
            pageNumber++
        } while (line < textLayout.lineCount)

        val file = freshFile(context, "note.pdf")
        file.outputStream().use { document.writeTo(it) }
        document.close()
        share(context, file, "application/pdf")
    }

    private fun layout(text: String, width: Int, size: Float, bold: Boolean): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint(size, bold), width)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(0f, 1.2f)
            .build()

    /** No layout for a note with no title, so no empty space is left for one. */
    private fun layoutOrNull(text: String, width: Int, size: Float, bold: Boolean): StaticLayout? =
        if (text.isBlank()) null else layout(text, width, size, bold)

    private fun paint(size: Float, bold: Boolean) = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
        color = INK
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    /** The shared folder keeps only the file being sent now. */
    private fun freshFile(context: Context, name: String): File {
        val folder = File(context.cacheDir, FOLDER).apply { mkdirs() }
        folder.listFiles()?.forEach { it.delete() }
        return File(folder, name)
    }

    private fun share(context: Context, file: File, type: String) {
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + AUTHORITY_SUFFIX, file)
        val send = Intent(Intent.ACTION_SEND)
            .setType(type)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, null))
    }
}
