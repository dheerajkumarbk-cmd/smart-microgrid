// Cartographic plan of the village (survey-map style) with the power
// network drawn on top as a utility layer. Builds the SVG once per layout
// and then updates powered / flow / output state in place.
import { esc } from "../core/dom.js";
import { seeded, blob, noiseTable, occupancy, routeCable, corners, roadTiles } from "./geo.js";

export const T = 40;          // SVG units per tile
const M = 30;                 // frame margin for coordinate ticks

const kwDur = (kw) => (kw > 0.05 ? Math.max(0.35, Math.min(4, 30 / kw)).toFixed(2) + "s" : "0s");
const letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";

/** Demand that maps to the top of the colour scale (kW). The largest demo building is 60 kW. */
export const HEAT_MAX_KW = 80;

/**
 * VIRIDIS colour scale (van der Walt & Smith, matplotlib default since 2015).
 * Chosen on purpose, not by taste:
 *  - perceptually uniform (built in the CAM02-UCS colour space): equal steps in kW look like equal steps in colour;
 *  - lightness rises monotonically, so the order still reads in greyscale / on a projector;
 *  - safe for the common kinds of colour blindness (no red-green contrast).
 * These are 9 evenly spaced samples of the published 256-entry table; we interpolate linearly between them.
 */
export const VIRIDIS = ["#440154", "#472d7b", "#3b528b", "#2c728e", "#21918c", "#28ae80", "#5ec962", "#addc30", "#fde725"];

export function viridis(t) {
  const x = Math.max(0, Math.min(1, t)) * (VIRIDIS.length - 1);
  const i = Math.min(VIRIDIS.length - 2, Math.floor(x)), f = x - i;
  const a = hexRgb(VIRIDIS[i]), b = hexRgb(VIRIDIS[i + 1]);
  return "#" + a.map((v, k) => Math.round(v + (b[k] - v) * f).toString(16).padStart(2, "0")).join("");
}
function hexRgb(h) { return [1, 3, 5].map((k) => parseInt(h.slice(k, k + 2), 16)); }

function layoutKey(m) {
  return JSON.stringify([m.village, m.substation, m.roads, m.features, (m.sources || []).map((s) => [s.name, s.x, s.y, s.w, s.h]), (m.buildings || []).map((b) => [b.id, b.name, b.type, b.x, b.y, b.w, b.h])]);
}

export class VillageMap {
  constructor(host, opts = {}) {
    this.host = host;
    this.opts = opts;
    this.layers = { base: true, network: true, labels: true, heat: false, ...(opts.layers || {}) };
    this.view = { k: 1, tx: 0, ty: 0 };
    this.key = null;
    this.data = null;
    this.selected = null;
    this.addType = null;
    host.classList.add("vmap");
    host.innerHTML = `<svg class="vmap__svg" role="img" aria-label="Village map"></svg><div class="vmap__tip" hidden></div>`;
    this.svg = host.querySelector("svg");
    this.tip = host.querySelector(".vmap__tip");
    if (opts.interactive !== false) this.bind();
  }

  /** Full or in-place update depending on whether the layout changed. */
  setData(map) {
    this.data = map;
    const key = layoutKey(map);
    if (key !== this.key) { this.key = key; this.build(); }
    this.refresh();
  }

  setLayers(l) { Object.assign(this.layers, l); this.applyLayers(); }
  applyLayers() {
    for (const k of ["base", "network", "labels", "heat"]) {
      const g = this.svg.querySelector(`[data-layer="${k}"]`);
      if (g) g.style.display = this.layers[k] ? "" : "none";
    }
  }

