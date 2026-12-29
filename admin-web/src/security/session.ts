import { useSyncExternalStore } from "react";
export interface AdminSession {
  token: string;
  username: string;
  principalId: string;
  expiresAt: string;
}
let current: AdminSession | null = null;
let timer: ReturnType<typeof setTimeout> | undefined;
const listeners = new Set<() => void>();
export const session = {
  get: () => current,
  set(value: AdminSession | null) {
    current = value;
    if (timer) clearTimeout(timer);
    if (value)
      timer = setTimeout(
        () => session.set(null),
        Math.max(0, new Date(value.expiresAt).getTime() - Date.now()),
      );
    listeners.forEach((fn) => fn());
  },
  subscribe(fn: () => void) {
    listeners.add(fn);
    return () => {
      listeners.delete(fn);
    };
  },
};
export function useSession() {
  return useSyncExternalStore(session.subscribe, session.get, () => null);
}
