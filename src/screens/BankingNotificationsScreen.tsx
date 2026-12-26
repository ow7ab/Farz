import React, { useMemo, useState } from 'react';
import {
  CheckSquare,
  Download,
  Plus,
  Search,
  Square,
  Trash2,
  X,
} from 'lucide-react';
import type { TransactionType } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations, txTypeLabels } from '../i18n/translations';
import {
  exportNotificationsToCsv,
  formatCurrencyAmount,
  formatPercent,
} from '../utils/format';
import { isIncomingTransaction, isOutgoingTransaction } from '../services/notificationParser';
import { ConfirmDialog } from '../components/ConfirmDialog';

type FlowTab = 'all' | 'incoming' | 'outgoing' | 'needs_review';

export const BankingNotificationsScreen: React.FC = () => {
  const {
    notifications,
    bankRules,
    settings,
    setActiveScreen,
    setSelectedNotificationId,
    importNotificationText,
    softDeleteNotifications,
    pushToast,
  } = useApp();

  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [flowTab, setFlowTab] = useState<FlowTab>('all');
  const [groupBy, setGroupBy] = useState<'none' | 'bank'>('none');
  const [query, setQuery] = useState('');
  const [bankFilter, setBankFilter] = useState('all');
  const [typeFilter, setTypeFilter] = useState('all');
  const [currencyFilter, setCurrencyFilter] = useState('all');
  const [dateFrom, setDateFrom] = useState('');
  const [dateTo, setDateTo] = useState('');
  const [minAmount, setMinAmount] = useState('');
  const [maxAmount, setMaxAmount] = useState('');
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);

  // Add notification modal
  const [addModalOpen, setAddModalOpen] = useState(false);
  const [rawBatch, setRawBatch] = useState('');
  const [overrideBankRuleId, setOverrideBankRuleId] = useState('');

  const availableBanks = useMemo(
    () => Array.from(new Set(notifications.map((n) => n.bankName))).sort(),
    [notifications],
  );
  const availableCurrencies = useMemo(
    () =>
      Array.from(
        new Set(notifications.map((n) => n.currency).filter((c): c is string => Boolean(c))),
      ).sort(),
    [notifications],
  );

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    const min = minAmount !== '' ? Number.parseFloat(minAmount) : null;
    const max = maxAmount !== '' ? Number.parseFloat(maxAmount) : null;

    return notifications.filter((n) => {
      if (flowTab === 'incoming' && !isIncomingTransaction(n.transactionType)) return false;
      if (flowTab === 'outgoing' && !isOutgoingTransaction(n.transactionType)) return false;
      if (flowTab === 'needs_review' && n.status !== 'needs_review') return false;
      if (bankFilter !== 'all' && n.bankName !== bankFilter) return false;
      if (typeFilter !== 'all' && n.transactionType !== typeFilter) return false;
      if (currencyFilter !== 'all' && n.currency !== currencyFilter) return false;
      if (dateFrom && (!n.date || n.date < dateFrom)) return false;
      if (dateTo && (!n.date || n.date > dateTo)) return false;
      if (min !== null && Number.isFinite(min) && (n.amount === null || n.amount < min)) return false;
      if (max !== null && Number.isFinite(max) && (n.amount === null || n.amount > max)) return false;
      if (q) {
        const hay = [
          n.bankName,
          n.counterparty ?? '',
          n.referenceNumber ?? '',
          n.accountRef ?? '',
          n.originalText,
          n.amount !== null ? String(n.amount) : '',
        ]
          .join(' ')
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [
    notifications,
    flowTab,
    bankFilter,
    typeFilter,
    currencyFilter,
    dateFrom,
    dateTo,
    minAmount,
    maxAmount,
    query,
  ]);

  const summary = useMemo(() => {
    // Group totals per currency honestly so different currencies are never mixed
    const incomingByCurrency = new Map<string, number>();
    const outgoingByCurrency = new Map<string, number>();
    filtered.forEach((n) => {
      if (n.amount === null) return;
      const cur = n.currency || '—';
      if (isIncomingTransaction(n.transactionType)) {
        incomingByCurrency.set(cur, (incomingByCurrency.get(cur) || 0) + n.amount);
      } else if (isOutgoingTransaction(n.transactionType)) {
        outgoingByCurrency.set(cur, (outgoingByCurrency.get(cur) || 0) + n.amount);
      }
    });
    return {
      incoming: Array.from(incomingByCurrency.entries()),
      outgoing: Array.from(outgoingByCurrency.entries()),
    };
  }, [filtered]);

  const groupedByBank = useMemo(() => {
    if (groupBy !== 'bank') return null;
    const map = new Map<string, typeof filtered>();
    filtered.forEach((n) => {
      const list = map.get(n.bankName) || [];
      list.push(n);
      map.set(n.bankName, list);
    });
    return Array.from(map.entries()).sort((a, b) => a[0].localeCompare(b[0]));
  }, [filtered, groupBy]);

  const toggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const handleExportCsv = () => {
    const records =
      selectedIds.size > 0 ? filtered.filter((n) => selectedIds.has(n.id)) : filtered;
    if (records.length === 0) {
      pushToast(lang === 'ar' ? 'لا توجد سجلات للتصدير' : 'No records to export', 'info');
      return;
    }
    exportNotificationsToCsv(records);
    pushToast(
      lang === 'ar'
        ? `تم تصدير ${records.length} سجل إلى CSV`
        : `Exported ${records.length} record(s) to CSV`,
      'success',
    );
  };

  const handleImportSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!rawBatch.trim()) return;
    await importNotificationText(rawBatch, overrideBankRuleId || undefined);
    setRawBatch('');
    setOverrideBankRuleId('');
    setAddModalOpen(false);
  };

  const handleConfirmDelete = async () => {
    await softDeleteNotifications(Array.from(selectedIds));
    setSelectedIds(new Set());
    setConfirmDeleteOpen(false);
  };

  const renderRow = (n: (typeof filtered)[number]) => {
    const selected = selectedIds.has(n.id);
    const incoming = isIncomingTransaction(n.transactionType);
    return (
      <div
        key={n.id}
        className={`flex items-start gap-3 px-4 py-3.5 transition-colors sm:items-center ${
          selected ? 'bg-blue-50/60 dark:bg-blue-950/30' : 'hover:bg-slate-50 dark:hover:bg-slate-800/40'
        }`}
      >
        <button
          type="button"
          onClick={() => toggleSelect(n.id)}
          className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-lg text-slate-400 hover:bg-slate-100 hover:text-slate-700 sm:mt-0 dark:hover:bg-slate-800 dark:hover:text-slate-200"
          aria-label="Select notification"
        >
          {selected ? (
            <CheckSquare className="h-4 w-4 text-blue-700 dark:text-blue-400" />
          ) : (
            <Square className="h-4 w-4" />
          )}
        </button>

        <button
          type="button"
          onClick={() => {
            setSelectedNotificationId(n.id);
            setActiveScreen('transaction-details');
          }}
          className="flex min-w-0 flex-1 flex-col gap-1 text-start sm:flex-row sm:items-center sm:justify-between sm:gap-4"
        >
          <div className="min-w-0">
            <p className="truncate text-sm font-semibold text-slate-900 dark:text-slate-100">
              {n.bankName}
              {n.counterparty && (
                <span className="font-normal text-slate-500 dark:text-slate-400">
                  {' · '}
                  {n.counterparty}
                </span>
              )}
            </p>
            <p className="mt-0.5 truncate text-xs text-slate-500 dark:text-slate-400">
              {txTypeLabels[n.transactionType][lang]}
              {n.date && (
                <>
                  {' · '}
                  <span className="font-mono tabular-nums">
                    {n.date}
                    {n.time ? ` ${n.time}` : ''}
                  </span>
                </>
              )}
              {n.referenceNumber && (
                <>
                  {' · '}
                  <span className="font-mono tabular-nums">{n.referenceNumber}</span>
                </>
              )}
              {n.status === 'needs_review' && (
                <span className="text-amber-600 dark:text-amber-400">
                  {' · '}
                  {t.common.needsReview}
                </span>
              )}
            </p>
          </div>

          <div className="shrink-0 sm:text-end">
            <span
              className={`block font-mono text-sm font-semibold tabular-nums ${
                incoming
                  ? 'text-emerald-700 dark:text-emerald-400'
                  : 'text-slate-900 dark:text-slate-100'
              }`}
            >
              {n.amount !== null ? `${incoming ? '+' : ''}${formatCurrencyAmount(n.amount, n.currency, lang)}` : formatCurrencyAmount(null, null, lang)}
            </span>
            <span className="block font-mono text-[11px] tabular-nums text-slate-400 dark:text-slate-500">
              {formatPercent(n.confidence)} · {n.language.toUpperCase()}
            </span>
          </div>
        </button>
      </div>
    );
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.banking.title}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {t.banking.subtitle}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={handleExportCsv}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
          >
            <Download className="h-4 w-4" />
            {selectedIds.size > 0
              ? `${t.common.exportCsv} (${selectedIds.size})`
              : t.common.exportCsv}
          </button>
          <button
            type="button"
            onClick={() => setAddModalOpen(true)}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
          >
            <Plus className="h-4 w-4" />
            {t.common.addNotification}
          </button>
        </div>
      </div>

      {/* Per-currency Incoming/Outgoing Summary */}
      {(summary.incoming.length > 0 || summary.outgoing.length > 0) && (
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {t.banking.incomingTotal}
            </span>
            <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1 font-mono text-base font-semibold tabular-nums text-emerald-700 dark:text-emerald-400">
              {summary.incoming.length > 0
                ? summary.incoming.map(([cur, amt]) => (
                    <span key={cur}>{formatCurrencyAmount(amt, cur === '—' ? null : cur, lang)}</span>
                  ))
                : '0.00'}
            </div>
          </div>
          <div className="rounded-2xl border border-slate-200 bg-white p-4 dark:border-slate-800 dark:bg-slate-900">
            <span className="text-xs font-medium text-slate-500 dark:text-slate-400">
              {t.banking.outgoingTotal}
            </span>
            <div className="mt-2 flex flex-wrap gap-x-5 gap-y-1 font-mono text-base font-semibold tabular-nums text-slate-900 dark:text-white">
              {summary.outgoing.length > 0
                ? summary.outgoing.map(([cur, amt]) => (
                    <span key={cur}>{formatCurrencyAmount(amt, cur === '—' ? null : cur, lang)}</span>
                  ))
                : '0.00'}
            </div>
          </div>
        </div>
      )}

      {/* Flow Tabs + Grouping */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="inline-flex rounded-xl border border-slate-200 bg-slate-100 p-1 dark:border-slate-800 dark:bg-slate-900">
          {(
            [
              { id: 'all' as FlowTab, label: t.common.all },
              { id: 'incoming' as FlowTab, label: t.common.incoming },
              { id: 'outgoing' as FlowTab, label: t.common.outgoing },
              { id: 'needs_review' as FlowTab, label: t.common.needsReview },
            ]
          ).map((item) => (
            <button
              key={item.id}
              type="button"
              onClick={() => setFlowTab(item.id)}
              className={`min-h-[34px] rounded-lg px-3 py-1 text-xs font-medium transition-colors whitespace-nowrap ${
                flowTab === item.id
                  ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-800 dark:text-white'
                  : 'text-slate-600 hover:text-slate-900 dark:text-slate-400 dark:hover:text-white'
              }`}
            >
              {item.label}
            </button>
          ))}
        </div>

        <select
          value={groupBy}
          onChange={(e) => setGroupBy(e.target.value as 'none' | 'bank')}
          className="min-h-[38px] rounded-lg border border-slate-200 bg-white px-3 text-xs font-medium text-slate-700 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200"
          aria-label="Group notifications"
        >
          <option value="none">{lang === 'ar' ? 'ترتيب زمني' : 'Chronological'}</option>
          <option value="bank">{lang === 'ar' ? 'تجميع حسب البنك' : 'Group by Bank'}</option>
        </select>
      </div>

      {/* Filters Panel */}
      <div className="grid grid-cols-1 gap-3 rounded-2xl border border-slate-200 bg-white p-4 sm:grid-cols-2 lg:grid-cols-4 dark:border-slate-800 dark:bg-slate-900">
        <div className="relative sm:col-span-2">
          <Search className="pointer-events-none absolute top-1/2 start-3 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="search"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={
              lang === 'ar'
                ? 'ابحث بالمرجع أو المرسل/المستلم أو نص الإشعار...'
                : 'Search reference, sender/recipient, or notification text...'
            }
            className="min-h-[40px] w-full rounded-lg border border-slate-200 bg-slate-50 ps-9 pe-3 text-sm text-slate-900 placeholder:text-slate-400 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
          />
        </div>

        <select
          value={bankFilter}
          onChange={(e) => setBankFilter(e.target.value)}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
        >
          <option value="all">{lang === 'ar' ? 'كل البنوك' : 'All Banks'}</option>
          {availableBanks.map((b) => (
            <option key={b} value={b}>
              {b}
            </option>
          ))}
        </select>

        <select
          value={typeFilter}
          onChange={(e) => setTypeFilter(e.target.value)}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
        >
          <option value="all">{lang === 'ar' ? 'كل الأنواع' : 'All Types'}</option>
          {(Object.keys(txTypeLabels) as TransactionType[]).map((key) => (
            <option key={key} value={key}>
              {txTypeLabels[key][lang]}
            </option>
          ))}
        </select>

        <select
          value={currencyFilter}
          onChange={(e) => setCurrencyFilter(e.target.value)}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
        >
          <option value="all">{lang === 'ar' ? 'كل العملات' : 'All Currencies'}</option>
          {availableCurrencies.map((c) => (
            <option key={c} value={c}>
              {c}
            </option>
          ))}
        </select>

        <input
          type="number"
          inputMode="decimal"
          value={minAmount}
          onChange={(e) => setMinAmount(e.target.value)}
          placeholder={lang === 'ar' ? 'أقل مبلغ' : 'Min amount'}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm font-mono tabular-nums text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
        />
        <input
          type="number"
          inputMode="decimal"
          value={maxAmount}
          onChange={(e) => setMaxAmount(e.target.value)}
          placeholder={lang === 'ar' ? 'أعلى مبلغ' : 'Max amount'}
          className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-3 text-sm font-mono tabular-nums text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
        />
        <div className="flex gap-2">
          <input
            type="date"
            value={dateFrom}
            onChange={(e) => setDateFrom(e.target.value)}
            className="min-h-[40px] min-w-0 flex-1 rounded-lg border border-slate-200 bg-white px-2 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            aria-label="Date from"
          />
          <input
            type="date"
            value={dateTo}
            onChange={(e) => setDateTo(e.target.value)}
            className="min-h-[40px] min-w-0 flex-1 rounded-lg border border-slate-200 bg-white px-2 text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            aria-label="Date to"
          />
        </div>
      </div>

      {/* Bulk Toolbar */}
      {filtered.length > 0 && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs dark:border-slate-800 dark:bg-slate-900">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => setSelectedIds(new Set(filtered.map((n) => n.id)))}
              className="font-medium text-blue-700 hover:underline dark:text-blue-400"
            >
              {t.common.selectAll} ({filtered.length})
            </button>
            <button
              type="button"
              onClick={() =>
                setSelectedIds((prev) => {
                  const next = new Set<string>();
                  filtered.forEach((n) => {
                    if (!prev.has(n.id)) next.add(n.id);
                  });
                  return next;
                })
              }
              className="font-medium text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white"
            >
              {t.common.invertSelection}
            </button>
            {selectedIds.size > 0 && (
              <>
                <button
                  type="button"
                  onClick={() => setSelectedIds(new Set())}
                  className="font-medium text-slate-500 hover:text-slate-800 dark:text-slate-400"
                >
                  {t.common.clearSelection}
                </button>
                <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
                  {selectedIds.size} {t.common.selected}
                </span>
              </>
            )}
          </div>

          {selectedIds.size > 0 && (
            <button
              type="button"
              onClick={() => setConfirmDeleteOpen(true)}
              className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg bg-red-600 px-3 py-1.5 text-xs font-medium text-white hover:bg-red-700"
            >
              <Trash2 className="h-3.5 w-3.5" />
              {t.bulk.deleteSelected}
            </button>
          )}
        </div>
      )}

      {/* Records List */}
      {filtered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-slate-300 bg-white px-6 py-16 text-center text-sm text-slate-500 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-400">
          {t.common.noData}
        </div>
      ) : groupedByBank ? (
        <div className="space-y-4">
          {groupedByBank.map(([bank, items]) => (
            <section
              key={bank}
              className="overflow-hidden rounded-2xl border border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900"
            >
              <div className="flex items-center justify-between border-b border-slate-100 bg-slate-50 px-4 py-2.5 dark:border-slate-800 dark:bg-slate-800/50">
                <h2 className="text-sm font-semibold text-slate-900 dark:text-white">{bank}</h2>
                <span className="font-mono text-xs tabular-nums text-slate-500 dark:text-slate-400">
                  {items.length}
                </span>
              </div>
              <div className="divide-y divide-slate-100 dark:divide-slate-800">
                {items.map(renderRow)}
              </div>
            </section>
          ))}
        </div>
      ) : (
        <div className="divide-y divide-slate-100 overflow-hidden rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
          {filtered.map(renderRow)}
        </div>
      )}

      {/* Add Notification Modal */}
      {addModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4 backdrop-blur-xs"
          onClick={() => setAddModalOpen(false)}
        >
          <form
            onSubmit={(e) => void handleImportSubmit(e)}
            className="w-full max-w-xl rounded-2xl border border-slate-200 bg-white p-6 shadow-xl dark:border-slate-800 dark:bg-slate-900"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h2 className="text-base font-semibold text-slate-900 dark:text-white">
                {t.banking.pasteTitle}
              </h2>
              <button
                type="button"
                onClick={() => setAddModalOpen(false)}
                className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-400 hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-2 text-xs text-slate-500 dark:text-slate-400">
              {t.banking.batchHint}
            </p>
            <textarea
              required
              rows={6}
              value={rawBatch}
              onChange={(e) => setRawBatch(e.target.value)}
              placeholder={t.banking.pastePlaceholder}
              className="mt-3 w-full rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-sm leading-relaxed text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
            <div className="mt-3">
              <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
                {lang === 'ar' ? 'تحديد البنك (اختياري)' : 'Override Bank Rule (optional)'}
              </label>
              <select
                value={overrideBankRuleId}
                onChange={(e) => setOverrideBankRuleId(e.target.value)}
                className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
              >
                <option value="">{lang === 'ar' ? 'كشف تلقائي' : 'Auto-detect bank'}</option>
                {bankRules.map((rule) => (
                  <option key={rule.id} value={rule.id}>
                    {rule.bankName}
                  </option>
                ))}
              </select>
            </div>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setAddModalOpen(false)}
                className="min-h-[40px] rounded-lg border border-slate-200 px-4 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200 dark:hover:bg-slate-800"
              >
                {t.common.cancel}
              </button>
              <button
                type="submit"
                className="min-h-[40px] rounded-lg bg-blue-700 px-4 text-sm font-medium text-white hover:bg-blue-800 dark:bg-blue-600 dark:hover:bg-blue-500"
              >
                {lang === 'ar' ? 'تحليل وحفظ محلياً' : 'Parse & Save Locally'}
              </button>
            </div>
          </form>
        </div>
      )}

      <ConfirmDialog
        open={confirmDeleteOpen}
        destructive
        title={
          lang === 'ar'
            ? `نقل ${selectedIds.size} إشعار إلى سلة المحذوفات؟`
            : `Move ${selectedIds.size} notification(s) to Recycle Bin?`
        }
        description={
          lang === 'ar'
            ? 'يمكنك التراجع فوراً أو الاستعادة لاحقاً من سلة المحذوفات.'
            : 'You can undo right away or restore them later from the Recycle Bin.'
        }
        note={t.banking.deleteNote}
        confirmLabel={t.bulk.moveToBin}
        cancelLabel={t.common.cancel}
        onConfirm={() => void handleConfirmDelete()}
        onCancel={() => setConfirmDeleteOpen(false)}
      />
    </div>
  );
};