  // ----------------------------------------------------------- build
  build() {
    const m = this.data, V = m.village, W = V.width * T, H = V.height * T;
    this.W = W; this.H = H;
    const occ = occupancy(m);
    this.occ = occ;
    let s = `<defs>
      <pattern id="vm-hatch" width="7" height="7" patternUnits="userSpaceOnUse" patternTransform="rotate(45)"><line x1="0" y1="0" x2="0" y2="7" stroke="var(--map-field-hatch)" stroke-width="1.1"/></pattern>
      <pattern id="vm-hatch-off" width="6" height="6" patternUnits="userSpaceOnUse" patternTransform="rotate(-45)"><line x1="0" y1="0" x2="0" y2="6" stroke="var(--ink-4)" stroke-width="1"/></pattern>
      <pattern id="vm-dots" width="8" height="8" patternUnits="userSpaceOnUse"><circle cx="2" cy="2" r=".9" fill="var(--map-tree-edge)"/></pattern>
    </defs>`;
    s += `<g class="vmap__view">`;
    // ---- base
    s += `<g data-layer="base">`;
    s += `<rect x="0" y="0" width="${W}" height="${H}" fill="var(--map-ground)"/>`;
    for (let x = 0; x <= V.width; x++) s += `<line x1="${x * T}" y1="0" x2="${x * T}" y2="${H}" stroke="var(--map-grid)"/>`;
    for (let y = 0; y <= V.height; y++) s += `<line x1="0" y1="${y * T}" x2="${W}" y2="${y * T}" stroke="var(--map-grid)"/>`;
    s += this.contours();
    for (const f of m.features || []) s += this.feature(f);
    s += this.roads();
    s += `</g>`;
    s += `<g data-layer="heat" data-heat></g>`;
    // ---- network
    s += `<g data-layer="network">${this.network(occ)}</g>`;
    // ---- sources + buildings
    s += `<g data-sources>${(m.sources || []).map((src, i) => this.source(src, i)).join("")}</g>`;
    s += `<g data-buildings>${(m.buildings || []).map((b) => this.building(b)).join("")}</g>`;
    s += `<rect data-night x="0" y="0" width="${W}" height="${H}" fill="#14213d" opacity="0" pointer-events="none"/>`;
    s += `<g data-layer="labels" class="vmap__labels">${this.labels()}</g>`;
    s += `<g data-ghost></g>`;
    s += this.frame();
    s += `</g>`;
    this.svg.setAttribute("viewBox", `${-M} ${-M} ${W + 2 * M} ${H + 2 * M}`);
    this.svg.innerHTML = s;
    this.viewEl = this.svg.querySelector(".vmap__view");
    this.applyView();
    this.applyLayers();
  }

  contours() {
    // A hill around the wind turbine (or the top-left quarter if there is none).
    const wind = (this.data.sources || []).find((x) => x.type === "Wind");
    const cx = wind ? (wind.x + (wind.w || 1) / 2) * T : this.W * 0.2, cy = wind ? (wind.y + (wind.h || 1) / 2) * T : this.H * 0.25;
    const nz = noiseTable(7);
    let s = `<g fill="none" stroke="var(--map-contour)">`;
    for (let i = 1; i <= 7; i++) {
      const r = i * T * 0.95;
      s += `<path d="${blob(cx, cy, r * 1.25, r, nz, 0.14 + i * 0.01)}" stroke-width="${i % 5 === 0 ? 1.4 : 0.8}"/>`;
    }
    s += `<text x="${cx + T * 0.95 * 5 * 1.25 * 0.72}" y="${cy + T * 0.95 * 5 * 0.72}" class="vmap__contour-lbl">560</text>`;
    // a second gentle rise
    const nz2 = noiseTable(19);
    for (let i = 1; i <= 3; i++) s += `<path d="${blob(this.W * 0.08, this.H * 0.98, i * T * 1.4, i * T * 1.0, nz2, 0.18)}" stroke-width=".8"/>`;
    return s + `</g>`;
  }

  feature(f) {
    const x = f.x * T, y = f.y * T, w = f.w * T, h = f.h * T;
    const r = seeded(f.x * 31 + f.y * 17 + f.w);
    if (f.kind === "pond") {
      const nz = noiseTable(f.x * 5 + f.y + 3);
      const cx = x + w / 2, cy = y + h / 2;
      return `<g><path d="${blob(cx, cy, w * 0.46, h * 0.44, nz, 0.1)}" fill="var(--map-water)" stroke="var(--map-water-edge)" stroke-width="1.2"/>
        <path d="${blob(cx, cy, w * 0.38, h * 0.34, nz, 0.1)}" fill="none" stroke="var(--map-water-edge)" stroke-width=".5" opacity=".6"/>
        <path d="${blob(cx, cy, w * 0.29, h * 0.24, nz, 0.1)}" fill="none" stroke="var(--map-water-edge)" stroke-width=".5" opacity=".4"/></g>`;
    }
    if (f.kind === "trees") {
      let s = `<g><rect x="${x + 3}" y="${y + 3}" width="${w - 6}" height="${h - 6}" fill="var(--map-park)" stroke="var(--map-tree-edge)" stroke-width=".7" stroke-dasharray="1 3"/>`;
      const step = T * 0.5;
      for (let ty = y + step * 0.6; ty < y + h - 4; ty += step) for (let tx = x + step * 0.6; tx < x + w - 4; tx += step) {
        const rr = T * (0.15 + r() * 0.08);
        s += `<circle cx="${(tx + (r() - 0.5) * 8).toFixed(1)}" cy="${(ty + (r() - 0.5) * 8).toFixed(1)}" r="${rr.toFixed(1)}" fill="var(--map-tree)" stroke="var(--map-tree-edge)" stroke-width=".8"/>`;
      }
      return s + `</g>`;
    }
    if (f.kind === "field") {
      let s = `<g><rect x="${x + 2}" y="${y + 2}" width="${w - 4}" height="${h - 4}" fill="var(--map-field)"/><rect x="${x + 2}" y="${y + 2}" width="${w - 4}" height="${h - 4}" fill="url(#vm-hatch)" stroke="var(--map-field-hatch)" stroke-width=".8"/>`;
      const parts = Math.max(2, Math.round(f.w / 2));
      for (let i = 1; i < parts; i++) s += `<line x1="${x + (w * i) / parts}" y1="${y + 2}" x2="${x + (w * i) / parts}" y2="${y + h - 2}" stroke="var(--map-field-hatch)" stroke-width="1.2"/>`;
      return s + `</g>`;
    }
    // park
    let s = `<g><rect x="${x + 3}" y="${y + 3}" width="${w - 6}" height="${h - 6}" fill="var(--map-park)" stroke="var(--map-tree-edge)" stroke-width=".8" stroke-dasharray="3 2"/><rect x="${x + 3}" y="${y + 3}" width="${w - 6}" height="${h - 6}" fill="url(#vm-dots)" opacity=".6"/>`;
    for (let i = 0; i < 3; i++) s += `<circle cx="${x + w * (0.25 + r() * 0.5)}" cy="${y + h * (0.25 + r() * 0.5)}" r="${T * 0.14}" fill="var(--map-tree)" stroke="var(--map-tree-edge)" stroke-width=".7"/>`;
    return s + `</g>`;
  }

