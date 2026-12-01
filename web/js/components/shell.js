// The signed-in app frame: sidebar navigation + top bar + <main>.
// The top bar updates in place from the store (no full re-render each hour).
import { html, setHTML, fromHTML, $, $$, on, setText } from "../core/dom.js";
import { icon, levelIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { hh, ago } from "../core/format.js";
import { MOCK } from "../core/api.js";
import { toggleTheme, currentTheme, onThemeChange } from "../core/theme.js";
import { nextHour, resetDay, setWeather, toggleAutoplay, setLiveMode, markAllRead } from "../core/sync.js";
import { popover, closePopover } from "./overlay.js";
import { go } from "../core/router.js";

export const NAV = [
  { group: "Operate", items: [
    { route: "overview", label: "Overview", icon: "overview" },
    { route: "grid", label: "Live grid", icon: "grid" },
    { route: "map", label: "Village map", icon: "map" },
  ] },
  { group: "Analyse", items: [
    { route: "lab", label: "Simulation lab", icon: "lab" },
    { route: "ai", label: "AI & forecasts", icon: "ai" },
    { route: "reports", label: "Reports", icon: "reports" },
  ] },
  { group: "Manage", items: [
    { route: "buildings", label: "Buildings", icon: "buildings" },
    { route: "alerts", label: "Alerts", icon: "alerts", count: true },
    { route: "settings", label: "Settings", icon: "settings" },
    { route: "help", label: "Help", icon: "help" },
  ] },
];

export const BRAND_MARK = html`<svg class="brand__mark" viewBox="0 0 28 28" fill="none" stroke="currentColor" aria-hidden="true">
  <rect x=".75" y=".75" width="26.5" height="26.5" stroke-width="1.5"/>
  <path d="M5.5 12h17" stroke-width="2.5"/>
  <path d="M9 12v9.5M14 12v9.5M19 12v9.5" stroke-width="1.5"/>
  <path d="M7 21.5h4M12 21.5h4M17 21.5h4" stroke-width="1.5"/>
  <circle cx="14" cy="6.5" r="2.2" fill="var(--signal)" stroke="none"/>
</svg>`;

const COLLAPSE_KEY = "mg.sidebar";

/** Build the shell inside #app. Returns { main } (the element pages mount into). */
export function mountShell(root, { onSignOut, onPalette, onTour }) {
  let n = 0;
  setHTML(root, html`
  <div class="shell" id="shell">
    <aside class="sidebar" aria-label="Main navigation">
      <a class="brand" href="#/overview" aria-label="Microgrid home">
        ${BRAND_MARK}
        <span class="brand__text"><span class="brand__name">Microgrid</span><span class="brand__sub" data-village>Power manager</span></span>
      </a>
      <nav class="nav">
        ${NAV.map((g) => html`
          <div class="nav__group">
            <div class="nav__label"><span>${g.group}</span></div>
            ${g.items.map((it) => html`
              <a class="nav__item" href="#/${it.route}" data-route="${it.route}" title="${it.label}">
                ${icon(it.icon)}<span>${it.label}</span>
                ${it.count ? html`<b class="nav__count" data-nav-count hidden>0</b>` : html`<span class="nav__num">${String(++n).padStart(2, "0")}</span>`}
              </a>`)}
          </div>`)}
      </nav>
      <div class="sidebar__foot">
        <div class="sidebar__meta">
          ${MOCK ? html`<span class="mock-badge">Mock data</span><br>` : ""}
          <span data-db>H2 database · MySQL mode</span>
        </div>
        <button class="nav__item" type="button" data-act="collapse" aria-label="Collapse sidebar" style="border:0;background:none;width:100%">${icon("sidebar")}<span>Collapse</span></button>
      </div>
    </aside>

    <header class="topbar">
      <div class="clock" id="tour-clock" title="Simulated clock">
        <div class="clock__time" data-clock>--:--</div>
        <div class="clock__meta hide-md">
          <div class="clock__label"><span data-daypart>Day</span><span data-dayfrac>--/24</span></div>
          <div class="dayscale" aria-hidden="true">
            <div class="dayscale__track"></div>
            <div class="dayscale__night" style="left:0;width:25%"></div>
            <div class="dayscale__night" style="left:79.2%;width:20.8%"></div>
            <div class="dayscale__ticks">${Array.from({ length: 13 }, () => html`<i></i>`)}</div>
            <div class="dayscale__pin" data-pin style="left:0"></div>
          </div>
        </div>
      </div>
      <div class="topbar__sep"></div>
      <div class="seg" role="group" aria-label="Weather" id="tour-weather" data-weather>
        <button type="button" data-w="SUNNY" aria-pressed="false" title="Sunny">${icon("sun")}<span class="hide-lg">Sunny</span></button>
        <button type="button" data-w="CLOUDY" aria-pressed="false" title="Cloudy">${icon("cloud")}<span class="hide-lg">Cloudy</span></button>
        <button type="button" data-w="STORMY" aria-pressed="false" title="Stormy">${icon("storm")}<span class="hide-lg">Stormy</span></button>
      </div>
      <div class="topbar__group" id="tour-controls">
        <button class="btn btn--primary" type="button" data-act="next" title="Advance one hour (N)">${icon("step")}<span>Next hour</span></button>
        <button class="btn" type="button" data-act="auto" aria-pressed="false" title="Auto-play (Space)">${icon("play")}<span class="hide-xl">Auto-play</span></button>
        <button class="icon-btn" type="button" data-act="reset" aria-label="Reset day" title="Reset to 08:00">${icon("reset")}</button>
      </div>
      <div class="topbar__spacer"></div>
      <div class="topbar__group" id="tour-live">
        <label class="switch" title="Follow real weather from Open-Meteo">
          <input type="checkbox" data-live><span class="switch__track"></span><span class="hide-xl">Live weather</span>
        </label>
        <span class="livechip livechip--off hide-lg" data-livechip><span class="dot"></span><span>Offline</span></span>
      </div>
      <div class="topbar__sep"></div>
      <div class="topbar__group">
        <button class="cmd-btn hide-md" type="button" data-act="palette" aria-label="Open command palette">${icon("search")}<span class="hide-xl">Search</span><kbd>Ctrl K</kbd></button>
        <button class="icon-btn" type="button" data-act="bell" aria-label="Notifications" aria-haspopup="dialog" aria-expanded="false" id="tour-bell">${icon("bell")}<b class="badge-count" data-badge hidden>0</b></button>
        <button class="icon-btn" type="button" data-act="theme" aria-label="Switch theme" title="Switch theme (T)">${icon(currentTheme() === "dark" ? "sun" : "moon")}</button>
        <button class="user-btn" type="button" data-act="user" aria-haspopup="menu" aria-expanded="false" aria-label="Account menu"><span class="avatar" data-initials>O</span>${icon("chevronDown")}</button>
      </div>
    </header>

    <main class="main" id="main" tabindex="-1"></main>
  </div>`);

  const shell = $("#shell", root);
  try { if (localStorage.getItem(COLLAPSE_KEY) === "1") shell.classList.add("is-collapsed"); } catch {}

  // ---- clicks
  on(shell, "click", "[data-act]", (e, el) => {
    const act = el.dataset.act;
    if (act === "next") nextHour().catch(() => {});
    else if (act === "auto") toggleAutoplay();
    else if (act === "reset") resetDay().catch(() => {});
    else if (act === "theme") toggleTheme();
    else if (act === "palette") onPalette();
    else if (act === "collapse") toggleCollapse(shell);
    else if (act === "bell") openNotifications(el);
    else if (act === "user") openUserMenu(el, onSignOut, onTour);
  });
  on(shell, "click", "[data-w]", (e, el) => { setWeather(el.dataset.w).catch(() => {}); });
  $("[data-live]", shell).addEventListener("change", (e) => {
    setLiveMode(e.target.checked).catch(() => { e.target.checked = !e.target.checked; });
  });

  onThemeChange((t) => setHTML($('[data-act="theme"]', shell), icon(t === "dark" ? "sun" : "moon")));

  // ---- live updates from the store
  const unsubs = [
    store.on("state", () => renderState(shell)),
    store.on("live", () => renderLive(shell)),
    store.on("notifications", () => renderBadge(shell)),
    store.on("autoplay", (on) => {
      const b = $('[data-act="auto"]', shell);
      b.classList.toggle("is-playing", on);
      b.setAttribute("aria-pressed", String(on));
      setHTML(b, html`${icon(on ? "pause" : "play")}<span class="hide-xl">${on ? "Pause" : "Auto-play"}</span>`);
    }),
    store.on("user", () => renderUser(shell)),
    store.on("map", (m) => { if (m?.village) setText($("[data-village]", shell), `${m.village.name} · ${m.village.district.split(",")[0]}`); }),
  ];
  renderState(shell); renderLive(shell); renderBadge(shell); renderUser(shell);

  return {
    main: $("#main", shell),
    setActive(route) {
      $$(".nav__item[data-route]", shell).forEach((a) => {
        if (a.dataset.route === route) a.setAttribute("aria-current", "page"); else a.removeAttribute("aria-current");
      });
    },
    destroy() { unsubs.forEach((u) => u()); closePopover(); },
  };
}

function toggleCollapse(shell) {
  const c = shell.classList.toggle("is-collapsed");
  try { localStorage.setItem(COLLAPSE_KEY, c ? "1" : "0"); } catch {}
  const b = shell.querySelector('[data-act="collapse"]');
  b.setAttribute("aria-label", c ? "Expand sidebar" : "Collapse sidebar");
  setHTML(b, html`${icon("sidebar")}<span>${c ? "Expand" : "Collapse"}</span>`);
  window.dispatchEvent(new Event("resize"));
}

function renderState(shell) {
  const s = store.get("state");
  if (!s) return;
  setText($("[data-clock]", shell), hh(s.hour));
  setText($("[data-dayfrac]", shell), String(s.hour).padStart(2, "0") + "/24");
  const part = s.hour < 6 ? "Night" : s.hour < 12 ? "Morning" : s.hour < 17 ? "Afternoon" : s.hour < 21 ? "Evening" : "Night";
  setText($("[data-daypart]", shell), part);
  $("[data-pin]", shell).style.left = (s.hour / 24) * 100 + "%";
  $$("[data-w]", shell).forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.w === s.weather)));
  const live = $("[data-live]", shell);
  if (typeof s.liveMode === "boolean") live.checked = s.liveMode;
}

