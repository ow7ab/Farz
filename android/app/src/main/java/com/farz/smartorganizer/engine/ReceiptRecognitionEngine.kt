package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.farz.smartorganizer.data.local.entity.BankProfileEntity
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

data class FastVisualFeatures(
    val dHash: String,
    val embedding: FloatArray,
    val layoutSignature: String,
    val structure: VisualStructureMetrics,
    val width: Int,
    val height: Int
)

data class OcrAndHash(
    val contentHash: String,
    val ocrText: String
)

data class ExtractedReceiptFeatures(
    val contentHash: String,
    val dHash: String,
    val embedding: FloatArray,
    val layoutSignature: String,
    val structure: VisualStructureMetrics,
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
    val status: RecognitionStatus,
    val reviewReasons: List<String> = emptyList(),
    val extractedData: ExtractedReceiptData? = null
)

/**
 * Multi-signal offline financial transfer receipt recognition engine.
 *
 * Phase 1 (Fast Structural & Visual Pass):
 *   Decodes a small thumbnail directly from stream (zero full-file heap allocation) and computes:
 *   - Color-agnostic receipt layout geometry (`ReceiptVisualStructureAnalyzer`)
 *   - Visual embedding (color histogram + 3x3 mini-HOG) + dHash + 8-band layout signature
 *
 * Phase 2 (OCR, Semantic & Coherence Pass):
 *   Runs on-device ML Kit OCR + streaming SHA-256 ONLY on images that pass the structural/template
 *   pre-filter, then fuses 5 independent signals:
 *     1. Semantic Arabic/English financial terminology across distinct categories
 *     2. Structured financial field coherence (amount, currency, date, time, tx ID/ref, accounts, fee)
 *     3. Color-agnostic receipt layout geometry (horizontal rules, boxed rows, row bands, badge)
 *     4. Reference template similarity (optional refinement — NEVER sufficient alone!)
 *     5. Negative-evidence suppression (natural photo noise, blank screens, chat bubbles, social/log cues)
 *
 * Never uploads images or OCR text off-device.
 */
@Singleton
class ReceiptRecognitionEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractVisualFeatures(uri: Uri): FastVisualFeatures? = withContext(Dispatchers.IO) {
        val bounds = decodeBounds(uri) ?: return@withContext null
        val origW = bounds.first
        val origH = bounds.second
        if (origW <= 0 || origH <= 0) return@withContext null

