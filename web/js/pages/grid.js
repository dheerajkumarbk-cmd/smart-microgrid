// Live grid: the four steps of the current hour (supply, priorities, dispatch, battery),
// the sources and every building with an on/off switch.
import { html, setHTML, $, on } from "../core/dom.js";
import { icon, sourceIcon, typeIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { nu, rs, hh, kw, n, weatherLabel, typeLabel } from "../core/format.js";
import { nextHour, resetDay, toggleBuilding } from "../core/sync.js";
import { pageHead, loadingBox, errorBox, emptyBox, prio, statusTag, SRC_COLOR } from "./common.js";

export default {
  title: "Live grid",
  mount(root) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 02 · Operate", "Live grid", "Every hour the controller runs four steps: measure supply, rank the buildings, pick the cheapest sources, and store what is left over.",
        html`<button class="btn" type="button" data-act="reset">${icon("reset")}New day</button><button class="btn btn--primary" type="button" data-act="next">${icon("step")}Next hour</button>`)}
      <div class="stack">
        <div data-status></div>
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>This hour, step by step</h2></div><span class="eyebrow" data-hour></span></div>
          <div data-steps>${loadingBox()}</div>
        </section>
        <div class="grid-12">
          <section class="panel c-5 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Power sources</h2></div></div>
            <div class="table-wrap" data-sources></div>
          </section>
          <section class="panel c-7 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">C</span><h2>Buildings</h2></div><a class="btn btn--ghost btn--sm" href="#/buildings">Manage${icon("arrowRight")}</a></div>
            <div class="table-wrap" data-loads></div>
          </section>
        </div>
      </div>
    </div>`);

    const offs = [
      on(root, "click", "[data-act]", (e, el) => {
        const a = el.dataset.act;
        if (a === "next") nextHour().catch(() => {});
        if (a === "reset") resetDay().catch(() => {});
      }),
      on(root, "change", "[data-toggle]", (e, el) => {
        const s = store.get("state");
        const b = (s?.loads || []).find((l) => String(l.id ?? l.name) === el.dataset.toggle);
        if (b) { el.disabled = true; toggleBuilding(b).catch(() => { el.checked = !el.checked; }).finally(() => { el.disabled = false; }); }
      }),
    ];

    function render() {
      const s = store.get("state"), err = store.get("errors").state;
      if (!s || !s.report) {
        setHTML($("[data-steps]", root), err ? errorBox(err) : s ? emptyBox("No hour simulated yet", "Press Next hour.") : loadingBox());
        return;
      }
      const r = s.report;
      $("[data-hour]", root).textContent = `${hh(s.hour)} · ${weatherLabel(s.weather)}${s.liveMode ? " · live weather" : ""}`;
      const cut = (r.decisions || []).filter((d) => d.result === "CUT");
      setHTML($("[data-status]", root), cut.length
        ? html`<div class="callout callout--signal">${icon("warning")}<div><b>Load shedding.</b> ${cut.map((c) => c.building).join(", ")} ${cut.length > 1 ? "are" : "is"} cut because higher-priority buildings used the power first.</div></div>`
        : html`<div class="callout callout--ok">${icon("check")}<div><b>All connected buildings are powered.</b> ${kw(r.capacity)} kW available against ${kw(r.demand)} kW of demand.</div></div>`);

      const sources = s.sources || [];
      const step1 = html`<div class="dstep"><div class="dstep__n"><b>1</b><span class="eyebrow">Measure supply</span></div><h3>What can each source give?</h3>
        <table><tbody>${sources.map((x) => html`<tr><td>${x.name}</td><td class="r">${kw(x.available)} kW</td></tr>`)}
        <tr class="tot"><td>Total available</td><td class="r">${kw(r.capacity)} kW</td></tr></tbody></table>
        <p class="dstep__note">Solar follows the sun and the weather; the battery is limited by how fast it can discharge.</p></div>`;
      const step2 = html`<div class="dstep"><div class="dstep__n"><b>2</b><span class="eyebrow">Rank by priority</span></div><h3>Who gets power?</h3>
        <table><tbody>${(r.decisions || []).map((d) => html`<tr><td>${d.building}<br><span class="muted" style="font-size:11px">${d.priority} · ${kw(d.leftBefore)} kW left</span></td><td class="r">${kw(d.need)} kW<br>${d.result === "CUT" ? html`<span class="signal">CUT</span>` : html`<span class="ok">ON</span>`}</td></tr>`)}</tbody></table>
        <p class="dstep__note">Critical first. A building that does not fit is cut, but smaller ones after it may still fit.</p></div>`;
      const step3 = html`<div class="dstep"><div class="dstep__n"><b>3</b><span class="eyebrow">Merit order</span></div><h3>Cheapest source first</h3>
        <table><tbody>${(r.dispatches || []).map((d) => html`<tr><td><span class="sw" style="background:${SRC_COLOR[d.type] || "var(--ink)"}"></span> ${d.source}</td><td class="r">${kw(d.kw)} kW<br>${d.cost > 0 ? html`Rs ${n(d.cost, 0)}` : "free"}</td></tr>`)}
        <tr class="tot"><td>Supplied</td><td class="r">${kw(r.supplied)} kW</td></tr></tbody></table>
        <p class="dstep__note">Solar and wind are free, the battery costs a little wear, diesel is the last resort.</p></div>`;
      const battery = sources.find((x) => x.type === "Battery");
      const step4 = html`<div class="dstep"><div class="dstep__n"><b>4</b><span class="eyebrow">Store</span></div><h3>Leftover energy</h3>
        <table><tbody>
          <tr><td>Stored in battery</td><td class="r">${kw(r.stored)} kW</td></tr>
          <tr><td>Wasted (battery full)</td><td class="r">${kw(r.wasted)} kW</td></tr>
          <tr><td>Battery level</td><td class="r">${n(battery?.chargePercent ?? r.battery, 0)}%</td></tr>
          <tr><td>Cost this hour</td><td class="r">Rs ${n(r.cost, 0)}</td></tr>
          <tr><td>CO2 this hour</td><td class="r">${n(r.co2, 1)} kg</td></tr>
        </tbody></table>
        ${(r.events || []).length ? html`<p class="dstep__note">${r.events.join(" · ")}</p>` : ""}</div>`;
      setHTML($("[data-steps]", root), html`<div class="dsteps">${step1}${step2}${step3}${step4}</div>`);

      setHTML($("[data-sources]", root), html`<table class="table"><thead><tr><th>Source</th><th class="r">Output</th><th class="r">Capacity</th><th class="r">Rs/kWh</th></tr></thead><tbody>
        ${sources.map((x) => html`<tr><td><span class="row">${icon(sourceIcon(x.type))}<span>${x.name}${x.type === "Battery" ? html`<br><span class="muted" style="font-size:11px">${n(x.chargePercent, 0)}% of ${n(x.storageKwh, 0)} kWh</span>` : ""}${x.type === "Diesel" ? html`<br><span class="muted" style="font-size:11px">${x.running ? "Running" : "Stopped"}</span>` : ""}</span></span></td>
          <td class="r">${kw(x.output)} kW<div class="kpi__bar"><i style="width:${x.capacity > 0 ? Math.min(100, (x.output / x.capacity) * 100) : 0}%;background:${SRC_COLOR[x.type] || "var(--ink)"}"></i></div></td>
          <td class="r">${kw(x.capacity)} kW</td><td class="r">${n(x.costPerKwh, 2)}</td></tr>`)}
      </tbody></table>`);

      const loads = (s.loads || []).slice().sort((a, b) => (a.priorityRank || 9) - (b.priorityRank || 9));
      setHTML($("[data-loads]", root), loads.length ? html`<table class="table"><thead><tr><th>Building</th><th>Priority</th><th class="r">Demand now</th><th>Status</th><th>Connected</th></tr></thead><tbody>
        ${loads.map((b) => html`<tr><td><span class="row">${icon(typeIcon(b.type))}<span>${b.name}<br><span class="muted" style="font-size:11px">${typeLabel(b.type)} · rated ${kw(b.ratedKw)} kW</span></span></span></td>
          <td>${prio(b.priority, b.priorityRank)}</td><td class="r">${kw(b.demand)} kW</td><td>${statusTag(b)}</td>
          <td><label class="switch"><input type="checkbox" data-toggle="${b.id ?? b.name}" ${b.connected ? "checked" : ""} aria-label="Connect ${b.name}"><span class="switch__track"></span></label></td></tr>`)}
      </tbody></table>` : emptyBox("No buildings", "Add one on the village map.", "buildings"));
    }

    const unsubs = [store.on("state", render), store.on("errors", () => { if (!store.get("state")) render(); })];
    render();
    return () => { unsubs.forEach((u) => u()); offs.forEach((o) => o()); };
  },
};