function renderLive(shell) {
  const l = store.get("live");
  const chip = $("[data-livechip]", shell);
  const err = store.get("errors").live;
  if (l && l.available) {
    chip.className = "livechip hide-lg";
    setHTML(chip, html`<span class="dot ${l.liveMode ? "dot--ok" : ""}"></span><b>${l.temperatureC?.toFixed?.(1) ?? "–"}°C</b><span>${Math.round(l.cloudCoverPct ?? 0)}% cloud</span><span>${Math.round(l.windKmh ?? 0)} km/h</span>`);
    chip.title = `Live from ${l.source || "Open-Meteo"}: maps to ${l.mappedWeather || "?"}`;
    if (typeof l.liveMode === "boolean") $("[data-live]", shell).checked = l.liveMode;
  } else {
    chip.className = "livechip livechip--off hide-lg";
    setHTML(chip, html`<span class="dot dot--off"></span><span>${l && l.error ? "Weather offline" : err ? "Not available" : "Connecting"}</span>`);
    chip.title = (l && l.error) || err || "";
  }
}

function renderBadge(shell) {
  const nfy = store.get("notifications");
  const badge = $("[data-badge]", shell);
  const count = $("[data-nav-count]", shell);
  const u = nfy.unread || 0;
  badge.hidden = count.hidden = u === 0;
  setText(badge, u > 99 ? "99+" : u);
  setText(count, u > 99 ? "99+" : u);
  $('[data-act="bell"]', shell).setAttribute("aria-label", `Notifications, ${u} unread`);
}

