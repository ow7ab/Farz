import type {
  BankAppRule,
  BankingNotification,
  NotificationParseResult,
  TransactionType,
} from '../types/models';

const EASTERN_ARABIC_DIGITS: Record<string, string> = {
  '٠': '0',
  '١': '1',
  '٢': '2',
  '٣': '3',
  '٤': '4',
  '٥': '5',
  '٦': '6',
  '٧': '7',
  '٨': '8',
  '٩': '9',
  '٫': '.',
  '٬': ',',
};

export function normalizeDigits(input: string): string {
  return input.replace(/[٠-٩٫٬]/g, (ch) => EASTERN_ARABIC_DIGITS[ch] ?? ch);
}

export const DEFAULT_BANK_RULES: BankAppRule[] = [
  {
    id: 'rule-alrajhi',
    packageName: 'com.alrajhiretailapp',
    bankName: 'Al Rajhi Bank',
    bankNameAr: 'مصرف الراجحي',
    keywords: ['al rajhi', 'alrajhi', 'الراجحي', 'مصرف الراجحي'],
    enabled: true,
    createdAt: 1700000000001,
  },
  {
    id: 'rule-snb',
    packageName: 'com.alahli.mobile',
    bankName: 'Saudi National Bank (SNB)',
    bankNameAr: 'البنك الأهلي السعودي',
    keywords: ['snb', 'alahli', 'ncb', 'البنك الأهلي السعودي', 'الأهلي'],
    enabled: true,
    createdAt: 1700000000002,
  },
  {
    id: 'rule-riyad',
    packageName: 'com.riyadbank.mobile',
    bankName: 'Riyad Bank',
    bankNameAr: 'بنك الرياض',
    keywords: ['riyad bank', 'riyadbank', 'بنك الرياض'],
    enabled: true,
    createdAt: 1700000000003,
  },
  {
    id: 'rule-stcpay',
    packageName: 'com.stc.pay',
    bankName: 'STC Pay',
    bankNameAr: 'إس تي سي باي',
    keywords: ['stc pay', 'stcpay', 'إس تي سي باي', 'اس تي سي باي'],
    enabled: true,
    createdAt: 1700000000004,
  },
  {
    id: 'rule-enbd',
    packageName: 'com.emiratesnbd.mobile',
    bankName: 'Emirates NBD',
    bankNameAr: 'بنك الإمارات دبي الوطني',
    keywords: ['emirates nbd', 'enbd', 'الإمارات دبي الوطني'],
    enabled: true,
    createdAt: 1700000000005,
  },
  {
    id: 'rule-cib',
    packageName: 'eg.com.cib.mobile',
    bankName: 'CIB Egypt',
    bankNameAr: 'البنك التجاري الدولي CIB',
    keywords: ['cib', 'التجاري الدولي'],
    enabled: true,
    createdAt: 1700000000006,
  },
  {
    id: 'rule-qnb',
    packageName: 'com.qnb.mobile',
    bankName: 'QNB',
    bankNameAr: 'بنك قطر الوطني QNB',
    keywords: ['qnb', 'قطر الوطني'],
    enabled: true,
    createdAt: 1700000000007,
  },
  {
    id: 'rule-chase',
    packageName: 'com.chase.sig.android',
    bankName: 'Chase',
    bankNameAr: 'تشيس Chase',
    keywords: ['chase', 'jpmorgan'],
    enabled: true,
    createdAt: 1700000000008,
  },
  {
    id: 'rule-revolut',
    packageName: 'com.revolut.revolut',
    bankName: 'Revolut',
    bankNameAr: 'ريفولت Revolut',
    keywords: ['revolut'],
    enabled: true,
    createdAt: 1700000000009,
  },
  {
    id: 'rule-wise',
    packageName: 'com.transferwise.android',
    bankName: 'Wise',
    bankNameAr: 'وايز Wise',
    keywords: ['wise', 'transferwise'],
    enabled: true,
    createdAt: 1700000000010,
  },
];

