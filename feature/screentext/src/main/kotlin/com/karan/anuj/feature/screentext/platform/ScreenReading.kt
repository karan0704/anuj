package com.karan.anuj.feature.screentext.platform

import android.app.assist.AssistStructure
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.net.Uri
import android.view.View
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.karan.anuj.core.domain.screentext.Box
import com.karan.anuj.core.domain.screentext.ClipSource
import com.karan.anuj.core.domain.screentext.TextLine
import com.karan.anuj.core.domain.screentext.TextPart
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * The text the app on screen reported about itself, with where each piece is.
 *
 * A view's position is given relative to its parent, so the walk carries the
 * parent's place on the screen down with it, less how far the parent has been
 * scrolled. Views that are hidden, and everything inside them, are passed over.
 */
internal fun AssistStructure.textLines(): List<TextLine> {
    val found = mutableListOf<TextLine>()
    for (index in 0 until windowNodeCount) {
        val window = getWindowNodeAt(index)
        window.rootViewNode?.collect(window.left.toFloat(), window.top.toFloat(), found)
    }
    return found
}

private fun AssistStructure.ViewNode.collect(parentLeft: Float, parentTop: Float, into: MutableList<TextLine>) {
    if (visibility != View.VISIBLE || alpha == 0f) return
    val ownLeft = parentLeft + left
    val ownTop = parentTop + top
    val said = text?.toString()?.trim().orEmpty()
    if (said.isNotEmpty() && width > 0 && height > 0) {
        into += TextLine(said, Box(ownLeft, ownTop, ownLeft + width, ownTop + height))
    }
    for (index in 0 until childCount) {
        getChildAt(index)?.collect(ownLeft - scrollX, ownTop - scrollY, into)
    }
}

/** The app the screen belongs to. The name stays empty when the phone will not give it. */
internal fun AssistStructure.source(context: Context): ClipSource {
    val packageName = activityComponent?.packageName ?: return ClipSource()
    val appName = try {
        val packages = context.packageManager
        packages.getApplicationLabel(packages.getApplicationInfo(packageName, 0)).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        ""
    }
    return ClipSource(appName, packageName)
}

/**
 * Reads the text off a picture, on the phone, without the internet. This is
 * the only way to get text that is part of an image, and it gives a
 * rectangle for every word, which the app's own report does not.
 */
@Singleton
class PictureTextReader @Inject constructor(@ApplicationContext private val context: Context) {

    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /**
     * @param scale how many screen pixels one pixel of [picture] stands for,
     * so the rectangles come back in the screen's own pixels
     * @return the lines found; none when the picture could not be read
     */
    suspend fun read(picture: Bitmap, scale: Float): List<TextLine> {
        val readable = withContext(Dispatchers.Default) { picture.readable() } ?: return emptyList()
        return suspendCancellableCoroutine { waiting ->
            recognizer.process(InputImage.fromBitmap(readable, 0))
                .addOnSuccessListener { result ->
                    val lines = result.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                        val box = line.boundingBox ?: return@mapNotNull null
                        val words = line.elements.mapNotNull { word -> word.boundingBox?.let { TextPart(word.text, it.scaled(scale)) } }
                        TextLine(line.text, box.scaled(scale), words)
                    }
                    if (waiting.isActive) waiting.resume(lines)
                }
                .addOnFailureListener { if (waiting.isActive) waiting.resume(emptyList()) }
        }
    }

    /**
     * Reads the text of a photo the user picked, line by line from the top.
     *
     * @return the text, empty when the photo could not be opened or has no text
     */
    suspend fun readPhoto(photo: Uri): String {
        val picture = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(photo)?.use(BitmapFactory::decodeStream)
            } catch (_: IOException) {
                null
            }
        } ?: return ""
        return read(picture, scale = 1f).sortedWith(compareBy({ it.box.top }, { it.box.left })).joinToString("\n") { it.text }
    }

    private fun Rect.scaled(scale: Float) = Box(left * scale, top * scale, right * scale, bottom * scale)

    /** A screen picture is usually held by the graphics chip, where its pixels cannot be read; this gives a copy that can. */
    private fun Bitmap.readable(): Bitmap? =
        if (config == Bitmap.Config.HARDWARE) copy(Bitmap.Config.ARGB_8888, false) else this
}
