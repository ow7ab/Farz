import type {
  BankAppRule,
  BankingNotification,
  ImageCategory,
  IndexedImage,
  RecognitionSample,
  ScanHistoryEntry,
} from '../types/models';
import { analyzeImageFile, analyzeImageFromUrl, classifyImageEmbedding } from './visionEngine';
import { parseBankingNotification } from './notificationParser';
import { generateId } from '../utils/format';

export const DEMO_IMAGE_ASSETS = {
  receipt: '/src/assets/images/sample_receipt_doc_1798318338847.jpg',
  invoice: '/src/assets/images/sample_invoice_card_1798318337860.jpg',
  transfer: '/src/assets/images/sample_transfer_screen_1798318337662.jpg',
  idBadge: '/src/assets/images/sample_id_badge_1798318337747.jpg',
} as const;

const DEMO_NOTIFICATION_TEXTS: Array<{ text: string; pkg: string }> = [
  {
    pkg: 'com.alrajhiretailapp',
    text: 'مصرف الراجحي: حوالة واردة بمبلغ 4,850.00 ر.س من شركة أفق التقنية إلى حسابك ****4821 بتاريخ 2026-12-20 09:42 صباحاً. المرجع: RJ202612200942',
  },
  {
    pkg: 'com.alahli.mobile',
    text: 'SNB: POS purchase of SAR 184.50 at Daily Goods Co. via card ****5432 on 2026-12-22 14:18. Ref: SNB8842109',
  },
  {
    pkg: 'com.stc.pay',
    text: 'STC Pay: تم إرسال مبلغ 320.00 ريال إلى خالد المنصور بتاريخ 23/12/2026 18:05 مساءً. رقم العملية: STCP992041',
  },
  {
    pkg: 'com.emiratesnbd.mobile',
    text: 'Emirates NBD: Cash withdrawal of AED 1,000.00 from ATM Marina Walk using card ****1190 on 2026-12-24 11:12. Ref: ENBD44312',
  },
  {
    pkg: 'eg.com.cib.mobile',
    text: 'البنك التجاري الدولي CIB: تم إيداع نقدي بمبلغ 2,500.00 ج.م في حسابك ****7743 بتاريخ 24/12/2026 15:30. المرجع: CIB770214',
  },
  {
    pkg: 'com.chase.sig.android',
    text: 'Chase: Payment of $1,485.20 to Apex Technologies completed from acct ****9876 on Dec 25, 2026 10:30 AM. Ref: 240515-AT-789XYZ',
  },
  {
    pkg: 'com.riyadbank.mobile',
    text: 'بنك الرياض: سداد فاتورة كهرباء بمبلغ ٤٢٦.٧٥ ر.س عبر حساب ****3308 بتاريخ 2026-12-25 19:20. رقم المرجع: RYB512098',
  },
  {
    pkg: 'com.revolut.revolut',
    text: 'Revolut: Available balance alert on EUR account ****6612 is EUR 3,240.80 as of 26/12/2026 08:00.',
  },
  {
    pkg: 'manual.import',
    text: 'Bank Alert: Adjustment posted on account reference pending confirmation.',
  },
];

async function createCroppedVariantBlob(url: string, cropRatio: number, quality: number): Promise<Blob> {
  const res = await fetch(url);
  const blob = await res.blob();
  const objUrl = URL.createObjectURL(blob);
  try {
    const img = await new Promise<HTMLImageElement>((resolve, reject) => {
      const el = new Image();
      el.onload = () => resolve(el);
      el.onerror = () => reject(new Error('Decode error'));
      el.src = objUrl;
    });
    const w = img.naturalWidth;
    const h = img.naturalHeight;
    const cw = Math.max(32, Math.round(w * cropRatio));
    const ch = Math.max(32, Math.round(h * cropRatio));
    const sx = Math.round((w - cw) / 2);
    const sy = Math.round((h - ch) / 2);
    const canvas = document.createElement('canvas');
    canvas.width = Math.round(cw * 0.8);
    canvas.height = Math.round(ch * 0.8);
    const ctx = canvas.getContext('2d');
    if (!ctx) return blob;
    ctx.drawImage(img, sx, sy, cw, ch, 0, 0, canvas.width, canvas.height);
    return await new Promise<Blob>((resolve, reject) => {
      canvas.toBlob(
        (b) => (b ? resolve(b) : reject(new Error('Blob encode failed'))),
        'image/jpeg',
        quality,
      );
    });
  } finally {
    URL.revokeObjectURL(objUrl);
  }
}

