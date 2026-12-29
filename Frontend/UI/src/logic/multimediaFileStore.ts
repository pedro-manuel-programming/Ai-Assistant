const DATABASE_NAME = "harnness-ui";
const STORE_NAME = "multimedia-files";

interface StoredFile {
  key: string;
  file: File;
}

// Opens the IndexedDB store used for persistent multimedia files.
const openDatabase = () =>
  new Promise<IDBDatabase>((resolve, reject) => {
    const request = indexedDB.open(DATABASE_NAME, 1);
    request.onupgradeneeded = () => {
      request.result.createObjectStore(STORE_NAME, { keyPath: "key" });
    };
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });

export async function loadMultimediaFiles(): Promise<File[]> {
  const database = await openDatabase();
  return new Promise((resolve, reject) => {
    const request = database
      .transaction(STORE_NAME, "readonly")
      .objectStore(STORE_NAME)
      .getAll();
    request.onsuccess = () => {
      database.close();
      resolve((request.result as StoredFile[]).map(({ file }) => file));
    };
    request.onerror = () => {
      database.close();
      reject(request.error);
    };
  });
}

export async function saveMultimediaFiles(files: File[]): Promise<void> {
  const database = await openDatabase();
  return new Promise((resolve, reject) => {
    const transaction = database.transaction(STORE_NAME, "readwrite");
    const store = transaction.objectStore(STORE_NAME);
    store.clear();
    files.forEach((file) => {
      store.put({
        key: `${file.name}-${file.lastModified}`,
        file,
      } satisfies StoredFile);
    });
    transaction.oncomplete = () => {
      database.close();
      resolve();
    };
    transaction.onerror = () => {
      database.close();
      reject(transaction.error);
    };
  });
}
