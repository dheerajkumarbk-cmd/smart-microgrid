// Overlays: confirm dialog (native <dialog>, so focus trap and Esc come free)
// and anchored popovers (menus, notification dropdown).
import { html, fromHTML } from "../core/dom.js";

/**
 * Ask the user to confirm. Resolves true / false.
 * confirmDialog({ title, message, confirmLabel, danger })
 */
export function confirmDialog({ title, message, confirmLabel = "Confirm", cancelLabel = "Cancel", danger = false }) {
  return new Promise((resolve) => {
    const dlg = fromHTML(html`
      <dialog class="dialog" aria-labelledby="dlg-title">
        <form method="dialog">
          <div class="dialog__head"><p class="eyebrow">${danger ? "Confirm deletion" : "Please confirm"}</p><h2 id="dlg-title">${title}</h2></div>
          <div class="dialog__body">${message}</div>
          <div class="dialog__foot">
            <button class="btn" value="cancel" type="submit">${cancelLabel}</button>
            <button class="btn ${danger ? "btn--danger" : "btn--primary"}" value="ok" type="submit">${confirmLabel}</button>
          </div>
        </form>
      </dialog>`);
    document.body.appendChild(dlg);
    dlg.addEventListener("close", () => { resolve(dlg.returnValue === "ok"); dlg.remove(); });
    dlg.showModal();
    dlg.querySelector('[value="cancel"]').focus();
  });
}

let openPop = null;

/** Close the open popover (if any). */
export function closePopover() {
  if (openPop) { const p = openPop; openPop = null; p.close(); }
}

/**
 * Open a popover under an anchor button. `content` is an element.
 * Returns { el, close }. Clicking outside or pressing Esc closes it.
 */
export function popover(anchor, content, { align = "right", className = "" } = {}) {
  closePopover();
  const el = document.createElement("div");
  el.className = "pop " + className;
  el.setAttribute("role", "dialog");
  el.appendChild(content);
  document.body.appendChild(el);
  const r = anchor.getBoundingClientRect();
  const w = el.offsetWidth;
  el.style.top = r.bottom + 6 + "px";
  el.style.left = Math.max(8, Math.min(window.innerWidth - w - 8, align === "right" ? r.right - w : r.left)) + "px";
  anchor.setAttribute("aria-expanded", "true");

  const onDoc = (e) => { if (!el.contains(e.target) && !anchor.contains(e.target)) api.close(); };
  const onKey = (e) => { if (e.key === "Escape") { api.close(); anchor.focus(); } };
  setTimeout(() => document.addEventListener("pointerdown", onDoc), 0);
  document.addEventListener("keydown", onKey);

  const api = {
    el,
    close() {
      document.removeEventListener("pointerdown", onDoc);
      document.removeEventListener("keydown", onKey);
      anchor.setAttribute("aria-expanded", "false");
      el.remove();
      if (openPop === api) openPop = null;
    },
  };
  openPop = api;
  return api;
}
