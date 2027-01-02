package com.farz.smartorganizer.engine

import android.content.Context
import android.graphics.BitmapFactory
import com.farz.smartorganizer.data.local.dao.TemplateDao
import com.farz.smartorganizer.data.local.entity.ReceiptSampleEntity
import com.farz.smartorganizer.data.local.entity.ReceiptTemplateEntity
import com.farz.smartorganizer.data.local.entity.TransactionDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/**
 * Seeds the official unmodified positive reference receipts bundled in
 * `assets/reference_receipts/` on first run (never overwrites user templates).
 * Extracts real visual + layout + OCR features directly from the asset bytes.
 */
object ReferenceReceiptSeeder {

    private data class BuiltInRef(
        val templateId: String,
        val sampleId: String,
        val assetPath: String,
        val name: String,
        val bankName: String,
        val direction: TransactionDirection,
        val description: String,
        val keywordsCsv: String,
        val threshold: Float
    )

    private val builtInReferences = listOf(
        BuiltInRef(
            templateId = "ref-tpl-cashi",
            sampleId = "ref-sample-cashi-01",
            assetPath = "reference_receipts/ref_cashi_receipt.png",
            name = "Cashi Receipt (كاشي)",
            bankName = "Cashi",
            direction = TransactionDirection.UNKNOWN,
            description = "Official positive reference: Cashi cash wallet transaction receipt (SDG).",
            keywordsCsv = "cashi,كاشي,عملية ناجحة,مبلغ المعاملة,تكلفة الخدمة,رقم كاشي المرجعي,sdg",
            threshold = 0.66f
        ),
        BuiltInRef(
            templateId = "ref-tpl-bankak",
            sampleId = "ref-sample-bankak-01",
            assetPath = "reference_receipts/ref_mbok_bankak_transfer.jpg",
            name = "Bankak / mBOK Transfer (بنكك)",
            bankName = "Bank of Khartoum (Bankak)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Bank of Khartoum mBOK green transfer confirmation screen.",
            keywordsCsv = "bankak,mbok,بنك الخرطوم,بنكك,تحويلات,رقم العملية,من حساب,الى حساب,المبلغ",
            threshold = 0.66f
        ),
        BuiltInRef(
            templateId = "ref-tpl-mashreg",
            sampleId = "ref-sample-mashreg-01",
            assetPath = "reference_receipts/ref_mashreg_bluenile.jpg",
            name = "Blue Nile Mashreg / qiiiip (مشرق)",
            bankName = "Blue Nile Mashreg Bank (Mashreg)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Blue Nile Mashreg Bank (qiiiip) transfer receipt (SDG).",
            keywordsCsv = "blue nile,mashreg,qiiiip,بنك النيل الازرق,المشرق,مشرق,تمت المعاملة بنجاح,تحويل بالجنيه السوداني,معرف المعاملة,المبلغ المرسل,الحساب المرسل منه,sdg",
            threshold = 0.64f
        ),
        BuiltInRef(
            templateId = "ref-tpl-fawry",
            sampleId = "ref-sample-fawry-01",
            assetPath = "reference_receipts/ref_fawry_faisal.jpg",
            name = "Faisal Islamic / Fawry (فوري)",
            bankName = "Faisal Islamic Bank (Fawry)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Faisal Islamic Bank (Fawry) transfer confirmation (SDG).",
            keywordsCsv = "faisal islamic,fawry,بنك فيصل الاسلامي,فوري,ناجح,من الحساب,الى البطاقة رقم,اسم المستفيد,المبلغ,الرقم المرجعي",
            threshold = 0.64f
        ),
        BuiltInRef(
            templateId = "ref-tpl-masrafk",
            sampleId = "ref-sample-masrafk-01",
            assetPath = "reference_receipts/ref_masrafk_farmers.jpg",
            name = "Farmers Commercial / Masrafk (مصرفك)",
            bankName = "Farmers Commercial Bank (Masrafk)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Farmers Commercial Bank (Masrafk) transfer receipt (SDG).",
            keywordsCsv = "farmers commercial,masrafk,بنك المزارع التجاري,مصرفك,نجاح,تحويل من حساب الي حساب,الرقم المرجعي,نوع العملية,من حساب,الى الحساب,اسم العميل,المبلغ,ج.س",
            threshold = 0.64f
        ),
        BuiltInRef(
            templateId = "ref-tpl-ocash",
            sampleId = "ref-sample-ocash-01",
            assetPath = "reference_receipts/ref_ocash_omdurman.jpg",
            name = "Omdurman National / O-CASH (أوكاش)",
            bankName = "Omdurman National Bank (O-CASH)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Omdurman National Bank (O-CASH) transfer receipt (SDG).",
            keywordsCsv = "omdurman national,o-cash,ocash,اوو-كاش,أوكاش,اوكاش,تفاصيل الحركة,رقم الحركة,تاريخ الحركة,نوع الحركة,من حساب,إلى الحساب,رسوم,المبلغ,sdg",
            threshold = 0.64f
        ),
        BuiltInRef(
            templateId = "ref-tpl-amnplus",
            sampleId = "ref-sample-amnplus-01",
            assetPath = "reference_receipts/ref_amnplus_sib.jpg",
            name = "Sudanese Islamic / Amn Plus (أمن بلس)",
            bankName = "Sudanese Islamic Bank (Amn Plus)",
            direction = TransactionDirection.OUTGOING,
            description = "Official positive reference: Sudanese Islamic Bank (Amn Plus) transfer receipt (SDG).",
            keywordsCsv = "sudanese islamic,amn plus,البنك الإسلامي السوداني,أمن بلس,التحويل بين الحسابات,تفاصيل المعاملة,رقم المعاملة,وقت المعاملة,تحويل من حساب رقم,اسم المستلم,رقم حساب المستلم,المبلغ,الرسوم,الدمغة",
            threshold = 0.64f
        )
    )

