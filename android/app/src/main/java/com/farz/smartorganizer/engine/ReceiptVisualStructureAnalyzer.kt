package com.farz.smartorganizer.engine

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin structural & geometric receipt signals extracted from a 128x128 ARGB pixel buffer.
 * Color-agnostic by design: works for white thermal receipts (e.g. Cashi), green bank screens
 * (e.g. Bankak/mBOK), blue/purple banking apps, and dark-mode confirmations while penalizing
 * ordinary photographs, blank/dark screens, and chat bubble layouts.
 */
data class VisualStructureMetrics(
    val aspectRatioScore: Float,
    val axisAlignedEdgeRatio: Float,
    val horizontalRuleCount: Int,
    val horizontalRuleScore: Float,
    val boxedTableScore: Float,
    val rowBandCount: Int,
    val rowBandScore: Float,
    val textDensity: Float,
    val confirmationBadgeScore: Float,
    val backgroundCleanliness: Float,
    val naturalPhotoPenalty: Float,
    val blankScreenPenalty: Float,
    val chatBubblePenalty: Float,
    val receiptStructureScore: Float
)

object ReceiptVisualStructureAnalyzer {

    const val ANALYSIS_SIZE = 128

    /**
     * Extracts color-agnostic receipt layout geometry from ARGB IntArray pixels.
     */
    fun analyze(
        pixels: IntArray,
        width: Int,
        height: Int,
        origWidth: Int = width,
        origHeight: Int = height
    ): VisualStructureMetrics {
        val n = width * height
        if (n <= 0 || pixels.size < n || width < 16 || height < 16) {
            return VisualStructureMetrics(
                0f, 0f, 0, 0f, 0f, 0, 0f, 0f, 0f, 0f, 1f, 1f, 0f, 0f
            )
        }

        val lums = FloatArray(n)
        val sats = FloatArray(n)
        var lumSum = 0.0
        var satSum = 0.0

        for (i in 0 until n) {
            val p = pixels[i]
            val r = ((p shr 16) and 0xFF) / 255f
            val g = ((p shr 8) and 0xFF) / 255f
            val b = (p and 0xFF) / 255f
            val lum = 0.299f * r + 0.587f * g + 0.114f * b
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val sat = if (mx < 1e-4f) 0f else (mx - mn) / mx
            lums[i] = lum
            sats[i] = sat
            lumSum += lum
            satSum += sat
        }

        val avgSat = (satSum / n).toFloat()
        var satVarSum = 0.0
        for (i in 0 until n) {
            val ds = sats[i] - avgSat
            satVarSum += ds * ds
        }
        val satStd = sqrt(satVarSum / n).toFloat()

        // 1. Aspect ratio (receipts & mobile transfer screens are portrait or near-square)
        val ratio = origHeight.toFloat() / max(1f, origWidth.toFloat())
        val aspectScore = when {
            ratio in 0.80f..2.45f -> 1.0f
            ratio in 0.60f..0.80f || ratio in 2.45f..3.00f -> 0.60f
            else -> 0.15f
        }

        // 2. Axis-aligned vs diagonal edge energy (UI screens vs natural photos)
        var axisEnergy = 0f
        var diagEnergy = 0f
        for (y in 1 until height - 1) {
            val row = y * width
            for (x in 1 until width - 1) {
                val gx = abs(lums[row + x + 1] - lums[row + x - 1])
                val gy = abs(lums[row + width + x] - lums[row - width + x])
                if (gx + gy > 0.08f) {
                    val gd1 = abs(lums[row + width + x + 1] - lums[row - width + x - 1]) * 0.707f
                    val gd2 = abs(lums[row + width + x - 1] - lums[row - width + x + 1]) * 0.707f
                    axisEnergy += gx + gy
                    diagEnergy += gd1 + gd2
                }
            }
        }
        val totalEdge = axisEnergy + diagEnergy
        val axisRatio = if (totalEdge > 1e-4f) (axisEnergy / totalEdge).coerceIn(0f, 1f) else 0f

        // 3. Horizontal divider lines (solid rules, dashed lines, bordered table rows)
        var hRules = 0
        var prevRule = -10
        val minCols = (width - 8) * 0.42f
        for (y in 2 until height - 2) {
            var strongCols = 0
            val row = y * width
            val prevRow = (y - 1) * width
            for (x in 4 until width - 4) {
                if (abs(lums[row + x] - lums[prevRow + x]) > 0.09f) {
                    strongCols++
                }
            }
            if (strongCols >= minCols && y - prevRule >= 2) {
                hRules++
                prevRule = y
            }
        }
        val hRuleScore = (hRules / 8f).coerceIn(0f, 1f)

        // 4. Stacked boxed table borders (left & right aligned vertical edges + >=4 horizontal edges)
        val boxTop = (height * 0.18f).toInt()
        val boxBottom = (height * 0.85f).toInt()
        var leftEdgeRows = 0
        var rightEdgeRows = 0
        val leftScanEnd = min(width - 1, 18)
        val rightScanStart = max(1, width - 18)
        for (y in boxTop until boxBottom) {
            val row = y * width
            var hasLeft = false
            for (x in 4 until leftScanEnd) {
                if (abs(lums[row + x] - lums[row + x - 1]) > 0.10f) {
                    hasLeft = true
                    break
                }
            }
            var hasRight = false
            for (x in rightScanStart until width - 4) {
                if (abs(lums[row + x] - lums[row + x - 1]) > 0.10f) {
                    hasRight = true
                    break
                }
            }
            if (hasLeft) leftEdgeRows++
            if (hasRight) rightEdgeRows++
        }
        val boxedSide = min(leftEdgeRows, rightEdgeRows) / max(1f, (boxBottom - boxTop).toFloat())
        val boxedTableScore = if (hRules >= 4) {
            (boxedSide * 0.70f + hRuleScore * 0.50f).coerceIn(0f, 1f)
        } else {
            0f
        }

        // 5. Alternating horizontal text/row bands (labeled key-value receipt rows)
        var activeRows = 0
        var bandTransitions = 0
        var prevActive = false
        var leftHeavyRows = 0
        var rightHeavyRows = 0
        val midX = width / 2
        for (y in 0 until height) {
            val row = y * width
            var trans = 0
            var leftTrans = 0
            var rightTrans = 0
            for (x in 1 until width) {
                if (abs(lums[row + x] - lums[row + x - 1]) > 0.14f) {
                    trans++
                    if (x < midX) leftTrans++ else rightTrans++
                }
            }
            val isAct = trans >= 7
            if (isAct) {
                activeRows++
                if (leftTrans > rightTrans * 2 + 2) leftHeavyRows++
                else if (rightTrans > leftTrans * 2 + 2) rightHeavyRows++
            }
            if (isAct != prevActive) {
                bandTransitions++
                prevActive = isAct
            }
        }
        val rowBandCount = bandTransitions / 2
        val rowBandScore = (rowBandCount / 8f).coerceIn(0f, 1f)
        val textDensity = (activeRows.toFloat() / height.toFloat()).coerceIn(0f, 1f)

        // 6. High-contrast circular confirmation badge (bright disk contrasting against surrounding ring)
        // Requires luminance or saturation contrast so plain white paper scores 0.0.
        var innerLumSum = 0f
        var outerLumSum = 0f
        var innerSatSum = 0f
        var outerSatSum = 0f
        var innerCount = 0
        var outerCount = 0
        val badgeTop = (height * 0.04f).toInt()
        val badgeBottom = (height * 0.36f).toInt()
        val badgeLeft = (width * 0.24f).toInt()
        val badgeRight = (width * 0.76f).toInt()
        for (y in badgeTop until badgeBottom) {
            val dy = (y - height * 0.18f) / (height * 0.10f)
            val row = y * width
            for (x in badgeLeft until badgeRight) {
                val dx = (x - width * 0.50f) / (width * 0.18f)
                val dist = sqrt(dx * dx + dy * dy)
                val idx = row + x
                if (dist <= 0.78f) {
                    innerLumSum += lums[idx]
                    innerSatSum += sats[idx]
                    innerCount++
                } else if (dist in 1.15f..1.60f) {
                    outerLumSum += lums[idx]
                    outerSatSum += sats[idx]
                    outerCount++
                }
            }
        }
        val inLum = innerLumSum / max(1, innerCount)
        val outLum = outerLumSum / max(1, outerCount)
        val inSat = innerSatSum / max(1, innerCount)
        val outSat = outerSatSum / max(1, outerCount)
        val lumContrast = abs(inLum - outLum)
        val satContrast = abs(inSat - outSat)
        val badgeScore = if (lumContrast > 0.25f && (inLum > 0.72f || satContrast > 0.25f)) {
            (lumContrast * 1.4f + satContrast * 0.6f).coerceIn(0f, 1f)
        } else {
            0f
        }

        // 7. Background cleanliness along vertical left/right margins
        var marginDiffSum = 0f
        var marginSamples = 0
        val marginCols = intArrayOf(2, 3, width - 4, width - 3)
        for (y in 2 until height - 2) {
            val row = y * width
            val prevRow = (y - 1) * width
            for (col in marginCols) {
                if (col in 0 until width) {
                    marginDiffSum += abs(lums[row + col] - lums[prevRow + col])
                    marginSamples++
                }
            }
        }
        val avgMarginDiff = marginDiffSum / max(1, marginSamples)
        val bgCleanliness = (1f - avgMarginDiff * 12f).coerceIn(0f, 1f)

        // 8. Negative-structure penalties
        var naturalPenalty = 0f
        if (axisRatio < 0.56f && rowBandCount < 6) naturalPenalty += 0.45f
        if (satStd > 0.24f && hRules < 4 && rowBandCount < 6) naturalPenalty += 0.35f
        if (bgCleanliness < 0.72f && hRules < 3) naturalPenalty += 0.30f
        naturalPenalty = naturalPenalty.coerceIn(0f, 1f)

        val blankPenalty = if (rowBandCount < 4 && hRules < 4 && textDensity < 0.08f) 0.65f else 0f

        // Chat bubbles exhibit strongly alternating left-only & right-only rows without full-width rules
        val chatBubblePenalty = if (
            hRules < 4 &&
            leftHeavyRows >= 5 &&
            rightHeavyRows >= 5 &&
            (leftHeavyRows + rightHeavyRows) > activeRows * 0.45f
        ) {
            0.55f
        } else {
            0f
        }

        val axisComponent = ((axisRatio - 0.45f) / 0.25f).coerceIn(0f, 1f)
        val rawStructure = (
            rowBandScore * 0.30f +
                hRuleScore * 0.25f +
                boxedTableScore * 0.15f +
                axisComponent * 0.15f +
                aspectScore * 0.08f +
                badgeScore * 0.07f
            )
        val receiptStructureScore = (
            rawStructure *
                (1f - naturalPenalty * 0.65f) *
                (1f - blankPenalty * 0.70f) *
                (1f - chatBubblePenalty * 0.60f)
            ).coerceIn(0f, 1f)

        return VisualStructureMetrics(
            aspectRatioScore = aspectScore,
            axisAlignedEdgeRatio = axisRatio,
            horizontalRuleCount = hRules,
            horizontalRuleScore = hRuleScore,
            boxedTableScore = boxedTableScore,
            rowBandCount = rowBandCount,
            rowBandScore = rowBandScore,
            textDensity = textDensity,
            confirmationBadgeScore = badgeScore,
            backgroundCleanliness = bgCleanliness,
            naturalPhotoPenalty = naturalPenalty,
            blankScreenPenalty = blankPenalty,
            chatBubblePenalty = chatBubblePenalty,
            receiptStructureScore = receiptStructureScore
        )
    }

    /**
     * Serializes core structural metrics for storage/inspection without DB migration.
     */
    fun isLikelyReceiptLayout(metrics: VisualStructureMetrics): Boolean {
        return metrics.receiptStructureScore >= 0.48f &&
            metrics.naturalPhotoPenalty < 0.65f &&
            metrics.blankScreenPenalty < 0.50f &&
            metrics.chatBubblePenalty < 0.50f
    }
}
