// Number, time and unit formatting. Values with units are rendered as
// <span class="num">value</span><span class="unit">kW</span> so the unit sits in
// small monospace next to the figure.
import { html } from "./dom.js";

const isNum = (v) => typeof v === "number" && isFinite(v);

/** Plain number with a fixed number of decimals and Indian digit grouping. */
export function n(v, digits = 0) {
  if (!isNum(v)) return "–";
  return v.toLocaleString("en-IN", { minimumFractionDigits: digits, maximumFractionDigits: digits });
}

/** Number plus a mono unit, as safe HTML. */
export function nu(v, unit, digits = 0) {
  return html`<span class="num">${n(v, digits)}</span><span class="unit">${unit}</span>`;
}

/** Rupees: "Rs" prefix in mono. */
export function rs(v, digits = 0) {
  return html`<span class="unit unit--pre">Rs</span><span class="num">${n(v, digits)}</span>`;
}

/** Compact rupees for big values: 1.31 L, 8.12 L, 1.2 Cr. */
export function rsCompact(v) {
  if (!isNum(v)) return "–";
  const a = Math.abs(v);
  if (a >= 1e7) return (v / 1e7).toFixed(2) + " Cr";
  if (a >= 1e5) return (v / 1e5).toFixed(2) + " L";
  return n(v, 0);
}

/** Hour 0..23 to "19:00". */
export function hh(hour) {
  if (!isNum(hour)) return "--:--";
  const h = ((Math.round(hour) % 24) + 24) % 24;
  return String(h).padStart(2, "0") + ":00";
}

/** kW with one decimal under 100, none above. */
export function kw(v) { return n(v, isNum(v) && Math.abs(v) < 100 ? 1 : 0); }

export function pct(v, digits = 0) { return isNum(v) ? n(v, digits) + "%" : "–"; }

/** ISO date-time to "25 Nov 2026, 14:30". */
export function dateTime(iso) {
  if (!iso) return "–";
  const d = new Date(iso);
  if (isNaN(d)) return String(iso);
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" }) + ", " +
    d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" });
}

export function dateShort(iso) {
  if (!iso) return "–";
  const d = new Date(iso);
  if (isNaN(d)) return String(iso);
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short" });
}

/** "3 min ago" style relative time. */
export function ago(iso) {
  const d = new Date(iso);
  if (isNaN(d)) return "";
  const s = Math.max(0, (Date.now() - d.getTime()) / 1000);
  if (s < 50) return "just now";
  if (s < 3600) return Math.round(s / 60) + " min ago";
  if (s < 86400) return Math.round(s / 3600) + " h ago";
  return dateShort(iso);
}

/** Weather enum to label. */
export function weatherLabel(w) {
  return { SUNNY: "Sunny", CLOUDY: "Cloudy", STORMY: "Stormy" }[w] || (w ? String(w) : "–");
}

/** Title-case a type like "WaterPump" -> "Water pump". */
export function typeLabel(t) {
  if (!t) return "";
  const s = String(t).replace(/([a-z])([A-Z])/g, "$1 $2");
  return s.charAt(0).toUpperCase() + s.slice(1).toLowerCase();
}
