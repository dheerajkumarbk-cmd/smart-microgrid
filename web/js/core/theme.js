// Light / dark theme. Respects the OS setting until the user picks one,
// then remembers the choice in localStorage.

const KEY = "mg.theme";
const media = window.matchMedia("(prefers-color-scheme: dark)");
const listeners = new Set();

function saved() {
  try { return localStorage.getItem(KEY); } catch { return null; }
}

export function currentTheme() {
  return document.documentElement.dataset.theme === "dark" ? "dark" : "light";
}

function apply(theme) {
  document.documentElement.dataset.theme = theme;
  const meta = document.querySelector('meta[name="theme-color"]');
  if (meta) meta.setAttribute("content", theme === "dark" ? "#141516" : "#F3F0E8");
  listeners.forEach((fn) => fn(theme));
}

export function initTheme() {
  apply(saved() || (media.matches ? "dark" : "light"));
  media.addEventListener("change", (e) => { if (!saved()) apply(e.matches ? "dark" : "light"); });
}

export function setTheme(theme) {
  try { localStorage.setItem(KEY, theme); } catch { /* private mode: ignore */ }
  apply(theme);
}

export function toggleTheme() { setTheme(currentTheme() === "dark" ? "light" : "dark"); }

export function onThemeChange(fn) { listeners.add(fn); return () => listeners.delete(fn); }

/** Read a CSS custom property (for SVG drawing code that needs real colours). */
export function token(name) {
  return getComputedStyle(document.documentElement).getPropertyValue(name).trim();
}
