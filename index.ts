import { requireNativeModule } from 'expo-modules-core';
import { Platform } from 'react-native';

// Max bytes a single Block Store entry can hold.
export const MAX_ENTRY_SIZE = 4096;
// Max number of entries Block Store keeps per app.
export const MAX_ENTRY_COUNT = 16;

export interface SetItemOptions {
  // Back this entry up to the cloud so it can be restored on a *new* device,
  // not just an uninstall/reinstall of the same one. Requires the user's Google
  // Backup to be enabled; the entry is end-to-end encrypted when the device
  // supports it (see `isEndToEndEncryptionAvailable`). Default: `false` — local
  // backup only (same-device reinstall).
  shouldBackupToCloud?: boolean;
}

interface ExpoBlockStoreNativeModule {
  setItem(key: string, value: string, shouldBackupToCloud: boolean): Promise<boolean>;
  getItem(key: string): Promise<string | null>;
  getAllItems(): Promise<Record<string, string>>;
  removeItem(key: string): Promise<boolean>;
  clear(): Promise<boolean>;
  isEndToEndEncryptionAvailable(): Promise<boolean>;
}

// Block Store is Android-only. On iOS/web there is no native module; we resolve
// the lookup once (caching the miss) so every call degrades to a safe no-op
// instead of throwing "native module not found".
let nativeLookup: ExpoBlockStoreNativeModule | null | undefined;
const getNativeModule = (): ExpoBlockStoreNativeModule | null => {
  if (Platform.OS !== 'android') {
    return null;
  }
  if (nativeLookup !== undefined) {
    return nativeLookup;
  }
  try {
    nativeLookup = requireNativeModule<ExpoBlockStoreNativeModule>('ExpoBlockStore');
  } catch {
    nativeLookup = null;
  }
  return nativeLookup;
};

// `true` only on Android with the native module linked. Use it to branch
// recovery logic when the platform has no durable backup-backed storage.
export const isSupported = (): boolean => getNativeModule() !== null;

// Stores `value` under `key`. Resolves `true` on success. iOS/web: resolves
// `false` (no-op). On Android the promise rejects when the value exceeds
// `MAX_ENTRY_SIZE`, more than `MAX_ENTRY_COUNT` entries already exist, or Google
// Play services is unavailable — handle those at the call site.
export const setItem = (
  key: string,
  value: string,
  options: SetItemOptions = {},
): Promise<boolean> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve(false);
  }
  return native.setItem(key, value, options.shouldBackupToCloud ?? false);
};

// Reads the string stored under `key`, or `null` if there is none. iOS/web: `null`.
export const getItem = (key: string): Promise<string | null> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve(null);
  }
  return native.getItem(key);
};

// Reads every entry this app stored as a `key → value` map. iOS/web: `{}`.
export const getAllItems = (): Promise<Record<string, string>> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve({});
  }
  return native.getAllItems();
};

// Deletes the entry under `key`. Resolves `true` if something was deleted.
// iOS/web: `false`.
export const removeItem = (key: string): Promise<boolean> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve(false);
  }
  return native.removeItem(key);
};

// Deletes every entry this app stored. iOS/web: `false`.
export const clear = (): Promise<boolean> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve(false);
  }
  return native.clear();
};

// Whether data stored right now will be end-to-end encrypted (Android 9+ with a
// device screen lock set). Pair it with `shouldBackupToCloud` to only push to
// the cloud when the entry will be encrypted. iOS/web: `false`.
export const isEndToEndEncryptionAvailable = (): Promise<boolean> => {
  const native = getNativeModule();
  if (!native) {
    return Promise.resolve(false);
  }
  return native.isEndToEndEncryptionAvailable();
};
