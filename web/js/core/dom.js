// Small DOM helpers.
// The key idea: build HTML with the `html` tagged template. Every value put
// inside ${...} is HTML-escaped automatically unless it is itself the result
// of `html` (or `raw`). This is how we stop XSS from building names / notes,
// which are typed by users and come back from the server.

const ESC = { "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" };

/** Escape any value for safe use inside HTML text or a quoted attribute. */
export function esc(value) {
  if (value === null || value === undefined) return "";
  return String(value).replace(/[&<>"']/g, (c) => ESC[c]);
}

/** A string that is already safe HTML. */
class SafeHtml {
  constructor(text) { this.text = text; }
  toString() { return this.text; }
}

/** Mark trusted markup (our own SVG icons etc.) as safe. Never pass user data here. */
export function raw(text) { return new SafeHtml(String(text)); }

function part(value) {
  if (value instanceof SafeHtml) return value.text;
  if (Array.isArray(value)) return value.map(part).join("");
  if (value === false || value === null || value === undefined) return "";
  return esc(value);
}

/** Tagged template that escapes every interpolated value. */
export function html(strings, ...values) {
  let out = strings[0];
  for (let i = 0; i < values.length; i++) out += part(values[i]) + strings[i + 1];
  return new SafeHtml(out);
}

/** Put safe HTML into an element. */
export function setHTML(el, safe) {
  if (!el) return;
  el.innerHTML = safe instanceof SafeHtml ? safe.text : esc(safe);
}

/** Create an element from a safe HTML string (first element). */
export function fromHTML(safe) {
  const t = document.createElement("template");
  t.innerHTML = (safe instanceof SafeHtml ? safe.text : esc(safe)).trim();
  return t.content.firstElementChild;
}

export const $ = (sel, root = document) => root.querySelector(sel);
export const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

/** Event delegation: on(root, "click", "[data-act]", (e, el) => ...). Returns an off() function. */
export function on(root, type, selector, handler, opts) {
  const fn = (e) => {
    const el = e.target.closest ? e.target.closest(selector) : null;
    if (el && root.contains(el)) handler(e, el);
  };
  root.addEventListener(type, fn, opts);
  return () => root.removeEventListener(type, fn, opts);
}

/** Set text only when it changed (avoids layout work during live updates). */
export function setText(el, text) {
  if (el && el.textContent !== String(text)) el.textContent = String(text);
}

const SVG_NS = "http://www.w3.org/2000/svg";
/** Create an SVG element with attributes. */
export function svg(tag, attrs = {}, parent) {
  const el = document.createElementNS(SVG_NS, tag);
  for (const k in attrs) if (attrs[k] !== undefined && attrs[k] !== null) el.setAttribute(k, attrs[k]);
  if (parent) parent.appendChild(el);
  return el;
}

/** Debounce: run fn once after calls stop for `ms`. */
export function debounce(fn, ms) {
  let t;
  return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

export const prefersReducedMotion = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;
