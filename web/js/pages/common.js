// Shared bits for app pages: page header, loading / empty / error boxes,
// priority mark, status tag.
import { html } from "../core/dom.js";
import { icon } from "../core/icons.js";

export function pageHead(plate, title, lede, tools = "") {
  return html`<header class="page-head"><div class="page-head__text"><p class="plate">${plate}</p><h1 class="page-title">${title}</h1>${lede ? html`<p class="lede">${lede}</p>` : ""}</div><div class="page-head__tools">${tools}</div></header>`;
}

export function loadingBox(text = "Loading") {
  return html`<div class="state" aria-busy="true"><span class="spin"></span><div class="state__msg">${text}</div></div>`;
}

export function errorBox(message, title = "Not available") {
  return html`<div class="state state--error">${icon("warning")}<div class="state__title">${title}</div><div class="state__msg">${message}</div></div>`;
}

export function emptyBox(title, message = "", ic = "info") {
  return html`<div class="state">${icon(ic)}<div class="state__title">${title}</div>${message ? html`<div class="state__msg">${message}</div>` : ""}</div>`;
}

export function prio(priority, rank) {
  const r = rank || { Critical: 1, High: 2, Medium: 3, Low: 4 }[priority] || 4;
  return html`<span class="prio" data-rank="${r}"><span class="prio__bars"><i></i><i></i><i></i><i></i></span>${priority || "–"}</span>`;
}

export function statusTag(b) {
  if (!b.connected) return html`<span class="tag">Off</span>`;
  if (b.powered) return html`<span class="tag tag--ok">Powered</span>`;
  return html`<span class="tag tag--signal">Cut</span>`;
}

export const SRC_COLOR = { Solar: "var(--solar)", Wind: "var(--wind)", Battery: "var(--battery)", Diesel: "var(--diesel)" };
