// Village map page: survey-style plan with the power network, layers,
// building details (toggle / edit / delete) and an "Add building" mode.
import { html, setHTML, fromHTML, $, on } from "../core/dom.js";
import { icon, typeIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { api } from "../core/api.js";
import { hh, kw, n, dateTime, typeLabel } from "../core/format.js";
import { VillageMap, T, VIRIDIS, HEAT_MAX_KW } from "../map/village-map.js";
import { occupancy, placementProblem } from "../map/geo.js";
import { loadMap, loadState, toggleBuilding } from "../core/sync.js";
import { confirmDialog, popover } from "../components/overlay.js";
import { toast } from "../components/toast.js";
import { loadingBox, errorBox, prio, statusTag } from "./common.js";

const SCALE_M_PER_TILE = 25; // one tile = 25 m on the ground

export default {
  title: "Village map",
  mount(root) {
    setHTML(root, html`<div class="page page--full"><div class="mappage">
      <div class="mappage__canvas" data-tour="map">
        <div data-map style="position:absolute;inset:0">${loadingBox("Loading the village map")}</div>
        <div class="map-head"><span class="plate">Plate 03 · Village map</span><h1 data-vname>Village</h1><span class="eyebrow" data-vmeta></span></div>
        <div class="map-tools">
          <button class="btn" type="button" data-act="layers" aria-haspopup="dialog" aria-expanded="false">${icon("layers")}Layers</button>
          <button class="btn btn--primary" type="button" data-act="add">${icon("plus")}Add building</button>
        </div>
        <div class="map-zoom" role="group" aria-label="Zoom">
          <button type="button" data-act="zin" aria-label="Zoom in">${icon("plus")}</button>
          <button type="button" data-act="zout" aria-label="Zoom out">${icon("minus")}</button>
          <button type="button" data-act="zreset" aria-label="Reset view">${icon("crosshair")}</button>
        </div>
        <div class="map-scale" aria-hidden="true">
          <svg class="north" viewBox="0 0 26 34"><path d="M13 2 20 24 13 19 6 24Z" fill="currentColor"/><path d="M13 2 13 19 6 24Z" fill="var(--panel)" stroke="currentColor" stroke-width="1"/><text x="13" y="33" text-anchor="middle" font-family="var(--f-serif)" font-size="9" fill="currentColor">N</text></svg>
          <div class="scalebar"><div class="scalebar__bar" data-scalebar style="width:80px"></div><div class="row row--between"><span>0</span><span data-scalelbl>100 m</span></div></div>
        </div>
      </div>
      <aside class="mappage__side" data-side aria-live="polite"></aside>
    </div></div>`);

    const host = $("[data-map]", root), side = $("[data-side]", root);
    let vm = null, selected = null, mode = "legend", addType = null, addError = "";
    const layers = { base: true, network: true, labels: true, heat: false };

    function mapData() { return store.get("map"); }
    function checkPlacement(x, y, w, h) {
      const m = mapData();
      return m ? placementProblem(m, x, y, w, h, occupancy(m)) : "Map not loaded";
    }

    function ensureMap() {
      const m = mapData();
      if (!m) { setHTML(host, store.get("errors").map ? errorBox(store.get("errors").map, "Map not available") : loadingBox("Loading the village map")); return; }
      if (!vm) {
        setHTML(host, html``);
        vm = new VillageMap(host, { onSelect: select, onPlace: place, checkPlacement, onView: updateScale });
        vm.setLayers(layers);
        const want = sessionStorage.getItem("mg.select");
        if (want) { sessionStorage.removeItem("mg.select"); const b = m.buildings.find((x) => String(x.id) === want || x.name === want); if (b) selected = b.id; }
        if (sessionStorage.getItem("mg.addMode")) { sessionStorage.removeItem("mg.addMode"); mode = "add"; }
      }
      vm.setData(m);
      vm.select(selected);
      if (addType) vm.setAddType(addType);
      vm.setHour(store.get("state")?.hour ?? 12);
      $("[data-vname]", root).textContent = m.village?.name || "Village";
      $("[data-vmeta]", root).textContent = `${m.village?.district || ""} · ${n(m.village?.lat, 2)}N ${n(m.village?.lon, 2)}E`;
      updateScale();
      if (!side.querySelector("form")) renderSide(); // do not wipe a form the user is typing in
    }

    function updateScale() {
      if (!vm) return;
      const px = vm.pxPerUnit() * T; // pixels per tile
      const targets = [25, 50, 100, 200, 250, 500];
      const metres = targets.find((m) => (m / SCALE_M_PER_TILE) * px >= 70) || 500;
      $("[data-scalebar]", root).style.width = Math.round((metres / SCALE_M_PER_TILE) * px) + "px";
      $("[data-scalelbl]", root).textContent = metres + " m";
    }

    function select(id) {
      if (mode === "add") return;
      selected = id;
      mode = id ? "detail" : "legend";
      vm && vm.select(id);
      renderSide();
    }

    // ------------------------------------------------------------ side panel
    function renderSide() {
      if (mode === "add") return renderAdd();
      const m = mapData();
      const b = m && selected != null ? m.buildings.find((x) => x.id === selected) : null;
      if (mode === "detail" && b) return renderDetail(b);
      mode = "legend";
      renderLegend(m);
    }

    function renderLegend(m) {
      const bs = m?.buildings || [];
      const cut = bs.filter((b) => b.connected && !b.powered).length;
      setHTML(side, html`
        <div class="side-sec"><p class="eyebrow">Map key</p><h2 style="margin-top:4px">Survey plan with utility layer</h2><p class="muted" style="font-size:13px;margin-top:6px">Click a building for details. Drag to pan, scroll to zoom.</p></div>
        <div class="side-sec"><div class="kv">
          <dt>Buildings</dt><dd>${bs.length}</dd><dt>Powered</dt><dd>${bs.filter((b) => b.connected && b.powered).length}</dd>
          <dt>Cut this hour</dt><dd class="${cut ? "signal" : ""}">${cut}</dd><dt>Switched off</dt><dd>${bs.filter((b) => !b.connected).length}</dd>
        </div></div>
        <div class="side-sec"><p class="eyebrow" style="margin-bottom:10px">Legend</p><div class="legend-map">
          <div><svg viewBox="0 0 28 16"><rect x="4" y="2" width="20" height="12" fill="var(--map-bldg)" stroke="var(--map-bldg-edge)"/></svg>Building, powered</div>
          <div><svg viewBox="0 0 28 16"><rect x="4" y="2" width="20" height="12" fill="var(--signal-wash)" stroke="var(--signal)" stroke-width="1.5"/></svg>Building, cut by the controller</div>
          <div><svg viewBox="0 0 28 16"><rect x="4" y="2" width="20" height="12" fill="none" stroke="var(--ink-3)" stroke-dasharray="3 2"/></svg>Building, switched off</div>
          <div><svg viewBox="0 0 28 16"><path d="M2 8h24" stroke="var(--map-line)" stroke-width="1.3"/><circle cx="14" cy="8" r="2.2" fill="var(--map-ground)" stroke="var(--map-line)"/></svg>Overhead line and pole</div>
          <div><svg viewBox="0 0 28 16"><path d="M2 8h24" stroke="var(--solar)" stroke-width="2.4" stroke-dasharray="2 6"/></svg>Power flow (faster = more kW)</div>
          <div><svg viewBox="0 0 28 16"><rect x="9" y="3" width="10" height="10" fill="var(--map-ground)" stroke="var(--signal)" stroke-width="1.2"/><path d="M10 12 18 4" stroke="var(--signal)" stroke-width="1.4"/></svg>Breaker open (feeder cut)</div>
          <div><svg viewBox="0 0 28 16"><rect x="6" y="1" width="14" height="14" fill="none" stroke="var(--map-line)" stroke-dasharray="2 2"/><rect x="9" y="4" width="8" height="8" fill="none" stroke="var(--map-line)"/><path d="M9 4l8 8M17 4l-8 8" stroke="var(--map-line)"/></svg>Substation</div>
          <div><svg viewBox="0 0 28 16"><path d="M2 12c6-8 18-8 24 0" fill="none" stroke="var(--map-contour)"/></svg>Contour, 5 m interval</div>
        </div>
        <div class="heat-key" title="Viridis: perceptually uniform and colour-blind safe">
          <span class="eyebrow">Demand heat layer (kW)</span>
          <div class="heat-key__bar" style="background:linear-gradient(90deg, ${VIRIDIS.join(", ")})"></div>
          <div class="row row--between"><span>0</span><span>${HEAT_MAX_KW / 2}</span><span>${HEAT_MAX_KW}+</span></div>
          <p class="field__hint">Viridis scale: even steps in kW look even, readable for colour-blind viewers. Turn on under Layers.</p>
        </div></div>
        <div class="side-sec"><p class="eyebrow" style="margin-bottom:8px">Sources now</p><div class="kv">${(m?.sources || []).map((s) => html`<dt>${s.type}</dt><dd>${kw(s.output)} kW${s.chargePercent != null ? html` · ${Math.round(s.chargePercent)}%` : ""}</dd>`)}</div></div>`);
    }

    function renderDetail(b) {
      setHTML(side, html`
        <div class="side-sec">
          <div class="row row--between"><span class="eyebrow">Building #${b.id}</span><button class="icon-btn" type="button" data-s="close" aria-label="Close details">${icon("close")}</button></div>
          <h2 style="margin-top:4px">${b.name}</h2>
          <div class="row" style="margin-top:10px">${statusTag(b)}<span class="tag">${typeLabel(b.type)}</span></div>
        </div>
        <div class="side-sec"><dl class="kv">
          <dt>Priority</dt><dd>${prio(b.priority, b.priorityRank)}</dd>
          <dt>Rated</dt><dd class="mono">${kw(b.ratedKw)} kW</dd>
          <dt>Demand now</dt><dd class="mono">${kw(b.demand)} kW</dd>
          <dt>Grid ref</dt><dd class="mono">${"ABCDEFGHIJKLMNOPQRSTUVWXYZ"[b.x] || b.x}${b.y + 1}</dd>
          <dt>Created</dt><dd>${dateTime(b.createdAt)}</dd>
        </dl>${b.notes ? html`<p style="margin-top:14px;font-size:13px" class="ink2">${b.notes}</p>` : ""}</div>
        <div class="side-sec" data-edit-host>
          <div class="row row--wrap">
            <button class="btn ${b.connected ? "" : "btn--primary"}" type="button" data-s="toggle">${icon("power")}${b.connected ? "Switch off" : "Switch on"}</button>
            <button class="btn" type="button" data-s="edit">${icon("edit")}Edit</button>
            <button class="btn btn--danger" type="button" data-s="delete">${icon("trash")}Delete</button>
          </div>
        </div>`);
    }

    function renderEdit(b) {
      const hostEl = $("[data-edit-host]", side);
      setHTML(hostEl, html`<form class="stack" data-editform novalidate>
        <div class="field"><label for="ed-name">Name</label><input class="input" id="ed-name" name="name" maxlength="60" value="${b.name}" required></div>
        <div class="field"><label for="ed-kw">Rated kW</label><input class="input input--num" id="ed-kw" name="ratedKw" type="number" min="0.1" max="500" step="0.1" value="${b.ratedKw}"></div>
        <div class="field"><label for="ed-notes">Notes</label><textarea class="textarea" id="ed-notes" name="notes" maxlength="300">${b.notes || ""}</textarea></div>
        <div class="form-error" data-err hidden></div>
        <div class="form-actions"><button class="btn" type="button" data-s="cancel">Cancel</button><button class="btn btn--primary" type="submit">Save changes</button></div>
      </form>`);
      $("#ed-name", side).focus();
      $("[data-editform]", side).addEventListener("submit", async (e) => {
        e.preventDefault();
        const f = new FormData(e.target);
        const err = $("[data-err]", side);
        try {
          await api.put(`/api/buildings/${b.id}`, { name: String(f.get("name")).trim(), ratedKw: Number(f.get("ratedKw")), notes: String(f.get("notes") || "") });
          toast({ level: "OK", title: "Building updated", message: String(f.get("name")) });
          await Promise.all([loadMap(), loadState()]);
          renderSide();
        } catch (ex) { err.hidden = false; setHTML(err, html`${icon("warning")}<span>${ex.message}</span>`); }
      });
    }

    function renderAdd() {
      const types = store.get("types") || [];
      setHTML(side, html`
        <div class="side-sec"><div class="row row--between"><span class="eyebrow">Add building</span><button class="icon-btn" type="button" data-s="cancel-add" aria-label="Cancel adding">${icon("close")}</button></div>
          <h2 style="margin-top:4px">${addType ? "Place it on the map" : "Choose a type"}</h2>
          <p class="muted" style="font-size:13px;margin-top:6px">${addType ? "Move over the map: green outline means the spot is free. Click to place." : "The type sets its priority and footprint."}</p></div>
        <div class="side-sec">${types.length ? html`<div class="type-grid">${types.map((t) => html`<button class="type-btn" type="button" data-type="${t.type}" aria-pressed="${addType?.type === t.type}"><strong>${icon(typeIcon(t.type))}${typeLabel(t.type)}</strong><span>${t.priority} · ${t.w}x${t.h} · ${t.defaultRatedKw} kW</span></button>`)}</div>` : errorBox(store.get("errors").types || "Building types not loaded")}</div>
        ${addType ? html`<div class="side-sec"><form class="stack" data-addform novalidate>
          <div class="field"><label for="ad-name">Name</label><input class="input" id="ad-name" name="name" maxlength="60" placeholder="e.g. Gram Panchayat Office" required></div>
          <div class="field"><label for="ad-kw">Rated kW</label><input class="input input--num" id="ad-kw" name="ratedKw" type="number" min="0.1" max="500" step="0.1" value="${addType.defaultRatedKw}"></div>
          <div class="field"><label for="ad-notes">Notes (optional)</label><textarea class="textarea" id="ad-notes" name="notes" maxlength="300"></textarea></div>
          <p class="field__hint">${addType.description || ""}</p>
        </form></div>` : ""}
        <div class="side-sec" data-adderr ${addError ? "" : "hidden"}><div class="form-error">${icon("warning")}<span>${addError}</span></div></div>`);
    }

    async function place(g) {
      if (!addType) return;
      if (g.problem) { addError = g.problem; renderSideKeepForm(); return; }
      const nameEl = $("#ad-name", side);
      const name = nameEl ? nameEl.value.trim() : "";
      if (!name) { addError = "Enter a name first."; renderSideKeepForm(); nameEl && nameEl.focus(); return; }
      const body = { name, type: addType.type, x: g.x, y: g.y, ratedKw: Number($("#ad-kw", side).value) || addType.defaultRatedKw, notes: $("#ad-notes", side).value };
      try {
        const created = await api.post("/api/buildings", body);
        toast({ level: "OK", title: "Building added", message: `${name} placed at ${"ABCDEFGHIJKLMNOPQRSTUVWXYZ"[g.x]}${g.y + 1}.` });
        addType = null; addError = ""; mode = "detail"; selected = created?.id ?? null;
        vm.setAddType(null);
        renderSide();
        await Promise.all([loadMap(), loadState()]);
        renderSide();
      } catch (ex) { addError = ex.message; renderSideKeepForm(); }
    }

    function renderSideKeepForm() {
      const box = $("[data-adderr]", side);
      if (box) { box.hidden = !addError; setHTML(box, html`<div class="form-error">${icon("warning")}<span>${addError}</span></div>`); }
    }

    on(side, "click", "[data-s]", async (e, el) => {
      const a = el.dataset.s, m = mapData();
      const b = m?.buildings.find((x) => x.id === selected);
      if (a === "close") select(null);
      else if (a === "cancel-add") { mode = selected ? "detail" : "legend"; addType = null; addError = ""; vm && vm.setAddType(null); renderSide(); }
      else if (a === "toggle" && b) { el.disabled = true; try { await toggleBuilding(b); await loadMap(); } catch { el.disabled = false; } }
      else if (a === "edit" && b) renderEdit(b);
      else if (a === "cancel") renderSide();
      else if (a === "delete" && b) {
        const okDel = await confirmDialog({ title: `Delete ${b.name}?`, message: "The building and its feeder are removed from the database. This cannot be undone.", confirmLabel: "Delete building", danger: true });
        if (!okDel) return;
        try { await api.del(`/api/buildings/${b.id}`); toast({ level: "OK", title: "Building deleted", message: b.name }); select(null); await Promise.all([loadMap(), loadState()]); }
        catch (ex) { toast({ level: "CRITICAL", title: "Could not delete", message: ex.message }); }
      }
    });
    on(side, "click", "[data-type]", (e, el) => {
      addType = (store.get("types") || []).find((t) => t.type === el.dataset.type) || null;
      addError = "";
      vm && vm.setAddType(addType);
      renderAdd();
      const ne = $("#ad-name", side); ne && ne.focus();
    });

    on(root, "click", ".map-tools [data-act], .map-zoom [data-act]", (e, el) => {
      const a = el.dataset.act;
      if (a === "zin") vm && vm.zoomAt(1.3);
      else if (a === "zout") vm && vm.zoomAt(1 / 1.3);
      else if (a === "zreset") vm && vm.resetView();
      else if (a === "add") { mode = "add"; selected = null; vm && vm.select(null); renderSide(); }
      else if (a === "layers") openLayers(el);
    });

    function openLayers(anchor) {
      const names = { base: "Base map", network: "Power network", labels: "Labels", heat: "Demand heat" };
      const content = fromHTML(html`<div class="map-layers">${Object.keys(names).map((k) => html`<label><span>${names[k]}</span><span class="switch"><input type="checkbox" data-layer-k="${k}" ${layers[k] ? "checked" : ""}><span class="switch__track"></span></span></label>`)}</div>`);
      popover(anchor, content);
      content.addEventListener("change", (e) => { const k = e.target.dataset.layerK; layers[k] = e.target.checked; vm && vm.setLayers({ [k]: e.target.checked }); });
    }

    const onKey = (e) => { if (e.key === "Escape" && mode === "add") { mode = "legend"; addType = null; vm && vm.setAddType(null); renderSide(); } };
    document.addEventListener("keydown", onKey);
    const onResize = () => updateScale();
    window.addEventListener("resize", onResize);

    const unsubs = [
      store.on("map", ensureMap),
      store.on("types", () => mode === "add" && renderAdd()),
      store.on("state", (s) => vm && s && vm.setHour(s.hour)),
      store.on("errors", () => !vm && ensureMap()),
    ];
    ensureMap();
    loadMap();
    return () => { unsubs.forEach((u) => u()); document.removeEventListener("keydown", onKey); window.removeEventListener("resize", onResize); };
  },
};
