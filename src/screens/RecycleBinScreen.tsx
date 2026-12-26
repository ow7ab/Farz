import React, { useState } from 'react';
import { RotateCcw, Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations, txTypeLabels } from '../i18n/translations';
import { formatBytes, formatCurrencyAmount, formatDateTime } from '../utils/format';
import { ConfirmDialog } from '../components/ConfirmDialog';

export const RecycleBinScreen: React.FC = () => {
  const {
    trashedImages,
    trashedNotifications,
    restoreImages,
    permanentlyDeleteImages,
    restoreNotifications,
    permanentlyDeleteNotifications,
    settings,
  } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [emptyConfirmOpen, setEmptyConfirmOpen] = useState(false);

  const hasAny = trashedImages.length > 0 || trashedNotifications.length > 0;

  const handleEmptyBin = async () => {
    await Promise.all([
      permanentlyDeleteImages(trashedImages.map((i) => i.id)),
      permanentlyDeleteNotifications(trashedNotifications.map((n) => n.id)),
    ]);
    setEmptyConfirmOpen(false);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.recycleBin}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'استعد العناصر المحذوفة مؤقتاً أو احذفها نهائياً من قاعدة البيانات المحلية.'
              : 'Restore temporarily removed items or permanently delete them from the local database.'}
          </p>
        </div>

        {hasAny && (
          <button
            type="button"
            onClick={() => setEmptyConfirmOpen(true)}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-red-600 px-4 py-2 text-sm font-medium text-white hover:bg-red-700 whitespace-nowrap"
          >
            <Trash2 className="h-4 w-4" />
            {lang === 'ar' ? 'إفراغ السلة نهائياً' : 'Empty Recycle Bin'}
          </button>
        )}
      </div>

      {!hasAny ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900">
          {lang === 'ar' ? 'سلة المحذوفات فارغة.' : 'Recycle bin is empty.'}
        </div>
      ) : (
        <div className="space-y-6">
          {trashedImages.length > 0 && (
            <section className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
                {t.nav.images} ({trashedImages.length})
              </h2>
              <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
                {trashedImages.map((img) => (
                  <div
                    key={img.id}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <img
                        src={img.thumbnailUrl}
                        alt={img.fileName}
                        referrerPolicy="no-referrer"
                        className="h-12 w-12 shrink-0 rounded-lg object-cover opacity-80"
                      />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                          {img.fileName}
                        </p>
                        <p className="text-xs text-slate-500 dark:text-slate-400">
                          {formatBytes(img.sizeBytes)} · {formatDateTime(img.deletedAt ?? null, lang)}
                        </p>
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => void restoreImages([img.id])}
                        className="inline-flex min-h-[36px] items-center gap-1 rounded-lg border border-slate-200 px-3 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
                      >
                        <RotateCcw className="h-3.5 w-3.5" />
                        {t.common.restore}
                      </button>
                      <button
                        type="button"
                        onClick={() => void permanentlyDeleteImages([img.id])}
                        className="inline-flex min-h-[36px] items-center gap-1 rounded-lg bg-red-50 px-3 text-xs font-medium text-red-700 hover:bg-red-100 dark:bg-red-950/40 dark:text-red-300"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        {t.common.deleteForever}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </section>
          )}

          {trashedNotifications.length > 0 && (
            <section className="space-y-3">
              <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
                {t.nav.notifications} ({trashedNotifications.length})
              </h2>
              <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
                {trashedNotifications.map((n) => (
                  <div
                    key={n.id}
                    className="flex flex-wrap items-center justify-between gap-3 px-4 py-3"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                        {n.bankName} · {formatCurrencyAmount(n.amount, n.currency, lang)}
                      </p>
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        {txTypeLabels[n.transactionType][lang]} ·{' '}
                        {formatDateTime(n.deletedAt ?? null, lang)}
                      </p>
                    </div>
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => void restoreNotifications([n.id])}
                        className="inline-flex min-h-[36px] items-center gap-1 rounded-lg border border-slate-200 px-3 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
                      >
                        <RotateCcw className="h-3.5 w-3.5" />
                        {t.common.restore}
                      </button>
                      <button
                        type="button"
                        onClick={() => void permanentlyDeleteNotifications([n.id])}
                        className="inline-flex min-h-[36px] items-center gap-1 rounded-lg bg-red-50 px-3 text-xs font-medium text-red-700 hover:bg-red-100 dark:bg-red-950/40 dark:text-red-300"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        {t.common.deleteForever}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            </section>
          )}
        </div>
      )}

      <ConfirmDialog
        open={emptyConfirmOpen}
        destructive
        title={lang === 'ar' ? 'إفراغ سلة المحذوفات نهائياً؟' : 'Permanently empty Recycle Bin?'}
        description={
          lang === 'ar'
            ? 'لا يمكن التراجع عن هذا الإجراء. سيتم حذف جميع العناصر الموجودة في السلة من قاعدة البيانات المحلية.'
            : 'This action cannot be undone. All items currently in the Recycle Bin will be permanently removed from local storage.'
        }
        confirmLabel={t.common.deleteForever}
        cancelLabel={t.common.cancel}
        onConfirm={() => void handleEmptyBin()}
        onCancel={() => setEmptyConfirmOpen(false)}
      />
    </div>
  );
};
