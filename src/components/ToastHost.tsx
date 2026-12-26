import React from 'react';
import { RotateCcw, X } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';

export const ToastHost: React.FC = () => {
  const { toasts, dismissToast, settings } = useApp();
  const t = getTranslations(settings.language);

  if (toasts.length === 0) return null;

  return (
    <div
      className="pointer-events-none fixed bottom-20 start-4 end-4 z-50 flex flex-col items-center gap-2 lg:bottom-6 lg:start-auto lg:end-6 lg:w-96 lg:items-end"
      aria-live="polite"
    >
      {toasts.map((toast) => {
        const toneClasses =
          toast.tone === 'success'
            ? 'border-emerald-200 bg-white text-slate-900 dark:border-emerald-900/60 dark:bg-slate-900 dark:text-slate-100'
            : toast.tone === 'warning'
              ? 'border-amber-200 bg-white text-slate-900 dark:border-amber-900/60 dark:bg-slate-900 dark:text-slate-100'
              : toast.tone === 'error'
                ? 'border-red-200 bg-white text-slate-900 dark:border-red-900/60 dark:bg-slate-900 dark:text-slate-100'
                : 'border-slate-200 bg-white text-slate-900 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-100';

        return (
          <div
            key={toast.id}
            className={`pointer-events-auto flex w-full items-center justify-between gap-3 rounded-xl border px-4 py-3 text-sm shadow-lg ${toneClasses}`}
          >
            <span className="flex-1 leading-snug">{toast.message}</span>
            <div className="flex shrink-0 items-center gap-1.5">
              {toast.undoAction && (
                <button
                  type="button"
                  onClick={() => {
                    toast.undoAction?.();
                    dismissToast(toast.id);
                  }}
                  className="inline-flex min-h-[34px] items-center gap-1 rounded-lg bg-blue-50 px-2.5 py-1 text-xs font-semibold text-blue-700 hover:bg-blue-100 dark:bg-blue-950/60 dark:text-blue-300 dark:hover:bg-blue-900/60 whitespace-nowrap"
                >
                  <RotateCcw className="h-3.5 w-3.5" />
                  {t.common.undo}
                </button>
              )}
              <button
                type="button"
                onClick={() => dismissToast(toast.id)}
                className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-400 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800 dark:hover:text-slate-200"
                aria-label={t.common.close}
              >
                <X className="h-4 w-4" />
              </button>
            </div>
          </div>
        );
      })}
    </div>
  );
};
