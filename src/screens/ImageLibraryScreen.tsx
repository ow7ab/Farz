import React, { useMemo, useState } from 'react';
import {
  CheckSquare,
  RefreshCw,
  Search,
  Square,
  Trash2,
  Upload,
} from 'lucide-react';
import type { IndexedImage } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatBytes, formatPercent } from '../utils/format';
import { ImagePreviewModal } from '../components/ImagePreviewModal';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { dHashSimilarity } from '../services/visionEngine';

export const ImageLibraryScreen: React.FC = () => {
  const {
    images,
    categories,
    settings,
    selectedCategoryFilter,
    setSelectedCategoryFilter,
    importGalleryFiles,
    rescanAllImages,
    softDeleteImages,
  } = useApp();

  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [query, setQuery] = useState('');
  const [formatFilter, setFormatFilter] = useState('all');
  const [dateFilter, setDateFilter] = useState('');
  const [sortBy, setSortBy] = useState<'newest' | 'oldest' | 'category'>('newest');
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [previewImage, setPreviewImage] = useState<IndexedImage | null>(null);
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);

  const availableFormats = useMemo(() => {
    const set = new Set<string>();
    images.forEach((i) => set.add(i.format));
    return Array.from(set).sort();
  }, [images]);

  const duplicateIds = useMemo(() => {
    const dupSet = new Set<string>();
    const seenByHash = new Map<string, string>();
    const ordered = [...images].sort((a, b) => a.indexedAt - b.indexedAt);
    const originals: IndexedImage[] = [];
    for (const img of ordered) {
      if (img.contentHash && seenByHash.has(img.contentHash)) {
        dupSet.add(img.id);
        continue;
      }
      const isVisualDup = originals.some(
        (orig) =>
          img.embedding?.dHash &&
          orig.embedding?.dHash &&
          dHashSimilarity(img.embedding.dHash, orig.embedding.dHash) >= 0.94
      );
      if (isVisualDup) {
        dupSet.add(img.id);
      } else {
        if (img.contentHash) seenByHash.set(img.contentHash, img.id);
        originals.push(img);
      }
    }
    return dupSet;
  }, [images]);

  const filteredImages = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list = images.filter((img) => {
      if (selectedCategoryFilter === 'duplicates' && !duplicateIds.has(img.id)) {
        return false;
      }
      if (selectedCategoryFilter === 'unclassified' && img.matchStatus !== 'unclassified') {
        return false;
      }
      if (selectedCategoryFilter === 'needs_review' && img.matchStatus !== 'needs_review') {
        return false;
      }
      if (
        selectedCategoryFilter !== 'all' &&
        selectedCategoryFilter !== 'duplicates' &&
        selectedCategoryFilter !== 'unclassified' &&
        selectedCategoryFilter !== 'needs_review' &&
        img.categoryId !== selectedCategoryFilter
      ) {
        return false;
      }
      if (formatFilter !== 'all' && img.format !== formatFilter) return false;
      if (dateFilter) {
        const imgDate = new Date(img.lastModified).toISOString().slice(0, 10);
        if (imgDate !== dateFilter) return false;
      }
      if (q) {
        const catName = categories.find((c) => c.id === img.categoryId)?.name.toLowerCase() ?? '';
        const match =
          img.fileName.toLowerCase().includes(q) ||
          img.ocrText.toLowerCase().includes(q) ||
          catName.includes(q);
        if (!match) return false;
      }
      return true;
    });

    if (sortBy === 'newest') return [...list].sort((a, b) => b.lastModified - a.lastModified);
    if (sortBy === 'oldest') return [...list].sort((a, b) => a.lastModified - b.lastModified);
    return [...list].sort((a, b) => {
      const catA = categories.find((c) => c.id === a.categoryId)?.name ?? 'ZZZ';
      const catB = categories.find((c) => c.id === b.categoryId)?.name ?? 'ZZZ';
      return catA.localeCompare(catB);
    });
  }, [images, categories, duplicateIds, selectedCategoryFilter, formatFilter, dateFilter, query, sortBy]);

  const selectedBytes = useMemo(() => {
    let sum = 0;
    images.forEach((img) => {
      if (selectedIds.has(img.id)) sum += img.sizeBytes;
    });
    return sum;
  }, [images, selectedIds]);

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const selectAllFiltered = () => {
    setSelectedIds(new Set(filteredImages.map((i) => i.id)));
  };

  const invertSelection = () => {
    setSelectedIds((prev) => {
      const next = new Set<string>();
      filteredImages.forEach((i) => {
        if (!prev.has(i.id)) next.add(i.id);
      });
      return next;
    });
  };

  const clearSelection = () => setSelectedIds(new Set());

  const handleConfirmBulkDelete = async () => {
    await softDeleteImages(Array.from(selectedIds));
    setSelectedIds(new Set());
    setConfirmDeleteOpen(false);
  };

  const handleFileUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files.length > 0) {
      void importGalleryFiles(e.target.files, 'upload');
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.images.title}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {filteredImages.length} {lang === 'ar' ? 'صورة' : 'images'} ·{' '}
            <span className="font-mono tabular-nums">
              {formatBytes(filteredImages.reduce((acc, i) => acc + i.sizeBytes, 0))}
            </span>
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {duplicateIds.size > 0 && (
            <button
              type="button"
              onClick={() => {
                setSelectedIds(new Set(duplicateIds));
                setConfirmDeleteOpen(true);
              }}
              className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-red-200 bg-red-50 px-3.5 py-2 text-sm font-medium text-red-700 hover:bg-red-100 whitespace-nowrap dark:border-red-900/60 dark:bg-red-950/40 dark:text-red-300 dark:hover:bg-red-950/70"
            >
              <Trash2 className="h-4 w-4" />
              {lang === 'ar'
                ? `حذف المكررة (${duplicateIds.size})`
                : `Delete Duplicates (${duplicateIds.size})`}
            </button>
          )}
          {images.length > 0 && (
            <button
              type="button"
              onClick={() => void rescanAllImages()}
              className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              <RefreshCw className="h-4 w-4" />
              {t.common.scanNow}
            </button>
          )}
          <label className="inline-flex min-h-[40px] cursor-pointer items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500">
            <Upload className="h-4 w-4" />
            {t.common.importImages}
            <input
              type="file"
              accept="image/*"
              multiple
              className="hidden"
              onChange={handleFileUpload}
            />
          </label>
        </div>
      </div>

      {/* Filter & Search Bar */}
      <div className="grid grid-cols-1 gap-3 rounded-2xl border border-slate-200 bg-white p-4 sm:grid-cols-2 lg:grid-cols-5 dark:border-slate-800 dark:bg-slate-900">
        <div className="relative sm:col-span-2 lg:col-span-2">
          <Search className="pointer-events-none absolute top-1/2 start-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={
              lang === 'ar' ? 'ابحث باسم الملف أو النص المستخرج...' : 'Search filename or extracted text...'
            }
            className="min-h-[40px] w-full rounded-lg border border-slate-200 bg-slate-50 ps-9 pe-3 text-sm text-slate-900 placeholder:text-slate-400 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>

        <select
          value={selectedCategoryFilter}
          onChange={(e) => setSelectedCategoryFilter(e.target.value)}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          aria-label="Category filter"
        >
          <option value="all">{t.images.allCategories}</option>
          <option value="duplicates">
            {lang === 'ar' ? `المكررة (${duplicateIds.size})` : `Duplicates (${duplicateIds.size})`}
          </option>
          <option value="needs_review">{t.common.needsReview}</option>
          <option value="unclassified">{t.common.unclassified}</option>
          {categories.map((cat) => (
            <option key={cat.id} value={cat.id}>
              {cat.name}
            </option>
          ))}
        </select>

        <select
          value={formatFilter}
          onChange={(e) => setFormatFilter(e.target.value)}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          aria-label="Format filter"
        >
          <option value="all">{t.images.allFormats}</option>
          {availableFormats.map((fmt) => (
            <option key={fmt} value={fmt}>
              {fmt}
            </option>
          ))}
        </select>

        <div className="flex gap-2">
          <input
            type="date"
            value={dateFilter}
            onChange={(e) => setDateFilter(e.target.value)}
            className="min-h-[40px] min-w-0 flex-1 rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            aria-label="Date filter"
          />
          <select
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value as 'newest' | 'oldest' | 'category')}
            className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            aria-label="Sort order"
          >
            <option value="newest">{t.common.newest}</option>
            <option value="oldest">{t.common.oldest}</option>
            <option value="category">{t.common.byCategory}</option>
          </select>
        </div>
      </div>

      {/* Bulk Selection Toolbar */}
      {filteredImages.length > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={selectAllFiltered}
              className="font-medium text-blue-700 hover:underline dark:text-blue-400 whitespace-nowrap"
            >
              {t.common.selectAll} ({filteredImages.length})
            </button>
            <button
              type="button"
              onClick={invertSelection}
              className="font-medium text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white whitespace-nowrap"
            >
              {t.common.invertSelection}
            </button>
            {selectedIds.size > 0 && (
              <>
                <button
                  type="button"
                  onClick={clearSelection}
                  className="font-medium text-slate-500 hover:text-slate-800 dark:text-slate-400 dark:hover:text-white whitespace-nowrap"
                >
                  {t.common.clearSelection}
                </button>
                <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
                  {selectedIds.size} {t.common.selected} · {formatBytes(selectedBytes)}
                </span>
              </>
            )}
          </div>

          {selectedIds.size > 0 && (
            <button
              type="button"
              onClick={() => setConfirmDeleteOpen(true)}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700 whitespace-nowrap"
            >
              <Trash2 className="h-3.5 w-3.5" />
              {t.bulk.deleteSelected}
            </button>
          )}
        </div>
      )}

      {/* Image Grid */}
      {filteredImages.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center dark:border-slate-700 dark:bg-slate-900">
          <p className="text-sm font-medium text-slate-700 dark:text-slate-300">
            {t.common.noData}
          </p>
          <p className="mt-1.5 text-xs text-slate-500 dark:text-slate-400">
            {t.images.uploadHint}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
          {filteredImages.map((img) => {
            const cat = categories.find((c) => c.id === img.categoryId);
            const selected = selectedIds.has(img.id);
            return (
              <div
                key={img.id}
                className={`group overflow-hidden rounded-2xl border bg-white transition-colors dark:bg-slate-900 ${
                  selected
                    ? 'border-blue-600 ring-2 ring-blue-600/20 dark:border-blue-500'
                    : 'border-slate-200 hover:border-slate-300 dark:border-slate-800 dark:hover:border-slate-700'
                }`}
              >
                <div className="relative aspect-[4/3] overflow-hidden bg-slate-100 dark:bg-slate-800">
                  <button
                    type="button"
                    onClick={() => setPreviewImage(img)}
                    className="h-full w-full"
                    aria-label={img.fileName}
                  >
                    <img
                      src={img.thumbnailUrl}
                      alt={img.fileName}
                      loading="lazy"
                      referrerPolicy="no-referrer"
                      className="h-full w-full object-cover transition-transform duration-200 group-hover:scale-[1.03]"
                    />
                  </button>
                  <button
                    type="button"
                    onClick={() => toggleSelect(img.id)}
                    className="absolute top-2 start-2 flex h-9 w-9 items-center justify-center rounded-lg bg-black/55 text-white backdrop-blur-xs transition-colors hover:bg-black/75"
                    aria-label={selected ? 'Deselect image' : 'Select image'}
                  >
                    {selected ? (
                      <CheckSquare className="h-4 w-4 text-blue-300" />
                    ) : (
                      <Square className="h-4 w-4" />
                    )}
                  </button>
                </div>

                <div className="p-3">
                  <button
                    type="button"
                    onClick={() => setPreviewImage(img)}
                    className="block w-full truncate text-start text-sm font-medium text-slate-900 hover:text-blue-700 dark:text-slate-100 dark:hover:text-blue-400"
                  >
                    {img.fileName}
                  </button>
                  <p className="mt-1 truncate text-xs text-slate-500 dark:text-slate-400">
                    {cat ? cat.name : t.common.unclassified}
                    {img.confidence > 0 && (
                      <>
                        {' · '}
                        <span className="font-mono tabular-nums">
                          {formatPercent(img.confidence)}
                        </span>
                      </>
                    )}
                  </p>
                  <p className="mt-0.5 text-xs text-slate-400 dark:text-slate-500">
                    {img.format} ·{' '}
                    <span className="font-mono tabular-nums">{formatBytes(img.sizeBytes)}</span>
                    {img.matchStatus === 'needs_review' && (
                      <span className="text-amber-600 dark:text-amber-400">
                        {' · '}
                        {t.common.needsReview}
                      </span>
                    )}
                  </p>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <ImagePreviewModal
        image={previewImage}
        onClose={() => setPreviewImage(null)}
        onDelete={(id) => void softDeleteImages([id])}
      />

      <ConfirmDialog
        open={confirmDeleteOpen}
        destructive
        title={
          lang === 'ar'
            ? `نقل ${selectedIds.size} صورة إلى سلة المحذوفات؟`
            : `Move ${selectedIds.size} image(s) to Recycle Bin?`
        }
        description={
          lang === 'ar'
            ? `الحجم الإجمالي المحدد: ${formatBytes(selectedBytes)}. يمكنك التراجع أو استعادتها لاحقاً من سلة المحذوفات.`
            : `Total selected size: ${formatBytes(selectedBytes)}. You can undo or restore these images anytime from the Recycle Bin.`
        }
        note={t.images.removeIndexNote}
        confirmLabel={t.bulk.moveToBin}
        cancelLabel={t.common.cancel}
        onConfirm={() => void handleConfirmBulkDelete()}
        onCancel={() => setConfirmDeleteOpen(false)}
      />
    </div>
  );
};