function renderUser(shell) {
  const u = store.get("user");
  const name = (u && (u.displayName || u.username)) || "Operator";
  setText($("[data-initials]", shell), name.split(/\s+/).map((p) => p[0]).slice(0, 2).join("").toUpperCase());
}

function openNotifications(anchor) {
  if (anchor.getAttribute("aria-expanded") === "true") { closePopover(); return; }
  const nfy = store.get("notifications");
  const items = nfy.items.slice(0, 8);
  const content = fromHTML(html`
    <div class="notif-pop">
      <div class="pop__head"><h3>Notifications</h3><span class="eyebrow">${nfy.unread} unread</span></div>
      <div class="pop__body">
        ${items.length ? html`<ul class="feed">${items.map((n) => html`
          <li class="feed__item ${n.read ? "" : "is-unread"}" data-level="${n.level}">
            ${icon(levelIcon(n.level))}
            <div><div class="feed__title">${n.title}</div><div class="feed__msg">${n.message}</div></div>
            <div class="feed__meta">${n.hour !== undefined && n.hour !== null ? hh(n.hour) : ""}<br>${ago(n.createdAt)}</div>
          </li>`)}</ul>` : html`<div class="state">${icon("bell")}<div class="state__msg">${store.get("errors").notifications || "No notifications yet."}</div></div>`}
      </div>
      <div class="pop__foot">
        <button class="btn btn--ghost btn--sm" type="button" data-pop="read">${icon("check")}Mark all read</button>
        <a class="btn btn--sm" href="#/alerts" data-pop="all">View all</a>
      </div>
    </div>`);
  const pop = popover(anchor, content, { className: "" });
  on(content, "click", "[data-pop]", (e, el) => {
    if (el.dataset.pop === "read") markAllRead();
    pop.close();
  });
}

function openUserMenu(anchor, onSignOut, onTour) {
  if (anchor.getAttribute("aria-expanded") === "true") { closePopover(); return; }
  const u = store.get("user") || {};
  const content = fromHTML(html`
    <div class="menu" role="menu" style="width:240px">
      <div class="menu__head"><strong>${u.displayName || u.username || "Operator"}</strong><span class="eyebrow">${u.role || "Operator"} · ${u.username || "guest"}</span></div>
      <div class="menu__sep"></div>
      <button class="menu__item" role="menuitem" data-m="settings">${icon("settings")}Settings</button>
      <button class="menu__item" role="menuitem" data-m="tour">${icon("tour")}Take the tour</button>
      <button class="menu__item" role="menuitem" data-m="help">${icon("help")}Help and shortcuts</button>
      <div class="menu__sep"></div>
      <button class="menu__item" role="menuitem" data-m="out">${icon("logout")}Sign out</button>
    </div>`);
  const pop = popover(anchor, content);
  content.querySelector("button").focus();
  on(content, "click", "[data-m]", (e, el) => {
    pop.close();
    const m = el.dataset.m;
    if (m === "out") onSignOut();
    else if (m === "tour") onTour();
    else go(m);
  });
}
