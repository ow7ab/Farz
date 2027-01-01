import React, { useState } from 'react';
import {
  Bell,
  Building2,
  FolderKanban,
  History,
  Home,
  Image as ImageIcon,
  Languages,
  Menu,
  Moon,
  PlusSquare,
  ScanSearch,
  Search,
  Settings,
  ShieldCheck,
  Sparkles,
  Sun,
  Trash2,
  X,
} from 'lucide-react';
import type { ScreenId } from '../types/models';
import { useApp } from '../context/AppContext';
import { getTranslations } from '../i18n/translations';

interface NavGroup {
  labelKey: 'overview' | 'images' | 'banking' | 'tools' | 'system';
  items: Array<{
    id: ScreenId;
    labelKey: keyof ReturnType<typeof getTranslations>['nav'];
    icon: React.ComponentType<{ className?: string }>;
    badgeCount?: number;
  }>;
}

export const AppShell: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const {
    activeScreen,
    setActiveScreen,
    settings,
    setLanguage,
    setTheme,
    images,
    notifications,
    trashedImages,
    trashedNotifications,
    scanProgress,
  } = useApp();
  const t = getTranslations(settings.language);
  const [moreOpen, setMoreOpen] = useState(false);

  const reviewImagesCount = images.filter((i) => i.matchStatus === 'needs_review').length;
  const reviewNotifsCount = notifications.filter((n) => n.status === 'needs_review').length;
  const trashCount = trashedImages.length + trashedNotifications.length;

  const navGroups: NavGroup[] = [
    {
      labelKey: 'overview',
      items: [{ id: 'dashboard', labelKey: 'dashboard', icon: Home }],
    },
    {
      labelKey: 'images',
      items: [
        { id: 'images', labelKey: 'imageLibrary', icon: ImageIcon },
        { id: 'categories', labelKey: 'categories', icon: FolderKanban },
        { id: 'add-template', labelKey: 'addTemplate', icon: PlusSquare },
        {
          id: 'recognition-results',
          labelKey: 'recognitionResults',
          icon: ScanSearch,
          badgeCount: reviewImagesCount || undefined,
        },
      ],
    },
    {
      labelKey: 'banking',
      items: [
        {
          id: 'notifications',
          labelKey: 'notifications',
          icon: Bell,
          badgeCount: reviewNotifsCount || undefined,
        },
        { id: 'bank-details', labelKey: 'bankDetails', icon: Building2 },
      ],
    },
    {
      labelKey: 'tools',
      items: [
        { id: 'search', labelKey: 'search', icon: Search },
        { id: 'scan-history', labelKey: 'scanHistory', icon: History },
        {
          id: 'recycle-bin',
          labelKey: 'recycleBin',
          icon: Trash2,
          badgeCount: trashCount || undefined,
        },
      ],
    },
    {
      labelKey: 'system',
      items: [
        { id: 'onboarding', labelKey: 'onboarding', icon: Sparkles },
        { id: 'permissions', labelKey: 'permissions', icon: ShieldCheck },
        { id: 'settings', labelKey: 'settings', icon: Settings },
      ],
    },
  ];

  const navigate = (screen: ScreenId) => {
    setActiveScreen(screen);
    setMoreOpen(false);
    window.scrollTo({ top: 0, behavior: 'auto' });
  };

  const isActive = (id: ScreenId) => {
    if (id === 'notifications' && activeScreen === 'transaction-details') return true;
    return activeScreen === id;
  };

  return (
    <div className="min-h-screen bg-[#F6F7F9] text-slate-900 dark:bg-[#0B0F17] dark:text-slate-100">
      {/* Desktop Sidebar */}
      <aside className="fixed inset-y-0 start-0 z-30 hidden w-64 flex-col border-e border-slate-200 bg-white lg:flex dark:border-slate-800 dark:bg-[#0F141F]">
        <div className="flex h-16 shrink-0 items-center justify-between border-b border-slate-100 px-5 dark:border-slate-800/80">
          <button
            type="button"
            onClick={() => navigate('dashboard')}
            className="text-lg font-bold tracking-tight text-slate-900 whitespace-nowrap dark:text-white"
          >
            {t.brand}
          </button>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-4" aria-label="Primary navigation">
          {navGroups.map((group) => (
            <div key={group.labelKey} className="mb-5 last:mb-0">
              <div className="mb-1.5 px-3 text-[11px] font-medium text-slate-400 dark:text-slate-500">
                {t.nav[group.labelKey]}
              </div>
              <ul className="space-y-0.5">
                {group.items.map((item) => {
                  const Icon = item.icon;
                  const active = isActive(item.id);
                  return (
                    <li key={item.id}>
                      <button
                        type="button"
                        onClick={() => navigate(item.id)}
                        className={`flex min-h-[40px] w-full items-center justify-between gap-2.5 rounded-lg px-3 py-2 text-sm font-medium transition-colors whitespace-nowrap ${
                          active
                            ? 'bg-blue-50 text-blue-700 dark:bg-blue-950/60 dark:text-blue-400'
                            : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900 dark:text-slate-400 dark:hover:bg-slate-800/70 dark:hover:text-slate-100'
                        }`}
                      >
                        <span className="flex min-w-0 items-center gap-2.5">
                          <Icon className="h-[18px] w-[18px] shrink-0" />
                          <span className="truncate">{t.nav[item.labelKey]}</span>
                        </span>
                        {item.badgeCount !== undefined && (
                          <span className="font-mono text-xs tabular-nums text-slate-500 dark:text-slate-400">
                            {item.badgeCount}
                          </span>
                        )}
                      </button>
                    </li>
                  );
                })}
              </ul>
            </div>
          ))}
        </nav>

        <div className="shrink-0 border-t border-slate-100 p-3 dark:border-slate-800/80">
          <div className="grid grid-cols-2 gap-1.5">
            <button
              type="button"
              onClick={() => setLanguage(settings.language === 'en' ? 'ar' : 'en')}
              className="flex min-h-[38px] items-center justify-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2 text-xs font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              <Languages className="h-3.5 w-3.5" />
              {settings.language === 'en' ? 'العربية' : 'English'}
            </button>
            <button
              type="button"
              onClick={() => setTheme(settings.theme === 'light' ? 'dark' : 'light')}
              className="flex min-h-[38px] items-center justify-center gap-1.5 rounded-lg border border-slate-200 bg-white px-2 text-xs font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap dark:border-slate-700 dark:bg-slate-900 dark:text-slate-200 dark:hover:bg-slate-800"
            >
              {settings.theme === 'light' ? (
                <>
                  <Moon className="h-3.5 w-3.5" />
                  {t.common.darkMode}
                </>
              ) : (
                <>
                  <Sun className="h-3.5 w-3.5" />
                  {t.common.lightMode}
                </>
              )}
            </button>
          </div>
        </div>
      </aside>

      {/* Mobile Compact Top Bar (<= 52px) */}
      <header className="sticky top-0 z-30 flex h-[52px] items-center justify-between border-b border-slate-200 bg-white/95 px-4 backdrop-blur-md lg:hidden dark:border-slate-800 dark:bg-[#0F141F]/95">
        <button
          type="button"
          onClick={() => navigate('dashboard')}
          className="text-base font-bold tracking-tight text-slate-900 whitespace-nowrap dark:text-white"
        >
          {t.brand}
        </button>
        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={() => setLanguage(settings.language === 'en' ? 'ar' : 'en')}
            className="flex h-10 min-w-[44px] items-center justify-center rounded-lg px-2 text-xs font-semibold text-slate-700 hover:bg-slate-100 dark:text-slate-200 dark:hover:bg-slate-800"
            aria-label="Toggle language"
          >
            {settings.language === 'en' ? 'AR' : 'EN'}
          </button>
          <button
            type="button"
            onClick={() => setTheme(settings.theme === 'light' ? 'dark' : 'light')}
            className="flex h-10 w-10 items-center justify-center rounded-lg text-slate-700 hover:bg-slate-100 dark:text-slate-200 dark:hover:bg-slate-800"
            aria-label="Toggle theme"
          >
            {settings.theme === 'light' ? <Moon className="h-4 w-4" /> : <Sun className="h-4 w-4" />}
          </button>
        </div>
      </header>

      {/* Main Content Canvas */}
      <main className="min-h-screen pb-20 lg:ps-64 lg:pb-10">
        {scanProgress.active && (
          <div className="border-b border-blue-200 bg-blue-50 px-4 py-2.5 text-xs text-blue-900 lg:px-8 dark:border-blue-900/60 dark:bg-blue-950/50 dark:text-blue-200">
            <div className="mx-auto flex max-w-6xl items-center justify-between gap-4">
              <span className="truncate font-medium">
                {settings.language === 'ar' ? 'جارٍ الفحص:' : 'Scanning:'} {scanProgress.currentFile}
              </span>
              <span className="shrink-0 font-mono tabular-nums">
                {scanProgress.processed} / {scanProgress.total}
              </span>
            </div>
            <div className="mx-auto mt-1.5 h-1 max-w-6xl overflow-hidden rounded-full bg-blue-200 dark:bg-blue-900">
              <div
                className="h-full rounded-full bg-blue-700 transition-all duration-150 dark:bg-blue-400"
                style={{
                  width: `${Math.round((scanProgress.processed / Math.max(1, scanProgress.total)) * 100)}%`,
                }}
              />
            </div>
          </div>
        )}

        <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          {children}
        </div>
      </main>

      {/* Mobile Bottom Tab Bar (56px height) */}
      <nav
        className="fixed inset-x-0 bottom-0 z-40 grid h-14 grid-cols-5 items-center border-t border-slate-200 bg-white/95 backdrop-blur-md pb-safe lg:hidden dark:border-slate-800 dark:bg-[#0F141F]/95"
        aria-label="Mobile navigation"
      >
        {[
          { id: 'dashboard' as ScreenId, label: t.nav.dashboard, icon: Home },
          { id: 'images' as ScreenId, label: t.nav.images, icon: ImageIcon },
          { id: 'notifications' as ScreenId, label: t.nav.banking, icon: Bell },
          { id: 'search' as ScreenId, label: t.nav.search, icon: Search },
        ].map((tab) => {
          const Icon = tab.icon;
          const active = isActive(tab.id);
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => navigate(tab.id)}
              className={`flex h-full min-h-[44px] flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
                active
                  ? 'text-blue-700 dark:text-blue-400'
                  : 'text-slate-500 dark:text-slate-400'
              }`}
            >
              <Icon className="h-5 w-5" />
              <span className="max-w-full truncate px-1">{tab.label}</span>
            </button>
          );
        })}
        <button
          type="button"
          onClick={() => setMoreOpen(true)}
          className={`flex h-full min-h-[44px] flex-col items-center justify-center gap-0.5 text-[10px] font-medium transition-colors ${
            moreOpen || !(['dashboard', 'images', 'notifications', 'search'] as ScreenId[]).includes(activeScreen)
              ? 'text-blue-700 dark:text-blue-400'
              : 'text-slate-500 dark:text-slate-400'
          }`}
        >
          <Menu className="h-5 w-5" />
          <span>{t.nav.more}</span>
        </button>
      </nav>

      {/* Mobile More Bottom Sheet (secondary screens only — no duplicate primary tabs) */}
      {moreOpen && (
        <div
          className="fixed inset-0 z-50 flex items-end bg-black/50 backdrop-blur-xs lg:hidden"
          onClick={() => setMoreOpen(false)}
        >
          <div
            className="max-h-[82vh] w-full overflow-y-auto rounded-t-3xl border-t border-slate-200 bg-white p-5 pb-safe dark:border-slate-800 dark:bg-slate-900"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="mx-auto mb-3 h-1.5 w-10 rounded-full bg-slate-300 dark:bg-slate-700" />
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                {t.nav.more}
              </h2>
              <button
                type="button"
                onClick={() => setMoreOpen(false)}
                className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                aria-label={t.common.close}
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <div className="grid grid-cols-2 gap-2">
              {navGroups
                .flatMap((g) => g.items)
                .filter(
                  (item) =>
                    !(
                      ['dashboard', 'images', 'notifications', 'search'] as ScreenId[]
                    ).includes(item.id)
                )
                .map((item) => {
                  const Icon = item.icon;
                  const active = isActive(item.id);
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => navigate(item.id)}
                      className={`flex min-h-[48px] items-center justify-between gap-2 rounded-xl border px-3 py-2.5 text-sm font-medium ${
                        active
                          ? 'border-blue-200 bg-blue-50 text-blue-700 dark:border-blue-900 dark:bg-blue-950/60 dark:text-blue-300'
                          : 'border-slate-200 bg-white text-slate-700 dark:border-slate-800 dark:bg-slate-900 dark:text-slate-200'
                      }`}
                    >
                      <span className="flex min-w-0 items-center gap-2">
                        <Icon className="h-4 w-4 shrink-0" />
                        <span className="truncate">{t.nav[item.labelKey]}</span>
                      </span>
                      {item.badgeCount !== undefined && (
                        <span className="font-mono text-xs tabular-nums text-slate-500">
                          {item.badgeCount}
                        </span>
                      )}
                    </button>
                  );
                })}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
