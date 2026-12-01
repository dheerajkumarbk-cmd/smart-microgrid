// Alerts: the notifications table (Observer pattern: the grid raises events,
// the notification service stores them, this page shows them).
import { html, setHTML, $, on } from "../core/dom.js";
import { icon, levelIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { hh, dateTime } from "../core/format.js";
import { markAllRead } from "../core/sync.js";
import { pageHead, emptyBox } from "./common.js";

const LEVELS = ["ALL", "CRITICAL", "WARN", "INFO"];

export default {
  title: "Alerts",
  mount(root) {
    let level = "ALL";
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 09 · Manage", "Alerts", "Raised automatically: load shedding, battery low or full, diesel started, buildings changed, AI-predicted shortages and unusual demand.",
        html`<button class="btn" type="button" data-act="read">${icon("check")}Mark all read</button>`)}
      <section class="panel">
        <div class="searchbar"><div class="seg" role="group" aria-label="Level">${LEVELS.map((l) => html`<button type="button" data-level="${l}" aria-pressed="${l === level}">${l === "ALL" ? "All" : l === "WARN" ? "Warning" : l.charAt(0) + l.slice(1).toLowerCase()}</button>`)}</div><span class="eyebrow filter-seg" data-count></span></div>
        <div data-list></div>
      </section>
    </div>`);

    function render() {
      const nfy = store.get("notifications");
      const items = nfy.items.filter((x) => level === "ALL" || x.level === level);
      $("[data-count]", root).textContent = `${nfy.unread} unread · ${nfy.items.length} total`;
      setHTML($("[data-list]", root), items.length
        ? html`<ul class="feed">${items.map((x) => html`<li class="feed__item ${x.read ? "" : "is-unread"}" data-level="${x.level}">${icon(levelIcon(x.level))}<div><div class="feed__title">${x.title}</div><div class="feed__msg">${x.message}</div></div><div class="feed__meta">${x.hour != null && x.hour >= 0 ? "Sim " + hh(x.hour) : ""}<br>${dateTime(x.createdAt)}</div></li>`)}</ul>`
        : emptyBox("No alerts", store.get("errors").notifications || "Run the clock on the Live grid; alerts appear as things happen.", "bell"));
    }

    const offs = [
      on(root, "click", "[data-level]", (e, el) => { level = el.dataset.level; root.querySelectorAll("[data-level]").forEach((b) => b.setAttribute("aria-pressed", String(b === el))); render(); }),
      on(root, "click", "[data-act=read]", () => markAllRead()),
    ];
    const unsub = store.on("notifications", render);
    render();
    return () => { offs.forEach((o) => o()); unsub(); };
  },
};
