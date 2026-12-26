import type {
  BankAppRule,
  BankingNotification,
  ImageCategory,
  IndexedImage,
  RecognitionSample,
  SavedFilter,
  ScanHistoryEntry,
} from '../types/models';

const DB_NAME = 'vaultlens_offline_db';
const DB_VERSION = 1;

export type StoreName =
  | 'categories'
  | 'samples'
  | 'images'
  | 'notifications'
  | 'bankRules'
  | 'savedFilters'
  | 'scanHistory';

let dbPromise: Promise<IDBDatabase> | null = null;

function openDatabase(): Promise<IDBDatabase> {
  if (dbPromise) return dbPromise;

  dbPromise = new Promise((resolve, reject) => {
    const request = indexedDB.open(DB_NAME, DB_VERSION);

    request.onupgradeneeded = (event) => {
      const db = (event.target as IDBOpenDBRequest).result;

      if (!db.objectStoreNames.contains('categories')) {
        db.createObjectStore('categories', { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains('samples')) {
        const s = db.createObjectStore('samples', { keyPath: 'id' });
        s.createIndex('categoryId', 'categoryId', { unique: false });
      }
      if (!db.objectStoreNames.contains('images')) {
        const i = db.createObjectStore('images', { keyPath: 'id' });
        i.createIndex('contentHash', 'contentHash', { unique: false });
        i.createIndex('categoryId', 'categoryId', { unique: false });
      }
      if (!db.objectStoreNames.contains('notifications')) {
        const n = db.createObjectStore('notifications', { keyPath: 'id' });
        n.createIndex('bankName', 'bankName', { unique: false });
        n.createIndex('receivedAt', 'receivedAt', { unique: false });
      }
      if (!db.objectStoreNames.contains('bankRules')) {
        db.createObjectStore('bankRules', { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains('savedFilters')) {
        db.createObjectStore('savedFilters', { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains('scanHistory')) {
        db.createObjectStore('scanHistory', { keyPath: 'id' });
      }
    };

    request.onsuccess = () => resolve(request.result);
    request.onerror = () => {
      dbPromise = null;
      reject(request.error ?? new Error('Failed to open IndexedDB'));
    };
  });

  return dbPromise;
}

async function getAllFromStore<T>(storeName: StoreName): Promise<T[]> {
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, 'readonly');
    const store = tx.objectStore(storeName);
    const req = store.getAll();
    req.onsuccess = () => resolve(req.result as T[]);
    req.onerror = () => reject(req.error ?? new Error(`Failed reading ${storeName}`));
  });
}

async function putInStore<T>(storeName: StoreName, value: T): Promise<void> {
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, 'readwrite');
    tx.objectStore(storeName).put(value);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error(`Failed writing ${storeName}`));
  });
}

async function putManyInStore<T>(storeName: StoreName, values: T[]): Promise<void> {
  if (values.length === 0) return;
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, 'readwrite');
    const store = tx.objectStore(storeName);
    for (const v of values) {
      store.put(v);
    }
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error(`Failed batch writing ${storeName}`));
  });
}

async function deleteFromStore(storeName: StoreName, ids: string[]): Promise<void> {
  if (ids.length === 0) return;
  const db = await openDatabase();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, 'readwrite');
    const store = tx.objectStore(storeName);
    for (const id of ids) {
      store.delete(id);
    }
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error ?? new Error(`Failed deleting from ${storeName}`));
  });
}

export interface FullLocalState {
  categories: ImageCategory[];
  samples: RecognitionSample[];
  images: IndexedImage[];
  notifications: BankingNotification[];
  bankRules: BankAppRule[];
  savedFilters: SavedFilter[];
  scanHistory: ScanHistoryEntry[];
}

export const localDb = {
  async loadAll(): Promise<FullLocalState> {
    const [categories, samples, images, notifications, bankRules, savedFilters, scanHistory] =
      await Promise.all([
        getAllFromStore<ImageCategory>('categories'),
        getAllFromStore<RecognitionSample>('samples'),
        getAllFromStore<IndexedImage>('images'),
        getAllFromStore<BankingNotification>('notifications'),
        getAllFromStore<BankAppRule>('bankRules'),
        getAllFromStore<SavedFilter>('savedFilters'),
        getAllFromStore<ScanHistoryEntry>('scanHistory'),
      ]);
    return {
      categories,
      samples,
      images,
      notifications,
      bankRules,
      savedFilters,
      scanHistory,
    };
  },

  putCategory: (item: ImageCategory) => putInStore('categories', item),
  putCategories: (items: ImageCategory[]) => putManyInStore('categories', items),
  deleteCategories: (ids: string[]) => deleteFromStore('categories', ids),

  putSample: (item: RecognitionSample) => putInStore('samples', item),
  putSamples: (items: RecognitionSample[]) => putManyInStore('samples', items),
  deleteSamples: (ids: string[]) => deleteFromStore('samples', ids),

  putImage: (item: IndexedImage) => putInStore('images', item),
  putImages: (items: IndexedImage[]) => putManyInStore('images', items),
  deleteImages: (ids: string[]) => deleteFromStore('images', ids),

  putNotification: (item: BankingNotification) => putInStore('notifications', item),
  putNotifications: (items: BankingNotification[]) => putManyInStore('notifications', items),
  deleteNotifications: (ids: string[]) => deleteFromStore('notifications', ids),

  putBankRule: (item: BankAppRule) => putInStore('bankRules', item),
  putBankRules: (items: BankAppRule[]) => putManyInStore('bankRules', items),
  deleteBankRules: (ids: string[]) => deleteFromStore('bankRules', ids),

  putSavedFilter: (item: SavedFilter) => putInStore('savedFilters', item),
  deleteSavedFilters: (ids: string[]) => deleteFromStore('savedFilters', ids),

  putScanHistory: (item: ScanHistoryEntry) => putInStore('scanHistory', item),

  async clearAll(): Promise<void> {
    const db = await openDatabase();
    const storeNames: StoreName[] = [
      'categories',
      'samples',
      'images',
      'notifications',
      'bankRules',
      'savedFilters',
      'scanHistory',
    ];
    return new Promise((resolve, reject) => {
      const tx = db.transaction(storeNames, 'readwrite');
      for (const name of storeNames) {
        tx.objectStore(name).clear();
      }
      tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error ?? new Error('Failed clearing local database'));
    });
  },
};
