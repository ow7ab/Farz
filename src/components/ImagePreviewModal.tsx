import React, { useEffect, useState } from 'react';
import { Trash2, X } from 'lucide-react';
import type { IndexedImage } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatBytes, formatDateTime, formatPercent } from '../utils/format';

interface ImagePreviewModalProps {
  image: IndexedImage | null;
  onClose: () => void;
  onDelete: (id: string) => void;
}

export const ImagePreviewModal: React.FC<ImagePreviewModalProps> = ({
  image,
  onClose,
  onDelete,
}) => {
  const { categories, reassignImageCategory, updateImageOcrText, settings, pushToast } = useApp();
  const t = getTranslations(settings.language);
  const [ocrDraft, setOcrDraft] = useState('');

  useEffect(() => {
    setOcrDraft(image?.ocrText || '');
  }, [image]);

  useEffect(() => {
    if (!image) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [image, onClose]);

  if (!image) return null;

  const currentCat = categories.find((c) => c.id === image.categoryId);
  const topCandidate = image.candidates[0];

  const handleSaveOcr = async () => {
    await updateImageOcrText(image.id, ocrDraft.trim());
    pushToast(
      settings.language === 'ar' ? 'تم حفظ النص المستخرج' : 'Image text metadata saved',
      'success',
    );
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      onClick={onClose}
    >
      <div
        className="flex max-h-[92vh] w-full max-w-5xl flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl lg:flex-row dark:border-slate-800 dark:bg-slate-900"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Image viewer */}
        <div className="relative flex min-h-[260px] flex-1 items-center justify-center bg-slate-950 p-4 lg:min-h-[520px]">
          <img
            src={image.dataUrl || image.thumbnailUrl}
            alt={image.fileName}
            referrerPolicy="no-referrer"
            className="max-h-[75vh] w-auto max-w-full rounded-lg object-contain"
          />
          <button
            type="button"
            onClick={onClose}
            className="absolute top-3 end-3 flex h-10 w-10 items-center justify-center rounded-full bg-black/60 text-white hover:bg-black/80"
            aria-label={t.common.close}
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Details drawer */}
        <div className="flex w-full shrink-0 flex-col overflow-y-auto border-t border-slate-200 p-5 lg:w-[360px] lg:border-t-0 lg:border-s dark:border-slate-800">
          <div className="flex items-start justify-between gap-2">
            <div className="min-w-0">
              <h3 className="truncate text-base font-semibold text-slate-900 dark:text-slate-100">
                {image.fileName}
              </h3>
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {image.format} · {image.width}×{image.height} ·{' '}
                <span className="font-mono tabular-nums">{formatBytes(image.sizeBytes)}</span>
              </p>
            </div>
          </div>

          <div className="mt-5 grid grid-cols-2 gap-3 border-y border-slate-100 py-4 text-xs dark:border-slate-800">
            <div>
              <span className="block text-slate-500 dark:text-slate-400">
                {t.images.confidence}
              </span>
              <span className="mt-1 block font-mono text-sm font-semibold tabular-nums text-slate-900 dark:text-slate-100">
                {image.confidence > 0 ? formatPercent(image.confidence) : '—'}
              </span>
            </div>
            <div>
              <span className="block text-slate-500 dark:text-slate-400">
                {settings.language === 'ar' ? 'الحالة' : 'Status'}
              </span>
              <span className="mt-1 block text-sm font-medium text-slate-900 dark:text-slate-100">
                {image.matchStatus === 'classified'
                  ? t.common.classified
                  : image.matchStatus === 'needs_review'
                    ? t.common.needsReview
                    : t.common.unclassified}
              </span>
            </div>
            <div className="col-span-2">
              <span className="block text-slate-500 dark:text-slate-400">
                {settings.language === 'ar' ? 'تاريخ الصورة' : 'Modified'}
              </span>
              <span className="mt-0.5 block font-mono text-xs tabular-nums text-slate-700 dark:text-slate-300">
                {formatDateTime(image.lastModified, settings.language)}
              </span>
            </div>
          </div>

          {/* Manual category reassignment */}
          <div className="mt-4">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {settings.language === 'ar' ? 'التصنيف المعين' : 'Assigned Category'}
            </label>
            <select
              value={image.categoryId ?? ''}
              onChange={(e) => void reassignImageCategory(image.id, e.target.value || null)}
              className="mt-1.5 min-h-[42px] w-full rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            >
              <option value="">{t.common.unclassified}</option>
              {categories.map((cat) => (
                <option key={cat.id} value={cat.id}>
                  {cat.name}
                </option>
              ))}
            </select>
            {currentCat && (
              <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                {currentCat.description}
              </p>
            )}
          </div>

          {/* Recognition feature breakdown */}
          {topCandidate && (
            <div className="mt-5">
              <h4 className="text-xs font-semibold text-slate-700 dark:text-slate-200">
                {settings.language === 'ar' ? 'تفاصيل التطابق البصري' : 'Similarity Breakdown'}
              </h4>
              <div className="mt-2.5 space-y-2 text-xs">
                {[
                  { label: settings.language === 'ar' ? 'تخطيط الحواف (HOG)' : 'Edge Structure (HOG)', value: topCandidate.edgeScore },
                  { label: settings.language === 'ar' ? 'توزيع الألوان' : 'Color Histogram', value: topCandidate.colorScore },
                  { label: settings.language === 'ar' ? 'البنية الضوئية' : 'Spatial Layout', value: topCandidate.layoutScore },
                  { label: settings.language === 'ar' ? 'البصمة الإدراكية (dHash)' : 'Perceptual Hash (dHash)', value: topCandidate.hashScore },
                  { label: settings.language === 'ar' ? 'تطابق النص' : 'Text Overlap', value: topCandidate.textScore },
                ].map((metric) => (
                  <div key={metric.label}>
                    <div className="flex justify-between text-slate-600 dark:text-slate-300">
                      <span>{metric.label}</span>
                      <span className="font-mono tabular-nums">{formatPercent(metric.value)}</span>
                    </div>
                    <div className="mt-1 h-1.5 w-full overflow-hidden rounded-full bg-slate-100 dark:bg-slate-800">
                      <div
                        className="h-full rounded-full bg-blue-700 dark:bg-blue-500"
                        style={{ width: `${Math.round(metric.value * 100)}%` }}
                      />
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* OCR / Searchable Text */}
          <div className="mt-5">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {t.images.ocrText}
            </label>
            <textarea
              value={ocrDraft}
              onChange={(e) => setOcrDraft(e.target.value)}
              rows={3}
              placeholder={
                settings.language === 'ar'
                  ? 'أضف نصاً مستخرجاً أو كلمات مفتاحية لتحسين البحث...'
                  : 'Add OCR text or keywords to improve matching and search...'
              }
              className="mt-1.5 w-full rounded-lg border border-slate-200 bg-white px-3 py-2 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
            <button
              type="button"
              onClick={() => void handleSaveOcr()}
              className="mt-2 min-h-[36px] rounded-lg border border-slate-200 px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              {t.common.save}
            </button>
          </div>

          <div className="mt-auto pt-5">
            <button
              type="button"
              onClick={() => {
                onDelete(image.id);
                onClose();
              }}
              className="flex min-h-[42px] w-full items-center justify-center gap-2 rounded-lg border border-red-200 bg-red-50 px-4 py-2 text-sm font-medium text-red-700 hover:bg-red-100 dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-300 dark:hover:bg-red-950/70"
            >
              <Trash2 className="h-4 w-4" />
              {t.bulk.moveToBin}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};
