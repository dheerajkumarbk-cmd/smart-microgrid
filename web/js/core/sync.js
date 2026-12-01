// Data service: loads data from the server into the store and runs the
// operator actions (next hour, weather, toggle...). Pages never call fetch
// themselves for shared data; they read the store and call these actions.
import { api, ApiError } from "./api.js";
import { store } from "./store.js";
import { toast } from "../components/toast.js";

let pollTimer = null, autoTimer = null, derivedTimer = null;
let running = false;

/** Fetch a GET endpoint into a store key; remember errors for empty states. */
async function load(key, path) {
  try {
    const data = await api.get(path);
    store.set(key, data);
    store.setError(key, null);
    return data;
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) return null;
    store.setError(key, e.message || "Failed");
    return null;
  }
}

export const loadState = () => load("state", "/api/state");
export const loadMap = () => load("map", "/api/map");
export const loadTypes = () => load("types", "/api/building-types");
export const loadForecast = () => load("forecast", "/api/ai/forecast");
export const loadAdvice = () => load("advice", "/api/ai/advice");
export const loadLive = () => load("live", "/api/live/weather");
export const loadImpact = () => load("impact", "/api/sim/impact");
export const loadAssistantStatus = () => load("assistant", "/api/assistant/status");

/** After the grid changes, refresh everything that depends on it (debounced). */
function refreshDerived() {
  clearTimeout(derivedTimer);
  derivedTimer = setTimeout(() => { loadMap(); loadForecast(); loadAdvice(); }, 120);
}

/** Apply a new state returned by an action. */
function applyState(state) {
  if (state && typeof state === "object" && "hour" in state) {
    store.set("state", state);
    store.setError("state", null);
  } else {
    loadState();
  }
  refreshDerived();
}

async function act(fn, failTitle) {
  try {
    const res = await fn();
    return res;
  } catch (e) {
    if (!(e instanceof ApiError && e.status === 401)) toast({ level: "CRITICAL", title: failTitle, message: e.message });
    throw e;
  }
}

// ---------------------------------------------------------------- actions
export async function nextHour() { applyState(await act(() => api.get("/api/next"), "Could not advance the clock")); }
export async function resetDay() { applyState(await act(() => api.get("/api/reset"), "Could not reset the day")); }
export async function setWeather(value) {
  if (store.get("state")?.liveMode) await setLiveMode(false, true);
  applyState(await act(() => api.get("/api/weather?value=" + encodeURIComponent(value)), "Could not change the weather"));
}

/** Connect / disconnect a building. Uses the new id endpoint, falls back to the old name endpoint. */
export async function toggleBuilding(b) {
  if (b.id !== undefined && b.id !== null) {
    try {
      await api.post(`/api/buildings/${encodeURIComponent(b.id)}/toggle`);
      await loadState(); refreshDerived();
      return;
    } catch (e) {
      if (!(e instanceof ApiError && e.missing)) { if (e.status !== 401) toast({ level: "CRITICAL", title: "Could not switch " + b.name, message: e.message }); throw e; }
    }
  }
  applyState(await act(() => api.get("/api/toggle?name=" + encodeURIComponent(b.name)), "Could not switch " + b.name));
}

export async function setLiveMode(enabled, silent) {
  try {
    const live = await api.post("/api/live/mode?enabled=" + (enabled ? "true" : "false"));
    store.set("live", live);
    store.setError("live", null);
    if (!silent) await loadState();
    refreshDerived();
    if (!silent && enabled && live && live.available === false) toast({ level: "WARN", title: "Live weather unavailable", message: live.error || "The weather service did not answer." });
    return live;
  } catch (e) {
    if (e.status !== 401) toast({ level: "WARN", title: "Live weather is not available", message: e.message });
    throw e;
  }
}

// ---------------------------------------------------------------- auto-play
export function setAutoplay(on) {
  clearInterval(autoTimer);
  autoTimer = null;
  if (on) autoTimer = setInterval(() => { nextHour().catch(() => setAutoplay(false)); }, 1600);
  store.set("autoplay", !!on);
}
export const toggleAutoplay = () => setAutoplay(!store.get("autoplay"));

// ---------------------------------------------------------------- notifications polling
// Only CRITICAL alerts pop up, merged into one toast, at most once every 15 s.
// Everything else is counted on the bell and listed on the Alerts page.
const ALERT_TOAST_GAP_MS = 15000;
let lastAlertToast = 0;
function announce(fresh) {
  const critical = fresh.filter((n) => n.level === "CRITICAL");
  if (!critical.length || Date.now() - lastAlertToast < ALERT_TOAST_GAP_MS) return;
  lastAlertToast = Date.now();
  const n = critical[0];
  toast(critical.length === 1
    ? { level: "CRITICAL", title: n.title, message: n.message }
    : { level: "CRITICAL", title: `${critical.length} critical alerts`, message: `${n.title}, and more. See Alerts.` });
}
async function pollNotifications() {
  const cur = store.get("notifications");
  try {
    const res = await api.get("/api/notifications?after=" + cur.lastId);
    const fresh = (res.items || []).filter((n) => n.id > cur.lastId);
    const items = [...fresh, ...cur.items].slice(0, 200);
    const lastId = items.reduce((m, n) => Math.max(m, n.id), cur.lastId);
    // first poll only seeds the list; later polls toast new warnings
    if (cur.seeded) announce(fresh);
    store.set("notifications", { unread: res.unread ?? items.filter((n) => !n.read).length, items, lastId, seeded: true });
    store.setError("notifications", null);
  } catch (e) {
    store.setError("notifications", e.message);
  }
}

export async function markAllRead() {
  try {
    await api.post("/api/notifications/read-all");
    const cur = store.get("notifications");
    store.set("notifications", { ...cur, unread: 0, items: cur.items.map((n) => ({ ...n, read: true })) });
  } catch (e) {
    toast({ level: "WARN", title: "Could not mark as read", message: e.message });
  }
}

// ---------------------------------------------------------------- lifecycle
/** Start loading + polling after sign-in. */
export function startSync() {
  if (running) return;
  running = true;
  loadState().then(() => refreshDerived());
  loadTypes(); loadLive(); loadImpact(); loadAssistantStatus();
  pollNotifications();
  pollTimer = setInterval(pollNotifications, 2000);
}

/** Stop everything (sign out / 401). */
export function stopSync() {
  running = false;
  clearInterval(pollTimer); pollTimer = null;
  setAutoplay(false);
  ["state", "map", "forecast", "advice", "live", "impact", "assistant", "types"].forEach((k) => store.set(k, null));
  store.set("notifications", { unread: 0, items: [], lastId: 0 });
}
