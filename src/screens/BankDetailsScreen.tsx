import React, { useState } from 'react';
import { Plus, Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { generateId } from '../utils/format';

export const BankDetailsScreen: React.FC = () => {
  const { bankRules, notifications, settings, upsertBankRule, deleteBankRule, pushToast } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const [showForm, setShowForm] = useState(false);
  const [bankName, setBankName] = useState('');
  const [bankNameAr, setBankNameAr] = useState('');
  const [packageName, setPackageName] = useState('');
  const [keywords, setKeywords] = useState('');
  const [customRegex, setCustomRegex] = useState('');

  const handleAddRule = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!bankName.trim()) return;
    if (customRegex.trim()) {
      try {
        new RegExp(customRegex.trim(), 'i');
      } catch {
        pushToast(
          lang === 'ar' ? 'تعبير Regex غير صالح' : 'Invalid regular expression pattern',
          'error',
        );
        return;
      }
    }
    await upsertBankRule({
      id: generateId('rule'),
      bankName: bankName.trim(),
      bankNameAr: bankNameAr.trim() || bankName.trim(),
      packageName: packageName.trim() || `custom.${bankName.trim().toLowerCase().replace(/[^a-z0-9]/g, '')}`,
      keywords: keywords
        .split(',')
        .map((k) => k.trim())
        .filter(Boolean),
      customRegex: customRegex.trim() || undefined,
      enabled: true,
      isCustom: true,
      createdAt: Date.now(),
    });
    setBankName('');
    setBankNameAr('');
    setPackageName('');
    setKeywords('');
    setCustomRegex('');
    setShowForm(false);
    pushToast(lang === 'ar' ? 'تمت إضافة قاعدة البنك' : 'Bank rule added', 'success');
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col justify-between gap-4 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
            {t.nav.bankDetails}
          </h1>
          <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
            {lang === 'ar'
              ? 'أدر تطبيقات البنوك المدعومة والكلمات المفتاحية وقواعد الاستخراج.'
              : 'Configure monitored banking apps, display names, keywords, and custom parsing rules.'}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowForm((v) => !v)}
          className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-blue-700 px-4 py-2 text-sm font-medium text-white hover:bg-blue-800 whitespace-nowrap dark:bg-blue-600 dark:hover:bg-blue-500"
        >
          <Plus className="h-4 w-4" />
          {lang === 'ar' ? 'إضافة قاعدة بنك' : 'Add Bank Rule'}
        </button>
      </div>

      {showForm && (
        <form
          onSubmit={(e) => void handleAddRule(e)}
          className="grid grid-cols-1 gap-4 rounded-2xl border border-slate-200 bg-white p-5 sm:grid-cols-2 dark:border-slate-800 dark:bg-slate-900"
        >
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'اسم البنك (إنجليزي)' : 'Bank Display Name'} *
            </label>
            <input
              type="text"
              required
              value={bankName}
              onChange={(e) => setBankName(e.target.value)}
              placeholder="e.g., First Abu Dhabi Bank"
              className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'اسم البنك (عربي)' : 'Arabic Display Name'}
            </label>
            <input
              type="text"
              value={bankNameAr}
              onChange={(e) => setBankNameAr(e.target.value)}
              placeholder="بنك أبوظبي الأول"
              className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'معرف الحزمة (Android Package)' : 'Android Package Name'}
            </label>
            <input
              type="text"
              value={packageName}
              onChange={(e) => setPackageName(e.target.value)}
              placeholder="com.bank.mobile"
              className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'كلمات مفتاحية (مفصولة بفاصلة)' : 'Keywords (comma separated)'}
            </label>
            <input
              type="text"
              value={keywords}
              onChange={(e) => setKeywords(e.target.value)}
              placeholder="fab, أبوظبي الأول"
              className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 text-sm text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div className="sm:col-span-2">
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'تعبير نمطي مخصص (اختياري Regex)' : 'Custom Regex Matcher (optional)'}
            </label>
            <input
              type="text"
              value={customRegex}
              onChange={(e) => setCustomRegex(e.target.value)}
              placeholder="(?:FAB|First\s+Abu\s+Dhabi)"
              className="mt-1 min-h-[40px] w-full rounded-lg border border-slate-200 bg-white px-3 font-mono text-xs text-slate-900 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-100"
            />
          </div>
          <div className="flex justify-end gap-2 sm:col-span-2">
            <button
              type="button"
              onClick={() => setShowForm(false)}
              className="min-h-[38px] rounded-lg border border-slate-200 px-3.5 text-xs font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
            >
              {t.common.cancel}
            </button>
            <button
              type="submit"
              className="min-h-[38px] rounded-lg bg-blue-700 px-4 text-xs font-medium text-white hover:bg-blue-800 dark:bg-blue-600"
            >
              {t.common.save}
            </button>
          </div>
        </form>
      )}

      <div className="divide-y divide-slate-100 overflow-hidden rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
        {bankRules.map((rule) => {
          const count = notifications.filter(
            (n) => n.bankRuleId === rule.id || n.bankName === rule.bankName,
          ).length;
          return (
            <div
              key={rule.id}
              className="flex flex-col justify-between gap-3 px-4 py-4 sm:flex-row sm:items-center"
            >
              <div className="min-w-0">
                <p className="text-sm font-semibold text-slate-900 dark:text-slate-100">
                  {lang === 'ar' ? rule.bankNameAr || rule.bankName : rule.bankName}
                </p>
                <p className="mt-0.5 truncate font-mono text-xs text-slate-500 dark:text-slate-400">
                  {rule.packageName} · {count} {lang === 'ar' ? 'إشعار' : 'alerts'}
                </p>
                <p className="mt-1 truncate text-xs text-slate-500 dark:text-slate-400">
                  {lang === 'ar' ? 'كلمات:' : 'Keywords:'} {rule.keywords.join(', ')}
                </p>
              </div>
              <div className="flex shrink-0 items-center gap-2">
                <button
                  type="button"
                  onClick={() => void upsertBankRule({ ...rule, enabled: !rule.enabled })}
                  className={`min-h-[34px] rounded-lg px-3 py-1 text-xs font-medium transition-colors whitespace-nowrap ${
                    rule.enabled
                      ? 'bg-emerald-50 text-emerald-700 hover:bg-emerald-100 dark:bg-emerald-950/50 dark:text-emerald-300'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300'
                  }`}
                >
                  {rule.enabled ? t.common.enabled : t.common.disabled}
                </button>
                {rule.isCustom && (
                  <button
                    type="button"
                    onClick={() => void deleteBankRule(rule.id)}
                    className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-400 hover:bg-red-50 hover:text-red-600 dark:hover:bg-red-950/40"
                    aria-label={t.common.delete}
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
