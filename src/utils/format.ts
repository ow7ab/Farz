import type { BankingNotification } from '../types/models';

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB'];
  let idx = 0;
  let value = bytes;
  while (value >= 1024 && idx < units.length - 1) {
    value /= 1024;
    idx++;
  }
  return `${value >= 10 || idx === 0 ? value.toFixed(0) : value.toFixed(1)} ${units[idx]}`;
}

export function formatDateTime(timestamp: number | null, lang: 'en' | 'ar'): string {
  if (!timestamp) return lang === 'ar' ? 'أبداً' : 'Never';
  try {
    return new Intl.DateTimeFormat(lang === 'ar' ? 'ar-SA' : 'en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(timestamp));
  } catch {
    return new Date(timestamp).toLocaleString();
  }
}

export function formatDateOnly(isoDate: string | null, lang: 'en' | 'ar'): string {
  if (!isoDate) return '—';
  const parts = isoDate.split('-');
  if (parts.length !== 3) return isoDate;
  const dateObj = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
  if (Number.isNaN(dateObj.getTime())) return isoDate;
  try {
    return new Intl.DateTimeFormat(lang === 'ar' ? 'ar-SA' : 'en-US', {
      year: 'numeric',
      month: 'short',
      day: 'numeric',
    }).format(dateObj);
  } catch {
    return isoDate;
  }
}

export function formatCurrencyAmount(
  amount: number | null,
  currency: string | null,
  lang: 'en' | 'ar',
): string {
  if (amount === null || !Number.isFinite(amount)) {
    return lang === 'ar' ? 'غير محدد' : 'Not detected';
  }
  const formatted = new Intl.NumberFormat('en-US', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(amount);
  return currency ? `${formatted} ${currency}` : formatted;
}

export function formatPercent(score: number): string {
  const clamped = Math.max(0, Math.min(1, score));
  return `${Math.round(clamped * 100)}%`;
}

/**
 * Prevents CSV formula injection (Excel/Sheets DDE) by neutralizing cells
 * starting with =, +, -, @, tab, or carriage return.
 */
function safeCsvCell(value: string | number | null | undefined): string {
  const str = value === null || value === undefined ? '' : String(value);
  const neutralized = /^[=+\-@\t\r]/.test(str) ? `'${str}` : str;
  return `"${neutralized.replace(/"/g, '""')}"`;
}

export function exportNotificationsToCsv(
  records: BankingNotification[],
  fileName = 'vaultlens-banking-notifications.csv',
): void {
  const headers = [
    'ID',
    'Bank Name',
    'Package Name',
    'Transaction Type',
    'Amount',
    'Currency',
    'Date',
    'Time',
    'Sender / Recipient',
    'Account Reference',
    'Transaction Reference',
    'Status',
    'Confidence',
    'Language',
    'Missing Fields',
    'Original Notification Text',
  ];

  const rows = records.map((r) => [
    safeCsvCell(r.id),
    safeCsvCell(r.bankName),
    safeCsvCell(r.packageName),
    safeCsvCell(r.transactionType),
    safeCsvCell(r.amount !== null ? r.amount.toFixed(2) : ''),
    safeCsvCell(r.currency),
    safeCsvCell(r.date),
    safeCsvCell(r.time),
    safeCsvCell(r.counterparty),
    safeCsvCell(r.accountRef),
    safeCsvCell(r.referenceNumber),
    safeCsvCell(r.status),
    safeCsvCell(formatPercent(r.confidence)),
    safeCsvCell(r.language),
    safeCsvCell(r.missingFields.join('; ')),
    safeCsvCell(r.originalText),
  ]);

  // UTF-8 BOM ensures Excel opens Arabic characters properly
  const csvContent = '\uFEFF' + [headers.map(safeCsvCell).join(','), ...rows.map((r) => r.join(','))].join('\r\n');
  const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}

export function generateId(prefix: string): string {
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return `${prefix}_${crypto.randomUUID().slice(0, 12)}`;
  }
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 8)}`;
}
