// App entry point: theme, auth check, routing between the public pages
// (landing, login) and the signed-in app shell, global keyboard shortcuts.
import { initTheme, toggleTheme } from "./core/theme.js";
import { api, ApiError, setUnauthorizedHandler } from "./core/api.js";
import { store } from "./core/store.js";
import { register, onRouteChange, startRouter, currentRoute, go, loaderFor, hasRoute } from "./core/router.js";
import { startSync, stopSync, nextHour, toggleAutoplay } from "./core/sync.js";
import { mountShell, NAV } from "./components/shell.js";
import { openPalette } from "./components/palette.js";
import { mountAssistant, toggleAssistant } from "./components/assistant.js";
import { startTour } from "./components/tour.js";
import { toast } from "./components/toast.js";
import { closePopover } from "./components/overlay.js";
import { setHTML, html } from "./core/dom.js";

initTheme();

// --------------------------------------------------------------- routes
const PUBLIC = new Set(["", "login"]);
register("", () => import("./pages/landing.js"));
register("login", () => import("./pages/login.js"));
register("overview", () => import("./pages/overview.js"));
register("grid", () => import("./pages/grid.js"));
register("map", () => import("./pages/map.js"));
register("lab", () => import("./pages/lab.js"));
register("ai", () => import("./pages/ai.js"));
register("buildings", () => import("./pages/buildings.js"));
register("reports", () => import("./pages/reports.js"));
register("alerts", () => import("./pages/alerts.js"));
register("settings", () => import("./pages/settings.js"));
register("help", () => import("./pages/help.js"));

const app = document.getElementById("app");
const session = {
  authed: false,
  authMode: "server",   // "server" = real login, "none" = server has no auth endpoints (older backend)
  shell: null,
  unmount: null,
  wanted: "overview",
  assistant: null,
};
export const appSession = session;

// --------------------------------------------------------------- auth
async function checkSession() {
  try {
    const res = await api.get("/api/auth/me", { quiet401: true });
    store.set("user", res.user || res);
    session.authed = true;
  } catch (e) {
    if (e instanceof ApiError && e.missing) {
      // Older backend without login: let the operator straight in.
      session.authMode = "none";
      session.authed = true;
      store.set("user", { username: "operator", displayName: "Operator", role: "Operator" });
    } else {
      session.authed = false;
    }
  }
}

/** Called by the login page after a successful POST /api/auth/login. */
export function signedIn(user) {
  store.set("user", user);
  session.authed = true;
  go(session.wanted && session.wanted !== "login" ? session.wanted : "overview");
}

export async function signOut(message) {
  try { if (session.authMode === "server") await api.post("/api/auth/logout", {}, { quiet401: true }); } catch { /* ignore */ }
  endApp();
  session.authed = false;
  store.set("user", null);
  if (message) sessionStorage.setItem("mg.loginMsg", message);
  go("login");
}

setUnauthorizedHandler(() => {
  if (!session.authed) return;
  session.wanted = currentRoute() || "overview";
  signOut("Your session has ended. Please sign in again.");
});

// --------------------------------------------------------------- app shell lifecycle
function startApp() {
  if (session.shell) return;
  closePage();
  session.shell = mountShell(app, {
    onSignOut: () => signOut(),
    onPalette: () => openPalette(paletteContext()),
    onTour: () => startTour(),
  });
  session.assistant = mountAssistant();
  document.body.classList.add("has-assistant");
  startSync();
}

function endApp() {
  if (!session.shell) return;
  closePage();
  session.shell.destroy();
  session.shell = null;
  if (session.assistant) { session.assistant.destroy(); session.assistant = null; }
  document.body.classList.remove("has-assistant");
  stopSync();
  setHTML(app, html``);
}

function closePage() {
  if (session.unmount) { try { session.unmount(); } catch (e) { console.error(e); } }
  session.unmount = null;
}

let routeSeq = 0;
async function showRoute(route) {
  closePopover();
  const seq = ++routeSeq;
  if (!hasRoute(route)) { go(session.authed ? "overview" : ""); return; }

  if (route === "" && session.authed && session.authMode === "server") { go("overview"); return; }
  if (route === "login" && session.authed) { go("overview"); return; }
  if (!PUBLIC.has(route) && !session.authed) { session.wanted = route; go("login"); return; }

  const mod = await loaderFor(route)();
  if (seq !== routeSeq) return;
  const page = mod.default;

  if (PUBLIC.has(route)) {
    endApp();
    closePage();
    document.title = page.title ? page.title + " · Microgrid Power Manager" : "Microgrid Power Manager";
    session.unmount = page.mount(app, { authMode: session.authMode, authed: session.authed }) || null;
    window.scrollTo(0, 0);
    return;
  }

  startApp();
  closePage();
  const main = session.shell.main;
  main.scrollTop = 0;
  setHTML(main, html``);
  session.shell.setActive(route);
  document.title = page.title + " · Microgrid Power Manager";
  session.unmount = page.mount(main, { go }) || null;
}

onRouteChange((r) => { showRoute(r).catch((e) => { console.error(e); toast({ level: "CRITICAL", title: "Page failed to load", message: e.message }); }); });

// --------------------------------------------------------------- command palette context
function paletteContext() {
  return {
    pages: NAV.flatMap((g) => g.items.map((i) => ({ ...i, group: g.group }))),
    signOut: () => signOut(),
    tour: () => startTour(),
    assistant: () => toggleAssistant(true),
  };
}

// --------------------------------------------------------------- keyboard shortcuts
const GOTO = { o: "overview", g: "grid", m: "map", l: "lab", a: "ai", r: "reports", b: "buildings", e: "alerts", s: "settings", h: "help" };
let gPending = 0;

function typingIn(el) {
  return el && (el.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName));
}

document.addEventListener("keydown", (e) => {
  if (!session.shell) return;
  const k = e.key;
  if ((e.ctrlKey || e.metaKey) && k.toLowerCase() === "k") { e.preventDefault(); openPalette(paletteContext()); return; }
  if (e.ctrlKey || e.metaKey || e.altKey || typingIn(document.activeElement) || document.querySelector("dialog[open], .palette")) return;
  if (gPending && Date.now() - gPending < 1200 && GOTO[k.toLowerCase()]) { e.preventDefault(); gPending = 0; go(GOTO[k.toLowerCase()]); return; }
  gPending = 0;
  if (k === "g") { gPending = Date.now(); return; }
  if (k === "/") { e.preventDefault(); openPalette(paletteContext()); }
  else if (k === "n") { nextHour().catch(() => {}); }
  else if (k === " " && document.activeElement === document.body || k === " " && document.activeElement?.id === "main") { e.preventDefault(); toggleAutoplay(); }
  else if (k === "p") { toggleAutoplay(); }
  else if (k === "t") { toggleTheme(); }
  else if (k === "c") { toggleAssistant(); }
  else if (k === "?") { go("help"); }
});

// --------------------------------------------------------------- boot
(async function boot() {
  await checkSession();
  startRouter();
})();
