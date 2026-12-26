import React, { useState } from 'react';
import { Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { formatPercent } from '../utils/format';
import { ConfirmDialog } from '../components/ConfirmDialog';

export const SettingsScreen: React.FC = () => {
  const {
    settings,
    updateSettings,
    setLanguage,
    setTheme,
    loadDemoWorkspace,
    isLoadingDemo,
    clearAllData,
    images,
    samples,
    notifications,
    categories,
  } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;
  const [confirmClearOpen, setConfirmClearOpen] = useState(false);

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
          {t.nav.settings}
        </h1>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {lang === 'ar'
            ? 'خصص اللغة والمظهر وحدود دقة التعرف وإدارة البيانات المحلية.'
            : 'Configure language, theme, recognition thresholds, privacy shield, and local storage.'}
        </p>
      </div>

      {/* Appearance & Language */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
          {lang === 'ar' ? 'اللغة والمظهر' : 'Language & Appearance'}
        </h2>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <span className="text-sm text-slate-600 dark:text-slate-300">
            {lang === 'ar' ? 'لغة الواجهة (مع دعم RTL)' : 'Interface Language (RTL supported)'}
          </span>
          <div className="inline-flex rounded-xl border border-slate-200 bg-slate-100 p-1 dark:border-slate-700 dark:bg-slate-800">
            <button
              type="button"
              onClick={() => setLanguage('en')}
              className={`min-h-[34px] rounded-lg px-3 text-xs font-medium ${
                lang === 'en' ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-900 dark:text-white' : 'text-slate-600 dark:text-slate-300'
              }`}
            >
              English
            </button>
            <button
              type="button"
              onClick={() => setLanguage('ar')}
              className={`min-h-[34px] rounded-lg px-3 text-xs font-medium ${
                lang === 'ar' ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-900 dark:text-white' : 'text-slate-600 dark:text-slate-300'
              }`}
            >
              العربية
            </button>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4 dark:border-slate-800">
          <span className="text-sm text-slate-600 dark:text-slate-300">
            {lang === 'ar' ? 'المظهر' : 'Theme'}
          </span>
          <div className="inline-flex rounded-xl border border-slate-200 bg-slate-100 p-1 dark:border-slate-700 dark:bg-slate-800">
            <button
              type="button"
              onClick={() => setTheme('light')}
              className={`min-h-[34px] rounded-lg px-3 text-xs font-medium ${
                settings.theme === 'light'
                  ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-900 dark:text-white'
                  : 'text-slate-600 dark:text-slate-300'
              }`}
            >
              {t.common.lightMode}
            </button>
            <button
              type="button"
              onClick={() => setTheme('dark')}
              className={`min-h-[34px] rounded-lg px-3 text-xs font-medium ${
                settings.theme === 'dark'
                  ? 'bg-white text-slate-900 shadow-xs dark:bg-slate-900 dark:text-white'
                  : 'text-slate-600 dark:text-slate-300'
              }`}
            >
              {t.common.darkMode}
            </button>
          </div>
        </div>
      </section>

      {/* Recognition & Privacy */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
          {lang === 'ar' ? 'إعدادات التعرف والخصوصية' : 'Recognition & Privacy'}
        </h2>
        <div>
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'الحد الافتراضي للتصنيف التلقائي' : 'Default Auto-Match Threshold'}
            </span>
            <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
              {formatPercent(settings.defaultThreshold)}
            </span>
          </div>
          <input
            type="range"
            min={0.55}
            max={0.95}
            step={0.01}
            value={settings.defaultThreshold}
            onChange={(e) => updateSettings({ defaultThreshold: Number.parseFloat(e.target.value) })}
            className="mt-2 h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-slate-200 accent-blue-700 dark:bg-slate-700"
          />
        </div>

        <div>
          <div className="flex items-center justify-between text-xs">
            <span className="text-slate-600 dark:text-slate-300">
              {lang === 'ar' ? 'حد قائمة المراجعة' : 'Needs Review Floor Threshold'}
            </span>
            <span className="font-mono font-semibold tabular-nums text-slate-900 dark:text-white">
              {formatPercent(settings.reviewFloorThreshold)}
            </span>
          </div>
          <input
            type="range"
            min={0.35}
            max={Math.min(0.85, settings.defaultThreshold - 0.05)}
            step={0.01}
            value={settings.reviewFloorThreshold}
            onChange={(e) => updateSettings({ reviewFloorThreshold: Number.parseFloat(e.target.value) })}
            className="mt-2 h-1.5 w-full cursor-pointer appearance-none rounded-lg bg-slate-200 accent-blue-700 dark:bg-slate-700"
          />
        </div>

        <label className="flex items-center justify-between gap-4 border-t border-slate-100 pt-4 dark:border-slate-800">
          <div>
            <p className="text-sm font-medium text-slate-900 dark:text-white">
              {lang === 'ar' ? 'درع حجب رموز OTP وكلمات المرور' : 'OTP / PIN / Password Privacy Shield'}
            </p>
            <p className="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
              {lang === 'ar'
                ? 'يرفض تلقائياً حفظ أي رسالة تحتوي رمز تحقق مؤقت أو رقم سري أو CVV.'
                : 'Automatically blocks saving any notification containing OTPs, PINs, passwords, or CVVs.'}
            </p>
          </div>
          <input
            type="checkbox"
            checked={settings.blockOtpStorage}
            onChange={(e) => updateSettings({ blockOtpStorage: e.target.checked })}
            className="h-5 w-5 shrink-0 rounded accent-blue-700"
          />
        </label>
      </section>

      {/* Data Management */}
      <section className="space-y-4 rounded-2xl border border-slate-200 bg-white p-5 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
          {lang === 'ar' ? 'إدارة البيانات المحلية (IndexedDB)' : 'Local Data Management (IndexedDB)'}
        </h2>
        <p className="text-xs text-slate-500 dark:text-slate-400">
          {categories.length} {lang === 'ar' ? 'تصنيف' : 'categories'} · {samples.length}{' '}
          {lang === 'ar' ? 'عينة مرجعية' : 'samples'} · {images.length}{' '}
          {lang === 'ar' ? 'صورة مفهرسة' : 'indexed images'} · {notifications.length}{' '}
          {lang === 'ar' ? 'إشعار بنكي' : 'notifications'}
        </p>

        <div className="flex flex-wrap gap-3">
          <button
            type="button"
            disabled={isLoadingDemo}
            onClick={() => void loadDemoWorkspace()}
            className="min-h-[40px] rounded-lg border border-slate-200 bg-white px-4 text-sm font-medium text-slate-700 hover:bg-slate-50 disabled:opacity-60 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200"
          >
            {isLoadingDemo ? t.common.loadingDemo : t.common.loadDemo}
          </button>
          <button
            type="button"
            onClick={() => setConfirmClearOpen(true)}
            className="inline-flex min-h-[40px] items-center gap-2 rounded-lg bg-red-600 px-4 text-sm font-medium text-white hover:bg-red-700"
          >
            <Trash2 className="h-4 w-4" />
            {t.common.clearAllData}
          </button>
        </div>
      </section>

      <ConfirmDialog
        open={confirmClearOpen}
        destructive
        title={lang === 'ar' ? 'مسح جميع البيانات المحلية؟' : 'Clear all local data?'}
        description={
          lang === 'ar'
            ? 'سيتم حذف جميع التصنيفات والعينات المرجعية وفهرس الصور والإشعارات وسجل الفحص نهائياً من المتصفح.'
            : 'All categories, reference samples, indexed images, banking notifications, saved filters, and scan history will be permanently wiped from IndexedDB.'
        }
        confirmLabel={t.common.clearAllData}
        cancelLabel={t.common.cancel}
        onConfirm={() => {
          void clearAllData();
          setConfirmClearOpen(false);
        }}
        onCancel={() => setConfirmClearOpen(false)}
      />
    </div>
  );
};
