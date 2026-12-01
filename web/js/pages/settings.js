// Settings: appearance, simulation controls, live weather, assistant status, account.
import { html, setHTML, $, on } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { store } from "../core/store.js";
import { currentTheme, setTheme } from "../core/theme.js";
import { resetDay, setWeather, setLiveMode, setAutoplay, loadAssistantStatus } from "../core/sync.js";
import { appSession, signOut } from "../main.js";
import { pageHead } from "./common.js";

export default {
  title: "Settings",
  mount(root) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 10 · Manage", "Settings", "")}
      <div class="grid-12">
        <section class="panel c-6 c-md-12">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Appearance</h2></div></div>
          <div class="panel__body stack">
            <div class="seg" role="group" aria-label="Theme" data-theme-seg>
              <button type="button" data-theme="light">${icon("sun")}Light</button><button type="button" data-theme="dark">${icon("moon")}Dark</button>
            </div>
            <p class="field__hint">Shortcut: press T anywhere.</p>
          </div>
        </section>
        <section class="panel c-6 c-md-12">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Simulation</h2></div></div>
          <div class="panel__body stack">
            <div class="seg" role="group" aria-label="Weather" data-weather-seg>
              <button type="button" data-w="SUNNY">${icon("sun")}Sunny</button><button type="button" data-w="CLOUDY">${icon("cloud")}Cloudy</button><button type="button" data-w="STORMY">${icon("storm")}Stormy</button>
            </div>
            <label class="switch"><input type="checkbox" data-auto><span class="switch__track"></span>Auto-play (one hour every 1.6 s)</label>
            <label class="switch"><input type="checkbox" data-live><span class="switch__track"></span>Follow live weather (Open-Meteo)</label>
            <div><button class="btn" type="button" data-act="reset">${icon("reset")}Start a new day at 08:00</button></div>
          </div>
        </section>
        <section class="panel c-6 c-md-12">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">C</span><h2>AI assistant</h2></div></div>
          <div class="panel__body" data-asst></div>
        </section>
        <section class="panel c-6 c-md-12">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">D</span><h2>Account</h2></div></div>
          <div class="panel__body stack" data-account></div>
        </section>
      </div>
    </div>`);

    function render() {
      root.querySelectorAll("[data-theme]").forEach((b) => b.setAttribute("aria-pressed", String(b.dataset.theme === currentTheme())));
      const s = store.get("state");
      root.querySelectorAll("[data-w]").forEach((b) => b.setAttribute("aria-pressed", String(!!s && s.weather === b.dataset.w)));
      $("[data-auto]", root).checked = !!store.get("autoplay");
      $("[data-live]", root).checked = !!(store.get("live")?.liveMode || s?.liveMode);
      const a = store.get("assistant");
      const provs = a?.providers || [];
      setHTML($("[data-asst]", root), html`${a ? html`<table class="table"><thead><tr><th>#</th><th>Provider</th><th>Status</th></tr></thead><tbody>
        ${provs.map((p, i) => html`<tr><td class="mono">${i + 1}</td><td>${p.label}<br><span class="mono muted" style="font-size:11px">${p.ready ? p.model : p.problem}</span></td><td>${p.ready ? html`<span class="tag tag--ok">Ready</span>` : html`<span class="tag">Off</span>`}</td></tr>`)}
        </tbody></table>` : "Checking…"}
        <p class="field__hint" style="margin-top:12px">Questions go to the first ready provider; if it fails, the next one answers. Keys live only in <span class="mono">config/groq.properties</span> and <span class="mono">config/gemini.properties</span> on the server, never in the browser. The order is set in <span class="mono">config/assistant.properties</span>.</p>
        <div style="margin-top:12px"><button class="btn btn--sm" type="button" data-act="asst">${icon("reset")}Check again</button></div>`);
      const u = store.get("user") || {};
      setHTML($("[data-account]", root), html`<dl class="kv kv--left"><dt>Name</dt><dd>${u.displayName || u.username || "–"}</dd><dt>Username</dt><dd class="mono">${u.username || "–"}</dd><dt>Role</dt><dd>${u.role || "–"}</dd></dl>
        <p class="field__hint">Passwords are stored as PBKDF2 hashes with a per-user salt. Sessions expire after 8 hours.</p>
        ${appSession.authMode === "server" ? html`<div><button class="btn" type="button" data-act="logout">${icon("logout")}Sign out</button></div>` : ""}`);
    }

    const offs = [
      on(root, "click", "[data-theme]", (e, el) => { setTheme(el.dataset.theme); render(); }),
      on(root, "click", "[data-w]", (e, el) => setWeather(el.dataset.w).catch(() => {})),
      on(root, "change", "[data-auto]", (e, el) => setAutoplay(el.checked)),
      on(root, "change", "[data-live]", (e, el) => setLiveMode(el.checked).catch(() => { el.checked = !el.checked; })),
      on(root, "click", "[data-act]", (e, el) => {
        if (el.dataset.act === "reset") resetDay().catch(() => {});
        if (el.dataset.act === "asst") loadAssistantStatus();
        if (el.dataset.act === "logout") signOut();
      }),
    ];
    const unsubs = ["state", "autoplay", "live", "assistant", "user"].map((k) => store.on(k, render));
    render();
    return () => { offs.forEach((o) => o()); unsubs.forEach((u) => u()); };
  },
};
