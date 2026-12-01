// A tiny global store. Pages read with store.get("state") and react to
// changes with store.on("state", fn). Nothing fancy: one object, one event per key.

const data = {
  user: null,          // { username, displayName, role }
  state: null,         // GET /api/state
  map: null,           // GET /api/map
  types: null,         // GET /api/building-types
  forecast: null,      // GET /api/ai/forecast
  advice: null,        // GET /api/ai/advice
  live: null,          // GET /api/live/weather
  notifications: { unread: 0, items: [], lastId: 0 },
  impact: null,        // GET /api/sim/impact
  assistant: null,     // GET /api/assistant/status
  autoplay: false,
  errors: {},          // endpoint -> last error message (for empty / error states)
};

const listeners = new Map();

export const store = {
  get(key) { return data[key]; },

  /** Set one key and notify listeners of that key and of "*". */
  set(key, value) {
    data[key] = value;
    emit(key, value);
  },

  /** Record that an endpoint failed (or clear the error with null). */
  setError(key, message) {
    data.errors = { ...data.errors, [key]: message || undefined };
    emit("errors", data.errors);
  },

  /** Listen for changes of a key. Returns an unsubscribe function. */
  on(key, fn) {
    if (!listeners.has(key)) listeners.set(key, new Set());
    listeners.get(key).add(fn);
    return () => listeners.get(key).delete(fn);
  },
};

function emit(key, value) {
  const set = listeners.get(key);
  if (set) for (const fn of [...set]) { try { fn(value); } catch (e) { console.error(e); } }
}
