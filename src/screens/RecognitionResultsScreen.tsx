import React, { useMemo, useState } from 'react';
import { Check, RefreshCw } from 'lucide-react';
import type { ImageMatchStatus } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatPercent } from '../utils/format';

export const RecognitionResultsScreen: React.FC = () => {
  const { images, categories, settings, reassignImageCategory, rescanAllImages } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [tab, setTab] = useState<ImageMatchStatus>('needs_review');

  const counts = useMemo(
    () => ({
      needs_review: images.filter((i) => i.matchStatus === 'needs_review').length,
      classified: images.filter((i) => i.matchStatus === 'classified').length,
      unclassified: images.filter((i) => i.matchStatus === 'unclassified').length,
    }),
    [images],
  );

  const visible = useMemo(() => images.filter((i) => i.matchStatus === tab), [images, tab]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.recognitionResults}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'راجع التطابقات غير المؤكدة وأكد تصنيفها أو أعد تعيينها.'
              : 'Review uncertain matches, inspect visual similarity scores, and confirm classifications.'}
          </p>
        </div>
        <button
          type="button"
          onClick={() => void rescanAllImages()}
          className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
        >
          <RefreshCw className="h-4 w-4" />
          {t.common.scanNow}
        </button>
      </div>

      {/* Segmented filter tabs */}
      <div className="inline-flex rounded-xl border border-slate-200 bg-slate-100 p-1 dark:border-slate-800 dark:bg-slate-900">
        {(
          [
            { key: 'needs_review' as ImageMatchStatus, label: t.common.needsReview, count: counts.needs_review },
            { key: 'classified' as ImageMatchStatus, label: t.common.classified, count: counts.classified },
            { key: 'unclassified' as ImageMatchStatus, label: t.common.unclassified, count: counts.unclassified },
          ]
        ).map((item) => (
          <button
            key={item.key}
            type="button"
            onClick={() => setTab(item.key)}
            className={`min-h-[36px] rounded-lg px-3.5 py-1.5 text-xs font-medium transition-colors whitespace-nowrap ${
              tab === item.key
                ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-800 dark:text-white'
                : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white'
            }`}
          >
            {item.label}{' '}
            <span className="font-mono tabular-nums opacity-75">{item.count}</span>
          </button>
        ))}
      </div>

      {visible.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-400">
          {t.common.noData}
        </div>
      ) : (
        <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
          {visible.map((img) => {
            const top = img.candidates[0];
            const suggestedCat = categories.find((c) => c.id === (img.categoryId || top?.categoryId));
            return (
              <div
                key={img.id}
                className="flex flex-col gap-4 p-4 sm:flex-row sm:items-center sm:justify-between"
              >
                <div className="flex min-w-0 items-center gap-4">
                  <img
                    src={img.thumbnailUrl}
                    alt={img.fileName}
                    referrerPolicy="no-referrer"
                    className="h-16 w-16 shrink-0 rounded-xl border border-slate-200 object-cover dark:border-slate-700"
                  />
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-slate-900 dark:text-slate-100">
                      {img.fileName}
                    </p>
                    <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                      {suggestedCat
                        ? `${lang === 'ar' ? 'الأقرب' : 'Best match'}: ${suggestedCat.name}`
                        : t.common.unclassified}
                      {top && (
                        <>
                          {' · '}
                          <span className="font-mono font-medium tabular-nums">
                            {formatPercent(top.score)}
                          </span>
                          {' '}
                          (HOG {formatPercent(top.edgeScore)} / Color {formatPercent(top.colorScore)})
                        </>
                      )}
                    </p>
                  </div>
                </div>

                <div className="flex shrink-0 flex-wrap items-center gap-2">
                  <select
                    value={img.categoryId ?? ''}
                    onChange={(e) => void reassignImageCategory(img.id, e.target.value || null)}
                    className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
                  >
                    <option value="">{t.common.unclassified}</option>
                    {categories.map((cat) => (
                      <option key={cat.id} value={cat.id}>
                        {cat.name}
                      </option>
                    ))}
                  </select>
                  {top && img.matchStatus !== 'classified' && (
                    <button
                      type="button"
                      onClick={() => void reassignImageCategory(img.id, top.categoryId)}
                      className="inline-flex min-h-[38px] items-center gap-1.5 rounded-lg bg-blue-700 px-3 py-1.5 text-xs font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
                    >
                      <Check className="h-3.5 w-3.5" />
                      {t.common.confirm}
                    </button>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};
