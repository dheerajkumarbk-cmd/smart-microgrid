// Hand-built line icon set. 24 x 24 grid, 1.5 px stroke, no fills.
// icon("sun") returns safe SVG markup; every path here is our own constant.
import { raw } from "./dom.js";

const P = {
  overview: '<rect x="3.5" y="3.5" width="7" height="9"/><rect x="13.5" y="3.5" width="7" height="5"/><rect x="13.5" y="11.5" width="7" height="9"/><rect x="3.5" y="15.5" width="7" height="5"/>',
  grid: '<path d="M4 6h5M4 12h5M4 18h5M9 4v16M9 12h6M15 7v10M15 7h5M15 12h5M15 17h5"/><circle cx="9" cy="12" r="1.2"/>',
  map: '<path d="M3.5 6.5 9 4l6 2.5 5.5-2.5v13.5L15 20l-6-2.5-5.5 2.5z"/><path d="M9 4v13.5M15 6.5V20"/>',
  lab: '<path d="M9.5 3.5h5M10.5 3.5v6L5 18.5a1.5 1.5 0 0 0 1.3 2h11.4a1.5 1.5 0 0 0 1.3-2L13.5 9.5v-6"/><path d="M7.5 14.5h9"/>',
  ai: '<path d="M3.5 18c3-1 4-9 6.5-9s3 6 5.5 6 3-5 5-7"/><circle cx="20.5" cy="8" r="1"/><path d="M3.5 20.5h17" opacity=".5"/>',
  buildings: '<path d="M3.5 20.5h17M5 20.5V9l5-3v14.5M10 20.5V4.5h9v16"/><path d="M13 8h3M13 11h3M13 14h3M7 12h1M7 15h1"/>',
  reports: '<path d="M6.5 3.5h8l4 4v13h-12z"/><path d="M14.5 3.5v4h4"/><path d="M9.5 17v-3M12.5 17v-5M15.5 17v-2"/>',
  alerts: '<path d="M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 2h-15z"/><path d="M10 20.5a2 2 0 0 0 4 0"/>',
  bell: '<path d="M6 16.5V11a6 6 0 0 1 12 0v5.5l1.5 2h-15z"/><path d="M10 20.5a2 2 0 0 0 4 0"/>',
  settings: '<path d="M4 7h9M17 7h3M4 17h3M11 17h9"/><circle cx="15" cy="7" r="2"/><circle cx="9" cy="17" r="2"/><path d="M4 12h5M13 12h7"/><circle cx="11" cy="12" r="2"/>',
  help: '<circle cx="12" cy="12" r="8.5"/><path d="M9.6 9.5a2.5 2.5 0 1 1 3.4 2.3c-.6.3-1 .8-1 1.5v.7"/><path d="M12 16.8v.2"/>',
  sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"/>',
  cloud: '<path d="M7 18.5h10.5a3.5 3.5 0 0 0 .4-7A5.5 5.5 0 0 0 7.3 10 4.3 4.3 0 0 0 7 18.5z"/>',
  storm: '<path d="M7 15.5h10.5a3.5 3.5 0 0 0 .4-7A5.5 5.5 0 0 0 7.3 7 4.3 4.3 0 0 0 7 15.5z"/><path d="M12.5 15.5 10.5 19h3l-2 3"/>',
  moon: '<path d="M19.5 14.5A8 8 0 0 1 9.5 4.5a8 8 0 1 0 10 10z"/>',
  play: '<path d="M7.5 5v14l11-7z"/>',
  pause: '<path d="M8 5v14M16 5v14"/>',
  step: '<path d="M6 5v14l9-7zM18 5v14"/>',
  reset: '<path d="M4.5 12a7.5 7.5 0 1 0 2.2-5.3"/><path d="M4.5 4.5v4h4"/>',
  user: '<circle cx="12" cy="8.5" r="3.5"/><path d="M5 20c.8-3.6 3.6-5.5 7-5.5s6.2 1.9 7 5.5"/>',
  logout: '<path d="M14 4.5H5.5v15H14"/><path d="M10 12h10M16.5 8.5 20 12l-3.5 3.5"/>',
  search: '<circle cx="11" cy="11" r="6"/><path d="m15.5 15.5 4.5 4.5"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  minus: '<path d="M5 12h14"/>',
  close: '<path d="m6 6 12 12M18 6 6 18"/>',
  check: '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
  chevronDown: '<path d="m6 9 6 6 6-6"/>',
  chevronRight: '<path d="m9 6 6 6-6 6"/>',
  chevronLeft: '<path d="m15 6-6 6 6 6"/>',
  arrowRight: '<path d="M4.5 12h15M14 6.5l5.5 5.5-5.5 5.5"/>',
  arrowUp: '<path d="M12 19.5v-15M6.5 10 12 4.5 17.5 10"/>',
  arrowDown: '<path d="M12 4.5v15M6.5 14l5.5 5.5 5.5-5.5"/>',
  sort: '<path d="M8 4.5v15M4.5 16 8 19.5 11.5 16M16 19.5v-15M12.5 8 16 4.5 19.5 8"/>',
  edit: '<path d="M4.5 19.5h4l10-10-4-4-10 10z"/><path d="m13 7 4 4"/>',
  trash: '<path d="M4.5 6.5h15M9.5 6.5V4h5v2.5M6.5 6.5l1 13h9l1-13"/><path d="M10.5 10v6M13.5 10v6"/>',
  power: '<path d="M12 3.5v8"/><path d="M7 6.5a7 7 0 1 0 10 0"/>',
  mic: '<rect x="9" y="3.5" width="6" height="11" rx="3"/><path d="M5.5 11.5a6.5 6.5 0 0 0 13 0M12 18v2.5M8.5 20.5h7"/>',
  speaker: '<path d="M4.5 9.5h3.5l5-4v13l-5-4H4.5z"/><path d="M16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11"/>',
  send: '<path d="M4 12 20 4.5 15 20l-3-6.5z"/><path d="m12 13.5 8-9"/>',
  chat: '<path d="M4.5 5.5h15v10h-8l-4.5 4v-4h-2.5z"/><path d="M8.5 9.5h7M8.5 12.5h4"/>',
  warning: '<path d="M12 4 2.8 19.5h18.4z"/><path d="M12 10v4.5M12 17v.2"/>',
  info: '<circle cx="12" cy="12" r="8.5"/><path d="M12 11v5.5M12 7.8v.2"/>',
  critical: '<path d="M8.3 3.5h7.4l4.8 4.8v7.4l-4.8 4.8H8.3l-4.8-4.8V8.3z"/><path d="M12 8v5M12 15.8v.2"/>',
  layers: '<path d="m12 4 8.5 4.5L12 13 3.5 8.5z"/><path d="m3.5 12.5 8.5 4.5 8.5-4.5M3.5 16 12 20.5 20.5 16"/>',
  crosshair: '<circle cx="12" cy="12" r="7.5"/><path d="M12 2.5v5M12 16.5v5M2.5 12h5M16.5 12h5"/>',
  sidebar: '<rect x="3.5" y="4.5" width="17" height="15"/><path d="M9.5 4.5v15"/>',
  command: '<path d="M9 9V6.5A2.5 2.5 0 1 0 6.5 9H9zm0 0v6m0-6h6m-6 6H6.5A2.5 2.5 0 1 0 9 17.5V15zm0 0h6m0 0v2.5a2.5 2.5 0 1 0 2.5-2.5H15zm0 0V9m0 0h2.5A2.5 2.5 0 1 0 15 6.5V9z"/>',
  solar: '<path d="M3.5 17.5 6 9.5h12l2.5 8z"/><path d="M4.8 13.5h14.4M10 9.5l-1 8M14 9.5l1 8"/><path d="M12 17.5v3M9 20.5h6"/>',
  wind: '<path d="M12 11v9.5M10 20.5h4"/><circle cx="12" cy="9" r="1.3"/><path d="M12 7.7V2.5M10.9 9.7 6.4 12.3M13.1 9.7l4.5 2.6"/>',
  battery: '<rect x="3.5" y="7.5" width="15" height="9"/><path d="M18.5 10.5h2v3h-2"/><path d="M7 10.5v3M10 10.5v3M13 10.5v3"/>',
  diesel: '<rect x="3.5" y="7.5" width="17" height="10"/><circle cx="12" cy="12.5" r="3"/><path d="M6.5 7.5v-3h4v3M3.5 20.5h17"/>',
  bolt: '<path d="M13 3 5.5 13.5H12L11 21l7.5-10.5H12z"/>',
  leaf: '<path d="M5 19c0-9 6-14 15-14 0 9-5 15-14 15"/><path d="M5 19 13 11"/>',
  drop: '<path d="M12 3.5s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"/>',
  clock: '<circle cx="12" cy="12" r="8.5"/><path d="M12 7v5l3.5 2"/>',
  hospital: '<rect x="4.5" y="4.5" width="15" height="15"/><path d="M12 8.5v7M8.5 12h7"/>',
  school: '<path d="M3 9.5 12 5l9 4.5-9 4.5z"/><path d="M7 11.5v4.5c1.5 1.5 3 2 5 2s3.5-.5 5-2v-4.5"/>',
  home: '<path d="M4.5 11 12 4.5l7.5 6.5v8.5h-15z"/><path d="M10 19.5v-5h4v5"/>',
  factory: '<path d="M3.5 20.5V11l5 3v-3l5 3v-3l5 3V4.5h2v16z"/>',
  shop: '<path d="M4 9.5 5.5 4.5h13L20 9.5"/><path d="M4 9.5c0 1.4 1.1 2.5 2.7 2.5s2.6-1.1 2.6-2.5c0 1.4 1.2 2.5 2.7 2.5s2.7-1.1 2.7-2.5c0 1.4 1.1 2.5 2.6 2.5S20 10.9 20 9.5"/><path d="M5.5 12v8.5h13V12M10 20.5v-5h4v5"/>',
  pump: '<circle cx="9" cy="13" r="5"/><path d="M14 13h6.5M9 8V3.5h4M9 13l2.5-2.5"/>',
  lamp: '<path d="M8 20.5h8M12 20.5V6.5a3 3 0 0 1 3-3h3"/><path d="M15.5 6.5h5L18 9z"/>',
  external: '<path d="M14 4.5h5.5V10M19.5 4.5 11 13"/><path d="M17.5 14v5.5h-13v-13H10"/>',
  dot: '<circle cx="12" cy="12" r="3"/>',
  target: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="4.5"/><circle cx="12" cy="12" r=".8"/>',
  filter: '<path d="M4 5.5h16l-6.5 7.5v6l-3 1.5V13z"/>',
  compass: '<circle cx="12" cy="12" r="8.5"/><path d="m15 9-2 4-4 2 2-4z"/>',
  sparkline: '<path d="M3.5 16.5 8 11l4 3 4.5-7 4 4"/>',
  db: '<ellipse cx="12" cy="6" rx="7.5" ry="2.5"/><path d="M4.5 6v12c0 1.4 3.4 2.5 7.5 2.5s7.5-1.1 7.5-2.5V6M4.5 12c0 1.4 3.4 2.5 7.5 2.5s7.5-1.1 7.5-2.5"/>',
  key: '<circle cx="8" cy="15" r="4"/><path d="m11 12 8.5-8.5M16.5 6.5l2.5 2.5M14.5 8.5l2 2"/>',
  tour: '<path d="M5 20.5V4M5 4.5h12l-2.5 4 2.5 4H5"/>',
  eye: '<path d="M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="3"/>',
  eyeOff: '<path d="M4 4l16 16M10 6c.6-.2 1.3-.5 2-.5 6 0 9.5 6.5 9.5 6.5s-1 1.9-2.9 3.6M6.5 7.4C4 9.2 2.5 12 2.5 12s3.5 6.5 9.5 6.5c1.6 0 3-.4 4.2-1.1"/><path d="M9.9 9.9a3 3 0 0 0 4.2 4.2"/>',
};

/** Return the icon as safe SVG markup. */
export function icon(name, extraClass = "") {
  const body = P[name] || P.dot;
  return raw(
    `<svg class="ico ${extraClass}" viewBox="0 0 24 24" width="24" height="24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">${body}</svg>`
  );
}

/** Icon name for a building type. */
export function typeIcon(type) {
  return { Hospital: "hospital", School: "school", Home: "home", Factory: "factory", Shop: "shop", WaterPump: "pump", StreetLights: "lamp" }[type] || "buildings";
}

/** Icon name for a source type. */
export function sourceIcon(type) {
  return { Solar: "solar", Wind: "wind", Battery: "battery", Diesel: "diesel" }[type] || "bolt";
}

export function levelIcon(level) {
  return { CRITICAL: "critical", WARN: "warning", INFO: "info" }[level] || "info";
}
