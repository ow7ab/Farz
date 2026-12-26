export type Language = 'en' | 'ar';
export type ThemeMode = 'light' | 'dark';

export type ScreenId =
  | 'dashboard'
  | 'images'
  | 'categories'
  | 'add-template'
  | 'recognition-results'
  | 'notifications'
  | 'bank-details'
  | 'transaction-details'
  | 'search'
  | 'recycle-bin'
  | 'scan-history'
  | 'settings'
  | 'permissions'
  | 'onboarding';

export interface VisualEmbedding {
  /** L2-normalized spatial RGB + HSV color signature (96 dims) */
  colorVector: number[];
  /** L2-normalized mini-HOG gradient orientation histogram over 3x3 grid (72 dims) */
  edgeVector: number[];
  /** L2-normalized 8x8 luminance layout vector (64 dims) */
  layoutVector: number[];
  /** 64-bit perceptual difference hash as hex string (16 chars) */
  dHash: string;
  /** Aspect ratio (width / height) clamped to [0.2, 5.0] */
  aspectRatio: number;
  /** Edge density ratio (0..1) */
  edgeDensity: number;
  /** Dominant luminance (0..1) */
  meanBrightness: number;
  /** Optional cropped center embeddings for crop-resilient matching */
  centerCropColor?: number[];
  centerCropEdge?: number[];
}

export interface RecognitionSample {
  id: string;
  categoryId: string;
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  width: number;
  height: number;
  dataUrl: string;
  thumbnailUrl: string;
  contentHash: string;
  embedding: VisualEmbedding;
  ocrText: string;
  addedAt: number;
}

export interface ImageCategory {
  id: string;
  name: string;
  description: string;
  color: string;
  enabled: boolean;
  /** Minimum similarity score (0.45..0.95) for confident auto-classification */
  confidenceThreshold: number;
  createdAt: number;
  updatedAt: number;
}

export type ImageMatchStatus = 'classified' | 'needs_review' | 'unclassified';

export interface ImageMatchCandidate {
  categoryId: string;
  score: number;
  colorScore: number;
  edgeScore: number;
  layoutScore: number;
  hashScore: number;
  textScore: number;
  matchedSampleId: string;
}

export interface IndexedImage {
  id: string;
  fileName: string;
  format: string;
  mimeType: string;
  sizeBytes: number;
  width: number;
  height: number;
  lastModified: number;
  indexedAt: number;
  contentHash: string;
  dataUrl: string;
  thumbnailUrl: string;
  embedding: VisualEmbedding;
  ocrText: string;
  categoryId: string | null;
  confidence: number;
  matchStatus: ImageMatchStatus;
  candidates: ImageMatchCandidate[];
  deletedAt?: number | null;
  isDemo?: boolean;
}

export type TransactionType =
  | 'money_received'
  | 'money_sent'
  | 'cash_withdrawal'
  | 'cash_deposit'
  | 'balance'
  | 'payment'
  | 'purchase'
  | 'transfer'
  | 'unknown';

export type ExtractionStatus = 'verified' | 'needs_review';

export interface BankAppRule {
  id: string;
  packageName: string;
  bankName: string;
  bankNameAr: string;
  keywords: string[];
  customRegex?: string;
  enabled: boolean;
  isCustom?: boolean;
  createdAt: number;
}

export interface BankingNotification {
  id: string;
  bankRuleId: string | null;
  bankName: string;
  packageName: string;
  transactionType: TransactionType;
  amount: number | null;
  currency: string | null;
  date: string | null; // YYYY-MM-DD when detected
  time: string | null; // HH:mm when detected
  counterparty: string | null; // sender or recipient
  accountRef: string | null;
  referenceNumber: string | null;
  originalText: string;
  language: 'ar' | 'en' | 'mixed';
  confidence: number;
  status: ExtractionStatus;
  missingFields: string[];
  receivedAt: number;
  deletedAt?: number | null;
  isDemo?: boolean;
}

export interface SavedFilter {
  id: string;
  name: string;
  scope: 'all' | 'images' | 'notifications';
  query: string;
  categoryId: string;
  bankName: string;
  txType: string;
  currency: string;
  minAmount: string;
  maxAmount: string;
  dateFrom: string;
  dateTo: string;
  imageFormat: string;
  createdAt: number;
}

export interface ScanHistoryEntry {
  id: string;
  startedAt: number;
  completedAt: number;
  scannedCount: number;
  newCount: number;
  duplicateCount: number;
  classifiedCount: number;
  needsReviewCount: number;
  unclassifiedCount: number;
  source: 'upload' | 'rescan' | 'camera' | 'demo';
  durationMs: number;
}

export interface AppSettings {
  language: Language;
  theme: ThemeMode;
  defaultThreshold: number;
  reviewFloorThreshold: number;
  onboardingCompleted: boolean;
  backgroundScanEnabled: boolean;
  cameraPermissionGranted: boolean;
  galleryAccessNoteAccepted: boolean;
  notificationAccessNoteAccepted: boolean;
  lastScanAt: number | null;
  blockOtpStorage: boolean;
}

export interface NotificationParseResult {
  blockedSensitive: boolean;
  sensitiveReason?: string;
  record: Omit<BankingNotification, 'id' | 'receivedAt' | 'deletedAt' | 'isDemo'>;
}
