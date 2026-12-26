import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type {
  AppSettings,
  BankAppRule,
  BankingNotification,
  ImageCategory,
  IndexedImage,
  Language,
  RecognitionSample,
  SavedFilter,
  ScanHistoryEntry,
  ScreenId,
  ThemeMode,
} from '../types/models';
import { localDb } from '../services/database';
import { analyzeImageFile, classifyImageEmbedding } from '../services/visionEngine';
import { DEFAULT_BANK_RULES, parseBankingNotification } from '../services/notificationParser';
import { buildDemoWorkspace } from '../services/samplePack';
import { generateId } from '../utils/format';

const SETTINGS_KEY = 'vaultlens_settings_v1';

const DEFAULT_SETTINGS: AppSettings = {
  language: 'en',
  theme: 'light',
  defaultThreshold: 0.72,
  reviewFloorThreshold: 0.56,
  onboardingCompleted: false,
  backgroundScanEnabled: false,
  cameraPermissionGranted: false,
  galleryAccessNoteAccepted: false,
  notificationAccessNoteAccepted: false,
  lastScanAt: null,
  blockOtpStorage: true,
};

function loadSettings(): AppSettings {
  try {
    const raw = localStorage.getItem(SETTINGS_KEY);
    if (!raw) return DEFAULT_SETTINGS;
    const parsed = JSON.parse(raw) as Partial<AppSettings>;
    return { ...DEFAULT_SETTINGS, ...parsed };
  } catch {
    return DEFAULT_SETTINGS;
  }
}

export interface ToastMessage {
  id: string;
  message: string;
  tone: 'info' | 'success' | 'warning' | 'error';
  undoAction?: () => void;
}

export interface ScanProgressState {
  active: boolean;
  total: number;
  processed: number;
  currentFile: string;
  duplicates: number;
}

interface AppContextValue {
  ready: boolean;
  activeScreen: ScreenId;
  setActiveScreen: (screen: ScreenId) => void;
  selectedBankName: string | null;
  setSelectedBankName: (name: string | null) => void;
  selectedNotificationId: string | null;
  setSelectedNotificationId: (id: string | null) => void;
  selectedCategoryFilter: string;
  setSelectedCategoryFilter: (catId: string) => void;

  settings: AppSettings;
  updateSettings: (patch: Partial<AppSettings>) => void;
  setLanguage: (lang: Language) => void;
  setTheme: (theme: ThemeMode) => void;

  categories: ImageCategory[];
  samples: RecognitionSample[];
  images: IndexedImage[];
  trashedImages: IndexedImage[];
  notifications: BankingNotification[];
  trashedNotifications: BankingNotification[];
  bankRules: BankAppRule[];
  savedFilters: SavedFilter[];
  scanHistory: ScanHistoryEntry[];

  scanProgress: ScanProgressState;
  isLoadingDemo: boolean;
  toasts: ToastMessage[];
  dismissToast: (id: string) => void;
  pushToast: (message: string, tone?: ToastMessage['tone'], undoAction?: () => void) => void;

  // Image & Category operations
  createCategoryWithSamples: (
    name: string,
    description: string,
    color: string,
    threshold: number,
    files: Array<{ file: File | Blob; fileName: string; ocrText?: string }>,
  ) => Promise<ImageCategory | null>;
  addSamplesToCategory: (
    categoryId: string,
    files: Array<{ file: File | Blob; fileName: string; ocrText?: string }>,
  ) => Promise<number>;
  updateCategory: (category: ImageCategory) => Promise<void>;
  deleteCategory: (categoryId: string) => Promise<void>;
  deleteSample: (sampleId: string) => Promise<void>;
  importGalleryFiles: (files: FileList | File[], source?: 'upload' | 'camera') => Promise<{
    added: number;
    duplicates: number;
  }>;
  rescanAllImages: () => Promise<void>;
  reassignImageCategory: (imageId: string, categoryId: string | null) => Promise<void>;
  updateImageOcrText: (imageId: string, ocrText: string) => Promise<void>;
  softDeleteImages: (ids: string[]) => Promise<void>;
  restoreImages: (ids: string[]) => Promise<void>;
  permanentlyDeleteImages: (ids: string[]) => Promise<void>;