const SENSITIVE_PATTERNS: Array<{ regex: RegExp; reason: string }> = [
  {
    regex: /\b(?:otp|one[- ]time[- ]password|verification code|security code|passcode|login code|auth(?:entication)? code)\b/i,
    reason: 'OTP / verification code detected',
  },
  {
    regex: /(?:رمز\s*(?:التحقق|الدخول|الأمان|التفعيل)|كلمة\s*(?:المرور|السر)|الرقم\s*السري|رمز\s*مؤقت)/i,
    reason: 'Arabic OTP / PIN / password detected',
  },
  {
    regex: /\b(?:cvv|cvc|pin\s*(?:code|is|:))\b/i,
    reason: 'Card CVV or PIN detected',
  },
  {
    regex: /\b(?:do not share this code|never share this code|لا تشارك هذا الرمز|لا تشارك الرمز)\b/i,
    reason: 'Security authentication warning detected',
  },
];

const CURRENCY_MAP: Array<{ pattern: RegExp; code: string }> = [
  { pattern: /\bSAR\b|ر\.?\s*س\.?|ريال\s*سعودي|ريال/i, code: 'SAR' },
  { pattern: /\bAED\b|د\.?\s*إ\.?|درهم\s*إماراتي|درهم/i, code: 'AED' },
  { pattern: /\bEGP\b|ج\.?\s*م\.?|جنيه\s*مصري|جنيه/i, code: 'EGP' },
  { pattern: /\bKWD\b|د\.?\s*ك\.?|دينار\s*كويتي/i, code: 'KWD' },
  { pattern: /\bQAR\b|ر\.?\s*ق\.?|ريال\s*قطري/i, code: 'QAR' },
  { pattern: /\bBHD\b|د\.?\s*ب\.?|دينار\s*بحريني/i, code: 'BHD' },
  { pattern: /\bOMR\b|ر\.?\s*ع\.?|ريال\s*عماني/i, code: 'OMR' },
  { pattern: /\bJOD\b|د\.?\s*أ\.?|دينار\s*أردني/i, code: 'JOD' },
  { pattern: /\bUSD\b|\$|دولار/i, code: 'USD' },
  { pattern: /\bEUR\b|€|يورو/i, code: 'EUR' },
  { pattern: /\bGBP\b|£|جنيه\s*إسترليني/i, code: 'GBP' },
];

const TYPE_RULES: Array<{ type: TransactionType; patterns: RegExp[] }> = [
  {
    type: 'cash_withdrawal',
    patterns: [
      /\b(?:atm\s*withdrawal|cash\s*withdrawal|withdrew|withdrawal)\b/i,
      /(?:سحب\s*نقدي|سحب\s*صراف|عملية\s*سحب|تم\s*سحب)/i,
    ],
  },
  {
    type: 'cash_deposit',
    patterns: [
      /\b(?:cash\s*deposit|atm\s*deposit|deposited\s*cash)\b/i,
      /(?:إيداع\s*نقدي|ايداع\s*نقدي|إيداع\s*صراف|تم\s*إيداع|تم\s*ايداع)/i,
    ],
  },
  {
    type: 'money_received',
    patterns: [
      /\b(?:received|credited|credit alert|incoming transfer|salary deposited|direct deposit|you received|has sent you|refund)\b/i,
      /(?:حوالة\s*واردة|إضافة\s*مبلغ|تم\s*استلام|استلمت|إيداع\s*راتب|تحويل\s*وارد|رصيد\s*مضاف|استرداد)/i,
    ],
  },
  {
    type: 'money_sent',
    patterns: [
      /\b(?:you sent|outgoing transfer|wire sent|sent to|debited.*to)\b/i,
      /(?:حوالة\s*صادرة|تم\s*تحويل\s*مبلغ|أرسلت|تحويل\s*صادر|خصم\s*حوالة)/i,
    ],
  },
  {
    type: 'purchase',
    patterns: [
      /\b(?:purchase|pos\s*purchase|card purchase|spent at|charged at|transaction at|merchant)\b/i,
      /(?:شراء|عملية\s*شراء|نقاط\s*البيع|مدى\s*شراء|مشتريات|شراء\s*عبر\s*الإنترنت)/i,
    ],
  },
  {
    type: 'payment',
    patterns: [
      /\b(?:bill payment|sadad|payment successful|paid to|payment of|auto[- ]pay|invoice paid)\b/i,
      /(?:سداد\s*فاتورة|سداد|دفع\s*فاتورة|عملية\s*دفع|تم\s*دفع|مدفوعات)/i,
    ],
  },
  {
    type: 'transfer',
    patterns: [
      /\b(?:transfer|internal transfer|fund transfer|instant transfer)\b/i,
      /(?:تحويل|حوالة|حوالة\s*داخلية|تحويل\s*فوري)/i,
    ],
  },
  {
    type: 'balance',
    patterns: [
      /\b(?:available balance|account balance|current balance|balance inquiry|remaining balance)\b/i,
      /(?:الرصيد\s*المتاح|رصيدك\s*الحالي|كشف\s*رصيد|استعلام\s*عن\s*الرصيد|رصيد\s*الحساب)/i,
    ],
  },
];