  roadPath(r) {
    const V = this.data.village;
    const end = (lo, hi, max) => [lo === 0 ? 0 : (lo + 0.5) * T, hi === max - 1 ? max * T : (hi + 0.5) * T];
    if (r.y1 === r.y2) { const [a, b] = end(Math.min(r.x1, r.x2), Math.max(r.x1, r.x2), V.width); const y = (r.y1 + 0.5) * T; return `M${a} ${y}L${b} ${y}`; }
    if (r.x1 === r.x2) { const [a, b] = end(Math.min(r.y1, r.y2), Math.max(r.y1, r.y2), V.height); const x = (r.x1 + 0.5) * T; return `M${x} ${a}L${x} ${b}`; }
    return `M${(r.x1 + 0.5) * T} ${(r.y1 + 0.5) * T}L${(r.x2 + 0.5) * T} ${(r.y2 + 0.5) * T}`;
  }

  roads() {
    const rs = this.data.roads || [];
    let s = `<g fill="none" stroke-linecap="square">`;
    rs.forEach((r) => { s += `<path d="${this.roadPath(r)}" stroke="var(--map-road-case)" stroke-width="${T * 0.62}"/>`; });
    rs.forEach((r) => { s += `<path d="${this.roadPath(r)}" stroke="var(--map-road)" stroke-width="${T * 0.5}"/>`; });
    rs.forEach((r) => { s += `<path d="${this.roadPath(r)}" stroke="var(--map-road-centre)" stroke-width="1" stroke-dasharray="6 6" stroke-linecap="butt"/>`; });
    return s + `</g>`;
  }

  network(occ) {
    const m = this.data;
    if (!m.substation) return "";
    const ss = m.substation;
    const off = T * 0.5 + T * 0.3; // run cables along the road verge
    const P = (t) => [t[0] * T + off, t[1] * T + off];
    this.routes = {};
    let lines = "", poles = "";
    const targets = [...(m.sources || []).map((x) => ({ key: "s:" + x.name, t: x, src: true })), ...(m.buildings || []).map((b) => ({ key: "b:" + b.id, t: b }))];
    const poleSet = new Set();
    for (const tg of targets) {
      const tiles = routeCable(m, occ, ss, tg.t);
      const pts = corners(tiles).map(P);
      const c = [(tg.t.x + (tg.t.w || 1) / 2) * T, (tg.t.y + (tg.t.h || 1) / 2) * T];
      const last = pts[pts.length - 1];
      // final drop straight into the footprint
      const drop = Math.abs(c[0] - last[0]) < Math.abs(c[1] - last[1]) ? [last[0], c[1]] : [c[0], last[1]];
      pts.push(drop);
      if (tg.src) pts.reverse();
      const d = pts.map((p, i) => (i ? "L" : "M") + p[0].toFixed(1) + " " + p[1].toFixed(1)).join("");
      const bk = tg.src ? pts[0] : last;
      this.routes[tg.key] = { d, breaker: bk };
      lines += `<path class="vmap__cable" data-cable="${esc(tg.key)}" d="${d}"/><path class="vmap__flow" data-flow="${esc(tg.key)}" d="${d}"/>`;
      tiles.forEach((t) => { const k = t.join(","); if (!poleSet.has(k)) { poleSet.add(k); const p = P(t); poles += `<circle class="vmap__pole" cx="${p[0]}" cy="${p[1]}" r="2.2"/>`; } });
      if (!tg.src) lines += `<g class="vmap__breaker" data-breaker="${esc(tg.key)}" transform="translate(${bk[0]} ${bk[1]})"><rect x="-5" y="-5" width="10" height="10"/><line x1="-4" y1="4" x2="4" y2="-4"/></g>`;
    }
    const sx = ss.x * T + T / 2, sy = ss.y * T + T / 2;
    const sub = `<g class="vmap__substation" transform="translate(${sx} ${sy})"><rect x="-17" y="-17" width="34" height="34" class="fence"/><rect x="-11" y="-11" width="22" height="22"/><path d="M-11 -11L11 11M11 -11L-11 11"/></g>`;
    return `<g data-cables>${lines}</g><g>${poles}</g>${sub}`;
  }