  // Banking Notification operations
  importNotificationText: (
    rawBatch: string,
    overrideBankRuleId?: string,
  ) => Promise<{ added: number; blocked: number; needsReview: number }>;
  updateNotification: (item: BankingNotification) => Promise<void>;
  softDeleteNotifications: (ids: string[]) => Promise<void>;
  restoreNotifications: (ids: string[]) => Promise<void>;
  permanentlyDeleteNotifications: (ids: string[]) => Promise<void>;

  // Bank rules & saved filters
  upsertBankRule: (rule: BankAppRule) => Promise<void>;
  deleteBankRule: (id: string) => Promise<void>;
  addSavedFilter: (filter: Omit<SavedFilter, 'id' | 'createdAt'>) => Promise<void>;
  deleteSavedFilter: (id: string) => Promise<void>;

  // Demo & maintenance
  loadDemoWorkspace: () => Promise<void>;
  clearAllData: () => Promise<void>;
}

const AppContext = createContext<AppContextValue | null>(null);

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [ready, setReady] = useState(false);
  const [activeScreen, setActiveScreen] = useState<ScreenId>('dashboard');
  const [selectedBankName, setSelectedBankName] = useState<string | null>(null);
  const [selectedNotificationId, setSelectedNotificationId] = useState<string | null>(null);
  const [selectedCategoryFilter, setSelectedCategoryFilter] = useState<string>('all');

  const [settings, setSettings] = useState<AppSettings>(() => loadSettings());

  const [categories, setCategories] = useState<ImageCategory[]>([]);
  const [samples, setSamples] = useState<RecognitionSample[]>([]);
  const [allImages, setAllImages] = useState<IndexedImage[]>([]);
  const [allNotifications, setAllNotifications] = useState<BankingNotification[]>([]);
  const [bankRules, setBankRules] = useState<BankAppRule[]>(DEFAULT_BANK_RULES);
  const [savedFilters, setSavedFilters] = useState<SavedFilter[]>([]);
  const [scanHistory, setScanHistory] = useState<ScanHistoryEntry[]>([]);

  const [scanProgress, setScanProgress] = useState<ScanProgressState>({
    active: false,
    total: 0,
    processed: 0,
    currentFile: '',
    duplicates: 0,
  });
  const [isLoadingDemo, setIsLoadingDemo] = useState(false);
  const [toasts, setToasts] = useState<ToastMessage[]>([]);
  const toastTimersRef = useRef<Map<string, number>>(new Map());

  const dismissToast = useCallback((id: string) => {
    const timer = toastTimersRef.current.get(id);
    if (timer) {
      window.clearTimeout(timer);
      toastTimersRef.current.delete(id);
    }
    setToasts((prev) => prev.filter((t) => t.id !== id));
  }, []);

  const pushToast = useCallback(
    (message: string, tone: ToastMessage['tone'] = 'info', undoAction?: () => void) => {
      const id = generateId('tst');
      setToasts((prev) => [...prev.slice(-3), { id, message, tone, undoAction }]);
      const timer = window.setTimeout(() => {
        dismissToast(id);
      }, undoAction ? 6500 : 4000);
      toastTimersRef.current.set(id, timer);
    },
    [dismissToast],
  );

  // Sync theme and RTL direction onto <html>
  useEffect(() => {
    const root = document.documentElement;
    root.lang = settings.language;
    root.dir = settings.language === 'ar' ? 'rtl' : 'ltr';
    if (settings.theme === 'dark') {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
    try {
      localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings));
    } catch {
      // Ignore storage quota exceptions cleanly
    }
  }, [settings]);

  // Initial load from IndexedDB
  useEffect(() => {
    let mounted = true;
    localDb
      .loadAll()
      .then(async (state) => {
        if (!mounted) return;
        setCategories(state.categories.sort((a, b) => b.updatedAt - a.updatedAt));
        setSamples(state.samples.sort((a, b) => b.addedAt - a.addedAt));
        setAllImages(state.images.sort((a, b) => b.lastModified - a.lastModified));
        setAllNotifications(state.notifications.sort((a, b) => b.receivedAt - a.receivedAt));
        setSavedFilters(state.savedFilters.sort((a, b) => b.createdAt - a.createdAt));
        setScanHistory(state.scanHistory.sort((a, b) => b.startedAt - a.startedAt));

        if (state.bankRules.length > 0) {
          setBankRules(state.bankRules);
        } else {
          setBankRules(DEFAULT_BANK_RULES);
          await localDb.putBankRules(DEFAULT_BANK_RULES);
        }
        setReady(true);
      })
      .catch(() => {
        if (!mounted) return;
        setReady(true);
        pushToast('Local database unavailable. Changes may not persist across reloads.', 'error');
      });

    const timers = toastTimersRef.current;
    return () => {
      mounted = false;
      timers.forEach((t) => window.clearTimeout(t));
      timers.clear();
    };
  }, [pushToast]);

  const updateSettings = useCallback((patch: Partial<AppSettings>) => {
    setSettings((prev) => ({ ...prev, ...patch }));
  }, []);

  const setLanguage = useCallback((language: Language) => {
    setSettings((prev) => ({ ...prev, language }));
  }, []);

  const setTheme = useCallback((theme: ThemeMode) => {
    setSettings((prev) => ({ ...prev, theme }));
  }, []);

  const images = useMemo(() => allImages.filter((i) => !i.deletedAt), [allImages]);
  const trashedImages = useMemo(() => allImages.filter((i) => Boolean(i.deletedAt)), [allImages]);
  const notifications = useMemo(() => allNotifications.filter((n) => !n.deletedAt), [allNotifications]);
  const trashedNotifications = useMemo(
    () => allNotifications.filter((n) => Boolean(n.deletedAt)),
    [allNotifications],
  );

  // Helper to re-evaluate images against current templates
  const reclassifyList = useCallback(
    async (
      targetImages: IndexedImage[],
      targetCategories: ImageCategory[],
      targetSamples: RecognitionSample[],
      source: ScanHistoryEntry['source'],
    ) => {
      const startedAt = Date.now();
      let classifiedCount = 0;
      let needsReviewCount = 0;
      let unclassifiedCount = 0;

      const updated = targetImages.map((img) => {
        const res = classifyImageEmbedding(
          img.embedding,
          img.ocrText,
          targetCategories,
          targetSamples,
          settings.defaultThreshold,
          settings.reviewFloorThreshold,
        );
        if (res.matchStatus === 'classified') classifiedCount++;
        else if (res.matchStatus === 'needs_review') needsReviewCount++;
        else unclassifiedCount++;

        return {
          ...img,
          categoryId: res.categoryId,
          confidence: res.confidence,
          matchStatus: res.matchStatus,
          candidates: res.candidates,
        };
      });

      const completedAt = Date.now();
      const entry: ScanHistoryEntry = {
        id: generateId('scn'),
        startedAt,
        completedAt,
        scannedCount: updated.length,
        newCount: 0,
        duplicateCount: 0,
        classifiedCount,
        needsReviewCount,
        unclassifiedCount,
        source,
        durationMs: Math.max(5, completedAt - startedAt),
      };

      await Promise.all([localDb.putImages(updated), localDb.putScanHistory(entry)]);

      const updatedMap = new Map(updated.map((u) => [u.id, u]));
      setAllImages((prev) => prev.map((img) => updatedMap.get(img.id) ?? img));
      setScanHistory((prev) => [entry, ...prev]);
      updateSettings({ lastScanAt: completedAt });
      return entry;
    },
    [settings.defaultThreshold, settings.reviewFloorThreshold, updateSettings],
  );

  const createCategoryWithSamples = useCallback(
    async (
      name: string,
      description: string,
      color: string,
      threshold: number,
      files: Array<{ file: File | Blob; fileName: string; ocrText?: string }>,
    ): Promise<ImageCategory | null> => {
      if (!name.trim()) return null;
      const now = Date.now();
      const category: ImageCategory = {
        id: generateId('cat'),
        name: name.trim(),
        description: description.trim(),
        color,
        enabled: true,
        confidenceThreshold: Math.max(0.45, Math.min(0.95, threshold)),
        createdAt: now,
        updatedAt: now,
      };

      const newSamples: RecognitionSample[] = [];
      for (const item of files) {
        const analysis = await analyzeImageFile(item.file, item.fileName);
        newSamples.push({
          id: generateId('smp'),
          categoryId: category.id,
          fileName: item.fileName,
          mimeType: analysis.mimeType,
          sizeBytes: analysis.sizeBytes,
          width: analysis.width,
          height: analysis.height,
          dataUrl: analysis.dataUrl,
          thumbnailUrl: analysis.thumbnailUrl,
          contentHash: analysis.contentHash,
          embedding: analysis.embedding,
          ocrText: (item.ocrText || analysis.ocrText || '').trim(),
          addedAt: now,
        });
      }

      const nextCategories = [category, ...categories];
      const nextSamples = [...newSamples, ...samples];

      await Promise.all([localDb.putCategory(category), localDb.putSamples(newSamples)]);
      setCategories(nextCategories);
      setSamples(nextSamples);

      if (images.length > 0 && newSamples.length > 0) {
        await reclassifyList(images, nextCategories, nextSamples, 'rescan');
      }

      pushToast(
        settings.language === 'ar'
          ? `تم إنشاء التصنيف "${category.name}" بعدد ${newSamples.length} عينة`
          : `Category "${category.name}" created with ${newSamples.length} sample(s)`,
        'success',
      );
      return category;
    },
    [categories, images, pushToast, reclassifyList, samples, settings.language],
  );

  const addSamplesToCategory = useCallback(
    async (
      categoryId: string,
      files: Array<{ file: File | Blob; fileName: string; ocrText?: string }>,
    ): Promise<number> => {
      const cat = categories.find((c) => c.id === categoryId);
      if (!cat) return 0;
      const now = Date.now();
      const existingHashes = new Set(
        samples.filter((s) => s.categoryId === categoryId).map((s) => s.contentHash),
      );
      const added: RecognitionSample[] = [];
      for (const item of files) {
        const analysis = await analyzeImageFile(item.file, item.fileName);
        if (existingHashes.has(analysis.contentHash)) continue;
        existingHashes.add(analysis.contentHash);
        added.push({
          id: generateId('smp'),
          categoryId,
          fileName: item.fileName,
          mimeType: analysis.mimeType,
          sizeBytes: analysis.sizeBytes,
          width: analysis.width,
          height: analysis.height,
          dataUrl: analysis.dataUrl,
          thumbnailUrl: analysis.thumbnailUrl,
          contentHash: analysis.contentHash,
          embedding: analysis.embedding,
          ocrText: (item.ocrText || analysis.ocrText || '').trim(),
          addedAt: now,
        });
      }
      if (added.length === 0) {
        pushToast(
          settings.language === 'ar' ? 'جميع العينات مضافة مسبقاً' : 'All selected samples already exist in this category',
          'warning',
        );
        return 0;
      }

      const updatedCat = { ...cat, updatedAt: now };
      const nextCategories = categories.map((c) => (c.id === categoryId ? updatedCat : c));
      const nextSamples = [...added, ...samples];

      await Promise.all([localDb.putSamples(added), localDb.putCategory(updatedCat)]);
      setSamples(nextSamples);
      setCategories(nextCategories);

      if (images.length > 0) {
        await reclassifyList(images, nextCategories, nextSamples, 'rescan');
      }
      pushToast(
        settings.language === 'ar'
          ? `تمت إضافة ${added.length} عينة مرجعية`
          : `Added ${added.length} reference sample(s)`,
        'success',
      );
      return added.length;
    },
    [categories, images, pushToast, reclassifyList, samples, settings.language],
  );

  const updateCategory = useCallback(async (category: ImageCategory) => {
    const updated = { ...category, updatedAt: Date.now() };
    await localDb.putCategory(updated);
    setCategories((prev) => prev.map((c) => (c.id === updated.id ? updated : c)));
  }, []);

  const deleteCategory = useCallback(
    async (categoryId: string) => {
      const catSamples = samples.filter((s) => s.categoryId === categoryId);
      const affectedImages = allImages
        .filter((i) => i.categoryId === categoryId)
        .map((i) => ({ ...i, categoryId: null, matchStatus: 'unclassified' as const, confidence: 0 }));

      await Promise.all([
        localDb.deleteCategories([categoryId]),
        localDb.deleteSamples(catSamples.map((s) => s.id)),
        localDb.putImages(affectedImages),
      ]);
      setCategories((prev) => prev.filter((c) => c.id !== categoryId));
      setSamples((prev) => prev.filter((s) => s.categoryId !== categoryId));
      if (affectedImages.length > 0) {
        const affectedMap = new Map(affectedImages.map((a) => [a.id, a]));
        setAllImages((prev) => prev.map((i) => affectedMap.get(i.id) ?? i));
      }
      pushToast(
        settings.language === 'ar' ? 'تم حذف التصنيف' : 'Category deleted',
        'info',
      );
    },
    [allImages, pushToast, samples, settings.language],
  );

  const deleteSample = useCallback(async (sampleId: string) => {
    await localDb.deleteSamples([sampleId]);
    setSamples((prev) => prev.filter((s) => s.id !== sampleId));
  }, []);

  const importGalleryFiles = useCallback(
    async (
      fileList: FileList | File[],
      source: 'upload' | 'camera' = 'upload',
    ): Promise<{ added: number; duplicates: number }> => {
      const arr = Array.from(fileList).filter((f) => f.type.startsWith('image/'));
      if (arr.length === 0) return { added: 0, duplicates: 0 };

      const startedAt = Date.now();
      const existingHashes = new Set(allImages.map((i) => i.contentHash));
      const newItems: IndexedImage[] = [];
      let duplicates = 0;
      let classifiedCount = 0;
      let needsReviewCount = 0;
      let unclassifiedCount = 0;

      setScanProgress({
        active: true,
        total: arr.length,
        processed: 0,
        currentFile: arr[0].name,
        duplicates: 0,
      });

      for (let i = 0; i < arr.length; i++) {
        const file = arr[i];
        setScanProgress({
          active: true,
          total: arr.length,
          processed: i,
          currentFile: file.name,
          duplicates,
        });
        try {
          const analysis = await analyzeImageFile(file, file.name);
          if (existingHashes.has(analysis.contentHash)) {
            duplicates++;
            continue;
          }
          existingHashes.add(analysis.contentHash);

          const result = classifyImageEmbedding(
            analysis.embedding,
            analysis.ocrText,
            categories,
            samples,
            settings.defaultThreshold,
            settings.reviewFloorThreshold,
          );
          if (result.matchStatus === 'classified') classifiedCount++;
          else if (result.matchStatus === 'needs_review') needsReviewCount++;
          else unclassifiedCount++;

          newItems.push({
            id: generateId('img'),
            fileName: file.name,
            format: analysis.format,
            mimeType: analysis.mimeType,
            sizeBytes: analysis.sizeBytes,
            width: analysis.width,
            height: analysis.height,
            lastModified: file.lastModified || Date.now(),
            indexedAt: Date.now(),
            contentHash: analysis.contentHash,
            dataUrl: analysis.dataUrl,
            thumbnailUrl: analysis.thumbnailUrl,
            embedding: analysis.embedding,
            ocrText: analysis.ocrText,
            categoryId: result.categoryId,
            confidence: result.confidence,
            matchStatus: result.matchStatus,
            candidates: result.candidates,
          });
        } catch {
          // Skip unreadable image file gracefully
        }
      }

      const completedAt = Date.now();
      const entry: ScanHistoryEntry = {
        id: generateId('scn'),
        startedAt,
        completedAt,
        scannedCount: arr.length,
        newCount: newItems.length,
        duplicateCount: duplicates,
        classifiedCount,
        needsReviewCount,
        unclassifiedCount,
        source,
        durationMs: Math.max(5, completedAt - startedAt),
      };

      await Promise.all([
        localDb.putImages(newItems),
        localDb.putScanHistory(entry),
      ]);

      setAllImages((prev) => [...newItems, ...prev].sort((a, b) => b.lastModified - a.lastModified));
      setScanHistory((prev) => [entry, ...prev]);
      updateSettings({ lastScanAt: completedAt });
      setScanProgress({
        active: false,
        total: arr.length,
        processed: arr.length,
        currentFile: '',
        duplicates,
      });

      const msg =
        settings.language === 'ar'
          ? `تمت فهرسة ${newItems.length} صورة${duplicates ? ` (تم تخطي ${duplicates} مكرر)` : ''}`
          : `Indexed ${newItems.length} image(s)${duplicates ? ` (${duplicates} duplicate skipped)` : ''}`;
      pushToast(msg, newItems.length > 0 ? 'success' : 'warning');

      return { added: newItems.length, duplicates };
    },
    [
      allImages,
      categories,
      pushToast,
      samples,
      settings.defaultThreshold,
      settings.language,
      settings.reviewFloorThreshold,
      updateSettings,
    ],
  );

  const rescanAllImages = useCallback(async () => {
    if (images.length === 0) {
      pushToast(settings.language === 'ar' ? 'لا توجد صور لإعادة فحصها' : 'No indexed images to rescan', 'info');
      return;
    }
    const entry = await reclassifyList(images, categories, samples, 'rescan');
    pushToast(
      settings.language === 'ar'
        ? `اكتمل الفحص: ${entry.classifiedCount} مصنف، ${entry.needsReviewCount} للمراجعة`
        : `Rescan complete: ${entry.classifiedCount} classified, ${entry.needsReviewCount} need review`,
      'success',
    );
  }, [categories, images, pushToast, reclassifyList, samples, settings.language]);

  const reassignImageCategory = useCallback(async (imageId: string, categoryId: string | null) => {
    setAllImages((prev) => {
      const target = prev.find((i) => i.id === imageId);
      if (!target) return prev;
      const updated: IndexedImage = {
        ...target,
        categoryId,
        matchStatus: categoryId ? 'classified' : 'unclassified',
        confidence: categoryId ? Math.max(target.confidence, 1) : 0,
      };
      void localDb.putImage(updated);
      return prev.map((i) => (i.id === imageId ? updated : i));
    });
  }, []);

  const updateImageOcrText = useCallback(async (imageId: string, ocrText: string) => {
    setAllImages((prev) => {
      const target = prev.find((i) => i.id === imageId);
      if (!target) return prev;
      const updated: IndexedImage = { ...target, ocrText };
      void localDb.putImage(updated);
      return prev.map((i) => (i.id === imageId ? updated : i));
    });
  }, []);

  const restoreImages = useCallback(async (ids: string[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    const updated = allImages
      .filter((i) => idSet.has(i.id))
      .map((i) => ({ ...i, deletedAt: null }));
    await localDb.putImages(updated);
    const map = new Map(updated.map((u) => [u.id, u]));
    setAllImages((prev) => prev.map((i) => map.get(i.id) ?? i));
  }, [allImages]);

  const softDeleteImages = useCallback(
    async (ids: string[]) => {
      if (ids.length === 0) return;
      const now = Date.now();
      const idSet = new Set(ids);
      const updated = allImages
        .filter((i) => idSet.has(i.id))
        .map((i) => ({ ...i, deletedAt: now }));
      await localDb.putImages(updated);
      const map = new Map(updated.map((u) => [u.id, u]));
      setAllImages((prev) => prev.map((i) => map.get(i.id) ?? i));

      pushToast(
        settings.language === 'ar'
          ? `تم نقل ${ids.length} صورة إلى سلة المحذوفات`
          : `Moved ${ids.length} image(s) to Recycle Bin`,
        'info',
        () => {
          void restoreImages(ids);
        },
      );
    },
    [allImages, pushToast, restoreImages, settings.language],
  );

  const permanentlyDeleteImages = useCallback(
    async (ids: string[]) => {
      if (ids.length === 0) return;
      await localDb.deleteImages(ids);
      const idSet = new Set(ids);
      setAllImages((prev) => prev.filter((i) => !idSet.has(i.id)));
      pushToast(
        settings.language === 'ar'
          ? `تم حذف ${ids.length} صورة نهائياً من الفهرس`
          : `Permanently removed ${ids.length} image(s) from index`,
        'info',
      );
    },
    [pushToast, settings.language],
  );

  // Banking notifications
  const importNotificationText = useCallback(
    async (
      rawBatch: string,
      overrideBankRuleId?: string,
    ): Promise<{ added: number; blocked: number; needsReview: number }> => {
      const blocks = rawBatch
        .split(/\n\s*\n+/)
        .map((b) => b.trim())
        .filter(Boolean);

      if (blocks.length === 0) return { added: 0, blocked: 0, needsReview: 0 };

      const now = Date.now();
      const created: BankingNotification[] = [];
      let blocked = 0;
      let needsReview = 0;

      blocks.forEach((text, index) => {
        const res = parseBankingNotification(text, bankRules, {
          overrideBankRuleId,
          blockSensitive: settings.blockOtpStorage,
        });
        if (res.blockedSensitive) {
          blocked++;
          return;
        }
        if (res.record.status === 'needs_review') needsReview++;
        created.push({
          id: generateId('ntf'),
          ...res.record,
          receivedAt: now - index * 1000,
        });
      });

      if (created.length > 0) {
        await localDb.putNotifications(created);
        setAllNotifications((prev) => [...created, ...prev].sort((a, b) => b.receivedAt - a.receivedAt));
      }

      if (blocked > 0) {
        pushToast(
          settings.language === 'ar'
            ? `درع الخصوصية حجب ${blocked} رسالة تحتوي رمز OTP أو كلمة مرور`
            : `Privacy Shield blocked ${blocked} OTP/PIN/password message(s)`,
          'warning',
        );
      } else if (created.length > 0) {
        pushToast(
          settings.language === 'ar'
            ? `تم حفظ ${created.length} إشعار بنكي${needsReview ? ` (${needsReview} للمراجعة)` : ''}`
            : `Parsed & saved ${created.length} notification(s)${needsReview ? ` (${needsReview} need review)` : ''}`,
          'success',
        );
      }

      return { added: created.length, blocked, needsReview };
    },
    [bankRules, pushToast, settings.blockOtpStorage, settings.language],
  );

  const updateNotification = useCallback(async (item: BankingNotification) => {
    await localDb.putNotification(item);
    setAllNotifications((prev) => prev.map((n) => (n.id === item.id ? item : n)));
  }, []);

  const restoreNotifications = useCallback(async (ids: string[]) => {
    if (ids.length === 0) return;
    const idSet = new Set(ids);
    const updated = allNotifications
      .filter((n) => idSet.has(n.id))
      .map((n) => ({ ...n, deletedAt: null }));
    await localDb.putNotifications(updated);
    const map = new Map(updated.map((u) => [u.id, u]));
    setAllNotifications((prev) => prev.map((n) => map.get(n.id) ?? n));
  }, [allNotifications]);

  const softDeleteNotifications = useCallback(
    async (ids: string[]) => {
      if (ids.length === 0) return;
      const now = Date.now();
      const idSet = new Set(ids);
      const updated = allNotifications
        .filter((n) => idSet.has(n.id))
        .map((n) => ({ ...n, deletedAt: now }));
      await localDb.putNotifications(updated);
      const map = new Map(updated.map((u) => [u.id, u]));
      setAllNotifications((prev) => prev.map((n) => map.get(n.id) ?? n));

      pushToast(
        settings.language === 'ar'
          ? `تم نقل ${ids.length} إشعار إلى سلة المحذوفات`
          : `Moved ${ids.length} notification(s) to Recycle Bin`,
        'info',
        () => {
          void restoreNotifications(ids);
        },
      );
    },
    [allNotifications, pushToast, restoreNotifications, settings.language],
  );

  const permanentlyDeleteNotifications = useCallback(
    async (ids: string[]) => {
      if (ids.length === 0) return;
      await localDb.deleteNotifications(ids);
      const idSet = new Set(ids);
      setAllNotifications((prev) => prev.filter((n) => !idSet.has(n.id)));
    },
    [],
  );

  // Bank rules
  const upsertBankRule = useCallback(async (rule: BankAppRule) => {
    await localDb.putBankRule(rule);
    setBankRules((prev) => {
      const exists = prev.some((r) => r.id === rule.id);
      return exists ? prev.map((r) => (r.id === rule.id ? rule : r)) : [rule, ...prev];
    });
  }, []);

  const deleteBankRule = useCallback(async (id: string) => {
    await localDb.deleteBankRules([id]);
    setBankRules((prev) => prev.filter((r) => r.id !== id));
  }, []);

  // Saved filters
  const addSavedFilter = useCallback(async (filter: Omit<SavedFilter, 'id' | 'createdAt'>) => {
    const item: SavedFilter = {
      ...filter,
      id: generateId('flt'),
      createdAt: Date.now(),
    };
    await localDb.putSavedFilter(item);
    setSavedFilters((prev) => [item, ...prev]);
    pushToast(
      settings.language === 'ar' ? `تم حفظ التصفية "${item.name}"` : `Saved filter "${item.name}"`,
      'success',
    );
  }, [pushToast, settings.language]);

  const deleteSavedFilter = useCallback(async (id: string) => {
    await localDb.deleteSavedFilters([id]);
    setSavedFilters((prev) => prev.filter((f) => f.id !== id));
  }, []);

  // Sample workspace loader (explicit opt-in)
  const loadDemoWorkspace = useCallback(async () => {
    if (isLoadingDemo) return;
    setIsLoadingDemo(true);
    try {
      const demo = await buildDemoWorkspace(
        bankRules,
        settings.defaultThreshold,
        settings.reviewFloorThreshold,
      );
      await Promise.all([
        localDb.putCategories(demo.categories),
        localDb.putSamples(demo.samples),
        localDb.putImages(demo.images),
        localDb.putNotifications(demo.notifications),
        localDb.putScanHistory(demo.scanEntry),
      ]);
      setCategories((prev) => [...demo.categories, ...prev]);
      setSamples((prev) => [...demo.samples, ...prev]);
      setAllImages((prev) => [...demo.images, ...prev].sort((a, b) => b.lastModified - a.lastModified));
      setAllNotifications((prev) =>
        [...demo.notifications, ...prev].sort((a, b) => b.receivedAt - a.receivedAt),
      );
      setScanHistory((prev) => [demo.scanEntry, ...prev]);
      updateSettings({ lastScanAt: demo.scanEntry.completedAt, onboardingCompleted: true });
      pushToast(
        settings.language === 'ar'
          ? 'تم تحميل البيانات التجريبية وتحليل الصور والإشعارات محلياً'
          : 'Loaded sample workspace and analyzed images & notifications locally',
        'success',
      );
    } catch {
      pushToast(
        settings.language === 'ar' ? 'تعذر تحميل البيانات التجريبية' : 'Failed loading sample workspace',
        'error',
      );
    } finally {
      setIsLoadingDemo(false);
    }
  }, [
    bankRules,
    isLoadingDemo,
    pushToast,
    settings.defaultThreshold,
    settings.language,
    settings.reviewFloorThreshold,
    updateSettings,
  ]);

  const clearAllData = useCallback(async () => {
    await localDb.clearAll();
    await localDb.putBankRules(DEFAULT_BANK_RULES);
    setCategories([]);
    setSamples([]);
    setAllImages([]);
    setAllNotifications([]);
    setSavedFilters([]);
    setScanHistory([]);
    setBankRules(DEFAULT_BANK_RULES);
    updateSettings({ lastScanAt: null });
    pushToast(
      settings.language === 'ar' ? 'تم مسح جميع البيانات المحلية بنجاح' : 'All local data cleared',
      'info',
    );
  }, [pushToast, settings.language, updateSettings]);

  const value = useMemo<AppContextValue>(
    () => ({
      ready,
      activeScreen,
      setActiveScreen,
      selectedBankName,
      setSelectedBankName,
      selectedNotificationId,
      setSelectedNotificationId,
      selectedCategoryFilter,
      setSelectedCategoryFilter,
      settings,
      updateSettings,
      setLanguage,
      setTheme,
      categories,
      samples,
      images,
      trashedImages,
      notifications,
      trashedNotifications,
      bankRules,
      savedFilters,
      scanHistory,
      scanProgress,
      isLoadingDemo,
      toasts,
      dismissToast,
      pushToast,
      createCategoryWithSamples,
      addSamplesToCategory,
      updateCategory,
      deleteCategory,
      deleteSample,
      importGalleryFiles,
      rescanAllImages,
      reassignImageCategory,
      updateImageOcrText,
      softDeleteImages,
      restoreImages,
      permanentlyDeleteImages,
      importNotificationText,
      updateNotification,
      softDeleteNotifications,
      restoreNotifications,
      permanentlyDeleteNotifications,
      upsertBankRule,
      deleteBankRule,
      addSavedFilter,
      deleteSavedFilter,
      loadDemoWorkspace,
      clearAllData,
    }),
    [
      ready,
      activeScreen,
      selectedBankName,
      selectedNotificationId,
      selectedCategoryFilter,
      settings,
      updateSettings,
      setLanguage,
      setTheme,
      categories,
      samples,
      images,
      trashedImages,
      notifications,
      trashedNotifications,
      bankRules,
      savedFilters,
      scanHistory,
      scanProgress,
      isLoadingDemo,
      toasts,
      dismissToast,
      pushToast,
      createCategoryWithSamples,
      addSamplesToCategory,
      updateCategory,
      deleteCategory,
      deleteSample,
      importGalleryFiles,
      rescanAllImages,
      reassignImageCategory,
      updateImageOcrText,
      softDeleteImages,
      restoreImages,
      permanentlyDeleteImages,
      importNotificationText,
      updateNotification,
      softDeleteNotifications,
      restoreNotifications,
      permanentlyDeleteNotifications,
      upsertBankRule,
      deleteBankRule,
      addSavedFilter,
      deleteSavedFilter,
      loadDemoWorkspace,
      clearAllData,
    ],
  );

  return <AppContext.Provider value={value}>{children}</AppContext.Provider>;
};

export function useApp(): AppContextValue {
  const ctx = useContext(AppContext);
  if (!ctx) throw new Error('useApp must be used inside AppProvider');
  return ctx;
}