        val bitmap = decodeScaledBitmap(uri, origW, origH, maxDim = 256) ?: return@withContext null
        try {
            extractVisualFromBitmap(bitmap, origW, origH)
        } finally {
            bitmap.recycle()
        }
    }

    fun extractVisualFromBitmap(bitmap: Bitmap, origW: Int, origH: Int): FastVisualFeatures {
        val s64 = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
        val s128 = Bitmap.createScaledBitmap(
            bitmap,
            ReceiptVisualStructureAnalyzer.ANALYSIS_SIZE,
            ReceiptVisualStructureAnalyzer.ANALYSIS_SIZE,
            true
        )
        try {
            val pixels64 = IntArray(64 * 64)
            s64.getPixels(pixels64, 0, 64, 0, 0, 64, 64)
            val dHash = computeDHash(s64)
            val embedding = computeVisualEmbedding(pixels64, 64, 64)
            val layoutSignature = computeLayoutSignature(pixels64, 64, 64)

            val sz = ReceiptVisualStructureAnalyzer.ANALYSIS_SIZE
            val pixels128 = IntArray(sz * sz)
            s128.getPixels(pixels128, 0, sz, 0, 0, sz, sz)
            val structure = ReceiptVisualStructureAnalyzer.analyze(pixels128, sz, sz, origW, origH)

            return FastVisualFeatures(
                dHash = dHash,
                embedding = embedding,
                layoutSignature = layoutSignature,
                structure = structure,
                width = origW,
                height = origH
            )
        } finally {
            if (s64 !== bitmap) s64.recycle()
            if (s128 !== bitmap) s128.recycle()
        }
    }

    suspend fun extractOcrAndHash(
        uri: Uri,
        knownWidth: Int = -1,
        knownHeight: Int = -1
    ): OcrAndHash = withContext(Dispatchers.IO) {
        val hash = sha256StreamHex(uri)
        val bounds = if (knownWidth > 0 && knownHeight > 0) {
            knownWidth to knownHeight
        } else {
            decodeBounds(uri)
        }
        val ocrText = if (bounds != null && bounds.first > 0 && bounds.second > 0) {
            val ocrBitmap = decodeScaledBitmap(uri, bounds.first, bounds.second, maxDim = 960)
            if (ocrBitmap != null) {
                try {
                    runOnDeviceOcr(ocrBitmap)
                } finally {
                    ocrBitmap.recycle()
                }
            } else {
                ""
            }
        } else {
            ""
        }
        OcrAndHash(contentHash = hash, ocrText = ocrText)
    }

    suspend fun extractFeatures(uri: Uri): ExtractedReceiptFeatures? = withContext(Dispatchers.IO) {
        val visual = extractVisualFeatures(uri) ?: return@withContext null
        val ocr = extractOcrAndHash(uri, visual.width, visual.height)
        ExtractedReceiptFeatures(
            contentHash = ocr.contentHash,
            dHash = visual.dHash,
            embedding = visual.embedding,
            layoutSignature = visual.layoutSignature,
            structure = visual.structure,
            ocrText = ocr.ocrText,
            width = visual.width,
            height = visual.height
        )
    }

    suspend fun extractFeaturesFromBitmap(
        bitmap: Bitmap,
        origW: Int,
        origH: Int,
        contentHash: String
    ): ExtractedReceiptFeatures = withContext(Dispatchers.IO) {
        val visual = extractVisualFromBitmap(bitmap, origW, origH)
        val ocrText = runOnDeviceOcr(bitmap)
        ExtractedReceiptFeatures(
            contentHash = contentHash,
            dHash = visual.dHash,
            embedding = visual.embedding,
            layoutSignature = visual.layoutSignature,
            structure = visual.structure,
            ocrText = ocrText,
            width = origW,
            height = origH
        )
    }

    /**
     * Color-agnostic fast recall gate executed BEFORE ML Kit OCR.
     * - Passes ANY image whose layout geometry looks like a financial receipt or confirmation screen
     *   (even without a matching user template color!).
     * - Also passes close visual matches to enabled reference samples, provided they are NOT
     *   natural photographs or blank/dark frames.
     */
    fun passesVisualPreFilter(
        embedding: FloatArray,
        dHash: String,
        layoutSignature: String,
        structure: VisualStructureMetrics,
        templates: List<ReceiptTemplateEntity>,
        samples: List<ReceiptSampleEntity>,
        reviewFloor: Float
    ): Boolean {
        // Hard fast rejection of obvious dark/blank frames and strongly natural photographs
        if (structure.blankScreenPenalty >= 0.55f) return false
        if (structure.naturalPhotoPenalty >= 0.70f && structure.horizontalRuleCount < 4) return false

        // 1. Color-agnostic structural gate (recognizes ANY bank/wallet regardless of template color)
        if (ReceiptVisualStructureAnalyzer.isLikelyReceiptLayout(structure)) {
            return true
        }

        // 2. Reference-sample visual recall gate (for unusual receipt layouts added by the user)
        val enabledIds = templates.filter { it.enabled }.map { it.id }.toSet()
        if (enabledIds.isEmpty()) return false
        val activeSamples = samples.filter { enabledIds.contains(it.templateId) }
        if (activeSamples.isEmpty()) return false

        val gateThreshold = (reviewFloor - 0.10f).coerceIn(0.42f, 0.58f)
        for (sample in activeSamples) {
            val visual = cosineSimilarity(embedding, decodeVector(sample.embeddingBlob))
            val hash = dHashSimilarity(dHash, sample.dHash)
            val layout = layoutSimilarity(layoutSignature, sample.layoutSignature)
            val visualOnly = visual * 0.45f + layout * 0.35f + hash * 0.20f
            if ((visualOnly >= gateThreshold || hash >= 0.78f) && structure.rowBandCount >= 4) {
                return true
            }
        }
        return false
    }

    /**
     * Backward-compatible overload keeping older callers working seamlessly.
     */
    fun classifyStageA(
        embedding: FloatArray,
        dHash: String,
        layoutSignature: String,
        ocrText: String,
        templates: List<ReceiptTemplateEntity>,
        samples: List<ReceiptSampleEntity>,
        reviewFloor: Float
    ): ReceiptClassificationResult {
        val neutralStructure = VisualStructureMetrics(
            aspectRatioScore = 0.8f,
            axisAlignedEdgeRatio = 0.52f,
            horizontalRuleCount = 6,
            horizontalRuleScore = 0.6f,
            boxedTableScore = 0.5f,
            rowBandCount = 8,
            rowBandScore = 0.8f,
            textDensity = 0.25f,
            confirmationBadgeScore = 0f,
            backgroundCleanliness = 0.9f,
            naturalPhotoPenalty = 0f,
            blankScreenPenalty = 0f,
            chatBubblePenalty = 0f,
            receiptStructureScore = 0.65f
        )
        return classifyReceipt(
            embedding = embedding,
            dHash = dHash,
            layoutSignature = layoutSignature,
            structure = neutralStructure,
            ocrText = ocrText,
            templates = templates,
            samples = samples,
            bankProfiles = DefaultBankProfiles.profiles,
            reviewFloor = reviewFloor,
            defaultThreshold = 0.68f
        )
    }

    private fun decodeBounds(uri: Uri): Pair<Int, Int>? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
    }.getOrNull()

    private fun decodeScaledBitmap(uri: Uri, origW: Int, origH: Int, maxDim: Int): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeInSampleSize(origW, origH, maxDim)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }.getOrNull()

    private fun sha256StreamHex(uri: Uri): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        context.contentResolver.openInputStream(uri)?.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        } ?: return ""
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private suspend fun runOnDeviceOcr(bitmap: Bitmap): String =
        suspendCancellableCoroutine { cont ->
            val input = InputImage.fromBitmap(bitmap, 0)
            textRecognizer.process(input)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.take(4000))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume("")
                }
        }

    companion object {
        /**
         * Pure, deterministic multi-signal receipt classifier (directly unit-testable on JVM!).
         * Enforces strict financial proof — color/layout similarity alone can NEVER confirm a non-receipt.
         */
        fun classifyReceipt(
            embedding: FloatArray,
            dHash: String,
            layoutSignature: String,
            structure: VisualStructureMetrics,
            ocrText: String,
            templates: List<ReceiptTemplateEntity>,
            samples: List<ReceiptSampleEntity>,
            bankProfiles: List<BankProfileEntity>,
            reviewFloor: Float = 0.50f,
            defaultThreshold: Float = 0.66f
        ): ReceiptClassificationResult {
            val enabled = templates.filter { it.enabled }

            // 1. Optional reference template matching (refines/boosts genuine receipts; never overrides missing financial proof)
            var bestTemplate: ReceiptTemplateEntity? = null
            var bestTemplateScore = 0f
            var bestVisual = 0f
            var bestHash = 0f
            var bestLayout = 0f
            var bestOcrJaccard = 0f

            val samplesByTemplate = samples.groupBy { it.templateId }
            for (template in enabled) {
                val templateSamples = samplesByTemplate[template.id].orEmpty()
                for (sample in templateSamples) {
                    val visual = cosineSimilarity(embedding, decodeVector(sample.embeddingBlob))
                    val hash = dHashSimilarity(dHash, sample.dHash)
                    val layout = layoutSimilarity(layoutSignature, sample.layoutSignature)
                    val ocrTok = tokenJaccard(ocrText, sample.ocrText)
                    val tplScore = (visual * 0.38f + layout * 0.28f + hash * 0.14f + ocrTok * 0.20f)
                        .coerceIn(0f, 1f)
                    if (tplScore > bestTemplateScore) {
                        bestTemplateScore = tplScore
                        bestVisual = visual
                        bestHash = hash
                        bestLayout = layout
                        bestOcrJaccard = ocrTok
                        bestTemplate = template
                    }
                }
            }

            // Only attach template metadata if it is a genuinely strong reference match
            val matchedTemplate = if (bestTemplate != null && bestTemplateScore >= 0.62f) bestTemplate else null

            // 2. Semantic + structured financial field extraction
            val extracted = ReceiptOcrExtractor.extract(
                rawOcrText = ocrText,
                matchedTemplate = matchedTemplate,
                bankProfiles = bankProfiles
            )
            val evidence = extracted.evidence

            val ocrComposite = max(
                evidence.coherenceScore,
                max(evidence.semanticScore * 0.85f, bestOcrJaccard * 0.50f)
            ).coerceIn(0f, 1f)

            // 3. Calibrated multi-signal score (bank-color-agnostic!)
            val financialBase = (
                evidence.structureFieldScore * 0.42f +
                    evidence.semanticScore * 0.26f +
                    structure.receiptStructureScore * 0.32f
                ).coerceIn(0f, 1f)

            var combined = if (matchedTemplate != null) {
                financialBase * 0.78f + bestTemplateScore * 0.22f
            } else {
                financialBase
            }.coerceIn(0f, 1f)

            // 4. Strict negative-evidence suppression against false positives
            val reasons = evidence.reviewReasons.toMutableList()
            if (structure.receiptStructureScore < 0.45f) reasons.add("low_visual_structure")
            if (structure.chatBubblePenalty >= 0.50f) reasons.add("chat_like_layout")
            if (structure.naturalPhotoPenalty >= 0.55f) reasons.add("photo_like_texture")

            if (evidence.negativeContextHits >= 2) {
                combined = (combined - 0.42f).coerceAtLeast(0f)
            } else if (evidence.negativeContextHits == 1) {
                combined = (combined - 0.14f).coerceAtLeast(0f)
            }
            if (structure.naturalPhotoPenalty >= 0.55f) combined *= 0.48f
            if (structure.blankScreenPenalty >= 0.50f) combined *= 0.42f
            if (structure.chatBubblePenalty >= 0.50f) combined *= 0.52f

            // HARD SAFETY GATE #1: Zero financial proof = ALWAYS REJECT (fixes white wall / green lawn false positives!)
            if (evidence.financialFieldCount == 0 && evidence.semanticCategoryCount == 0) {
                combined = min(combined, 0.22f)
            } else if (!evidence.hasMinimumReceiptEvidence) {
                // HARD SAFETY GATE #2: Insufficient multi-signal proof = cap below review floor
                combined = min(combined, 0.42f)
            }

            combined = combined.coerceIn(0f, 1f)
            val threshold = (matchedTemplate?.sensitivityThreshold ?: defaultThreshold).coerceIn(0.60f, 0.88f)
            val safeReviewFloor = reviewFloor.coerceIn(0.45f, threshold - 0.06f)

            val confirmed = combined >= threshold &&
                evidence.hasConfirmedReceiptEvidence &&
                evidence.negativeContextHits < 2 &&
                structure.naturalPhotoPenalty < 0.55f &&
                structure.chatBubblePenalty < 0.50f &&
                structure.blankScreenPenalty < 0.50f

            // Latin-ML-Kit-on-Arabic boost: when structure is unmistakably a receipt (Cashi/Bankak >= 0.72)
            // AND concrete financial tuple survived OCR (amount + date + time + identifier/account)
            val arabicStructuredConfirmed = !confirmed &&
                structure.receiptStructureScore >= 0.72f &&
                evidence.hasMonetaryAmount &&
                evidence.hasDate &&
                (evidence.hasTime || evidence.hasIdentifier) &&
                (evidence.hasAccountOrParty || evidence.hasBankOrWalletMatch) &&
                evidence.negativeContextHits == 0 &&
                structure.naturalPhotoPenalty < 0.40f &&
                structure.chatBubblePenalty < 0.40f

            val status = when {
                confirmed || arabicStructuredConfirmed -> RecognitionStatus.HIGH_CONFIDENCE
                combined >= safeReviewFloor &&
                    evidence.hasMinimumReceiptEvidence &&
                    evidence.negativeContextHits < 2 &&
                    structure.naturalPhotoPenalty < 0.65f &&
                    structure.chatBubblePenalty < 0.50f -> RecognitionStatus.REQUIRES_REVIEW
                else -> RecognitionStatus.NOT_RECOGNIZED
            }

            return ReceiptClassificationResult(
                template = if (status == RecognitionStatus.NOT_RECOGNIZED) null else matchedTemplate,
                confidence = if (arabicStructuredConfirmed) max(combined, 0.72f) else combined,
                visualScore = max(bestVisual, structure.receiptStructureScore),
                hashScore = bestHash,
                layoutScore = structure.receiptStructureScore,
                ocrScore = ocrComposite,
                status = status,
                reviewReasons = reasons.distinct(),
                extractedData = extracted
            )
        }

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
            val pixels = IntArray(9 * 8)
            try {
                small.getPixels(pixels, 0, 9, 0, 0, 9, 8)
            } finally {
                if (small !== bitmap) small.recycle()
            }
            val gray = IntArray(9 * 8)
            for (i in pixels.indices) {
                val p = pixels[i]
                gray[i] = (((p shr 16) and 0xFF) * 299 + ((p shr 8) and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
            }
            val sb = StringBuilder(16)
            var nibble = 0
            var bits = 0
            for (y in 0 until 8) {
                val rowOffset = y * 9
                for (x in 0 until 8) {
                    nibble = (nibble shl 1) or if (gray[rowOffset + x] > gray[rowOffset + x + 1]) 1 else 0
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

        private fun computeLayoutSignature(pixels: IntArray, w: Int, h: Int): String {
            val bands = 8
            val sig = FloatArray(bands * 2)
            for (b in 0 until bands) {
                val y0 = (b * h) / bands
                val y1 = ((b + 1) * h) / bands
                var lumSum = 0f
                var edgeSum = 0f
                var count = 0
                for (y in y0 until y1) {
                    val rowOffset = y * w
                    for (x in 0 until w - 1) {
                        val p = pixels[rowOffset + x]
                        val pn = pixels[rowOffset + x + 1]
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

        private fun computeVisualEmbedding(pixels: IntArray, w: Int, h: Int): FloatArray {
            val gray = FloatArray(w * h)
            val colorBins = FloatArray(24)
            val hogBins = FloatArray(3 * 3 * 8)

            for (i in pixels.indices) {
                val p = pixels[i]
                val r = ((p shr 16) and 0xFF) / 255f
                val g = ((p shr 8) and 0xFF) / 255f
                val b = (p and 0xFF) / 255f
                gray[i] = 0.299f * r + 0.587f * g + 0.114f * b
                colorBins[min(7, floor(r * 8f).toInt())] += 1f
                colorBins[8 + min(7, floor(g * 8f).toInt())] += 1f
                colorBins[16 + min(7, floor(b * 8f).toInt())] += 1f
            }

            for (y in 1 until h - 1) {
                val cellY = min(2, (y * 3) / h)
                val rowOffset = y * w
                for (x in 1 until w - 1) {
                    val cellX = min(2, (x * 3) / w)
                    val idx = rowOffset + x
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
    }
}
