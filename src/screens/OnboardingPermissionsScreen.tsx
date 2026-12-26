import React from 'react';
import { ArrowRight, Bell, Camera, FolderSearch, ShieldCheck, Trash2 } from 'lucide-react';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';
import { isLocalTextDetectorAvailable } from '../services/visionEngine';

export const OnboardingScreen: React.FC = () => {
  const { settings, updateSettings, setActiveScreen, loadDemoWorkspace, isLoadingDemo } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;

  const steps = [
    {
      num: '01',
      title: lang === 'ar' ? 'أضف قالباً مرجعياً' : 'Register Reference Templates',
      desc:
        lang === 'ar'
          ? 'ارفع عينة أو أكثر من المعرض أو التقطها بالكاميرا لكل نوع صور تريد تنظيمه.'
          : 'Upload one or multiple sample images (or capture with camera) for each category you want to recognize.',
      actionLabel: t.nav.addTemplate,
      screen: 'add-template' as const,
    },
    {
      num: '02',
      title: lang === 'ar' ? 'استورد صور المعرض للفحص المحلي' : 'Scan Gallery Images Locally',
      desc:
        lang === 'ar'
          ? 'يستخرج المحرك خصائص الألوان والحواف (HOG) والبصمة الإدراكية (dHash) ويطابق الصور المقصوصة أو المضغوطة دون رفعها لأي خادم.'
          : 'Extracts color histograms, mini-HOG edge structure, and perceptual hashes locally to match cropped, resized, or compressed images offline.',
      actionLabel: t.nav.imageLibrary,
      screen: 'images' as const,
    },
    {
      num: '03',
      title: lang === 'ar' ? 'نظم الإشعارات البنكية بالعربية والإنجليزية' : 'Organize Banking Notifications',
      desc:
        lang === 'ar'
          ? 'الصق إشعاراً أو مجموعة إشعارات لتحليل البنك والمبلغ والعملة والمرجع مع حجب رموز التحقق OTP تلقائياً.'
          : 'Paste single or batch Arabic and English bank alerts to extract amounts, currencies, and references while blocking OTPs and PINs.',
      actionLabel: t.nav.notifications,
      screen: 'notifications' as const,
    },
  ];

  return (
    <div className="mx-auto max-w-3xl space-y-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl dark:text-white">
          {t.nav.onboarding}
        </h1>
        <p className="mt-2 text-sm leading-relaxed text-slate-600 dark:text-slate-400">
          {t.common.platformNote}
        </p>
      </div>

      <div className="divide-y divide-slate-200 overflow-hidden rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
        {steps.map((s) => (
          <div key={s.num} className="flex flex-col justify-between gap-4 p-6 sm:flex-row sm:items-center">
            <div className="space-y-1">
              <p className="font-mono text-xs font-semibold text-blue-700 dark:text-blue-400">
                {s.num}
              </p>
              <h2 className="text-base font-semibold text-slate-900 dark:text-white">
                {s.title}
              </h2>
              <p className="max-w-xl text-sm leading-relaxed text-slate-600 dark:text-slate-300">
                {s.desc}
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                updateSettings({ onboardingCompleted: true });
                setActiveScreen(s.screen);
              }}
              className="inline-flex min-h-[40px] shrink-0 items-center gap-1.5 rounded-lg border border-slate-200 px-4 text-xs font-medium text-slate-800 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:text-slate-100 dark:hover:bg-slate-800"
            >
              {s.actionLabel}
              <ArrowRight className="h-3.5 w-3.5 rtl:rotate-180" />
            </button>
          </div>
        ))}
      </div>

      {/* Android Architecture Reference Summary */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 dark:border-slate-800 dark:bg-slate-900">
        <h2 className="text-base font-semibold text-slate-900 dark:text-white">
          {lang === 'ar'
            ? 'مقارنة بنية المتصفح مع تطبيق أندرويد الأصلي'
            : 'Web Workspace vs. Native Android Architecture'}
        </h2>
        <div className="mt-4 grid grid-cols-1 gap-4 text-xs text-slate-600 sm:grid-cols-2 dark:text-slate-300">
          <div className="space-y-1.5">
            <p className="font-semibold text-slate-900 dark:text-white">
              {lang === 'ar' ? 'متاح الآن محلياً في المتصفح' : 'Live in This Web Workspace'}
            </p>
            <p>IndexedDB offline storage & schema versioning</p>
            <p>Canvas HOG + spatial color + dHash multi-crop matching</p>
            <p>SHA-256 duplicate prevention & incremental index</p>
            <p>Arabic & English banking notification parser + OTP shield</p>
            <p>Bulk selection, Recycle Bin undo, safe UTF-8 CSV export</p>
          </div>
          <div className="space-y-1.5">
            <p className="font-semibold text-slate-900 dark:text-white">
              {lang === 'ar' ? 'يتطلب Android Studio (APK أصلي)' : 'Requires Native Android Studio (APK)'}
            </p>
            <p>NotificationListenerService (live background interception)</p>
            <p>MediaStore & scoped storage deletion consent prompts</p>
            <p>WorkManager periodic background gallery scanning</p>
            <p>Room Database + SQLCipher hardware-backed encryption</p>
            <p>ML Kit Text Recognition (Arabic/Latin) + TFLite MobileNetV3</p>
          </div>
        </div>

        <div className="mt-6 flex flex-wrap gap-3">
          <button
            type="button"
            disabled={isLoadingDemo}
            onClick={() => {
              void loadDemoWorkspace();
              setActiveScreen('dashboard');
            }}
            className="min-h-[42px] rounded-lg bg-blue-700 px-5 text-sm font-medium text-white hover:bg-blue-800 disabled:opacity-60 dark:bg-blue-600"
          >
            {isLoadingDemo ? t.common.loadingDemo : t.common.loadDemo}
          </button>
          <button
            type="button"
            onClick={() => setActiveScreen('dashboard')}
            className="min-h-[42px] rounded-lg border border-slate-200 px-4 text-sm font-medium text-slate-700 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-200"
          >
            {t.nav.dashboard}
          </button>
        </div>
      </section>
    </div>
  );
};

