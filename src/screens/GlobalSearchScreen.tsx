import React, { useMemo, useState } from 'react';
import { BookmarkPlus, Search, Trash2, X } from 'lucide-react';
import type { SavedFilter, TransactionType } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations, txTypeLabels } from '../i18n/translations';
import { formatBytes, formatCurrencyAmount, formatPercent } from '../utils/format';

export const GlobalSearchScreen: React.FC = () => {
  const {
    images,
    categories,
    notifications,
    savedFilters,
    addSavedFilter,
    deleteSavedFilter,
    setActiveScreen,
    setSelectedNotificationId,
    setSelectedCategoryFilter,
    settings,
  } = useApp();

  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [scope, setScope] = useState<'all' | 'images' | 'notifications'>('all');
  const [query, setQuery] = useState('');
  const [categoryId, setCategoryId] = useState('all');
  const [bankName, setBankName] = useState('all');
  const [txType, setTxType] = useState('all');
  const [currency, setCurrency] = useState('all');
  const [minAmount, setMinAmount] = useState('');
  const [maxAmount, setMaxAmount] = useState('');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [imageFormat, setImageFormat] = useState('all');
  const [presetName, setPresetName] = useState('');
  const [showSavePreset, setShowSavePreset] = useState(false);

  const banks = useMemo(() => Array.from(new Set(notifications.map((n) => n.bankName))).sort(), [notifications]);
  const formats = useMemo(() => Array.from(new Set(images.map((i) => i.format))).sort(), [images]);
  const currencies = useMemo(
    () => Array.from(new Set(notifications.map((n) => n.currency).filter((c): c is string => Boolean(c)))).sort(),
    [notifications],
  );

  const imageResults = useMemo(() => {
    if (scope === 'notifications') return [];
    const q = query.trim().toLowerCase();
    return images.filter((img) => {
      if (categoryId !== 'all' && img.categoryId !== categoryId) return false;
      if (imageFormat !== 'all' && img.format !== imageFormat) return false;
      const d = new Date(img.lastModified).toISOString().slice(0, 10);
      if (dateFrom && d < dateFrom) return false;
      if (dateTo && d > dateTo) return false;
      if (q) {
        const catName = categories.find((c) => c.id === img.categoryId)?.name.toLowerCase() ?? '';
        return (
          img.fileName.toLowerCase().includes(q) ||
          img.ocrText.toLowerCase().includes(q) ||
          catName.includes(q)
        );
      }
      return true;
    });
  }, [scope, images, categories, categoryId, imageFormat, dateFrom, dateTo, query]);

  const notificationResults = useMemo(() => {
    if (scope === 'images') return [];
    const q = query.trim().toLowerCase();
    const min = minAmount !== '' ? Number.parseFloat(minAmount) : null;
    const max = maxAmount !== '' ? Number.parseFloat(maxAmount) : null;
    return notifications.filter((n) => {
      if (bankName !== 'all' && n.bankName !== bankName) return false;
      if (txType !== 'all' && n.transactionType !== txType) return false;
      if (currency !== 'all' && n.currency !== currency) return false;
      if (dateFrom && (!n.date || n.date < dateFrom)) return false;
      if (dateTo && (!n.date || n.date > dateTo)) return false;
      if (min !== null && Number.isFinite(min) && (n.amount === null || n.amount < min)) return false;
      if (max !== null && Number.isFinite(max) && (n.amount === null || n.amount > max)) return false;
      if (q) {
        const hay = [
          n.bankName,
          n.counterparty ?? '',
          n.referenceNumber ?? '',
          n.originalText,
          n.amount !== null ? String(n.amount) : '',
        ]
          .join(' ')
          .toLowerCase();
        return hay.includes(q);
      }
      return true;
    });
  }, [scope, notifications, bankName, txType, currency, dateFrom, dateTo, minAmount, maxAmount, query]);

  const resetAll = () => {
    setScope('all');
    setQuery('');
    setCategoryId('all');
    setBankName('all');
    setTxType('all');
    setCurrency('all');
    setMinAmount('');
    setMaxAmount('');
    setDateFrom('');
    setDateTo('');
    setImageFormat('all');
  };

  const applyPreset = (f: SavedFilter) => {
    setScope(f.scope);
    setQuery(f.query);
    setCategoryId(f.categoryId);
    setBankName(f.bankName);
    setTxType(f.txType);
    setCurrency(f.currency);
    setMinAmount(f.minAmount);
    setMaxAmount(f.maxAmount);
    setDateFrom(f.dateFrom);
    setDateTo(f.dateTo);
    setImageFormat(f.imageFormat);
  };

  const handleSavePreset = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!presetName.trim()) return;
    await addSavedFilter({
      name: presetName.trim(),
      scope,
      query,
      categoryId,
      bankName,
      txType,
      currency,
      minAmount,
      maxAmount,
      dateFrom,
      dateTo,
      imageFormat,
    });
    setPresetName('');
    setShowSavePreset(false);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.search}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'ابحث في الصور والإشعارات البنكية معاً واحفظ تركيبات التصفية المفضلة.'
              : 'Search across both images and banking notifications with combined filters and saved presets.'}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={resetAll}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-3 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          >
            {t.common.reset}
          </button>
          <button
            type="button"
            onClick={() => setShowSavePreset((v) => !v)}
            className="inline-flex min-h-[38px] items-center gap-1.5 rounded-lg bg-blue-700 px-3.5 text-xs font-medium text-white hover:bg-blue-800 dark:bg-blue-600"
          >
            <BookmarkPlus className="h-4 w-4" />
            {lang === 'ar' ? 'حفظ التصفية' : 'Save Filter'}
          </button>
        </div>
      </div>

      {/* Save preset inline form */}
      {showSavePreset && (
        <form
          onSubmit={(e) => void handleSavePreset(e)}
          className="flex flex-wrap items-center gap-2 rounded-xl border border-blue-200 bg-blue-50/70 p-3 dark:border-blue-900/60 dark:bg-blue-950/30"
        >
          <input
            type="text"
            required
            value={presetName}
            onChange={(e) => setPresetName(e.target.value)}
            placeholder={lang === 'ar' ? 'اسم التصفية المحفوظة...' : 'Preset name (e.g., Large SAR Incoming)'}
            className="min-h-[38px] min-w-[200px] flex-1 rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-900 dark:text-white"
          />
          <button
            type="submit"
            className="min-h-[38px] rounded-lg bg-blue-700 px-4 text-xs font-medium text-white hover:bg-blue-800"
          >
            {t.common.save}
          </button>
          <button
            type="button"
            onClick={() => setShowSavePreset(false)}
            className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 hover:bg-white/60"
          >
            <X className="h-4 w-4" />
          </button>
        </form>
      )}

      {/* Saved Presets */}
      {savedFilters.length > 0 && (
        <div className="flex flex-wrap items-center gap-2">
          <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
            {lang === 'ar' ? 'التصفيات المحفوظة:' : 'Saved:'}
          </span>
          {savedFilters.map((f) => (
            <div
              key={f.id}
              className="inline-flex items-center overflow-hidden rounded-lg border border-slate-200 bg-white text-xs dark:border-slate-700 dark:bg-slate-900"
            >
              <button
                type="button"
                onClick={() => applyPreset(f)}
                className="px-3 py-1.5 font-medium text-slate-700 hover:bg-slate-50 dark:text-slate-200 dark:hover:bg-slate-800"
              >
                {f.name}
              </button>
              <button
                type="button"
                onClick={() => void deleteSavedFilter(f.id)}
                className="border-s border-slate-200 px-2 py-1.5 text-slate-400 hover:bg-red-50 hover:text-red-600 dark:border-slate-700"
                aria-label="Delete saved filter"
              >
                <Trash2 className="h-3 w-3" />
              </button>
            </div>
          ))}
        </div>
      )}

      {/* Combined Filters */}
      <div className="space-y-3 rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
        <div className="flex flex-wrap gap-3">
          <div className="relative min-w-[220px] flex-1">
            <Search className="pointer-events-none absolute top-1/2 start-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
            <input
              type="search"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={
                lang === 'ar'
                  ? 'ابحث بالتصنيف، البنك، المبلغ، المرجع، اسم الملف، أو نص OCR...'
                  : 'Search category, bank, amount, reference, filename, or OCR text...'
              }
              className="min-h-[42px] w-full rounded-lg border border-slate-200 bg-slate-50 ps-9 pe-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div className="inline-flex rounded-xl border border-slate-200 bg-slate-100 p-1 dark:border-slate-700 dark:bg-slate-800">
            {(
              [
                { id: 'all', label: t.common.all },
                { id: 'images', label: t.nav.images },
                { id: 'notifications', label: t.nav.banking },
              ] as const
            ).map((s) => (
              <button
                key={s.id}
                type="button"
                onClick={() => setScope(s.id)}
                className={`min-h-[34px] rounded-lg px-3 text-xs font-medium whitespace-nowrap ${
                  scope === s.id
                    ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-900 dark:text-white'
                    : 'text-slate-600 dark:text-slate-300'
                }`}
              >
                {s.label}
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-3 lg:grid-cols-6">
          <select
            value={categoryId}
            onChange={(e) => setCategoryId(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          >
            <option value="all">{t.images.allCategories}</option>
            {categories.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
              </option>
            ))}
          </select>
          <select
            value={imageFormat}
            onChange={(e) => setImageFormat(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          >
            <option value="all">{t.images.allFormats}</option>
            {formats.map((f) => (
              <option key={f} value={f}>
                {f}
              </option>
            ))}
          </select>
          <select
            value={bankName}
            onChange={(e) => setBankName(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          >
            <option value="all">{lang === 'ar' ? 'كل البنوك' : 'All Banks'}</option>
            {banks.map((b) => (
              <option key={b} value={b}>
                {b}
              </option>
            ))}
          </select>
          <select
            value={txType}
            onChange={(e) => setTxType(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          >
            <option value="all">{lang === 'ar' ? 'كل الأنواع' : 'All Types'}</option>
            {(Object.keys(txTypeLabels) as TransactionType[]).map((k) => (
              <option key={k} value={k}>
                {txTypeLabels[k][lang]}
              </option>
            ))}
          </select>
          <select
            value={currency}
            onChange={(e) => setCurrency(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          >
            <option value="all">{lang === 'ar' ? 'كل العملات' : 'All Currencies'}</option>
            {currencies.map((c) => (
              <option key={c} value={c}>
                {c}
              </option>
            ))}
          </select>
          <input
            type="number"
            value={minAmount}
            onChange={(e) => setMinAmount(e.target.value)}
            placeholder={lang === 'ar' ? 'أقل مبلغ' : 'Min amount'}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
          <input
            type="number"
            value={maxAmount}
            onChange={(e) => setMaxAmount(e.target.value)}
            placeholder={lang === 'ar' ? 'أعلى مبلغ' : 'Max amount'}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2.5 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
          <input
            type="date"
            value={dateFrom}
            onChange={(e) => setDateFrom(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
          <input
            type="date"
            value={dateTo}
            onChange={(e) => setDateTo(e.target.value)}
            className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-2 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>
      </div>

      {/* Results */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        {scope !== 'notifications' && (
          <section className="space-y-3">
            <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
              {t.nav.images}{' '}
              <span className="font-mono text-xs tabular-nums text-slate-500">
                ({imageResults.length})
              </span>
            </h2>
            {imageResults.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-xs text-slate-500 dark:border-slate-700 dark:bg-slate-900">
                {t.common.noData}
              </div>
            ) : (
              <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
                {imageResults.map((img) => {
                  const cat = categories.find((c) => c.id === img.categoryId);
                  return (
                    <button
                      key={img.id}
                      type="button"
                      onClick={() => {
                        setSelectedCategoryFilter(img.categoryId || 'all');
                        setActiveScreen('images');
                      }}
                      className="flex w-full items-center gap-3 px-4 py-3 text-start hover:bg-slate-50 dark:hover:bg-slate-800/50"
                    >
                      <img
                        src={img.thumbnailUrl}
                        alt={img.fileName}
                        referrerPolicy="no-referrer"
                        className="h-12 w-12 shrink-0 rounded-lg object-cover"
                      />
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                          {img.fileName}
                        </p>
                        <p className="truncate text-xs text-slate-500 dark:text-slate-400">
                          {cat ? cat.name : t.common.unclassified} · {img.format} ·{' '}
                          <span className="font-mono tabular-nums">{formatBytes(img.sizeBytes)}</span>
                          {img.confidence > 0 && ` · ${formatPercent(img.confidence)}`}
                        </p>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </section>
        )}

        {scope !== 'images' && (
          <section className="space-y-3">
            <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
              {t.nav.notifications}{' '}
              <span className="font-mono text-xs tabular-nums text-slate-500">
                ({notificationResults.length})
              </span>
            </h2>
            {notificationResults.length === 0 ? (
              <div className="rounded-xl border border-dashed border-slate-300 bg-white p-8 text-center text-xs text-slate-500 dark:border-slate-700 dark:bg-slate-900">
                {t.common.noData}
              </div>
            ) : (
              <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
                {notificationResults.map((n) => (
                  <button
                    key={n.id}
                    type="button"
                    onClick={() => {
                      setSelectedNotificationId(n.id);
                      setActiveScreen('transaction-details');
                    }}
                    className="flex w-full items-center justify-between gap-3 px-4 py-3 text-start hover:bg-slate-50 dark:hover:bg-slate-800/50"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-medium text-slate-900 dark:text-slate-100">
                        {n.bankName}
                        {n.counterparty ? ` · ${n.counterparty}` : ''}
                      </p>
                      <p className="truncate text-xs text-slate-500 dark:text-slate-400">
                        {txTypeLabels[n.transactionType][lang]}
                        {n.referenceNumber ? ` · ${n.referenceNumber}` : ''}
                        {n.date ? ` · ${n.date}` : ''}
                      </p>
                    </div>
                    <span className="shrink-0 font-mono text-sm font-semibold tabular-nums text-slate-900 dark:text-white">
                      {formatCurrencyAmount(n.amount, n.currency, lang)}
                    </span>
                  </button>
                ))}
              </div>
            )}
          </section>
        )}
      </div>
    </div>
  );
};