  source(src) {
    const x = src.x * T, y = src.y * T, w = (src.w || 1) * T, h = (src.h || 1) * T;
    const key = esc("s:" + src.name);
    let s = `<g class="vmap__src" data-src="${key}" data-type="${esc(src.type)}" tabindex="-1">`;
    if (src.type === "Solar") {
      s += `<rect x="${x + 3}" y="${y + 3}" width="${w - 6}" height="${h - 6}" fill="var(--map-ground)" stroke="var(--map-bldg-edge)" stroke-width=".6" stroke-dasharray="2 2"/>`;
      const rows = Math.max(2, Math.floor((h - 10) / 9));
      for (let i = 0; i < rows; i++) s += `<rect x="${x + 7}" y="${y + 7 + i * 9}" width="${w - 14}" height="5.5" fill="var(--solar-wash)" stroke="var(--solar)" stroke-width=".8"/>`;
    } else if (src.type === "Wind") {
      const cx = x + w / 2, cy = y + h / 2;
      s += `<circle cx="${cx}" cy="${cy}" r="${T * 0.42}" fill="var(--map-ground)" stroke="var(--map-bldg-edge)" stroke-width=".6" stroke-dasharray="2 2"/><rect x="${cx - 3}" y="${cy - 3}" width="6" height="6" fill="var(--wind)"/>`;
      s += `<g class="vmap__rotor" data-rotor style="transform-origin:${cx}px ${cy}px"><path d="M${cx} ${cy}L${cx} ${cy - T * 0.62}M${cx} ${cy}L${cx + T * 0.54} ${cy + T * 0.31}M${cx} ${cy}L${cx - T * 0.54} ${cy + T * 0.31}" stroke="var(--wind)" stroke-width="2.4" stroke-linecap="round"/><circle cx="${cx}" cy="${cy}" r="3" fill="var(--panel)" stroke="var(--wind)" stroke-width="1.5"/></g>`;
    } else if (src.type === "Battery") {
      s += `<rect x="${x + 4}" y="${y + 6}" width="${w - 8}" height="${h - 16}" fill="var(--battery-wash)" stroke="var(--battery)" stroke-width="1.2"/>`;
      for (let i = x + 10; i < x + w - 8; i += 6) s += `<line x1="${i}" y1="${y + 8}" x2="${i}" y2="${y + h - 12}" stroke="var(--battery)" stroke-width=".6"/>`;
      s += `<rect x="${x + 4}" y="${y + h - 7}" width="${w - 8}" height="3" fill="var(--map-ground)" stroke="var(--battery)" stroke-width=".5"/><rect data-charge x="${x + 4}" y="${y + h - 7}" width="0" height="3" fill="var(--battery)"/>`;
    } else {
      const cx = x + w / 2, cy = y + h / 2;
      s += `<rect x="${x + 4}" y="${y + 6}" width="${w - 8}" height="${h - 12}" fill="var(--map-bldg)" stroke="var(--diesel)" stroke-width="1.2"/><circle data-genset cx="${cx}" cy="${cy}" r="${Math.min(w, h) * 0.24}" fill="var(--panel)" stroke="var(--diesel)" stroke-width="1.2"/><text x="${cx}" y="${cy + 3.5}" text-anchor="middle" class="vmap__g">G</text>`;
    }
    return s + `<rect class="vmap__hit" x="${x}" y="${y}" width="${w}" height="${h}" fill="transparent"/></g>`;
  }