export const PermissionsScreen: React.FC = () => {
  const { settings } = useApp();
  const t = getTranslations(settings.language);
  const lang = settings.language;
  const textDetectorSupported = isLocalTextDetectorAvailable();

  const items = [
    {
      icon: FolderSearch,
      title: lang === 'ar' ? 'الوصول إلى الصور والملفات' : 'Photo & Gallery Access',
      state: lang === 'ar' ? 'عند اختيار الملفات يدوياً' : 'On-demand via File Picker',
      desc:
        lang === 'ar'
          ? 'يصل التطبيق فقط للصور التي تختارها صراحةً، وتُحفظ بصماتها البصرية محلياً داخل IndexedDB.'
          : 'Only files you explicitly select are processed locally. Original device gallery photos are never uploaded or altered.',
    },
    {
      icon: Camera,
      title: lang === 'ar' ? 'الوصول إلى الكاميرا' : 'Camera Access',
      state: lang === 'ar' ? 'عند الطلب فقط' : 'Requested on capture',
      desc:
        lang === 'ar'
          ? 'تُستخدم الكاميرا حصرياً لالتقاط عينات مرجعية جديدة داخل شاشة إضافة القالب.'
          : 'Camera permission is requested solely when you click Capture with Camera inside Add Template.',
    },
    {
      icon: Bell,
      title: lang === 'ar' ? 'الوصول إلى الإشعارات البنكية' : 'Banking Notification Access',
      state: lang === 'ar' ? 'استيراد يدوي في المتصفح' : 'Manual paste/import (Web)',
      desc:
        lang === 'ar'
          ? 'في بيئة الويب لا يمكن اعتراض إشعارات النظام تلقائياً. في نسخة أندرويد يُستخدم NotificationListenerService بموافقة المستخدم الصريحة.'
          : 'Web browsers cannot read OS notifications. On Android, this maps to NotificationListenerService enabled explicitly by the user in System Settings.',
    },
    {
      icon: Trash2,
      title: lang === 'ar' ? 'صلاحية حذف الوسائط' : 'Media Deletion Safety',
      state: lang === 'ar' ? 'حذف من الفهرس فقط' : 'Index-only in browser',
      desc:
        lang === 'ar'
          ? 'حذف الصور في التطبيق يزيلها من الفهرس المحلي فقط مع نافذة تأكيد وسلة محذوفات للتراجع.'
          : 'Deleting images removes only the indexed entry inside VaultLens, with confirmation dialogs and Undo via Recycle Bin.',
    },
    {
      icon: ShieldCheck,
      title: lang === 'ar' ? 'التعرف المحلي على النصوص (OCR)' : 'On-Device OCR Capability',
      state: textDetectorSupported
        ? lang === 'ar'
          ? 'مدعوم محلياً (TextDetector)'
          : 'Available (Browser TextDetector)'
        : lang === 'ar'
          ? 'غير مدعوم في هذا المتصفح (متاح الوسم اليدوي)'
          : 'Unavailable in this browser (manual tags supported)',
      desc:
        lang === 'ar'
          ? 'لا تُرسل أي صورة لخدمات OCR سحابية؛ يُستخدم محرك الجهاز المحلي إن كان مدعوماً.'
          : 'Zero cloud OCR requests are made. VaultLens checks for the browser-native TextDetector API and lets you tag searchable text locally.',
    },
  ];

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-white">
          {t.nav.permissions}
        </h1>
        <p className="mt-1 text-sm text-slate-600 dark:text-slate-400">
          {lang === 'ar'
            ? 'لا يطلب التطبيق صلاحيات غير ضرورية، ولا يجمع كلمات المرور أو رموز OTP أبداً.'
            : 'Least-privilege privacy model. VaultLens never collects passwords, PINs, CVVs, or OTP codes.'}
        </p>
      </div>

      <div className="divide-y divide-slate-100 rounded-2xl border border-slate-200 bg-white dark:divide-slate-800 dark:border-slate-800 dark:bg-slate-900">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <div key={item.title} className="flex items-start gap-4 p-5">
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-slate-100 text-slate-700 dark:bg-slate-800 dark:text-slate-200">
                <Icon className="h-5 w-5" />
              </span>
              <div className="min-w-0 flex-1">
                <div className="flex flex-wrap items-baseline justify-between gap-2">
                  <h2 className="text-sm font-semibold text-slate-900 dark:text-white">
                    {item.title}
                  </h2>
                  <span className="text-xs font-medium text-blue-700 dark:text-blue-400">
                    {item.state}
                  </span>
                </div>
                <p className="mt-1 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
                  {item.desc}
                </p>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
};
