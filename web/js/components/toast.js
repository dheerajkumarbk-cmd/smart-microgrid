// Small toasts (top-right, under the top bar, away from the chat window).
// Auto-dismiss after a few seconds; at most 2 on screen.
import { html, fromHTML } from "../core/dom.js";
import { icon, levelIcon } from "../core/icons.js";

const MAX = 2;

export function toast({ level = "INFO", title, message = "", timeout } = {}) {
  const host = document.getElementById("toasts");
  if (!host) return;
  const ic = level === "OK" ? "check" : levelIcon(level);
  const el = fromHTML(html`
    <div class="toast" data-level="${level}" role="${level === "CRITICAL" ? "alert" : "status"}">
      ${icon(ic)}
      <div><div class="toast__title">${title}</div>${message ? html`<div class="toast__msg">${message}</div>` : ""}</div>
      <button class="icon-btn" type="button" aria-label="Dismiss">${icon("close")}</button>
    </div>`);
  const close = () => {
    if (!el.isConnected) return;
    el.classList.add("is-leaving");
    setTimeout(() => el.remove(), 200);
  };
  el.querySelector("button").addEventListener("click", close);
  host.appendChild(el);
  while (host.children.length > MAX) host.firstElementChild.remove();
  let t = setTimeout(close, timeout || (level === "CRITICAL" ? 6000 : 3500));
  el.addEventListener("mouseenter", () => clearTimeout(t));
  el.addEventListener("mouseleave", () => { t = setTimeout(close, 2500); });
}
