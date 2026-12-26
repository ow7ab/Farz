package com.farz.smartorganizer.engine

import com.farz.smartorganizer.data.local.dao.ReceiptArchiveRow
import com.farz.smartorganizer.data.local.entity.DuplicateCandidateEntity
import com.farz.smartorganizer.data.local.entity.DuplicateResolution
import java.util.UUID

/**
 * Detects exact image duplicates and suspected duplicate financial transactions.
 * Never automatically deletes or discards suspected duplicates — emits reviewable candidates only.
 */
object DuplicateDetector {

    fun detectCandidates(rows: List<ReceiptArchiveRow>): List<DuplicateCandidateEntity> {
        val candidates = mutableListOf<DuplicateCandidateEntity>()
        val seenPairs = mutableSetOf<Pair<String, String>>()

        for (i in rows.indices) {
            for (j in i + 1 until rows.size) {
                val a = rows[i]
                val b = rows[j]
                val pair = if (a.transactionId < b.transactionId) {
                    a.transactionId to b.transactionId
                } else {
                    b.transactionId to a.transactionId
                }
                if (!seenPairs.add(pair)) continue

                val exactImage = a.contentHash.isNotBlank() && a.contentHash == b.contentHash
                val sameRef = !a.referenceNumber.isNullOrBlank() &&
                    a.referenceNumber.equals(b.referenceNumber, ignoreCase = true) &&
                    a.bankName.equals(b.bankName, ignoreCase = true)
                val sameTxFingerprint = a.amountMinor != null &&
                    a.amountMinor == b.amountMinor &&
                    a.currency.equals(b.currency, ignoreCase = true) &&
                    !a.transactionDate.isNullOrBlank() &&
                    a.transactionDate == b.transactionDate &&
                    a.bankName.equals(b.bankName, ignoreCase = true)
                val perceptual = ReceiptRecognitionEngine.dHashSimilarity(a.dHash, b.dHash)

                val reason: String?
                val score: Float
                when {
                    exactImage -> {
                        reason = "EXACT_IMAGE_HASH"
                        score = 1.0f
                    }
                    sameRef -> {
                        reason = "SAME_REFERENCE_AND_BANK"
                        score = 0.98f
                    }
                    sameTxFingerprint -> {
                        reason = "SAME_AMOUNT_DATE_BANK"
                        score = 0.90f
                    }
                    perceptual >= 0.94f -> {
                        reason = "NEAR_IDENTICAL_IMAGE"
                        score = perceptual
                    }
                    else -> {
                        reason = null
                        score = 0f
                    }
                }

                if (reason != null) {
                    candidates += DuplicateCandidateEntity(
                        id = UUID.randomUUID().toString(),
                        primaryTransactionId = pair.first,
                        duplicateTransactionId = pair.second,
                        matchReason = reason,
                        similarityScore = score,
                        resolution = DuplicateResolution.PENDING
                    )
                }
            }
        }
        return candidates
    }
}