  building(b) {
    const x = b.x * T + 5, y = b.y * T + 5, w = (b.w || 1) * T - 10, h = (b.h || 1) * T - 10;
    let shape;
    const r = seeded(b.id * 13 + 5);
    if (b.type === "Home" && w > T) {
      shape = "";
      const n = 2;
      for (let i = 0; i < n; i++) for (let j = 0; j < n; j++) {
        const hw = w / n - 6, hh = h / n - 6;
        const hx = x + i * (w / n) + 3 + (r() - 0.5) * 3, hy = y + j * (h / n) + 3 + (r() - 0.5) * 3;
        shape += `<rect class="sh" x="${hx + 2.5}" y="${hy + 2.5}" width="${hw}" height="${hh}"/><rect class="fp" x="${hx}" y="${hy}" width="${hw}" height="${hh}"/><line class="ridge" x1="${hx + 2}" y1="${hy + hh / 2}" x2="${hx + hw - 2}" y2="${hy + hh / 2}"/>`;
      }
    } else if (b.type === "Hospital") {
      const t = w * 0.3;
      const d = `M${x} ${y}h${t}v${h * 0.35}h${w - 2 * t}v${-h * 0.35}h${t}v${h}h${-t}v${-h * 0.35}h${-(w - 2 * t)}v${h * 0.35}h${-t}Z`;
      shape = `<path class="sh" d="${d}" transform="translate(2.5 2.5)"/><path class="fp" d="${d}"/>`;
    } else if (b.type === "School") {
      const d = `M${x} ${y}h${w}v${h * 0.45}h${-w * 0.62}v${h * 0.55}h${-w * 0.38}Z`;
      shape = `<path class="sh" d="${d}" transform="translate(2.5 2.5)"/><path class="fp" d="${d}"/>`;
    } else if (b.type === "Factory") {
      shape = `<rect class="sh" x="${x + 3}" y="${y + 3}" width="${w}" height="${h}"/><rect class="fp" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
      for (let i = x + 9; i < x + w - 3; i += 9) shape += `<line class="ridge" x1="${i}" y1="${y + 3}" x2="${i}" y2="${y + h - 3}"/>`;
    } else if (b.type === "WaterPump") {
      const cx = x + w / 2, cy = y + h / 2;
      shape = `<circle class="sh" cx="${cx + 2}" cy="${cy + 2}" r="${w * 0.4}"/><circle class="fp" cx="${cx}" cy="${cy}" r="${w * 0.4}"/><circle class="ridge" cx="${cx}" cy="${cy}" r="${w * 0.18}" fill="none"/>`;
    } else if (b.type === "StreetLights") {
      shape = `<rect class="fp fp--ghost" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
      for (let i = 0; i < 3; i++) shape += `<circle class="lamp" cx="${x + w * (0.2 + i * 0.3)}" cy="${y + h * (0.2 + i * 0.3)}" r="3"/>`;
    } else {
      shape = `<rect class="sh" x="${x + 2.5}" y="${y + 2.5}" width="${w}" height="${h}"/><rect class="fp" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
    }
    return `<g class="vmap__bldg" data-id="${esc(b.id)}" data-type="${esc(b.type)}" tabindex="0" role="button" aria-label="${esc(b.name)}">${shape}<rect class="vmap__sel" x="${x - 4}" y="${y - 4}" width="${w + 8}" height="${h + 8}"/><rect class="vmap__hit" x="${b.x * T}" y="${b.y * T}" width="${(b.w || 1) * T}" height="${(b.h || 1) * T}" fill="transparent"/></g>`;
  }

  labels() {
    const m = this.data;
    const boxes = [];
    const fits = (bx) => !boxes.some((o) => bx.x < o.x + o.w && bx.x + bx.w > o.x && bx.y < o.y + o.h && bx.y + bx.h > o.y);
    let s = "";
    // feature names: italic serif, cartographic convention for natural features
    (m.features || []).forEach((f) => {
      if (!f.name) return;
      const cx = (f.x + f.w / 2) * T, cy = (f.y + f.h / 2) * T + 4;
      const wpx = f.name.length * 6.2;
      boxes.push({ x: cx - wpx / 2, y: cy - 10, w: wpx, h: 14 });
      s += `<text class="lbl-feature${f.kind === "pond" ? " lbl-water" : ""}" x="${cx}" y="${cy}" text-anchor="middle">${esc(f.name)}</text>`;
    });
    (m.roads || []).forEach((r) => {
      if (!r.name) return;
      const horiz = r.y1 === r.y2;
      const len = (horiz ? Math.abs(r.x2 - r.x1) : Math.abs(r.y2 - r.y1)) * T;
      if (len < r.name.length * 7 + 40) return;
      const cx = ((r.x1 + r.x2) / 2 + 0.5) * T, cy = ((r.y1 + r.y2) / 2 + 0.5) * T;
      const ox = horiz ? cx + T * 2.2 : cx, oy = horiz ? cy : cy + T * 1.6;
      s += `<text class="lbl-road" x="${ox}" y="${oy + 3}" text-anchor="middle" ${horiz ? "" : `transform="rotate(-90 ${ox} ${oy})"`}>${esc(r.name.toUpperCase())}</text>`;
    });
    const place = (key, name, sub, x, y, w, h) => {
      const tw = Math.max(name.length * 6.3, sub.length * 5.8) + 6, th = 24;
      const cands = [[x + w / 2 - tw / 2, y + h + 3], [x + w / 2 - tw / 2, y - th - 2], [x + w + 4, y + h / 2 - th / 2], [x - tw - 4, y + h / 2 - th / 2]];
      let pos = cands.find(([px, py]) => fits({ x: px, y: py, w: tw, h: th })) || cands[0];
      boxes.push({ x: pos[0], y: pos[1], w: tw, h: th });
      const cx = pos[0] + tw / 2;
      return `<g data-label="${esc(key)}"><text class="lbl-name" x="${cx}" y="${pos[1] + 10}" text-anchor="middle">${esc(name)}</text><text class="lbl-sub" data-sub x="${cx}" y="${pos[1] + 21}" text-anchor="middle">${esc(sub)}</text></g>`;
    };
    // reserve footprints first so labels avoid them
    (m.buildings || []).forEach((b) => boxes.push({ x: b.x * T + 4, y: b.y * T + 4, w: (b.w || 1) * T - 8, h: (b.h || 1) * T - 8 }));
    (m.sources || []).forEach((b) => boxes.push({ x: b.x * T + 4, y: b.y * T + 4, w: (b.w || 1) * T - 8, h: (b.h || 1) * T - 8 }));
    (m.sources || []).forEach((src) => { s += place("s:" + src.name, shortName(src.name), "", src.x * T, src.y * T, (src.w || 1) * T, (src.h || 1) * T); });
    (m.buildings || []).forEach((b) => { s += place("b:" + b.id, b.name, "", b.x * T, b.y * T, (b.w || 1) * T, (b.h || 1) * T); });
    return s;
  }

  frame() {
    const V = this.data.village, W = this.W, H = this.H;
    let s = `<g class="vmap__frame" pointer-events="none"><rect x="-0.5" y="-0.5" width="${W + 1}" height="${H + 1}" fill="none" stroke="var(--ink)" stroke-width="1"/><rect x="-7" y="-7" width="${W + 14}" height="${H + 14}" fill="none" stroke="var(--ink)" stroke-width="2.2"/>`;
    for (let x = 0; x < V.width; x++) {
      const cx = x * T + T / 2;
      s += `<line x1="${x * T}" y1="-7" x2="${x * T}" y2="-3" stroke="var(--ink)"/><text x="${cx}" y="-12" text-anchor="middle">${letters[x] || x}</text><text x="${cx}" y="${H + 20}" text-anchor="middle">${letters[x] || x}</text>`;
    }
    for (let y = 0; y < V.height; y++) {
      const cy = y * T + T / 2 + 3;
      s += `<text x="-12" y="${cy}" text-anchor="end">${y + 1}</text><text x="${W + 12}" y="${cy}">${y + 1}</text>`;
    }
    return s + `</g>`;
  }

  // ----------------------------------------------------------- dynamic state
  refresh() {
    const m = this.data;
    if (!m || !this.viewEl) return;
    const svg = this.svg;
    for (const b of m.buildings || []) {
      const g = svg.querySelector(`.vmap__bldg[data-id="${CSS.escape(String(b.id))}"]`);
      if (!g) continue;
      const st = !b.connected ? "off" : b.powered ? "on" : "cut";
      g.dataset.state = st;
      g.classList.toggle("is-selected", this.selected === b.id);
      const key = "b:" + b.id;
      const flow = svg.querySelector(`[data-flow="${CSS.escape(key)}"]`);
      const cable = svg.querySelector(`[data-cable="${CSS.escape(key)}"]`);
      if (flow) { flow.style.animationDuration = st === "on" ? kwDur(b.demand) : "0s"; flow.style.display = st === "on" && b.demand > 0.05 ? "" : "none"; }
      if (cable) cable.dataset.state = st;
      const br = svg.querySelector(`[data-breaker="${CSS.escape(key)}"]`);
      if (br) br.dataset.state = st;
      const lab = svg.querySelector(`[data-label="${CSS.escape(key)}"] [data-sub]`);
      if (lab) lab.textContent = st === "off" ? "switched off" : st === "cut" ? `cut · ${fmt(b.demand)} kW` : `${fmt(b.demand)} kW`;
      const lg = svg.querySelector(`[data-label="${CSS.escape(key)}"]`);
      if (lg) lg.dataset.state = st;
    }
    for (const src of m.sources || []) {
      const key = "s:" + src.name;
      const g = svg.querySelector(`[data-src="${CSS.escape(key)}"]`);
      const out = src.output || 0;
      const flow = svg.querySelector(`[data-flow="${CSS.escape(key)}"]`);
      if (flow) { flow.style.animationDuration = kwDur(out); flow.style.display = out > 0.05 ? "" : "none"; flow.dataset.type = src.type; }
      const lab = svg.querySelector(`[data-label="${CSS.escape(key)}"] [data-sub]`);
      if (lab) lab.textContent = src.type === "Battery" && src.chargePercent != null ? `${fmt(out)} kW · ${Math.round(src.chargePercent)}%` : `${fmt(out)} / ${fmt(src.capacity)} kW`;
      if (!g) continue;
      g.dataset.running = out > 0.05 ? "1" : "0";
      const rotor = g.querySelector("[data-rotor]");
      if (rotor) rotor.style.animationDuration = out > 0.05 ? Math.max(0.6, Math.min(8, 60 / out)).toFixed(2) + "s" : "0s";
      const ch = g.querySelector("[data-charge]");
      if (ch && src.chargePercent != null) ch.setAttribute("width", (((src.w || 1) * T - 8) * Math.max(0, Math.min(100, src.chargePercent))) / 100);
    }
    // demand heat
    const heat = svg.querySelector("[data-heat]");
    // Colour = demand on the viridis scale (fixed 0..HEAT_MAX_KW so a colour means the same kW at every hour);
    // radius grows with sqrt(demand) so the AREA is proportional to kW.
    if (heat) heat.innerHTML = (m.buildings || []).filter((b) => b.connected).map((b, i) => {
      const t = Math.max(0, Math.min(1, (b.demand || 0) / HEAT_MAX_KW));
      const c = viridis(t), a = (0.35 + 0.5 * t).toFixed(2);
      return `<radialGradient id="vm-heat-${i}"><stop offset="0" stop-color="${c}" stop-opacity="${a}"/><stop offset=".55" stop-color="${c}" stop-opacity="${(a * 0.6).toFixed(2)}"/><stop offset="1" stop-color="${c}" stop-opacity="0"/></radialGradient>`
        + `<circle cx="${(b.x + (b.w || 1) / 2) * T}" cy="${(b.y + (b.h || 1) / 2) * T}" r="${(12 + Math.sqrt(Math.max(0, b.demand || 0)) * 9).toFixed(1)}" fill="url(#vm-heat-${i})"><title>${esc(b.name)}: ${fmt(b.demand || 0)} kW</title></circle>`;
    }).join("");
  }

  setHour(hour) {
    const night = svg_night(hour);
    const el = this.svg.querySelector("[data-night]");
    if (el) el.setAttribute("opacity", document.documentElement.dataset.theme === "dark" ? 0 : night);
  }

  select(id) { this.selected = id; this.refresh(); }

  // ----------------------------------------------------------- pan / zoom
  applyView() {
    if (this.viewEl) this.viewEl.setAttribute("transform", `translate(${this.view.tx} ${this.view.ty}) scale(${this.view.k})`);
    if (this.opts.onView) this.opts.onView(this.view);
  }
  /** Convert a client point to map units (before the view transform). */
  toMap(clientX, clientY) {
    const pt = this.svg.createSVGPoint();
    pt.x = clientX; pt.y = clientY;
    const p = pt.matrixTransform(this.viewEl.getScreenCTM().inverse());
    return { x: p.x, y: p.y };
  }
  zoomAt(factor, cx, cy) {
    const v = this.view;
    const k = Math.max(0.7, Math.min(5, v.k * factor));
    let px, py;
    if (cx === undefined) { px = this.W / 2; py = this.H / 2; } else { const p = this.toMap(cx, cy); px = p.x; py = p.y; }
    v.tx += px * v.k - px * k; v.ty += py * v.k - py * k; v.k = k;
    this.applyView();
  }
  resetView() { this.view = { k: 1, tx: 0, ty: 0 }; this.applyView(); }
  /** Screen pixels per map unit (for the scale bar). */
  pxPerUnit() { const r = this.svg.getBoundingClientRect(); const vb = this.svg.viewBox.baseVal; return Math.min(r.width / vb.width, r.height / vb.height) * this.view.k; }

  setAddType(t) {
    this.addType = t;
    this.host.classList.toggle("is-adding", !!t);
    const g = this.svg.querySelector("[data-ghost]");
    if (g && !t) g.innerHTML = "";
  }

  bind() {
    const svg = this.svg;
    let drag = null;
    svg.addEventListener("pointerdown", (e) => {
      if (e.button !== 0) return;
      drag = { x: e.clientX, y: e.clientY, tx: this.view.tx, ty: this.view.ty, moved: false };
      svg.setPointerCapture(e.pointerId);
    });
    svg.addEventListener("pointermove", (e) => {
      if (drag) {
        const dx = e.clientX - drag.x, dy = e.clientY - drag.y;
        if (Math.abs(dx) + Math.abs(dy) > 4) drag.moved = true;
        if (drag.moved) {
          const s = 1 / this.pxPerUnit() * this.view.k;
          this.view.tx = drag.tx + dx * s; this.view.ty = drag.ty + dy * s;
          this.applyView(); this.host.classList.add("is-panning"); this.tip.hidden = true; return;
        }
      }
      this.hover(e);
    });
    svg.addEventListener("pointerup", (e) => {
      const d = drag; drag = null; this.host.classList.remove("is-panning");
      if (d && !d.moved) this.click(e);
    });
    svg.addEventListener("pointerleave", () => { this.tip.hidden = true; const g = svg.querySelector("[data-ghost]"); if (g) g.innerHTML = ""; });
    svg.addEventListener("wheel", (e) => { e.preventDefault(); this.zoomAt(e.deltaY < 0 ? 1.15 : 1 / 1.15, e.clientX, e.clientY); }, { passive: false });
    svg.addEventListener("keydown", (e) => {
      const g = e.target.closest && e.target.closest(".vmap__bldg");
      if (g && (e.key === "Enter" || e.key === " ")) { e.preventDefault(); this.opts.onSelect && this.opts.onSelect(Number(g.dataset.id)); }
    });
  }

  tileAt(e) { const p = this.toMap(e.clientX, e.clientY); return { x: Math.floor(p.x / T), y: Math.floor(p.y / T) }; }

  hover(e) {
    if (this.addType) { this.drawGhost(e); return; }
    const g = e.target.closest && e.target.closest(".vmap__bldg, .vmap__src");
    if (!g || !this.data) { this.tip.hidden = true; return; }
    let html;
    if (g.classList.contains("vmap__bldg")) {
      const b = this.data.buildings.find((x) => String(x.id) === g.dataset.id);
      if (!b) return;
      const st = !b.connected ? "Switched off" : b.powered ? "Powered" : "Cut off";
      html = `<b>${esc(b.name)}</b><span>${esc(b.type)} · ${esc(b.priority || "")}</span><span>${fmt(b.demand)} kW now · ${esc(st)}</span>`;
    } else {
      const s = this.data.sources.find((x) => "s:" + x.name === g.dataset.src);
      if (!s) return;
      html = `<b>${esc(s.name)}</b><span>${fmt(s.output)} kW of ${fmt(s.available)} kW available</span>${s.chargePercent != null ? `<span>Charge ${Math.round(s.chargePercent)}%</span>` : ""}`;
    }
    this.tip.innerHTML = html;
    this.tip.hidden = false;
    const r = this.host.getBoundingClientRect();
    this.tip.style.left = e.clientX - r.left + 14 + "px";
    this.tip.style.top = e.clientY - r.top + 14 + "px";
  }

  drawGhost(e) {
    const t = this.addType, g = this.svg.querySelector("[data-ghost]");
    const c = this.tileAt(e);
    const x = c.x - Math.floor((t.w - 1) / 2), y = c.y - Math.floor((t.h - 1) / 2);
    const problem = this.opts.checkPlacement ? this.opts.checkPlacement(x, y, t.w, t.h) : null;
    this.ghost = { x, y, problem };
    g.innerHTML = `<rect class="vmap__ghost ${problem ? "is-bad" : "is-ok"}" x="${x * T + 2}" y="${y * T + 2}" width="${t.w * T - 4}" height="${t.h * T - 4}"/><text class="vmap__ghost-lbl ${problem ? "is-bad" : ""}" x="${x * T}" y="${y * T - 6}">${esc(problem || `${letters[x] || x}${y + 1} · click to place`)}</text>`;
  }

  click(e) {
    if (this.addType) { if (this.ghost && this.opts.onPlace) this.opts.onPlace(this.ghost); return; }
    const g = e.target.closest && e.target.closest(".vmap__bldg");
    if (this.opts.onSelect) this.opts.onSelect(g ? Number(g.dataset.id) : null);
  }
}

function fmt(v) { return typeof v === "number" ? (Math.abs(v) < 100 ? v.toFixed(1) : Math.round(v)) : "–"; }
function shortName(n) { return String(n).replace(/^(Rooftop|Hilltop|Lithium|Diesel Backup)\s+/i, (m) => m); }
function svg_night(h) {
  if (h >= 7 && h <= 17) return 0;
  if (h === 6 || h === 18) return 0.06;
  if (h === 5 || h === 19) return 0.11;
  return 0.16;
}
export { roadTiles };
