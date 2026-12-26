import React, { useState } from 'react';
import { FolderPlus, Plus, Trash2, X } from 'lucide-react';
import type { ImageCategory } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatPercent } from '../utils/format';
import { ConfirmDialog } from '../components/ConfirmDialog';

export const CategoriesScreen: React.FC = () => {
  const {
    categories,
    samples,
    images,
    settings,
    setActiveScreen,
    setSelectedCategoryFilter,
    updateCategory,
    deleteCategory,
    addSamplesToCategory,
    deleteSample,
  } = useApp();

  const t = getTranslations(settings.language);
  const lang = settings.language;
  const [deleteTarget, setDeleteTarget] = useState<ImageCategory | null>(null);

  const handleAddSamples = (catId: string, files: FileList | null) => {
    if (!files || files.length === 0) return;
    const list = Array.from(files)
      .filter((f) => f.type.startsWith('image/'))
      .map((f) => ({ file: f, fileName: f.name }));
    void addSamplesToCategory(catId, list);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.categories}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'أضف عينات متعددة لكل تصنيف واضبط حساسية التطابق لتحسين الدقة.'
              : 'Manage reference samples, enable/disable categories, and tune similarity thresholds.'}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setActiveScreen('add-template')}
          className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
        >
          <FolderPlus className="h-4 w-4" />
          {t.nav.addTemplate}
        </button>
      </div>

      {categories.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center dark:border-slate-700 dark:bg-slate-900">
          <p className="text-sm font-medium text-slate-700 dark:text-slate-300">
            {t.common.noData}
          </p>
          <button
            type="button"
            onClick={() => setActiveScreen('add-template')}
            className="mt-4 inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 dark:bg-blue-600"
          >
            <Plus className="h-4 w-4" />
            {t.images.addTemplate}
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-5 lg:grid-cols-2">
          {categories.map((cat) => {
            const catSamples = samples.filter((s) => s.categoryId === cat.id);
            const matchedCount = images.filter((i) => i.categoryId === cat.id).length;

            return (
              <section
                key={cat.id}
                className="flex flex-col rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900"
              >
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0">
                    <button
                      type="button"
                      onClick={() => {
                        setSelectedCategoryFilter(cat.id);
                        setActiveScreen('images');
                      }}
                      className="text-start text-base font-semibold text-slate-900 hover:text-blue-700 dark:text-white dark:hover:text-blue-400"
                    >
                      {cat.name}
                    </button>
                    {cat.description && (
                      <p className="mt-1 text-xs leading-relaxed text-slate-500 dark:text-slate-400">
                        {cat.description}
                      </p>
                    )}
                    <p className="mt-1.5 text-xs text-slate-500 dark:text-slate-400">
                      {matchedCount} {lang === 'ar' ? 'صورة مطابقة' : 'matches'} ·{' '}
                      {catSamples.length} {lang === 'ar' ? 'عينة مرجعية' : 'reference samples'}
                    </p>
                  </div>

                  <div className="flex shrink-0 items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => void updateCategory({ ...cat, enabled: !cat.enabled })}
                      className={`min-h-[34px] rounded-lg px-3 py-1 text-xs font-medium transition-colors whitespace-nowrap ${
                        cat.enabled
                          ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100 dark:bg-emerald-950/50 dark:text-emerald-300'
                          : 'bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300'
                      }`}
                    >
                      {cat.enabled ? t.common.enabled : t.common.disabled}
                    </button>
                    <button
                      type="button"
                      onClick={() => setDeleteTarget(cat)}
                      className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-400 hover:bg-red-50 hover:text-red-600 dark:hover:bg-red-950/40 dark:hover:text-red-400"
                      aria-label={t.common.delete}
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </div>
                </div>

                {/* Threshold Slider */}
                <div className="mt-4 border-t border-slate-100 pt-4 dark:border-slate-800">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-600 dark:text-slate-300">
                      {lang === 'ar' ? 'حد الثقة للتصنيف التلقائي' : 'Auto-match Threshold'}
                    </span>
                    <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
                      {formatPercent(cat.confidenceThreshold)}
                    </span>
                  </div>
                  <input
                    type="range"
                    min={0.5}
                    max={0.95}
                    step={0.01}
                    value={cat.confidenceThreshold}
                    onChange={(e) =>
                      void updateCategory({
                        ...cat,
                        confidenceThreshold: Number.parseFloat(e.target.value),
                      })
                    }
                    className="mt-2 h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-slate-200 accent-blue-700 dark:bg-slate-700 dark:accent-blue-500"
                  />
                </div>

                {/* Reference Samples Strip */}
                <div className="mt-4 flex flex-wrap items-center gap-2.5">
                  {catSamples.map((smp) => (
                    <div
                      key={smp.id}
                      className="group relative h-16 w-16 overflow-hidden rounded-xl border border-slate-200 bg-slate-100 dark:border-slate-700 dark:bg-slate-800"
                    >
                      <img
                        src={smp.thumbnailUrl}
                        alt={smp.fileName}
                        referrerPolicy="no-referrer"
                        className="h-full w-full object-cover"
                      />
                      <button
                        type="button"
                        onClick={() => void deleteSample(smp.id)}
                        className="absolute top-0.5 end-0.5 flex h-5 w-5 items-center justify-center rounded-md bg-black/70 text-white opacity-0 transition-opacity group-hover:opacity-100"
                        aria-label="Remove sample"
                      >
                        <X className="h-3 w-3" />
                      </button>
                    </div>
                  ))}

                  <label className="flex h-16 w-16 cursor-pointer flex-col items-center justify-center rounded-xl border border-dashed border-slate-300 text-slate-500 transition-colors hover:border-blue-600 hover:text-blue-700 dark:border-slate-700 dark:text-slate-400 dark:hover:border-blue-500 dark:hover:text-blue-400">
                    <Plus className="h-5 w-5" />
                    <span className="mt-0.5 text-[10px] font-medium">
                      {t.common.add}
                    </span>
                    <input
                      type="file"
                      accept="image/*"
                      multiple
                      className="hidden"
                      onChange={(e) => {
                        handleAddSamples(cat.id, e.target.files);
                        e.target.value = '';
                      }}
                    />
                  </label>
                </div>
              </section>
            );
          })}
        </div>
      )}

      <ConfirmDialog
        open={Boolean(deleteTarget)}
        destructive
        title={
          lang === 'ar'
            ? `حذف تصنيف "${deleteTarget?.name ?? ''}"؟`
            : `Delete category "${deleteTarget?.name ?? ''}"?`
        }
        description={
          lang === 'ar'
            ? 'سيتم حذف العينات المرجعية المرتبطة وستتحول الصور المطابقة إلى "غير مصنف". لن تُحذف الصور من الفهرس.'
            : 'Reference samples in this category will be removed and matched images will move to Unclassified. No indexed images will be deleted.'
        }
        confirmLabel={t.common.delete}
        cancelLabel={t.common.cancel}
        onConfirm={() => {
          if (deleteTarget) void deleteCategory(deleteTarget.id);
          setDeleteTarget(null);
        }}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
};
