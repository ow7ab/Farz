import React, { useMemo } from 'react';
import {
  ArrowRight,
  Bell,
  FolderKanban,
  HardDrive,
  Image as ImageIcon,
  Plus,
  RefreshCw,
  Upload,
} from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations, txTypeLabels } from '../i18n/translations';
import { formatBytes, formatCurrencyAmount, formatDateTime, formatPercent } from '../utils/format';

export const DashboardScreen: React.FC = () => {
  const {
    settings,
    categories,
    samples,
    images,
    notifications,
    setActiveScreen,
    setSelectedCategoryFilter,
    setSelectedNotificationId,
    importGalleryFiles,
    rescanAllImages,
    loadDemoWorkspace,
    isLoadingDemo,
  } = useApp();

  const t = getTranslations(settings.language);
  const lang = settings.language;

  const stats = useMemo(() => {
    const classified = images.filter((i) => i.matchStatus === 'classified').length;
    const reviewImages = images.filter((i) => i.matchStatus === 'needs_review').length;
    const reviewNotifs = notifications.filter((n) => n.status === 'needs_review').length;
    const totalBytes =
      images.reduce((acc, i) => acc + i.sizeBytes, 0) +
      samples.reduce((acc, s) => acc + s.sizeBytes, 0);
    return { classified, reviewImages, reviewNotifs, totalBytes };
  }, [images, notifications, samples]);

  const recentImages = images.slice(0, 6);
  const recentNotifs = notifications.slice(0, 5);
  const isEmpty = images.length === 0 && notifications.length === 0 && categories.length === 0;

  const handleFileInput = (e: React.ChangeEvent<HTMLInputElement>) => {
    if (e.target.files && e.target.files.length > 0) {
      void importGalleryFiles(e.target.files, 'upload');
      e.target.value = '';
    }
  };

  return (
    <div className="space-y-8">
      {/* Header Row */}
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl dark:text-white">
            {t.dashboard.title}
          </h1>
          <p className="mt-1.5 text-sm text-slate-600 dark:text-slate-400">
            {t.dashboard.subtitle}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <label className="inline-flex min-h-[40px] cursor-pointer items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 transition-colors hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800">
            <Upload className="h-4 w-4" />
            {t.common.importImages}
            <input
              type="file"
              accept="image/*"
              multiple
              className="hidden"
              onChange={handleFileInput}
            />
          </label>
          <button
            type="button"
            onClick={() => setActiveScreen('add-template')}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white transition-colors hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
          >
            <Plus className="h-4 w-4" />
            {t.nav.addTemplate}
          </button>
        </div>
      </div>

      {/* Empty First-Run Setup Card */}
      {isEmpty && (
        <section className="rounded-2xl border border-slate-200 bg-white p-6 sm:p-8 dark:border-slate-800 dark:bg-slate-900">
          <div className="max-w-2xl">
            <h2 className="text-lg font-semibold text-slate-900 dark:text-white">
              {t.dashboard.emptyTitle}
            </h2>
            <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-slate-300">
              {t.dashboard.emptyDesc}
            </p>
            <p className="mt-3 text-xs leading-relaxed text-slate-500 dark:text-slate-400">
              {t.dashboard.loadSampleHint}
            </p>
            <div className="mt-6 flex flex-wrap items-center gap-3">
              <button
                type="button"
                disabled={isLoadingDemo}
                onClick={() => void loadDemoWorkspace()}
                className="inline-flex min-h-[42px] items-center gap-2 rounded-lg bg-blue-700 px-5 py-2.5 text-sm font-medium text-white transition-colors hover:bg-blue-800 disabled:opacity-60 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
              >
                {isLoadingDemo ? t.common.loadingDemo : t.common.loadDemo}
              </button>
              <button
                type="button"
                onClick={() => setActiveScreen('notifications')}
                className="inline-flex min-h-[42px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-4 py-2.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700"
              >
                <Bell className="h-4 w-4" />
                {t.common.addNotification}
              </button>
              <button
                type="button"
                onClick={() => setActiveScreen('onboarding')}
                className="inline-flex min-h-[42px] items-center gap-1.5 px-3 py-2 text-sm font-medium text-slate-600 hover:text-slate-900 whitespace-nowrap dark:text-slate-400 dark:hover:text-white"
              >
                {t.nav.onboarding}
                <ArrowRight className="h-4 w-4 rtl:rotate-180" />
              </button>
            </div>
          </div>
        </section>
      )}

      {/* Primary KPI Grid */}
      <section className="grid grid-cols-2 gap-4 lg:grid-cols-4">
        <button
          type="button"
          onClick={() => {
            setSelectedCategoryFilter('all');
            setActiveScreen('images');
          }}
          className="rounded-2xl border border-slate-200 bg-white p-5 text-start transition-colors hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
        >
          <div className="flex items-center justify-between text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>{t.dashboard.recognizedImages}</span>
            <ImageIcon className="h-4 w-4" />
          </div>
          <p className="mt-3 font-mono text-2xl font-semibold tabular-nums text-slate-900 sm:text-3xl dark:text-white">
            {stats.classified}
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            {images.length} {lang === 'ar' ? 'مفهرس' : 'indexed'}
            {stats.reviewImages > 0 && ` · ${stats.reviewImages} ${t.common.needsReview.toLowerCase()}`}
          </p>
        </button>

        <button
          type="button"
          onClick={() => setActiveScreen('notifications')}
          className="rounded-2xl border border-slate-200 bg-white p-5 text-start transition-colors hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
        >
          <div className="flex items-center justify-between text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>{t.dashboard.bankingAlerts}</span>
            <Bell className="h-4 w-4" />
          </div>
          <p className="mt-3 font-mono text-2xl font-semibold tabular-nums text-slate-900 sm:text-3xl dark:text-white">
            {notifications.length}
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            {stats.reviewNotifs > 0
              ? `${stats.reviewNotifs} ${t.common.needsReview.toLowerCase()}`
              : lang === 'ar'
                ? 'جميعها مؤكدة'
                : 'All parsed cleanly'}
          </p>
        </button>

        <button
          type="button"
          onClick={() => setActiveScreen('categories')}
          className="rounded-2xl border border-slate-200 bg-white p-5 text-start transition-colors hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
        >
          <div className="flex items-center justify-between text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>{t.dashboard.activeCategories}</span>
            <FolderKanban className="h-4 w-4" />
          </div>
          <p className="mt-3 font-mono text-2xl font-semibold tabular-nums text-slate-900 sm:text-3xl dark:text-white">
            {categories.length}
          </p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            {samples.length} {lang === 'ar' ? 'عينة مرجعية' : 'reference samples'}
          </p>
        </button>

        <button
          type="button"
          onClick={() => setActiveScreen('scan-history')}
          className="rounded-2xl border border-slate-200 bg-white p-5 text-start transition-colors hover:border-slate-300 dark:border-slate-800 dark:bg-slate-900 dark:hover:border-slate-700"
        >
          <div className="flex items-center justify-between text-xs font-medium text-slate-500 dark:text-slate-400">
            <span>{t.dashboard.localStorageUsed}</span>
            <HardDrive className="h-4 w-4" />
          </div>
          <p className="mt-3 font-mono text-2xl font-semibold tabular-nums text-slate-900 sm:text-3xl dark:text-white">
            {formatBytes(stats.totalBytes)}
          </p>
          <p className="mt-1 truncate text-xs text-slate-500 dark:text-slate-400">
            {t.dashboard.lastScan}: {formatDateTime(settings.lastScanAt, lang)}
          </p>
        </button>
      </section>

      {/* Main Split Content */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        {/* Image Categories + Recent Thumbnails */}
        <section className="space-y-4 lg:col-span-7">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900 dark:text-white">
              {t.dashboard.quickCategories}
            </h2>
            <div className="flex items-center gap-3">
              {images.length > 0 && (
                <button
                  type="button"
                  onClick={() => void rescanAllImages()}
                  className="inline-flex items-center gap-1.5 text-xs font-medium text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white"
                >
                  <RefreshCw className="h-3.5 w-3.5" />
                  {t.common.scanNow}
                </button>
              )}
              <button
                type="button"
                onClick={() => setActiveScreen('categories')}
                className="text-xs font-medium text-blue-700 hover:underline dark:text-blue-400"
              >
                {t.common.all}
              </button>
            </div>
          </div>

          {categories.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-400">
              {lang === 'ar'
                ? 'لا توجد تصنيفات بعد. أضف قالباً مرجعياً للبدء.'
                : 'No categories yet. Add a recognition template to start classifying.'}
            </div>
          ) : (
            <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
              {categories.slice(0, 5).map((cat) => {
                const matchCount = images.filter((i) => i.categoryId === cat.id).length;
                const sampleCount = samples.filter((s) => s.categoryId === cat.id).length;
                const preview = samples.find((s) => s.categoryId === cat.id)?.thumbnailUrl;
                return (
                  <button
                    key={cat.id}
                    type="button"
                    onClick={() => {
                      setSelectedCategoryFilter(cat.id);
                      setActiveScreen('images');
                    }}
                    className="flex w-full items-center gap-4 px-4 py-3.5 text-start transition-colors hover:bg-slate-50 dark:hover:bg-slate-800/50"
                  >
                    <div className="h-12 w-12 shrink-0 overflow-hidden rounded-xl bg-slate-100 dark:bg-slate-800">
                      {preview ? (
                        <img
                          src={preview}
                          alt={cat.name}
                          referrerPolicy="no-referrer"
                          className="h-full w-full object-cover"
                        />
                      ) : (
                        <div className="flex h-full w-full items-center justify-center text-slate-400">
                          <FolderKanban className="h-5 w-5" />
                        </div>
                      )}
                    </div>
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-sm font-semibold text-slate-900 dark:text-slate-100">
                        {cat.name}
                      </p>
                      <p className="mt-0.5 truncate text-xs text-slate-500 dark:text-slate-400">
                        {sampleCount} {lang === 'ar' ? 'عينات' : 'samples'} ·{' '}
                        {cat.enabled ? t.common.enabled : t.common.disabled} ·{' '}
                        <span className="font-mono tabular-nums">
                          {formatPercent(cat.confidenceThreshold)}
                        </span>
                      </p>
                    </div>
                    <span className="shrink-0 font-mono text-sm font-semibold tabular-nums text-slate-700 dark:text-slate-300">
                      {matchCount}
                    </span>
                  </button>
                );
              })}
            </div>
          )}

          {/* Recent Images Preview Strip */}
          {recentImages.length > 0 && (
            <div className="pt-2">
              <div className="mb-3 flex items-center justify-between">
                <h3 className="text-sm font-semibold text-slate-900 dark:text-white">
                  {t.dashboard.recentActivity}
                </h3>
                <button
                  type="button"
                  onClick={() => setActiveScreen('images')}
                  className="text-xs font-medium text-blue-700 hover:underline dark:text-blue-400"
                >
                  {t.nav.imageLibrary}
                </button>
              </div>
              <div className="grid grid-cols-3 gap-2.5 sm:grid-cols-6">
                {recentImages.map((img) => (
                  <button
                    key={img.id}
                    type="button"
                    onClick={() => setActiveScreen('images')}
                    className="group relative aspect-square overflow-hidden rounded-xl border border-slate-200 bg-slate-100 dark:border-slate-800 dark:bg-slate-800"
                  >
                    <img
                      src={img.thumbnailUrl}
                      alt={img.fileName}
                      referrerPolicy="no-referrer"
                      className="h-full w-full object-cover transition-transform duration-200 group-hover:scale-105"
                    />
                  </button>
                ))}
              </div>
            </div>
          )}
        </section>

        {/* Recent Banking Notifications */}
        <section className="space-y-4 lg:col-span-5">
          <div className="flex items-center justify-between">
            <h2 className="text-base font-semibold text-slate-900 dark:text-white">
              {t.nav.notifications}
            </h2>
            <button
              type="button"
              onClick={() => setActiveScreen('notifications')}
              className="text-xs font-medium text-blue-700 hover:underline dark:text-blue-400"
            >
              {t.common.all}
            </button>
          </div>

          {recentNotifs.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-400">
              {lang === 'ar'
                ? 'لا توجد إشعارات بنكية محفوظة بعد.'
                : 'No banking notifications saved yet.'}
            </div>
          ) : (
            <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
              {recentNotifs.map((n) => (
                <button
                  key={n.id}
                  type="button"
                  onClick={() => {
                    setSelectedNotificationId(n.id);
                    setActiveScreen('transaction-details');
                  }}
                  className="flex w-full items-center justify-between gap-3 px-4 py-3.5 text-start transition-colors hover:bg-slate-50 dark:hover:bg-slate-800/50"
                >
                  <div className="min-w-0">
                    <p className="truncate text-sm font-semibold text-slate-900 dark:text-slate-100">
                      {n.bankName}
                    </p>
                    <p className="mt-0.5 truncate text-xs text-slate-500 dark:text-slate-400">
                      {txTypeLabels[n.transactionType][lang]}
                      {n.date ? ` · ${n.date}` : ''}
                      {n.status === 'needs_review' ? ` · ${t.common.needsReview}` : ''}
                    </p>
                  </div>
                  <span
                    className={`shrink-0 font-mono text-sm font-semibold tabular-nums ${
                      n.transactionType === 'money_received' || n.transactionType === 'cash_deposit'
                        ? 'text-emerald-700 dark:text-emerald-400'
                        : 'text-slate-900 dark:text-slate-100'
                    }`}
                  >
                    {formatCurrencyAmount(n.amount, n.currency, lang)}
                  </span>
                </button>
              ))}
            </div>
          )}

          {/* Local privacy note */}
          <p className="text-xs leading-relaxed text-slate-500 dark:text-slate-400">
            {t.common.platformNote}
          </p>
        </section>
      </div>
    </div>
  );
};
