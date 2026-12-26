package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.farz.smartorganizer.data.local.entity.ReceiptSampleEntity
import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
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
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ExtractedReceiptFeatures(
    val contentHash: String,
    val dHash: String,
    val embedding: FloatArray,
    val layoutSignature: String,
    val ocrText: String,
    val width: Int,
    val height: Int
)

data class ReceiptClassificationResult(
    val template: ReceiptTemplateEntity?,
    val confidence: Float,
    val visualScore: Float,
    val hashScore: Float,
    val layoutScore: Float,
    val ocrScore: Float,
    val status: RecognitionStatus
)

/**
 * Two-stage on-device receipt recognition engine.
 * Combines RGB spatial histogram + mini-HOG structure embedding + horizontal band layout signature + dHash + OCR keywords.
 * Never uploads images or OCR text off-device.
 */
@Singleton
class ReceiptRecognitionEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractFeatures(uri: Uri): ExtractedReceiptFeatures? = withContext(Dispatchers.IO) {
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull() ?: return@withContext null

        val contentHash = sha256Hex(rawBytes)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val origW = bounds.outWidth
        val origH = bounds.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(origW, origH, 768)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: return@withContext null

        try {
            val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
            val dHash = computeDHash(scaled)
            val embedding = computeVisualEmbedding(scaled)
            val layoutSignature = computeLayoutSignature(scaled)
            val ocrText = runOnDeviceOcr(bitmap)
            if (scaled !== bitmap) scaled.recycle()

            ExtractedReceiptFeatures(
                contentHash = contentHash,
                dHash = dHash,
                embedding = embedding,
                layoutSignature = layoutSignature,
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
                    if (cont.isActive) cont.resume(result.text.take(3000))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    fun classifyStageA(
        embedding: FloatArray,
        dHash: String,
        layoutSignature: String,
        ocrText: String,
        templates: List<ReceiptTemplateEntity>,
        samples: List<ReceiptSampleEntity>,
        reviewFloor: Float
    ): ReceiptClassificationResult {
        val enabled = templates.filter { it.enabled }
        if (enabled.isEmpty() || samples.isEmpty()) {
            return ReceiptClassificationResult(null, 0f, 0f, 0f, 0f, 0f, RecognitionStatus.NOT_RECOGNIZED)
        }

        val receiptSignal = ReceiptOcrExtractor.receiptKeywordScore(ocrText)
        var bestTemplate: ReceiptTemplateEntity? = null
        var bestCombined = 0f
        var bestVisual = 0f
        var bestHash = 0f
        var bestLayout = 0f
        var bestOcr = 0f

        for (template in enabled) {
            val templateSamples = samples.filter { it.templateId == template.id }
            for (sample in templateSamples) {
                val visual = cosineSimilarity(embedding, decodeVector(sample.embeddingBlob))
                val hash = dHashSimilarity(dHash, sample.dHash)
                val layout = layoutSimilarity(layoutSignature, sample.layoutSignature)
                val ocrTokens = tokenJaccard(ocrText, sample.ocrText)
                val ocrScore = max(ocrTokens, receiptSignal * 0.85f)

                val hasOcr = ocrText.isNotBlank() && sample.ocrText.isNotBlank()
                val combined = if (hasOcr) {
                    (visual * 0.35f + layout * 0.25f + hash * 0.10f + ocrScore * 0.30f)
                } else {
                    (visual * 0.45f + layout * 0.35f + hash * 0.20f)
                }.coerceIn(0f, 1f)

                // Guard against false positives on random images that happen to contain digits
                val structurePenalty = if (layout < 0.35f && visual < 0.55f && receiptSignal < 0.25f) 0.72f else 1f
                val adjusted = (combined * structurePenalty).coerceIn(0f, 1f)

                if (adjusted > bestCombined) {
                    bestCombined = adjusted
                    bestVisual = visual
                    bestHash = hash
                    bestLayout = layout
                    bestOcr = ocrScore
                    bestTemplate = template
                }
            }
        }

        val threshold = bestTemplate?.sensitivityThreshold ?: 0.70f
        val status = when {
            bestTemplate != null && bestCombined >= threshold -> RecognitionStatus.HIGH_CONFIDENCE
            bestTemplate != null && bestCombined >= reviewFloor -> RecognitionStatus.REQUIRES_REVIEW
            else -> RecognitionStatus.NOT_RECOGNIZED
        }

        return ReceiptClassificationResult(
            template = if (status == RecognitionStatus.NOT_RECOGNIZED) null else bestTemplate,
            confidence = bestCombined,
            visualScore = bestVisual,
            hashScore = bestHash,
            layoutScore = bestLayout,
            ocrScore = bestOcr,
            status = status
        )
    }

    companion object {
        fun encodeVector(vec: FloatArray): String = vec.joinToString(",")

        fun decodeVector(blob: String): FloatArray {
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
            return (1f - hamming / (hexA.length * 4f)).coerceIn(0f, 1f)
        }

        fun layoutSimilarity(sigA: String, sigB: String): Float {
            val a = decodeVector(sigA)
            val b = decodeVector(sigB)
            val len = min(a.size, b.size)
            if (len == 0) return 0f
            var diffSum = 0f
            for (i in 0 until len) {
                diffSum += abs(a[i] - b[i])
            }
            return (1f - (diffSum / len)).coerceIn(0f, 1f)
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
            while (max(width, height) / sample > maxDim * 2) sample *= 2
            return sample
        }

        private fun computeDHash(bitmap: Bitmap): String {
            val small = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
            val gray = IntArray(9 * 8)
            for (y in 0 until 8) {
                for (x in 0 until 9) {
                    val p = small.getPixel(x, y)
                    gray[y * 9 + x] = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
                }
            }
            small.recycle()
            val sb = StringBuilder()
            var nibble = 0
            var bits = 0
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    nibble = (nibble shl 1) or if (gray[y * 9 + x] > gray[y * 9 + x + 1]) 1 else 0
                    bits++
                    if (bits == 4) {
                        sb.append(nibble.toString(16))
                        nibble = 0
                        bits = 0
                    }
                }
            }
            return sb.toString()
        }

        /**
         * Horizontal band density signature (8 vertical bands measuring text/edge energy + brightness)
         * to capture receipt header / amount / details / footer structure.
         */
        private fun computeLayoutSignature(bitmap: Bitmap): String {
            val w = bitmap.width
            val h = bitmap.height
            val bands = 8
            val sig = FloatArray(bands * 2)
            for (b in 0 until bands) {
                val y0 = (b * h) / bands
                val y1 = ((b + 1) * h) / bands
                var lumSum = 0f
                var edgeSum = 0f
                var count = 0
                for (y in y0 until y1) {
                    for (x in 0 until w - 1) {
                        val p = bitmap.getPixel(x, y)
                        val pn = bitmap.getPixel(x + 1, y)
                        val l1 = (((p shr 16) and 0xFF) * 0.299f + ((p shr 8) and 0xFF) * 0.587f + (p and 0xFF) * 0.114f) / 255f
                        val l2 = (((pn shr 16) and 0xFF) * 0.299f + ((pn shr 8) and 0xFF) * 0.587f + (pn and 0xFF) * 0.114f) / 255f
                        lumSum += l1
                        edgeSum += abs(l2 - l1)
                        count++
                    }
                }
                if (count > 0) {
                    sig[b * 2] = (lumSum / count).coerceIn(0f, 1f)
                    sig[b * 2 + 1] = ((edgeSum / count) * 4f).coerceIn(0f, 1f)
                }
            }
            return encodeVector(sig)
        }

        private fun computeVisualEmbedding(bitmap: Bitmap): FloatArray {
            val w = bitmap.width
            val h = bitmap.height
            val gray = FloatArray(w * h)
            val colorBins = FloatArray(24)
            val hogBins = FloatArray(3 * 3 * 8)

            for (y in 0 until h) {
                for (x in 0 until w) {
                    val p = bitmap.getPixel(x, y)
                    val r = ((p shr 16) and 0xFF) / 255f
                    val g = ((p shr 8) and 0xFF) / 255f
                    val b = (p and 0xFF) / 255f
                    gray[y * w + x] = 0.299f * r + 0.587f * g + 0.114f * b
                    colorBins[min(7, floor(r * 8f).toInt())] += 1f
                    colorBins[8 + min(7, floor(g * 8f).toInt())] += 1f
                    colorBins[16 + min(7, floor(b * 8f).toInt())] += 1f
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
                        hogBins[(cellY * 3 + cellX) * 8 + min(7, floor(deg / 22.5f).toInt())] += mag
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

        private fun sha256Hex(bytes: ByteArray): String =
            MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }
}
