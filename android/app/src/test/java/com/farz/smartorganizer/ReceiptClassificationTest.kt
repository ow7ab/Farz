package com.farz.smartorganizer

import com.farz.smartorganizer.data.local.entity.ReceiptSampleEntity
import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.RecognitionStatus
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import com.farz.smartorganizer.engine.DefaultBankProfiles
import com.farz.smartorganizer.engine.ReceiptRecognitionEngine
import com.farz.smartorganizer.engine.ReceiptVisualStructureAnalyzer
import com.farz.smartorganizer.engine.VisualStructureMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiptClassificationTest {

    private fun strongReceiptStructure(badge: Float = 0f): VisualStructureMetrics = VisualStructureMetrics(
        aspectRatioScore = 1.0f,
        axisAlignedEdgeRatio = 0.78f,
        horizontalRuleCount = 14,
        horizontalRuleScore = 1.0f,
        boxedTableScore = 0.88f,
        rowBandCount = 12,
        rowBandScore = 1.0f,
        textDensity = 0.36f,
        confirmationBadgeScore = badge,
        backgroundCleanliness = 0.98f,
        naturalPhotoPenalty = 0f,
        blankScreenPenalty = 0f,
        chatBubblePenalty = 0f,
        receiptStructureScore = 0.83f
    )

    private fun weakPhotoStructure(): VisualStructureMetrics = VisualStructureMetrics(
        aspectRatioScore = 0.6f,
        axisAlignedEdgeRatio = 0.44f,
        horizontalRuleCount = 1,
        horizontalRuleScore = 0.12f,
        boxedTableScore = 0f,
        rowBandCount = 2,
        rowBandScore = 0.25f,
        textDensity = 0.12f,
        confirmationBadgeScore = 0f,
        backgroundCleanliness = 0.62f,
        naturalPhotoPenalty = 0.75f,
        blankScreenPenalty = 0f,
        chatBubblePenalty = 0f,
        receiptStructureScore = 0.19f
    )

    private fun chatStructure(): VisualStructureMetrics = VisualStructureMetrics(
        aspectRatioScore = 1.0f,
        axisAlignedEdgeRatio = 0.65f,
        horizontalRuleCount = 1,
        horizontalRuleScore = 0.12f,
        boxedTableScore = 0f,
        rowBandCount = 9,
        rowBandScore = 1.0f,
        textDensity = 0.38f,
        confirmationBadgeScore = 0f,
        backgroundCleanliness = 0.95f,
        naturalPhotoPenalty = 0f,
        blankScreenPenalty = 0f,
        chatBubblePenalty = 0.55f,
        receiptStructureScore = 0.32f
    )

    private fun identicalTemplateAndSample(): Pair<List<ReceiptTemplateEntity>, List<ReceiptSampleEntity>> {
        val vec = FloatArray(96) { if (it % 4 == 0) 0.5f else 0.1f }
        val tpl = ReceiptTemplateEntity(
            id = "tpl-bankak",
            name = "Bankak Transfer",
            bankName = "Bank of Khartoum (Bankak)",
            direction = TransactionDirection.OUTGOING,
            sensitivityThreshold = 0.66f
        )
        val sample = ReceiptSampleEntity(
            id = "smp-1",
            templateId = "tpl-bankak",
            uriString = "file:///android_asset/reference_receipts/ref_mbok_bankak_transfer.jpg",
            displayName = "ref_mbok_bankak_transfer.jpg",
            contentHash = "abc",
            dHash = "0123456789abcdef",
            embeddingBlob = ReceiptRecognitionEngine.encodeVector(vec),
            layoutSignature = ReceiptRecognitionEngine.encodeVector(FloatArray(16) { 0.5f }),
            ocrText = "20241497941 28-Dec-2026 2,500,000.00",
            width = 1080,
            height = 2400
        )
        return listOf(tpl) to listOf(sample)
    }

    @Test
    fun identicalGreenImageWithNoFinancialOcrIsRejected() {
        val (templates, samples) = identicalTemplateAndSample()
        val vec = FloatArray(96) { if (it % 4 == 0) 0.5f else 0.1f }
        val layout = ReceiptRecognitionEngine.encodeVector(FloatArray(16) { 0.5f })

        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = vec,
            dHash = "0123456789abcdef",
            layoutSignature = layout,
            structure = strongReceiptStructure(badge = 0.85f),
            ocrText = "",
            templates = templates,
            samples = samples,
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.NOT_RECOGNIZED, result.status)
        assertTrue(result.confidence <= 0.22f)
    }

    @Test
    fun cashiReceiptConfirmedEvenWithLatinOnlyMlKitOcr() {
        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = FloatArray(96),
            dHash = "",
            layoutSignature = "",
            structure = strongReceiptStructure(badge = 0f),
            ocrText = "Cashi\n200024090\n100,000.00 SDG\n0.00 SDG\n100,000.00 SDG\n2756506\n28/12/2026 17:48:48\n1916462969-869000856",
            templates = emptyList(),
            samples = emptyList(),
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.HIGH_CONFIDENCE, result.status)
        assertEquals(10000000L, result.extractedData?.amountMinor)
        assertEquals("SDG", result.extractedData?.currency)
    }

    @Test
    fun bankakReceiptConfirmedEvenWithLatinOnlyMlKitOcr() {
        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = FloatArray(96),
            dHash = "",
            layoutSignature = "",
            structure = strongReceiptStructure(badge = 0.85f),
            ocrText = "20241497941\n28-Dec-2026 17:17:01\n0983 0162 3855 0001\n0483 0213 6681 0001\nMujtaba Bakre Ahmed\n249 12 198 6868\nN/A\n2,500,000.00",
            templates = emptyList(),
            samples = emptyList(),
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.HIGH_CONFIDENCE, result.status)
        assertEquals(250000000L, result.extractedData?.amountMinor)
        assertEquals("20241497941", result.extractedData?.transactionId)
    }

    @Test
    fun partialFinancialEvidencePlacedInRequiresReviewWithReasons() {
        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = FloatArray(96),
            dHash = "",
            layoutSignature = "",
            structure = strongReceiptStructure(badge = 0f),
            ocrText = "Transfer receipt\nAmount: 450.00 SAR",
            templates = emptyList(),
            samples = emptyList(),
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.REQUIRES_REVIEW, result.status)
        assertTrue(result.reviewReasons.contains("missing_date"))
        assertTrue(result.reviewReasons.contains("missing_identifier"))
    }

    @Test
    fun githubAndChromeScreenshotRejectedDespiteNumbers() {
        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = FloatArray(96),
            dHash = "",
            layoutSignature = "",
            structure = weakPhotoStructure(),
            ocrText = "github.com\nChrome\nBUILD FAILED\ncompileDebugKotlin\n164:9 val cannot be reassigned\n2026-12-27 01:04\nexit code 1",
            templates = emptyList(),
            samples = emptyList(),
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.NOT_RECOGNIZED, result.status)
    }

    @Test
    fun whatsappChatLayoutWithAmountIsRejected() {
        val result = ReceiptRecognitionEngine.classifyReceipt(
            embedding = FloatArray(96),
            dHash = "",
            layoutSignature = "",
            structure = chatStructure(),
            ocrText = "WhatsApp\nOnline now\nTyping...\nUnread messages\nI sent 250.00 SAR today",
            templates = emptyList(),
            samples = emptyList(),
            bankProfiles = DefaultBankProfiles.profiles
        )
        assertEquals(RecognitionStatus.NOT_RECOGNIZED, result.status)
    }

    @Test
    fun visualStructureAnalyzerRejectsSolidBlankFrame() {
        val sz = ReceiptVisualStructureAnalyzer.ANALYSIS_SIZE
        val whitePixels = IntArray(sz * sz) { 0xFFFFFFFF.toInt() }
        val metrics = ReceiptVisualStructureAnalyzer.analyze(whitePixels, sz, sz, 1080, 2400)
        assertTrue(metrics.blankScreenPenalty >= 0.50f)
        assertFalse(ReceiptVisualStructureAnalyzer.isLikelyReceiptLayout(metrics))
    }

    @Test
    fun visualStructureAnalyzerScoresSyntheticBorderedReceiptHigh() {
        val sz = ReceiptVisualStructureAnalyzer.ANALYSIS_SIZE
        val pixels = IntArray(sz * sz) { 0xFF2E8B22.toInt() } // green background
        // Bright circular confirmation badge
        for (y in 10 until 36) {
            for (x in 46 until 82) {
                val dx = (x - 64) / 16f
                val dy = (y - 23) / 12f
                if (dx * dx + dy * dy <= 1f) {
                    pixels[y * sz + x] = 0xFFFFFFFF.toInt()
                }
            }
        }
        // 8 horizontal bordered table rows
        for (r in 0 until 8) {
            val yTop = 44 + r * 8
            val yBot = yTop + 6
            for (x in 10 until sz - 10) {
                pixels[yTop * sz + x] = 0xFFFFFFFF.toInt()
                pixels[yBot * sz + x] = 0xFFFFFFFF.toInt()
            }
            for (y in yTop..yBot) {
                pixels[y * sz + 10] = 0xFFFFFFFF.toInt()
                pixels[y * sz + (sz - 11)] = 0xFFFFFFFF.toInt()
            }
            // Faux label & value text ticks inside row
            val yMid = yTop + 3
            for (x in 16 until 54 step 3) pixels[yMid * sz + x] = 0xFFFFFFFF.toInt()
            for (x in 84 until 112 step 3) pixels[yMid * sz + x] = 0xFFFFFFFF.toInt()
        }

        val metrics = ReceiptVisualStructureAnalyzer.analyze(pixels, sz, sz, 1080, 2400)
        assertTrue("Expected high confirmationBadgeScore, got ${metrics.confirmationBadgeScore}", metrics.confirmationBadgeScore > 0.5f)
        assertTrue("Expected high horizontalRuleCount, got ${metrics.horizontalRuleCount}", metrics.horizontalRuleCount >= 6)
        assertTrue("Expected likely receipt layout, score=${metrics.receiptStructureScore}", ReceiptVisualStructureAnalyzer.isLikelyReceiptLayout(metrics))
    }
}
