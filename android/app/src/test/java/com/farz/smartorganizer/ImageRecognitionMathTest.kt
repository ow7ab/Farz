package com.farz.smartorganizer

import com.farz.smartorganizer.engine.ImageRecognitionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageRecognitionMathTest {

    @Test
    fun dHashSimilarityDetectsIdenticalAndOppositeHashes() {
        assertEquals(1f, ImageRecognitionEngine.dHashSimilarity("ffffffffffffffff", "ffffffffffffffff"), 0.001f)
        assertEquals(0f, ImageRecognitionEngine.dHashSimilarity("ffffffffffffffff", "0000000000000000"), 0.001f)
    }

    @Test
    fun cosineSimilarityMatchesAlignedVectors() {
        val a = floatArrayOf(1f, 0f, 0f)
        val b = floatArrayOf(0.95f, 0.31f, 0f)
        val c = floatArrayOf(0f, 1f, 0f)

        assertTrue(ImageRecognitionEngine.cosineSimilarity(a, b) > 0.9f)
        assertEquals(0f, ImageRecognitionEngine.cosineSimilarity(a, c), 0.001f)
    }

    @Test
    fun tokenJaccardMeasuresOcrOverlap() {
        val score = ImageRecognitionEngine.tokenJaccard("Invoice total VAT 125", "Monthly invoice total VAT")
        assertTrue(score > 0.5f)
        assertEquals(0f, ImageRecognitionEngine.tokenJaccard("receipt", "passport"), 0.001f)
    }
}
