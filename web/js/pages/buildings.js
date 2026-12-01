// Buildings: the `buildings` table as a searchable, sortable list with
// connect / edit / delete (CRUD over the REST API).
import { html, setHTML, $, on } from "../core/dom.js";
import { icon, typeIcon } from "../core/icons.js";
import { api } from "../core/api.js";
import { store } from "../core/store.js";
import { kw, dateTime, typeLabel } from "../core/format.js";
import { loadMap, loadState } from "../core/sync.js";
import { confirmDialog } from "../components/overlay.js";
import { toast } from "../components/toast.js";
import { pageHead, loadingBox, errorBox, emptyBox, prio, statusTag } from "./common.js";

const COLS = [
  { key: "name", label: "Building" }, { key: "priorityRank", label: "Priority" }, { key: "ratedKw", label: "Rated", r: true },
  { key: "demand", label: "Demand now", r: true }, { key: "connected", label: "Status" }, { key: "createdAt", label: "Added" },
];

export default {
  title: "Buildings",
  mount(root) {
    let rows = null, error = null, query = "", sort = { key: "priorityRank", dir: 1 }, editing = null;

    setHTML(root, html`<div class="page">
      ${pageHead("Plate 08 · Manage", "Buildings", "Every building is a row in the database. Priority comes from its type (a JOIN with building_types).",
        html`<a class="btn btn--primary" href="#/map">${icon("plus")}Add on the map</a>`)}
      <section class="panel">
        <div class="searchbar"><div class="input-wrap">${icon("search")}<input class="input" type="search" placeholder="Search name, type or notes" data-q aria-label="Search buildings"></div><span class="eyebrow" data-count></span></div>
        <div class="table-wrap" data-table>${loadingBox()}</div>
        <div data-drawer></div>
      </section>
    </div>`);

    async function load() {
      try { rows = await api.get("/api/buildings"); error = null; } catch (e) { error = e.message; }
      render();
    }

    function render() {
      const host = $("[data-table]", root);
      if (error) { setHTML(host, errorBox(error)); return; }
      if (!rows) { setHTML(host, loadingBox()); return; }
      const q = query.toLowerCase();
      const list = rows.filter((b) => !q || [b.name, b.type, b.notes, b.priority].some((v) => v && String(v).toLowerCase().includes(q)))
        .sort((a, b) => { const x = a[sort.key], y = b[sort.key]; return (x > y ? 1 : x < y ? -1 : 0) * sort.dir; });
      $("[data-count]", root).textContent = `${list.length} of ${rows.length}`;
      if (!list.length) { setHTML(host, emptyBox(rows.length ? "No match" : "No buildings yet", rows.length ? "Try another search." : "Add one on the village map.", "buildings")); return; }
      setHTML(host, html`<table class="table"><thead><tr>
        ${COLS.map((c) => html`<th class="${c.r ? "r" : ""}" aria-sort="${sort.key === c.key ? (sort.dir > 0 ? "ascending" : "descending") : "none"}"><button type="button" data-sort="${c.key}">${c.label}${sort.key === c.key ? icon(sort.dir > 0 ? "arrowUp" : "arrowDown") : ""}</button></th>`)}
        <th class="r">Actions</th></tr></thead><tbody>
        ${list.map((b) => html`<tr>
          <td><span class="row">${icon(typeIcon(b.type))}<span>${b.name}<br><span class="muted" style="font-size:11px">${typeLabel(b.type)}${b.notes ? " · " + b.notes : ""}</span></span></span></td>
          <td>${prio(b.priority, b.priorityRank)}</td><td class="r">${kw(b.ratedKw)} kW</td><td class="r">${kw(b.demand)} kW</td>
          <td>${statusTag(b)}</td><td class="mono" style="font-size:12px">${dateTime(b.createdAt)}</td>
          <td class="r"><span class="row" style="justify-content:flex-end">
            <button class="btn btn--sm" type="button" data-act="toggle" data-id="${b.id}">${icon("power")}${b.connected ? "Disconnect" : "Connect"}</button>
            <button class="icon-btn" type="button" data-act="edit" data-id="${b.id}" aria-label="Edit ${b.name}">${icon("edit")}</button>
            <button class="icon-btn" type="button" data-act="delete" data-id="${b.id}" aria-label="Delete ${b.name}">${icon("trash")}</button>
          </span></td></tr>`)}
      </tbody></table>`);
    }

    function renderDrawer() {
      const host = $("[data-drawer]", root);
      const b = editing && rows?.find((x) => x.id === editing);
      if (!b) { setHTML(host, html``); return; }
      setHTML(host, html`<form class="drawer" data-edit>
        <p class="eyebrow">Edit building #${b.id}</p>
        <div class="form-grid" style="margin-top:12px">
          <div class="field"><label for="bd-name">Name</label><input class="input" id="bd-name" name="name" maxlength="60" value="${b.name}" required></div>
          <div class="field"><label for="bd-kw">Rated kW</label><input class="input input--num" id="bd-kw" name="ratedKw" type="number" min="0.1" max="500" step="0.1" value="${b.ratedKw}" required></div>
          <div class="field span-2"><label for="bd-notes">Notes</label><textarea class="textarea" id="bd-notes" name="notes" maxlength="300">${b.notes || ""}</textarea></div>
        </div>
        <p class="form-error" data-err role="alert"></p>
        <div class="form-actions"><button class="btn" type="button" data-act="cancel">Cancel</button><button class="btn btn--primary" type="submit">${icon("check")}Save</button></div>
      </form>`);
      $("#bd-name", host).focus();
    }

    async function refreshAll() { await load(); loadMap(); loadState(); }

    const offs = [
      on(root, "input", "[data-q]", (e, el) => { query = el.value; render(); }),
      on(root, "click", "[data-sort]", (e, el) => { const k = el.dataset.sort; sort = { key: k, dir: sort.key === k ? -sort.dir : 1 }; render(); }),
      on(root, "click", "[data-act]", async (e, el) => {
        const id = Number(el.dataset.id), b = rows?.find((x) => x.id === id), act = el.dataset.act;
        if (act === "cancel") { editing = null; renderDrawer(); return; }
        if (!b) return;
        if (act === "edit") { editing = id; renderDrawer(); return; }
        if (act === "toggle") {
          el.disabled = true;
          try { await api.post(`/api/buildings/${id}/toggle`); await refreshAll(); } catch (err) { toast({ level: "WARN", title: "Could not switch " + b.name, message: err.message }); el.disabled = false; }
        }
        if (act === "delete") {
          const ok = await confirmDialog({ title: `Delete ${b.name}?`, message: "The row is removed from the database. This cannot be undone.", confirmLabel: "Delete building", danger: true });
          if (!ok) return;
          try { await api.del(`/api/buildings/${id}`); toast({ level: "OK", title: "Building deleted", message: b.name }); if (editing === id) { editing = null; renderDrawer(); } await refreshAll(); }
          catch (err) { toast({ level: "WARN", title: "Could not delete", message: err.message }); }
        }
      }),
      on(root, "submit", "[data-edit]", async (e, form) => {
        e.preventDefault();
        const f = new FormData(form);
        try {
          await api.put(`/api/buildings/${editing}`, { name: String(f.get("name")).trim(), ratedKw: Number(f.get("ratedKw")), notes: String(f.get("notes")) });
          toast({ level: "OK", title: "Building updated", message: String(f.get("name")) });
          editing = null; renderDrawer(); await refreshAll();
        } catch (err) { $("[data-err]", form).textContent = err.message; }
      }),
    ];
    const unsub = store.on("state", () => { if (rows) load(); });
    load();
    return () => { offs.forEach((o) => o()); unsub(); };
  },
};
