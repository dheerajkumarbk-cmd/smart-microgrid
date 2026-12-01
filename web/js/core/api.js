// API client. Every call goes through request(), which
//  - sends/receives JSON with the session cookie,
//  - turns HTTP errors into ApiError { status, message },
//  - on 401 calls the onUnauthorized hook (the app then shows the login page),
//  - in mock mode (?mock=1) answers from js/mock.js instead of the network.

export const MOCK = new URLSearchParams(location.search).get("mock") === "1";

export class ApiError extends Error {
  constructor(status, message, body) {
    super(message);
    this.status = status;
    this.body = body;
  }
  get missing() { return this.status === 404 || this.status === 405 || this.status === 501; }
}

let onUnauthorized = () => {};
export function setUnauthorizedHandler(fn) { onUnauthorized = fn; }

let mockModule = null;
async function mockFetch(method, path, body) {
  if (!mockModule) mockModule = await import("../mock.js");
  return mockModule.handle(method, path, body);
}

/** Low level request. Returns parsed JSON (or null for empty bodies). */
export async function request(method, path, body, { quiet401 = false } = {}) {
  let status, payload;
  try {
    if (MOCK) {
      ({ status, body: payload } = await mockFetch(method, path, body));
    } else {
      const res = await fetch(path, {
        method,
        credentials: "same-origin",
        headers: body !== undefined ? { "Content-Type": "application/json" } : {},
        body: body !== undefined ? JSON.stringify(body) : undefined,
      });
      status = res.status;
      const text = await res.text();
      try { payload = text ? JSON.parse(text) : null; } catch { payload = { error: text.slice(0, 200) }; }
    }
  } catch (err) {
    throw new ApiError(0, "Cannot reach the server. Is the Java app running?");
  }
  if (status >= 200 && status < 300) return payload;

  const message = (payload && payload.error) || defaultMessage(status);
  if (status === 401 && !quiet401) onUnauthorized(message);
  throw new ApiError(status, message, payload);
}

function defaultMessage(status) {
  if (status === 404) return "This feature is not available on the server yet (404).";
  if (status === 501) return "The server does not support this yet (501).";
  if (status >= 500) return "The server had a problem (" + status + ").";
  return "Request failed (" + status + ").";
}

export const api = {
  get: (path, opts) => request("GET", path, undefined, opts),
  post: (path, body, opts) => request("POST", path, body === undefined ? {} : body, opts),
  put: (path, body) => request("PUT", path, body),
  del: (path) => request("DELETE", path),
};
