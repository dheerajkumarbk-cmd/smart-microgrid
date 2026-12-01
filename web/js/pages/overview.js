// Overview: status sentence, key figures, impact, forecast, advice, alerts.
import { html, setHTML, $ } from "../core/dom.js";
import { icon, levelIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { n, nu, rs, hh, kw, weatherLabel, ago } from "../core/format.js";
import { lineChart } from "../charts/charts.js";
import { pageHead, loadingBox, errorBox, emptyBox } from "./common.js";
import { loadImpact } from "../core/sync.js";

export default {
  title: "Overview",
  mount(root, { go }) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 01 · Operate", "Overview", "", html`<a class="btn" href="#/grid">${icon("grid")}Live grid</a><a class="btn" href="#/map">${icon("map")}Village map</a>`)}
      <div class="stack">
        <div data-status data-tour="status"></div>
        <div class="kpis" data-kpis data-tour="kpis"></div>
        <section class="panel" data-tour="impact">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Impact of the smart controller</h2></div><div class="panel__tools"><span class="eyebrow" data-impact-period></span></div></div>
          <div data-impact>${loadingBox("Running the impact simulation")}</div>
        </section>
        <div class="grid-12">
          <section class="panel c-7 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Next 12 hours</h2></div><a class="btn btn--ghost btn--sm" href="#/ai">Forecast detail${icon("arrowRight")}</a></div>
            <div class="panel__body"><div data-fc></div></div>
          </section>
          <section class="panel c-5 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">C</span><h2>AI advice</h2></div></div>
            <div data-advice></div>
          </section>
          <section class="panel c-7 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">D</span><h2>Today, hour by hour</h2></div><div class="legend"><span style="color:var(--signal)"><i class="ln ln--dash"></i>Demand</span><span style="color:var(--ink)"><i class="ln"></i>Supplied</span><span style="color:var(--battery)"><i class="ln"></i>Solar + wind</span></div></div>
            <div class="panel__body"><div data-hist></div></div>
          </section>
          <section class="panel c-5 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">E</span><h2>Latest alerts</h2></div><a class="btn btn--ghost btn--sm" href="#/alerts">All alerts${icon("arrowRight")}</a></div>
            <div data-alerts></div>
          </section>
        </div>
      </div>
    </div>`);

    const fcChart = lineChart($("[data-fc]", root));
    const histChart = lineChart($("[data-hist]", root));

    function renderState() {
      const s = store.get("state"), err = store.get("errors").state;
      if (!s || !s.report) { setHTML($("[data-status]", root), s ? emptyBox("No hour simulated yet") : err ? errorBox(err) : loadingBox()); return; }
      const r = s.report;
      const loads = s.loads || [];
      const cut = (r.decisions || []).filter((d) => d.result === "CUT");
      const on = loads.filter((l) => l.connected && l.powered).length;
      const conn = loads.filter((l) => l.connected).length;
      const sentence = cut.length
        ? html`Load shedding: <em>${cut.map((c) => c.building).join(", ")}</em> ${cut.length > 1 ? "are" : "is"} cut.`
        : html`All ${conn} connected building${conn === 1 ? "" : "s"} powered.`;
      const sub = cut.length
        ? `${cut[0].building} needs ${kw(cut[0].need)} kW but only ${kw(cut[0].leftBefore)} kW was left after higher-priority buildings.`
        : `${kw(r.capacity)} kW available against ${kw(r.demand)} kW of demand.`;
      setHTML($("[data-status]", root), html`<div class="status-line ${cut.length ? "is-alarm" : ""}">
        <div><div class="status-line__text">${sentence}</div><div class="status-line__sub">${sub}</div></div>
        <div class="status-line__meta"><span class="eyebrow">${hh(s.hour)} · ${weatherLabel(s.weather)}${s.liveMode ? " · live" : ""}</span><span class="tag ${cut.length ? "tag--signal" : "tag--ok"}">${on} of ${loads.length} powered</span></div>
      </div>`);
      const battery = (s.sources || []).find((x) => x.type === "Battery");
      const bPct = battery?.chargePercent ?? r.battery;
      setHTML($("[data-kpis]", root), html`
        ${kpi("Demand", nu(r.demand, "kW", 1), `${loads.length} buildings`, "var(--signal)")}
        ${kpi("Supplied", nu(r.supplied, "kW", 1), r.unmet > 0.01 ? `${kw(r.unmet)} kW unmet` : "Demand fully met", "var(--ink)")}
        ${kpi("Clean share", nu(r.renewablePercent, "%", 0), `${kw(r.renewable)} kW from solar and wind`, "var(--battery)", r.renewablePercent)}
        ${kpi("Battery", nu(bPct, "%", 0), r.stored > 0.1 ? `Charging ${kw(r.stored)} kW` : battery && battery.output > 0.1 ? `Supplying ${kw(battery.output)} kW` : "Idle", "var(--battery)", bPct)}
        ${kpi("Cost this hour", rs(r.cost), r.cost > 0 ? "Battery wear and diesel" : "All free energy", "var(--solar)")}
        ${kpi("CO2 this hour", nu(r.co2, "kg", 1), r.co2 > 0 ? "From diesel" : "Zero emissions", "var(--diesel)")}`);
      const h = s.history || [];
      histChart.update({
        labels: h.map((x) => hh(x.hour).slice(0, 2)), height: 210, unit: "kW", aria: "Demand and supply today",
        fillBetween: { upper: h.map((x) => x.demand), lower: h.map((x) => x.supplied), color: "var(--signal-wash)" },
        series: [
          { label: "Renewable", values: h.map((x) => x.renewable), color: "var(--battery)", width: 1.5 },
          { label: "Supplied", values: h.map((x) => x.supplied), color: "var(--ink)", width: 2 },
          { label: "Demand", values: h.map((x) => x.demand), color: "var(--signal)", dash: "4 3", width: 1.5 },
        ],
        tooltip: (i) => [hh(h[i].hour), `Demand ${kw(h[i].demand)} kW`, `Supplied ${kw(h[i].supplied)} kW`, `Renewable ${kw(h[i].renewable)} kW`],
      });
    }

    function renderForecast() {
      const f = store.get("forecast"), err = store.get("errors").forecast;
      const host = $("[data-fc]", root);
      if (!f || !f.points?.length) { setHTML(host, err ? errorBox(err, "Forecast not available") : loadingBox()); return; }
      const p = f.points;
      fcChart.update({
        labels: p.map((x) => hh(x.hour).slice(0, 2)), height: 210, unit: "kW", aria: "Twelve hour forecast",
        fillBetween: { upper: p.map((x) => x.demand), lower: p.map((x) => x.capacity), color: "var(--signal-wash)" },
        series: [
          { label: "Capacity", values: p.map((x) => x.capacity), color: "var(--ink)", width: 2 },
          { label: "Demand", values: p.map((x) => x.demand), color: "var(--signal)", dash: "4 3" },
          { label: "Solar+wind", values: p.map((x) => x.renewable), color: "var(--solar)", width: 1.5 },
        ],
        tooltip: (i) => [hh(p[i].hour), `Demand ${kw(p[i].demand)} kW`, `Capacity ${kw(p[i].capacity)} kW`, p[i].shortage > 0 ? `Short ${kw(p[i].shortage)} kW` : "No shortage"],
      });
    }

    function renderAdvice() {
      const a = store.get("advice"), err = store.get("errors").advice;
      const host = $("[data-advice]", root);
      if (!a) { setHTML(host, err ? errorBox(err, "Advice not available") : loadingBox()); return; }
      const items = (a.items || []).slice(0, 4);
      setHTML(host, items.length ? html`<ul class="feed">${items.map((it) => html`<li class="feed__item" data-level="${it.severity}">${icon(levelIcon(it.severity))}<div><div class="feed__title">${it.title}</div><div class="feed__msg">${it.detail}</div></div><div class="feed__meta">${it.atHour !== null && it.atHour !== undefined ? hh(it.atHour) : ""}</div></li>`)}</ul>` : emptyBox("Nothing to act on", "The forecast shows no problems."));
    }

    function renderAlerts() {
      const nfy = store.get("notifications");
      const items = nfy.items.slice(0, 5);
      setHTML($("[data-alerts]", root), items.length ? html`<ul class="feed">${items.map((x) => html`<li class="feed__item ${x.read ? "" : "is-unread"}" data-level="${x.level}">${icon(levelIcon(x.level))}<div><div class="feed__title">${x.title}</div><div class="feed__msg">${x.message}</div></div><div class="feed__meta">${x.hour != null ? hh(x.hour) : ""}<br>${ago(x.createdAt)}</div></li>`)}</ul>` : emptyBox("No alerts yet", store.get("errors").notifications || "Alerts appear as the day runs.", "bell"));
    }

    function renderImpact() {
      const im = store.get("impact"), err = store.get("errors").impact;
      const host = $("[data-impact]", root);
      if (!im) { setHTML(host, err ? errorBox(err, "Impact not available") : loadingBox("Running the impact simulation")); return; }
      $("[data-impact-period]", root).textContent = `Smart vs naive operator · per ${im.period || "month"}${im.runs ? " · " + im.runs + " runs" : ""}`;
      const cell = (v, title, desc) => html`<div class="impact__cell"><span class="eyebrow">${title}</span><div class="impact__value">${v}</div><div class="impact__desc">${desc}</div></div>`;
      setHTML(host, html`<div class="impact">
        ${im.unservedKwhAvoided >= 0
          ? cell(nu(im.unservedKwhAvoided, "kWh", 0), "More energy delivered", "Energy that reaches buildings instead of being cut, compared with the manual operator.")
          : cell(nu(-im.unservedKwhAvoided, "kWh", 0), "Extra energy cut", "The controller cut more energy than the manual operator in this run.")}
        ${im.rupeesSaved >= 0
          ? cell(rs(im.rupeesSaved), "Money saved", `Less diesel and battery wear than the manual operator (${n(im.dieselLitresSaved)} L diesel).`)
          : cell(rs(-im.rupeesSaved), "Extra fuel cost", "Diesel run earlier to keep a battery reserve for the night, so fewer cuts later.")}
        ${cell(nu(im.criticalOutageHoursAvoided, "h", 1), "Critical outage avoided", "Hours the hospital would have been dark under the baseline.")}
        ${cell(nu(im.operatorHoursSaved, "h", 1), "Operator time saved", "Manual switching decisions the controller makes instead.")}
      </div>
      ${im.assumptions?.length ? html`<details class="assumptions"><summary>${icon("chevronRight")}Assumptions (${im.assumptions.length})</summary><ol>${im.assumptions.map((a) => html`<li>${a}</li>`)}</ol></details>` : ""}`);
    }

    const unsubs = [
      store.on("state", renderState), store.on("forecast", renderForecast), store.on("advice", renderAdvice),
      store.on("notifications", renderAlerts), store.on("impact", renderImpact),
      store.on("errors", () => { if (!store.get("impact")) renderImpact(); if (!store.get("forecast")) renderForecast(); if (!store.get("advice")) renderAdvice(); if (!store.get("state")) renderState(); }),
    ];
    renderState(); renderForecast(); renderAdvice(); renderAlerts(); renderImpact();
    if (!store.get("impact") && store.get("errors").impact) loadImpact();
    return () => { unsubs.forEach((u) => u()); fcChart.destroy(); histChart.destroy(); };
  },
};

function kpi(label, value, note, color, bar) {
  return html`<div class="kpi"><div class="kpi__label eyebrow"><span class="sw" style="background:${color}"></span>${label}</div><div class="kpi__value">${value}</div>${typeof bar === "number" ? html`<div class="kpi__bar"><i style="width:${Math.max(0, Math.min(100, bar))}%"></i></div>` : ""}<div class="kpi__note">${note}</div></div>`;
}
