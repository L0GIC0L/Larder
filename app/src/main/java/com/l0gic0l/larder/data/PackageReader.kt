package com.l0gic0l.larder.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.l0gic0l.larder.ai.LlmService
import com.l0gic0l.larder.domain.PackageLabel
import com.l0gic0l.larder.domain.PackageLabels
import com.l0gic0l.larder.ocr.Ocr
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads a package from photos of it: the words by text recognition, and what they mean by the model where there is one. */
class PackageReader(private val context: Context, private val ocr: Ocr, private val llm: LlmService) {
    /** The first photo shows the front, and others whatever else is of use, such as the date on the lid. */
    suspend fun read(photos: List<Uri>): PackageLabel? {
        val seen = photos.map { ocr.label(it) }
        val text = seen.joinToString("\n") { it.text }
        val reply = try {
            if (llm.isAvailable()) llm.look(PackageLabels.SYSTEM, { PackageLabels.prompt(text, it) }, PackageLabels.FORM, 120) { small(photos.first()) } else null
        } catch (c: CancellationException) {
            throw c
        } catch (e: Exception) {
            Log.w("Larder", "The model did not read the package", e)
            null
        }
        return PackageLabels.read(text, seen.first().lines, reply)
    }

    /** The photo as a JPEG that is no larger than the model has use for. */
    private suspend fun small(uri: Uri): ByteArray? = withContext(Dispatchers.IO) {
        fun <T> open(use: (java.io.InputStream) -> T): T? = context.contentResolver.openInputStream(uri)?.use(use)
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open { BitmapFactory.decodeStream(it, null, o) }
        val long = maxOf(o.outWidth, o.outHeight)
        if (long <= 0) return@withContext null
        val rough = open { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit((long / SIDE).coerceAtLeast(1)) }) } ?: return@withContext null
        val f = SIDE / maxOf(rough.width, rough.height).toFloat()
        val b = if (f < 1) Bitmap.createScaledBitmap(rough, (rough.width * f).roundToInt().coerceAtLeast(1), (rough.height * f).roundToInt().coerceAtLeast(1), true) else rough
        ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }

    private companion object { const val SIDE = 1024 }
}
