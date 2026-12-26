import React from 'react';
import { RefreshCw } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatDateTime } from '../utils/format';

export const ScanHistoryScreen: React.FC = () => {
  const { scanHistory, images, rescanAllImages, settings } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.scanHistory}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'سجل جلسات الفحص التراكمي واكتشاف المكررات وحالة التصنيف.'
              : 'History of incremental gallery scans, duplicate skipping, and classification results.'}
          </p>
        </div>
        {images.length > 0 && (
          <button
            type="button"
            onClick={() => void rescanAllImages()}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600"
          >
            <RefreshCw className="h-4 w-4" />
            {t.common.scanNow}
          </button>
        )}
      </div>

      {scanHistory.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
          {t.common.noData}
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900">
          <table className="w-full min-w-[640px] text-start text-sm">
            <thead>
              <tr className="border-b border-slate-200 text-xs font-medium text-slate-500 dark:border-slate-800 dark:text-slate-400">
                <th className="px-4 py-3 text-start">{lang === 'ar' ? 'الوقت' : 'Timestamp'}</th>
                <th className="px-4 py-3 text-start">{lang === 'ar' ? 'المصدر' : 'Source'}</th>
                <th className="px-4 py-3 text-end">{lang === 'ar' ? 'مفحوص' : 'Scanned'}</th>
                <th className="px-4 py-3 text-end">{lang === 'ar' ? 'جديد' : 'New'}</th>
                <th className="px-4 py-3 text-end">{lang === 'ar' ? 'مكرر' : 'Duplicates'}</th>
                <th className="px-4 py-3 text-end">{t.common.classified}</th>
                <th className="px-4 py-3 text-end">{t.common.needsReview}</th>
                <th className="px-4 py-3 text-end">{lang === 'ar' ? 'المدة' : 'Duration'}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
              {scanHistory.map((entry) => (
                <tr key={entry.id} className="hover:bg-slate-50 dark:hover:bg-slate-800/40">
                  <td className="px-4 py-3 font-mono text-xs tabular-nums text-slate-700 dark:text-slate-300">
                    {formatDateTime(entry.startedAt, lang)}
                  </td>
                  <td className="px-4 py-3 text-xs capitalize text-slate-600 dark:text-slate-300">
                    {entry.source}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-slate-900 dark:text-white">
                    {entry.scannedCount}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-slate-900 dark:text-white">
                    {entry.newCount}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-slate-500">
                    {entry.duplicateCount}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-emerald-700 dark:text-emerald-400">
                    {entry.classifiedCount}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-amber-700 dark:text-amber-400">
                    {entry.needsReviewCount}
                  </td>
                  <td className="px-4 py-3 text-end font-mono text-xs tabular-nums text-slate-500">
                    {entry.durationMs} ms
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
};