    suspend fun seedIfNeeded(
        context: Context,
        templateDao: TemplateDao,
        recognitionEngine: ReceiptRecognitionEngine
    ) = withContext(Dispatchers.IO) {
        val existingSamples = templateDao.getAllSamples().map { it.id }.toSet()
        for (ref in builtInReferences) {
            if (existingSamples.contains(ref.sampleId)) continue

            val bytes = runCatching {
                context.assets.open(ref.assetPath).use { it.readBytes() }
            }.getOrNull() ?: continue

            val sha = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it) }

            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: continue
            try {
                val features = recognitionEngine.extractFeaturesFromBitmap(
                    bitmap = bitmap,
                    origW = bitmap.width,
                    origH = bitmap.height,
                    contentHash = sha
                )
                val now = System.currentTimeMillis()
                templateDao.upsertTemplate(
                    ReceiptTemplateEntity(
                        id = ref.templateId,
                        name = ref.name,
                        bankName = ref.bankName,
                        direction = ref.direction,
                        description = ref.description,
                        keywordsCsv = ref.keywordsCsv,
                        enabled = true,
                        sensitivityThreshold = ref.threshold,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                templateDao.upsertSample(
                    ReceiptSampleEntity(
                        id = ref.sampleId,
                        templateId = ref.templateId,
                        uriString = "file:///android_asset/${ref.assetPath}",
                        displayName = ref.assetPath.substringAfterLast('/'),
                        contentHash = features.contentHash,
                        dHash = features.dHash,
                        embeddingBlob = ReceiptRecognitionEngine.encodeVector(features.embedding),
                        layoutSignature = features.layoutSignature,
                        ocrText = features.ocrText,
                        width = features.width,
                        height = features.height,
                        createdAt = now
                    )
                )
            } finally {
                bitmap.recycle()
            }
        }
    }
}