function detectLanguage(text: string): 'ar' | 'en' | 'mixed' {
  const hasArabic = /[\u0600-\u06FF]/.test(text);
  const hasLatin = /[A-Za-z]/.test(text);
  if (hasArabic && hasLatin) return 'mixed';
  if (hasArabic) return 'ar';
  return 'en';
}

function extractAmountAndCurrency(normalized: string): {
  amount: number | null;
  currency: string | null;
} {
  let currency: string | null = null;
  for (const entry of CURRENCY_MAP) {
    if (entry.pattern.test(normalized)) {
      currency = entry.code;
      break;
    }
  }

  // Prefer numbers immediately adjacent to a currency code/symbol or amount keyword
  const amountPatterns: RegExp[] = [
    /(?:SAR|AED|EGP|KWD|QAR|BHD|OMR|JOD|USD|EUR|GBP|\$|€|£)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,3})?|[0-9]+(?:\.[0-9]{1,3})?)/i,
    /([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,3})?|[0-9]+(?:\.[0-9]{1,3})?)\s*(?:SAR|AED|EGP|KWD|QAR|BHD|OMR|JOD|USD|EUR|GBP|ر\.?\s*س\.?|د\.?\s*إ\.?|ج\.?\s*م\.?|د\.?\s*ك\.?|ر\.?\s*ق\.?|ريال|درهم|جنيه|دينار|دولار|يورو)/i,
    /(?:amount|amt|total|sum|بمبلغ|مبلغ|قيمة|بقيمة)\s*[:：]?\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,3})?|[0-9]+(?:\.[0-9]{1,3})?)/i,
  ];

  for (const regex of amountPatterns) {
    const match = normalized.match(regex);
    if (match?.[1]) {
      const cleaned = match[1].replace(/,/g, '');
      const val = Number.parseFloat(cleaned);
      if (Number.isFinite(val) && val >= 0) {
        return { amount: val, currency };
      }
    }
  }

  return { amount: null, currency };
}

function extractDate(normalized: string): string | null {
  // ISO: YYYY-MM-DD or YYYY/MM/DD
  const iso = normalized.match(/\b(20\d{2})[/-](0?[1-9]|1[0-2])[/-](0?[1-9]|[12]\d|3[01])\b/);
  if (iso) {
    return `${iso[1]}-${iso[2].padStart(2, '0')}-${iso[3].padStart(2, '0')}`;
  }
  // DD/MM/YYYY or DD-MM-YYYY or DD/MM/YY
  const dmy = normalized.match(/\b(0?[1-9]|[12]\d|3[01])[/-](0?[1-9]|1[0-2])[/-](20\d{2}|\d{2})\b/);
  if (dmy) {
    const year = dmy[3].length === 2 ? `20${dmy[3]}` : dmy[3];
    return `${year}-${dmy[2].padStart(2, '0')}-${dmy[1].padStart(2, '0')}`;
  }
  // Month name format: 15 May 2026 or May 15, 2026
  const months: Record<string, string> = {
    jan: '01', january: '01', feb: '02', february: '02', mar: '03', march: '03',
    apr: '04', april: '04', may: '05', jun: '06', june: '06', jul: '07', july: '07',
    aug: '08', august: '08', sep: '09', sept: '09', september: '09', oct: '10', october: '10',
    nov: '11', november: '11', dec: '12', december: '12',
  };
  const named = normalized.match(/\b(\d{1,2})\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(20\d{2})\b/i);
  if (named) {
    const mm = months[named[2].toLowerCase()];
    if (mm) return `${named[3]}-${mm}-${named[1].padStart(2, '0')}`;
  }
  const namedUs = normalized.match(/\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2}),?\s+(20\d{2})\b/i);
  if (namedUs) {
    const mm = months[namedUs[1].toLowerCase()];
    if (mm) return `${namedUs[3]}-${mm}-${namedUs[2].padStart(2, '0')}`;
  }
  return null;
}

