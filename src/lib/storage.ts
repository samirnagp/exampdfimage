import type { SavedDownload } from '@/src/types/exam';

const DB_NAME = 'easypdf_on_device_db';
const DB_VERSION = 1;
const STORE_NAME = 'downloads';
const FALLBACK_KEY = 'easypdf_downloads_v1';

function openDatabase(): Promise<IDBDatabase | null> {
  if (typeof indexedDB === 'undefined') {
    return Promise.resolve(null);
  }
  return new Promise((resolve) => {
    try {
      const request = indexedDB.open(DB_NAME, DB_VERSION);
      request.onupgradeneeded = () => {
        const db = request.result;
        if (!db.objectStoreNames.contains(STORE_NAME)) {
          db.createObjectStore(STORE_NAME, { keyPath: 'id' });
        }
      };
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => resolve(null);
    } catch {
      resolve(null);
    }
  });
}

export async function getAllDownloads(): Promise<SavedDownload[]> {
  const db = await openDatabase();
  if (!db) {
    try {
      const raw = localStorage.getItem(FALLBACK_KEY);
      if (!raw) return [];
      const parsed = JSON.parse(raw) as SavedDownload[];
      return parsed.sort((a, b) => b.createdAt - a.createdAt);
    } catch {
      return [];
    }
  }

  return new Promise((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readonly');
      const store = tx.objectStore(STORE_NAME);
      const req = store.getAll();
      req.onsuccess = () => {
        const list = (req.result as SavedDownload[]) ?? [];
        resolve(list.sort((a, b) => b.createdAt - a.createdAt));
      };
      req.onerror = () => resolve([]);
    } catch {
      resolve([]);
    }
  });
}

export async function saveDownload(item: SavedDownload): Promise<void> {
  const db = await openDatabase();
  if (!db) {
    try {
      const existing = await getAllDownloads();
      const next = [item, ...existing.filter((x) => x.id !== item.id)].slice(0, 20);
      localStorage.setItem(FALLBACK_KEY, JSON.stringify(next));
    } catch {
      // Storage full fallback ignored safely
    }
    return;
  }

  return new Promise((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      tx.objectStore(STORE_NAME).put(item);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    }
  });
}

export async function deleteDownload(id: string): Promise<void> {
  const db = await openDatabase();
  if (!db) {
    try {
      const existing = await getAllDownloads();
      localStorage.setItem(FALLBACK_KEY, JSON.stringify(existing.filter((x) => x.id !== id)));
    } catch {
      // Safe no-op
    }
    return;
  }

  return new Promise((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      tx.objectStore(STORE_NAME).delete(id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    }
  });
}

export async function clearAllDownloads(): Promise<void> {
  const db = await openDatabase();
  if (!db) {
    try {
      localStorage.removeItem(FALLBACK_KEY);
    } catch {
      // Safe no-op
    }
    return;
  }

  return new Promise((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      tx.objectStore(STORE_NAME).clear();
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    }
  });
}
