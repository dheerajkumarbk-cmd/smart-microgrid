// Command palette (Ctrl+K): jump to pages, run actions, find buildings.
import { html, setHTML, fromHTML, on } from "../core/dom.js";
import { icon, typeIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { go } from "../core/router.js";
import { toggleTheme } from "../core/theme.js";
import { nextHour, resetDay, setWeather, toggleAutoplay, setLiveMode, markAllRead } from "../core/sync.js";

let openEl = null;

function commands(ctx) {
  const list = [];
  ctx.pages.forEach((p) => list.push({ group: "Go to", label: p.label, icon: p.icon, hint: "Page", run: () => go(p.route) }));
  const auto = store.get("autoplay");
  const live = store.get("state")?.liveMode;
  list.push(
    { group: "Simulation", label: "Next hour", icon: "step", hint: "N", run: () => nextHour().catch(() => {}) },
    { group: "Simulation", label: auto ? "Pause auto-play" : "Start auto-play", icon: auto ? "pause" : "play", hint: "P", run: toggleAutoplay },
    { group: "Simulation", label: "Reset day to 08:00", icon: "reset", run: () => resetDay().catch(() => {}) },
    { group: "Simulation", label: "Weather: Sunny", icon: "sun", run: () => setWeather("SUNNY").catch(() => {}) },
    { group: "Simulation", label: "Weather: Cloudy", icon: "cloud", run: () => setWeather("CLOUDY").catch(() => {}) },
    { group: "Simulation", label: "Weather: Stormy", icon: "storm", run: () => setWeather("STORMY").catch(() => {}) },
    { group: "Simulation", label: live ? "Turn live weather off" : "Turn live weather on", icon: "cloud", run: () => setLiveMode(!live).catch(() => {}) },
    { group: "Actions", label: "Add a building on the map", icon: "plus", run: () => { sessionStorage.setItem("mg.addMode", "1"); go("map"); } },
    { group: "Actions", label: "Run a Monte Carlo simulation", icon: "lab", run: () => go("lab") },
    { group: "Actions", label: "Ask the assistant", icon: "chat", hint: "C", run: ctx.assistant },
    { group: "Actions", label: "Mark all notifications read", icon: "check", run: markAllRead },
    { group: "Actions", label: "Switch light / dark theme", icon: "moon", hint: "T", run: toggleTheme },
    { group: "Actions", label: "Take the guided tour", icon: "tour", run: ctx.tour },
    { group: "Actions", label: "Sign out", icon: "logout", run: ctx.signOut },
  );
  const loads = store.get("state")?.loads || [];
  loads.forEach((l) => list.push({ group: "Buildings", label: l.name, icon: typeIcon(l.type), hint: l.powered ? "Powered" : l.connected ? "Cut" : "Off", run: () => { sessionStorage.setItem("mg.select", String(l.id ?? l.name)); go("map"); } }));
  return list;
}

/** Simple fuzzy score: all query chars in order; earlier and contiguous is better. */
function score(label, q) {
  if (!q) return 1;
  const s = label.toLowerCase();
  if (s.includes(q)) return 100 - s.indexOf(q);
  let i = 0, sc = 0;
  for (const ch of q) { const j = s.indexOf(ch, i); if (j < 0) return 0; sc += j === i ? 2 : 1; i = j + 1; }
  return sc;
}

export function openPalette(ctx) {
  if (openEl) return;
  const all = commands(ctx);
  const prevFocus = document.activeElement;
  const el = fromHTML(html`
    <div class="palette" role="dialog" aria-modal="true" aria-label="Command palette">
      <div class="palette__box">
        <div class="palette__input">${icon("search")}<input type="text" placeholder="Search pages, actions and buildings" aria-label="Search commands" role="combobox" aria-expanded="true" aria-controls="pal-list" autocomplete="off" spellcheck="false"><kbd>Esc</kbd></div>
        <ul class="palette__list" id="pal-list" role="listbox"></ul>
        <div class="palette__foot"><span>Up/Down to move</span><span>Enter to run</span><span>Esc to close</span></div>
      </div>
    </div>`);
  document.body.appendChild(el);
  openEl = el;
  const input = el.querySelector("input");
  const list = el.querySelector("ul");
  let shown = [], sel = 0;

  function render() {
    const q = input.value.trim().toLowerCase();
    shown = all.map((c) => ({ c, s: score(c.label, q) })).filter((x) => x.s > 0);
    if (q) shown.sort((a, b) => b.s - a.s);
    shown = shown.map((x) => x.c).slice(0, 40);
    sel = Math.min(sel, Math.max(0, shown.length - 1));
    let lastGroup = null;
    setHTML(list, shown.length ? html`${shown.map((c, i) => {
      const head = !q && c.group !== lastGroup ? html`<li class="palette__group" role="presentation">${c.group}</li>` : "";
      lastGroup = c.group;
      return html`${head}<li class="palette__item" role="option" id="pal-${i}" data-i="${i}" aria-selected="${i === sel}">${icon(c.icon)}<span>${c.label}</span>${c.hint ? html`<span class="palette__hint">${c.hint}</span>` : ""}</li>`;
    })}` : html`<li class="palette__empty">No matches for "${input.value}"</li>`);
    input.setAttribute("aria-activedescendant", shown.length ? "pal-" + sel : "");
    const cur = list.querySelector('[aria-selected="true"]');
    if (cur) cur.scrollIntoView({ block: "nearest" });
  }

  function close() {
    el.remove(); openEl = null;
    if (prevFocus && prevFocus.focus) prevFocus.focus();
  }
  function run(i) {
    const c = shown[i];
    close();
    if (c) c.run();
  }

  input.addEventListener("input", () => { sel = 0; render(); });
  input.addEventListener("keydown", (e) => {
    if (e.key === "ArrowDown") { e.preventDefault(); sel = (sel + 1) % Math.max(1, shown.length); render(); }
    else if (e.key === "ArrowUp") { e.preventDefault(); sel = (sel - 1 + shown.length) % Math.max(1, shown.length); render(); }
    else if (e.key === "Enter") { e.preventDefault(); run(sel); }
    else if (e.key === "Escape") { e.preventDefault(); close(); }
    else if (e.key === "Tab") e.preventDefault();
  });
  on(list, "click", "[data-i]", (e, li) => run(Number(li.dataset.i)));
  on(list, "mousemove", "[data-i]", (e, li) => { const i = Number(li.dataset.i); if (i !== sel) { sel = i; render(); } });
  el.addEventListener("pointerdown", (e) => { if (e.target === el) close(); });
  render();
  input.focus();
}
