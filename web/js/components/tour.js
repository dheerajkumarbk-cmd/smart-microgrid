// Guided tour: a spotlight + card that walks through the app.
// Each step may switch page first, then waits for its target element.
import { html, setHTML, fromHTML, $ } from "../core/dom.js";
import { go, currentRoute } from "../core/router.js";

const STEPS = [
  { route: "overview", target: "#tour-clock", title: "The simulated clock", text: "The grid runs on a simulated clock. Each tick is one hour; the orange pin shows where we are in the day, the dark segments are night." },
  { route: "overview", target: "#tour-weather", title: "Set the weather", text: "Sunny, Cloudy or Stormy changes how much power the solar farm and the wind turbine can give. Turn on Live weather to follow the real sky over the village instead." },
  { route: "overview", target: "#tour-controls", title: "Run the day", text: "Next hour advances the clock and makes the controller decide again. Auto-play runs the day by itself. Reset starts a new day at 08:00." },
  { route: "overview", target: "[data-tour=status]", title: "One sentence status", text: "The first thing to read: is everyone powered, or is someone being cut right now, and why." },
  { route: "overview", target: "[data-tour=kpis]", title: "Key figures", text: "Demand, supply, clean share, battery level, cost and CO2 for the current hour." },
  { route: "overview", target: "[data-tour=impact]", title: "Measured impact", text: "What the smart controller saves over a month compared with a naive operator, computed by Monte Carlo simulation on this exact grid. The assumptions are listed underneath." },
  { route: "grid", target: "[data-tour=sld]", title: "Single-line diagram", text: "Sources on the left feed the controller bus; feeders on the right go to every building. An open orange breaker means that building is cut this hour. Faster dashes mean more power." },
  { route: "grid", target: "[data-tour=steps]", title: "Why it decided", text: "The four steps the controller runs every hour, with this hour's real numbers: what is available, who gets power, which source supplies it, and what happens to the surplus." },
  { route: "map", target: "[data-tour=map]", title: "The village map", text: "A survey-style plan of the village with the power network drawn on top. Click any building to switch it, edit it or delete it. Use Add building to place a new one." },
  { route: "lab", target: "[data-tour=lab]", title: "Simulation lab", text: "Stress-test the grid with hundreds of random days, and let a genetic algorithm search for better solar, battery and diesel sizes." },
  { route: null, target: "#tour-bell", title: "Notifications", text: "Load shedding, low battery, diesel starts and AI warnings arrive here. Serious ones also pop up as toasts." },
  { route: null, target: "#tour-assistant", title: "Ask the grid", text: "The assistant answers questions about this grid in plain English, from live data. Click the microphone to ask by voice." },
];

let active = null;

function waitFor(sel, ms = 2500) {
  return new Promise((resolve) => {
    const t0 = performance.now();
    (function poll() {
      const el = document.querySelector(sel);
      if (el && el.getBoundingClientRect().width > 0) return resolve(el);
      if (performance.now() - t0 > ms) return resolve(null);
      requestAnimationFrame(poll);
    })();
  });
}

export function startTour(from = 0) {
  if (active) active.end();
  const root = fromHTML(html`
    <div class="tour" role="dialog" aria-modal="true" aria-labelledby="tour-title">
      <div class="tour__spot"></div>
      <div class="tour__card">
        <div class="tour__steps">${STEPS.map(() => html`<i></i>`)}</div>
        <p class="eyebrow" data-count></p>
        <h3 id="tour-title" data-title></h3>
        <p data-text></p>
        <div class="row row--between">
          <button class="btn btn--ghost btn--sm" type="button" data-t="end">Skip tour</button>
          <div class="row"><button class="btn btn--sm" type="button" data-t="prev">Back</button><button class="btn btn--primary btn--sm" type="button" data-t="next">Next</button></div>
        </div>
      </div>
    </div>`);
  document.body.appendChild(root);
  const spot = $(".tour__spot", root), card = $(".tour__card", root);
  let i = from, target = null;

  async function show() {
    const step = STEPS[i];
    if (step.route && currentRoute() !== step.route) go(step.route);
    $("[data-count]", root).textContent = `Step ${i + 1} of ${STEPS.length}`;
    $("[data-title]", root).textContent = step.title;
    $("[data-text]", root).textContent = step.text;
    root.querySelectorAll(".tour__steps i").forEach((d, j) => d.classList.toggle("on", j <= i));
    $('[data-t="prev"]', root).disabled = i === 0;
    $('[data-t="next"]', root).textContent = i === STEPS.length - 1 ? "Finish" : "Next";
    target = await waitFor(step.target);
    if (target) target.scrollIntoView({ block: "nearest" });
    await new Promise((r) => setTimeout(r, 60));
    place();
    $('[data-t="next"]', root).focus();
  }

  function place() {
    const pad = 6;
    const vw = window.innerWidth, vh = window.innerHeight;
    if (!target) { spot.style.cssText = "left:50%;top:40%;width:0;height:0"; card.style.left = (vw - 340) / 2 + "px"; card.style.top = vh * 0.35 + "px"; return; }
    const r = target.getBoundingClientRect();
    const top = Math.max(4, r.top - pad), left = Math.max(4, r.left - pad);
    const w = Math.min(vw - 8, r.width + pad * 2), h = Math.min(vh - top - 4, r.height + pad * 2);
    Object.assign(spot.style, { left: left + "px", top: top + "px", width: w + "px", height: h + "px" });
    const cw = 340, ch = card.offsetHeight || 220;
    let cx = left, cy = top + h + 12;
    if (cy + ch > vh - 8) cy = top - ch - 12;
    if (cy < 8) { cy = Math.min(vh - ch - 8, top + 12); cx = left + w + 12 > vw - cw - 8 ? left - cw - 12 : left + w + 12; }
    cx = Math.max(8, Math.min(vw - cw - 8, cx));
    card.style.left = cx + "px"; card.style.top = Math.max(8, cy) + "px";
  }

  function end() {
    root.remove(); window.removeEventListener("resize", place); document.removeEventListener("keydown", onKey, true); active = null;
  }
  function onKey(e) {
    if (e.key === "Escape") { e.stopPropagation(); end(); }
    else if (e.key === "ArrowRight") { e.preventDefault(); next(); }
    else if (e.key === "ArrowLeft" && i > 0) { e.preventDefault(); i--; show(); }
  }
  function next() { if (i < STEPS.length - 1) { i++; show(); } else end(); }

  root.addEventListener("click", (e) => {
    const b = e.target.closest("[data-t]");
    if (!b) return;
    if (b.dataset.t === "end") end();
    else if (b.dataset.t === "prev" && i > 0) { i--; show(); }
    else if (b.dataset.t === "next") next();
  });
  window.addEventListener("resize", place);
  document.addEventListener("keydown", onKey, true);
  active = { end };
  show();
}