function extractTime(normalized: string): string | null {
  const match = normalized.match(/\b([01]?\d|2[0-3]):([0-5]\d)(?:\s*(AM|PM|am|pm|صباحاً|صباحا|مساءً|مساء))?\b/);
  if (!match) return null;
  let hour = Number.parseInt(match[1], 10);
  const min = match[2];
  const meridiem = (match[3] || '').toLowerCase();
  if ((meridiem === 'pm' || meridiem.includes('مساء')) && hour < 12) hour += 12;
  if ((meridiem === 'am' || meridiem.includes('صباح')) && hour === 12) hour = 0;
  return `${String(hour).padStart(2, '0')}:${min}`;
}

function extractCounterparty(text: string): string | null {
  const patterns = [
    /(?:merchant|payee|beneficiary|recipient|sender)\s*[:：]\s*([^.,;\n|]{2,48})/i,
    /(?:المستفيد|المرسل|التاجر|المتجر)\s*[:：]\s*([^.,;\n|]{2,48})/i,
    /\b(?:at|from|to)\s+([A-Z][A-Za-z0-9 &.'-]{2,36}?)(?=\s+(?:on|via|using|ref|for|with|bal|balance|card|acct|ending|\d{2}[/-]|$)|[.,;\n|])/i,
    /(?:لدى|من|إلى|الى)\s+([^\n.,;|]{2,36}?)(?=\s+(?:في|بتاريخ|عبر|بطاقة|حساب|مرجع|الرصيد|رقم)|[.,;\n|]|$)/i,
  ];

  for (const regex of patterns) {
    const match = text.match(regex);
    if (match?.[1]) {
      const cleaned = match[1].trim().replace(/\s+/g, ' ');
      // Ignore pure account labels or numeric fragments
      if (cleaned.length >= 2 && !/^(?:your|account|card|حساب|بطاقة|\*{2,})/i.test(cleaned)) {
        return cleaned;
      }
    }
  }
  return null;
}

function extractAccountRef(normalized: string): string | null {
  const patterns = [
    /(?:acct|account|card|ending(?:\s+in)?|حساب|بطاقة|بطاقتك|الحساب)\s*(?:no\.?|number|رقم)?\s*[:：]?\s*(\*{2,}[0-9]{2,6}|x{2,}[0-9]{2,6}|[•]{2,}[0-9]{2,6}|[0-9]{4})/i,
    /(\*{2,}[0-9]{3,6}|x{2,}[0-9]{3,6}|[•]{2,}[0-9]{3,6})/i,
  ];
  for (const regex of patterns) {
    const match = normalized.match(regex);
    if (match?.[1]) {
      return match[1].trim();
    }
  }
  return null;
}

function extractReferenceNumber(normalized: string): string | null {
  const patterns = [
    /(?:ref(?:\.|erence)?(?:\s*(?:no\.?|num|id|#))?|txn(?:\s*id)?|rrn|trace(?:\s*no)?|auth(?:\s*id)?)\s*[:：#]?\s*([A-Z0-9-]{5,24})/i,
    /(?:المرجع|رقم\s*(?:العملية|المرجع|الحوالة))\s*[:：#]?\s*([A-Z0-9-]{5,24})/i,
  ];
  for (const regex of patterns) {
    const match = normalized.match(regex);
    if (match?.[1]) {
      return match[1].trim();
    }
  }
  return null;
}

export function isIncomingTransaction(type: TransactionType): boolean {
  return type === 'money_received' || type === 'cash_deposit';
}

export function isOutgoingTransaction(type: TransactionType): boolean {
  return (
    type === 'money_sent' ||
    type === 'cash_withdrawal' ||
    type === 'payment' ||
    type === 'purchase' ||
    type === 'transfer'
  );
}

export function parseBankingNotification(
  rawText: string,
  rules: BankAppRule[],
  options?: {
    overrideBankRuleId?: string;
    overridePackageName?: string;
    blockSensitive?: boolean;
  },
): NotificationParseResult {
  const trimmed = rawText.trim();
  const normalized = normalizeDigits(trimmed);

  // Privacy Shield: Refuse OTP / PIN / CVV / password codes if enabled
  if (options?.blockSensitive !== false) {
    for (const check of SENSITIVE_PATTERNS) {
      if (check.regex.test(normalized)) {
        return {
          blockedSensitive: true,
          sensitiveReason: check.reason,
          record: {
            bankRuleId: null,
            bankName: 'Blocked',
            packageName: '',
            transactionType: 'unknown',
            amount: null,
            currency: null,
            date: null,
            time: null,
            counterparty: null,
            accountRef: null,
            referenceNumber: null,
            originalText: '',
            language: detectLanguage(trimmed),
            confidence: 0,
            status: 'needs_review',
            missingFields: ['sensitive_content_blocked'],
          },
        };
      }
    }
  }

  // Match bank rule
  let matchedRule: BankAppRule | null = null;
  if (options?.overrideBankRuleId) {
    matchedRule = rules.find((r) => r.id === options.overrideBankRuleId) || null;
  }
  if (!matchedRule && options?.overridePackageName) {
    matchedRule =
      rules.find((r) => r.enabled && r.packageName === options.overridePackageName) || null;
  }
  if (!matchedRule) {
    const lower = normalized.toLowerCase();
    for (const rule of rules) {
      if (!rule.enabled) continue;
      if (rule.keywords.some((kw) => kw.trim() && lower.includes(kw.toLowerCase().trim()))) {
        matchedRule = rule;
        break;
      }
      if (rule.customRegex) {
        try {
          if (new RegExp(rule.customRegex, 'i').test(normalized)) {
            matchedRule = rule;
            break;
          }
        } catch {
          // Ignore malformed user regex cleanly
        }
      }
    }
  }

  // Detect transaction type
  let transactionType: TransactionType = 'unknown';
  for (const rule of TYPE_RULES) {
    if (rule.patterns.some((p) => p.test(normalized))) {
      transactionType = rule.type;
      break;
    }
  }

  // Strictly extract present fields (never fabricate missing values)
  const { amount, currency } = extractAmountAndCurrency(normalized);
  const date = extractDate(normalized);
  const time = extractTime(normalized);
  const counterparty = extractCounterparty(normalized);
  const accountRef = extractAccountRef(normalized);
  const referenceNumber = extractReferenceNumber(normalized);
  const language = detectLanguage(trimmed);

  // Track missing fields honestly
  const missingFields: string[] = [];
  if (!matchedRule) missingFields.push('bank');
  if (transactionType === 'unknown') missingFields.push('type');
  if (amount === null) missingFields.push('amount');
  if (!currency) missingFields.push('currency');
  if (!date) missingFields.push('date');

  // Weighted extraction confidence
  let score = 0;
  if (matchedRule) score += 0.25;
  if (transactionType !== 'unknown') score += 0.25;
  if (amount !== null) score += 0.25;
  if (currency) score += 0.1;
  if (date || time) score += 0.05;
  if (counterparty) score += 0.05;
  if (referenceNumber || accountRef) score += 0.05;
  const confidence = Number(Math.min(1, score).toFixed(2));

  const status =
    transactionType !== 'unknown' && amount !== null && (currency !== null || matchedRule !== null)
      ? 'verified'
      : 'needs_review';

  return {
    blockedSensitive: false,
    record: {
      bankRuleId: matchedRule?.id ?? null,
      bankName: matchedRule?.bankName ?? 'Unrecognized Bank',
      packageName: matchedRule?.packageName ?? options?.overridePackageName ?? 'manual.import',
      transactionType,
      amount,
      currency,
      date,
      time,
      counterparty,
      accountRef,
      referenceNumber,
      originalText: trimmed,
      language,
      confidence,
      status,
      missingFields,
    },
  };
}