export async function buildDemoWorkspace(
  bankRules: BankAppRule[],
  defaultThreshold: number,
  reviewFloor: number,
): Promise<{
  categories: ImageCategory[];
  samples: RecognitionSample[];
  images: IndexedImage[];
  notifications: BankingNotification[];
  scanEntry: ScanHistoryEntry;
}> {
  const startedAt = Date.now();

  const categories: ImageCategory[] = [
    {
      id: generateId('cat'),
      name: 'Receipts & Slips',
      description: 'Thermal store receipts, purchase slips, and barcode printouts',
      color: '#1D4ED8',
      enabled: true,
      confidenceThreshold: 0.72,
      createdAt: startedAt,
      updatedAt: startedAt,
    },
    {
      id: generateId('cat'),
      name: 'Invoices & Bills',
      description: 'Utility invoices, itemized PDFs, and billing statements',
      color: '#0F766E',
      enabled: true,
      confidenceThreshold: 0.72,
      createdAt: startedAt,
      updatedAt: startedAt,
    },
    {
      id: generateId('cat'),
      name: 'Payment Confirmations',
      description: 'Mobile banking transfer receipts and payment success screenshots',
      color: '#059669',
      enabled: true,
      confidenceThreshold: 0.72,
      createdAt: startedAt,
      updatedAt: startedAt,
    },
  ];

  // Extract real visual embeddings from generated local assets
  const [receiptRef, invoiceRef, transferRef, badgeCandidate] = await Promise.all([
    analyzeImageFromUrl(DEMO_IMAGE_ASSETS.receipt, 'store-receipt-ref.jpg'),
    analyzeImageFromUrl(DEMO_IMAGE_ASSETS.invoice, 'utility-invoice-ref.jpg'),
    analyzeImageFromUrl(DEMO_IMAGE_ASSETS.transfer, 'payment-screen-ref.jpg'),
    analyzeImageFromUrl(DEMO_IMAGE_ASSETS.idBadge, 'access-badge-scan.jpg'),
  ]);

  const samples: RecognitionSample[] = [
    {
      id: generateId('smp'),
      categoryId: categories[0].id,
      fileName: 'store-receipt-ref.jpg',
      mimeType: receiptRef.mimeType,
      sizeBytes: receiptRef.sizeBytes,
      width: receiptRef.width,
      height: receiptRef.height,
      dataUrl: receiptRef.dataUrl,
      thumbnailUrl: receiptRef.thumbnailUrl,
      contentHash: receiptRef.contentHash,
      embedding: receiptRef.embedding,
      ocrText: 'DAILY GOODS RECEIPT SUBTOTAL TAX TOTAL VISA 5432',
      addedAt: startedAt,
    },
    {
      id: generateId('smp'),
      categoryId: categories[1].id,
      fileName: 'utility-invoice-ref.jpg',
      mimeType: invoiceRef.mimeType,
      sizeBytes: invoiceRef.sizeBytes,
      width: invoiceRef.width,
      height: invoiceRef.height,
      dataUrl: invoiceRef.dataUrl,
      thumbnailUrl: invoiceRef.thumbnailUrl,
      contentHash: invoiceRef.contentHash,
      embedding: invoiceRef.embedding,
      ocrText: 'NORDIC ENERGY MONTHLY UTILITY INVOICE ELECTRICITY WATER VAT',
      addedAt: startedAt,
    },
    {
      id: generateId('smp'),
      categoryId: categories[2].id,
      fileName: 'payment-screen-ref.jpg',
      mimeType: transferRef.mimeType,
      sizeBytes: transferRef.sizeBytes,
      width: transferRef.width,
      height: transferRef.height,
      dataUrl: transferRef.dataUrl,
      thumbnailUrl: transferRef.thumbnailUrl,
      contentHash: transferRef.contentHash,
      embedding: transferRef.embedding,
      ocrText: 'Payment Successful Completed Reference ID Digital Wallet',
      addedAt: startedAt,
    },
  ];

  // Produce real cropped & compressed gallery candidates to prove similarity engine works
  const [receiptCroppedBlob, invoiceCroppedBlob, transferCompressedBlob] = await Promise.all([
    createCroppedVariantBlob(DEMO_IMAGE_ASSETS.receipt, 0.84, 0.65),
    createCroppedVariantBlob(DEMO_IMAGE_ASSETS.invoice, 0.86, 0.7),
    createCroppedVariantBlob(DEMO_IMAGE_ASSETS.transfer, 0.9, 0.6),
  ]);

  const [receiptCropped, invoiceCropped, transferCompressed] = await Promise.all([
    analyzeImageFile(receiptCroppedBlob, 'receipt-cropped-compressed.jpg'),
    analyzeImageFile(invoiceCroppedBlob, 'invoice-resized-oct.jpg'),
    analyzeImageFile(transferCompressedBlob, 'transfer-confirm-share.jpg'),
  ]);

  const rawCandidates = [
    {
      fileName: 'receipt-cropped-compressed.jpg',
      analysis: receiptCropped,
      ocr: 'Daily Goods subtotal total visa 5432',
      offsetMs: 3600_000 * 6,
    },
    {
      fileName: 'invoice-resized-oct.jpg',
      analysis: invoiceCropped,
      ocr: 'Utility invoice electricity amount due VAT',
      offsetMs: 3600_000 * 14,
    },
    {
      fileName: 'transfer-confirm-share.jpg',
      analysis: transferCompressed,
      ocr: 'Payment Successful completed reference ID 1485.20',
      offsetMs: 3600_000 * 24,
    },
    {
      fileName: 'access-badge-scan.jpg',
      analysis: badgeCandidate,
      ocr: 'Corporation employee badge department ID',
      offsetMs: 3600_000 * 38,
    },
  ];

  let classifiedCount = 0;
  let needsReviewCount = 0;
  let unclassifiedCount = 0;

  const images: IndexedImage[] = rawCandidates.map((item) => {
    const mergedOcr = item.analysis.ocrText || item.ocr;
    const result = classifyImageEmbedding(
      item.analysis.embedding,
      mergedOcr,
      categories,
      samples,
      defaultThreshold,
      reviewFloor,
    );
    if (result.matchStatus === 'classified') classifiedCount++;
    else if (result.matchStatus === 'needs_review') needsReviewCount++;
    else unclassifiedCount++;

    return {
      id: generateId('img'),
      fileName: item.fileName,
      format: item.analysis.format,
      mimeType: item.analysis.mimeType,
      sizeBytes: item.analysis.sizeBytes,
      width: item.analysis.width,
      height: item.analysis.height,
      lastModified: startedAt - item.offsetMs,
      indexedAt: startedAt,
      contentHash: item.analysis.contentHash,
      dataUrl: item.analysis.dataUrl,
      thumbnailUrl: item.analysis.thumbnailUrl,
      embedding: item.analysis.embedding,
      ocrText: mergedOcr,
      categoryId: result.categoryId,
      confidence: result.confidence,
      matchStatus: result.matchStatus,
      candidates: result.candidates,
      isDemo: true,
    };
  });

  // Parse real sample banking notifications through our bilingual parser
  const notifications: BankingNotification[] = DEMO_NOTIFICATION_TEXTS.map((entry, idx) => {
    const parsed = parseBankingNotification(entry.text, bankRules, {
      overridePackageName: entry.pkg,
      blockSensitive: true,
    });
    return {
      id: generateId('ntf'),
      ...parsed.record,
      receivedAt: startedAt - idx * 3600_000 * 4,
      isDemo: true,
    };
  });

  const completedAt = Date.now();
  const scanEntry: ScanHistoryEntry = {
    id: generateId('scn'),
    startedAt,
    completedAt,
    scannedCount: images.length,
    newCount: images.length,
    duplicateCount: 0,
    classifiedCount,
    needsReviewCount,
    unclassifiedCount,
    source: 'demo',
    durationMs: Math.max(12, completedAt - startedAt),
  };

  return { categories, samples, images, notifications, scanEntry };
}
