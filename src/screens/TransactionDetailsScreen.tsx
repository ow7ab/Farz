import React from 'react';
import { ArrowLeft, CheckCircle2, Download, Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations, txTypeLabels } from '../i18n/translations';
import {
  exportNotificationsToCsv,
  formatCurrencyAmount,
  formatDateOnly,
  formatDateTime,
  formatPercent,
} from '../utils/format';

export const TransactionDetailsScreen: React.FC = () => {
  const {
    notifications,
    selectedNotificationId,
    setActiveScreen,
    updateNotification,
    softDeleteNotifications,
    settings,
    pushToast,
  } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const record = notifications.find((n) => n.id === selectedNotificationId);

  if (!record) {
    return (
      <div className="space-y-4">
        <button
          type="button"
          onClick={() => setActiveScreen('notifications')}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-blue-700 hover:underline dark:text-blue-400"
        >
          <ArrowLeft className="h-4 w-4 rtl:rotate-180" />
          {t.nav.notifications}
        </button>
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
          {t.common.noData}
        </div>
      </div>
    );
  }

  const handleMarkVerified = async () => {
    await updateNotification({ ...record, status: 'verified', confidence: Math.max(record.confidence, 1) });
    pushToast(lang === 'ar' ? 'تم تأكيد السجل' : 'Transaction marked as verified', 'success');
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <button
          type="button"
          onClick={() => setActiveScreen('notifications')}
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white"
        >
          <ArrowLeft className="h-4 w-4 rtl:rotate-180" />
          {t.nav.notifications}
        </button>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => exportNotificationsToCsv([record], `transaction-${record.id}.csv`)}
            className="inline-flex min-h-[38px] items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            <Download className="h-3.5 w-3.5" />
            {t.common.exportCsv}
          </button>
          <button
            type="button"
            onClick={() => {
              void softDeleteNotifications([record.id]);
              setActiveScreen('notifications');
            }}
            className="inline-flex min-h-[38px] items-center gap-1.5 rounded-lg border border-red-200 bg-red-50 px-3 text-xs font-medium text-red-700 hover:bg-red-100 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-300"
          >
            <Trash2 className="h-3.5 w-3.5" />
            {t.common.delete}
          </button>
        </div>
      </div>

      <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-col justify-between gap-4 border-b border-slate-100 pb-5 sm:flex-row sm:items-start dark:border-slate-800">
          <div>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              {record.bankName} · {record.status === 'verified' ? t.common.verified : t.common.needsReview} ·{' '}
              <span className="font-mono tabular-nums">{formatPercent(record.confidence)}</span>
            </p>
            <h1 className="mt-2 font-mono text-3xl font-bold tabular-nums text-slate-900 dark:text-white">
              {formatCurrencyAmount(record.amount, record.currency, lang)}
            </h1>
            <p className="mt-1 text-sm text-slate-600 dark:text-slate-300">
              {txTypeLabels[record.transactionType][lang]}
            </p>
          </div>
          {record.status === 'needs_review' && (
            <button
              type="button"
              onClick={() => void handleMarkVerified()}
              className="inline-flex min-h-[40px] items-center gap-1.5 rounded-lg bg-blue-700 px-4 py-2 text-xs font-medium text-white hover:bg-blue-800 dark:bg-blue-600"
            >
              <CheckCircle2 className="h-4 w-4" />
              {lang === 'ar' ? 'تأكيد الاستخراج' : 'Mark as Verified'}
            </button>
          )}
        </div>

        <dl className="mt-5 grid grid-cols-1 gap-4 text-sm sm:grid-cols-2">
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'المرسل / المستلم' : 'Sender / Recipient'}
            </dt>
            <dd className="mt-1 font-medium text-slate-900 dark:text-slate-100">
              {record.counterparty ?? '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'رقم المرجع' : 'Reference Number'}
            </dt>
            <dd className="mt-1 font-mono text-xs tabular-nums text-slate-900 dark:text-slate-100">
              {record.referenceNumber ?? '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'مرجع الحساب / البطاقة' : 'Account / Card Reference'}
            </dt>
            <dd className="mt-1 font-mono text-xs tabular-nums text-slate-900 dark:text-slate-100">
              {record.accountRef ?? '—'}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'تاريخ ووقت العملية' : 'Transaction Date & Time'}
            </dt>
            <dd className="mt-1 font-mono text-xs tabular-nums text-slate-900 dark:text-slate-100">
              {formatDateOnly(record.date, lang)}
              {record.time ? ` · ${record.time}` : ''}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'وقت التسجيل المحلي' : 'Recorded Locally'}
            </dt>
            <dd className="mt-1 font-mono text-xs tabular-nums text-slate-900 dark:text-slate-100">
              {formatDateTime(record.receivedAt, lang)}
            </dd>
          </div>
          <div>
            <dt className="text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar' ? 'معرف التطبيق' : 'Source Package'}
            </dt>
            <dd className="mt-1 font-mono text-xs text-slate-700 dark:text-slate-300">
              {record.packageName}
            </dd>
          </div>
        </dl>

        {record.missingFields.length > 0 && (
          <p className="mt-5 rounded-xl bg-amber-50 px-3.5 py-2.5 text-xs text-amber-800 dark:bg-amber-950/40 dark:text-amber-200">
            {t.banking.missingFields}: {record.missingFields.join(', ')}
          </p>
        )}

        <div className="mt-6 border-t border-slate-100 pt-5 dark:border-slate-800">
          <h2 className="text-xs font-semibold text-slate-600 dark:text-slate-300">
            {t.banking.originalText}
          </h2>
          <pre className="mt-2 whitespace-pre-wrap rounded-xl border border-slate-200 bg-slate-50 p-4 font-sans text-sm leading-relaxed text-slate-800 dark:border-slate-700 dark:bg-slate-800/60 dark:text-slate-200">
            {record.originalText}
          </pre>
        </div>
      </section>
    </div>
  );
};
