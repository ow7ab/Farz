package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.farz.smartorganizer.data.local.entity.RecognitionCategoryEntity
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.RecognitionTemplateEntity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ExtractedImageFeatures(
    val contentHash: String,
    val dHash: String,
    val embedding: FloatArray,
    val ocrText: String,
    val width: Int,
    val height: Int
)

data class ClassificationDecision(
    val categoryId: String?,
    val confidence: Float,
    val visualScore: Float,
    val hashScore: Float,
    val ocrScore: Float,
    val status: RecognitionStatus
)

@Singleton
class ImageRecognitionEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractFeatures(uri: Uri): ExtractedImageFeatures? = withContext(Dispatchers.IO) {
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@withContext null
        val contentHash = sha256Hex(rawBytes)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        // Memory-safe downsampling for low-end and mid-range devices
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(origW, origH, 512)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return@withContext null

        try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
            val dHash = computeDHash(scaled)
            val embedding = computeVisualEmbedding(scaled)
            val ocrText = runOnDeviceOcr(bitmap)
            if (scaled !== bitmap) scaled.recycle()

            ExtractedImageFeatures(
                contentHash = contentHash,
                dHash = dHash,
                embedding = embedding,
                ocrText = ocrText,
                width = origW,
                height = origH
            )
        } finally {
            bitmap.recycle()
        }
    }

    private suspend fun runOnDeviceOcr(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val input = InputImage.fromBitmap(bitmap, 0)
            textRecognizer.process(input)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.take(1500))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    fun classify(
        embedding: FloatArray,
        dHash: String,
        ocrText: String,
        categories: List<RecognitionCategoryEntity>,
        templates: List<RecognitionTemplateEntity>,
        reviewFloor: Float
    ): ClassificationDecision {
        val enabled = categories.filter { it.enabled }
        if (enabled.isEmpty() || templates.isEmpty()) {
            return ClassificationDecision(null, 0f, 0f, 0f, 0f, RecognitionStatus.UNRECOGNIZED)
        }

        var bestCategory: RecognitionCategoryEntity? = null
        var bestScore = 0f
        var bestVisual = 0f
        var bestHash = 0f
        var bestOcr = 0f

        for (category in enabled) {
            val samples = templates.filter { it.categoryId == category.id }
            for (sample in samples) {
                val refEmbedding = decodeEmbedding(sample.embeddingBlob)
                val visual = cosineSimilarity(embedding, refEmbedding)
                val hash = dHashSimilarity(dHash, sample.dHash)
                val ocr = tokenJaccard(ocrText, sample.ocrText)

                val hasText = ocrText.isNotBlank() && sample.ocrText.isNotBlank()
                val combined = if (hasText) {
                    (visual * 0.65f + hash * 0.15f + ocr * 0.20f)
                } else {
                    (visual * 0.80f + hash * 0.20f)
                }.coerceIn(0f, 1f)

                if (combined > bestScore) {
                    bestScore = combined
                    bestVisual = visual
                    bestHash = hash
                    bestOcr = ocr
                    bestCategory = category
                }
            }
        }

        val threshold = bestCategory?.sensitivityThreshold ?: 0.72f
        val status = when {
            bestCategory != null && bestScore >= threshold -> RecognitionStatus.HIGH_CONFIDENCE
            bestCategory != null && bestScore >= reviewFloor -> RecognitionStatus.NEEDS_REVIEW
            else -> RecognitionStatus.UNRECOGNIZED
        }

        return ClassificationDecision(
            categoryId = if (status == RecognitionStatus.UNRECOGNIZED) null else bestCategory?.id,
            confidence = bestScore,
            visualScore = bestVisual,
            hashScore = bestHash,
            ocrScore = bestOcr,
            status = status
        )
    }

    companion object {
        fun encodeEmbedding(vec: FloatArray): String = vec.joinToString(",")

        fun decodeEmbedding(blob: String): FloatArray {
            if (blob.isBlank()) return FloatArray(0)
            return blob.split(",").mapNotNull { it.toFloatOrNull() }.toFloatArray()
        }

        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            val len = min(a.size, b.size)
            if (len == 0) return 0f
            var dot = 0.0
            var na = 0.0
            var nb = 0.0
            for (i in 0 until len) {
                dot += a[i] * b[i]
                na += a[i] * a[i]
                nb += b[i] * b[i]
            }
            val denom = sqrt(na) * sqrt(nb)
            if (denom < 1e-8) return 0f
            return (dot / denom).toFloat().coerceIn(0f, 1f)
        }

        fun dHashSimilarity(hexA: String, hexB: String): Float {
            if (hexA.length != hexB.length || hexA.isEmpty()) return 0f
            var hamming = 0
            for (i in hexA.indices) {
                val a = hexA[i].digitToIntOrNull(16) ?: return 0f
                val b = hexB[i].digitToIntOrNull(16) ?: return 0f
                hamming += Integer.bitCount(a xor b)
            }
            val totalBits = hexA.length * 4f
            return (1f - hamming / totalBits).coerceIn(0f, 1f)
        }

        fun tokenJaccard(a: String, b: String): Float {
            val ta = a.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }.toSet()
            val tb = b.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }.toSet()
            if (ta.isEmpty() || tb.isEmpty()) return 0f
            val inter = ta.intersect(tb).size.toFloat()
            val union = ta.union(tb).size.toFloat()
            return if (union > 0f) inter / union else 0f
        }

        private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
            var sample = 1
            while (max(width, height) / sample > maxDim * 2) {
                sample *= 2
            }
            return sample
        }

        private fun computeDHash(bitmap: Bitmap): String {
            val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
            val gray = IntArray(9 * 8)
            for (y in 0 until 8) {
                for (x in 0 until 9) {
                    val p = small.getPixel(x, y)
                    val r = (p shr 16) and 0xFF
                    val g = (p shr 8) and 0xFF
                    val b = p and 0xFF
                    gray[y * 9 + x] = (r * 299 + g * 587 + b * 114) / 1000
                }
            }
            small.recycle()
            val sb = StringBuilder()
            var nibble = 0
            var bitCount = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val bit = if (gray[y * 9 + x] > gray[y * 9 + x + 1]) 1 else 0
                    nibble = (nibble shl 1) or bit
                    bitCount++
                    if (bitCount == 4) {
                        sb.append(nibble.toString(16))
                        nibble = 0
                        bitCount = 0
                    }
                }
            }
            return sb.toString()
        }

        private fun computeVisualEmbedding(bitmap: Bitmap): FloatArray {
            val w = bitmap.width
            val h = bitmap.height
            val gray = FloatArray(w * h)
            val colorBins = FloatArray(24) // 8x3 RGB spatial coarse bins
            val hogBins = FloatArray(3 * 3 * 8) // 72-dim mini-HOG

            for (y in 0 until h) {
                for (x in 0 until w) {
                    val p = bitmap.getPixel(x, y)
                    val r = ((p shr 16) and 0xFF) / 255f
                    val g = ((p shr 8) and 0xFF) / 255f
                    val b = (p and 0xFF) / 255f
                    gray[y * w + x] = 0.299f * r + 0.587f * g + 0.114f * b

                    val rBin = min(7, floor(r * 8f).toInt())
                    val gBin = min(7, floor(g * 8f).toInt())
                    val bBin = min(7, floor(b * 8f).toInt())
                    colorBins[rBin] += 1f
                    colorBins[8 + gBin] += 1f
                    colorBins[16 + bBin] += 1f
                }
            }

            for (y in 1 until h - 1) {
                val cellY = min(2, (y * 3) / h)
                for (x in 1 until w - 1) {
                    val cellX = min(2, (x * 3) / w)
                    val idx = y * w + x
                    val gx = gray[idx + 1] - gray[idx - 1]
                    val gy = gray[idx + w] - gray[idx - w]
                    val mag = sqrt(gx * gx + gy * gy)
                    if (mag > 0.03f) {
                        var deg = (atan2(gy.toDouble(), gx.toDouble()) * 180.0 / PI).toFloat()
                        if (deg < 0f) deg += 180f
                        val bin = min(7, floor(deg / 22.5f).toInt())
                        hogBins[(cellY * 3 + cellX) * 8 + bin] += mag
                    }
                }
            }

            return l2Normalize(colorBins + hogBins)
        }

        private fun l2Normalize(vec: FloatArray): FloatArray {
            var sumSq = 0.0
            for (v in vec) sumSq += v * v
            val norm = sqrt(sumSq).toFloat()
            if (norm < 1e-6f) return vec
            return FloatArray(vec.size) { vec[it] / norm }
        }

        private fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
