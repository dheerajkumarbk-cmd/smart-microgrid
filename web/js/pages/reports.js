// Reports: SQL aggregates (SUM / AVG / MIN / COUNT ... GROUP BY day) over the
// hourly_readings table, plus buildings grouped by priority (a JOIN).
import { html, setHTML, $, on } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { api } from "../core/api.js";
import { store } from "../core/store.js";
import { n, nu, rs, dateTime } from "../core/format.js";
import { lineChart } from "../charts/charts.js";
import { pageHead, loadingBox, errorBox, emptyBox, prio } from "./common.js";

export default {
  title: "Reports",
  mount(root) {
    let days = 7, data = null;
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 06 · Analyse", "Reports", "One row is saved to the database after every simulated hour. These figures are SQL aggregates over that table.",
        html`<div class="seg" role="group" aria-label="Period" data-days>${[1, 7, 30].map((d) => html`<button type="button" data-d="${d}" aria-pressed="${d === days}">${d === 1 ? "Last day" : `${d} days`}</button>`)}</div>
        <button class="btn" type="button" data-act="csv">${icon("arrowDown")}CSV</button>`)}
      <div class="stack" data-body>${loadingBox()}</div>
    </div>`);

    async function load() {
      try { data = await api.get("/api/reports/summary?days=" + days); render(); }
      catch (e) { setHTML($("[data-body]", root), errorBox(e.message)); }
    }

    let chart = null;
    function render() {
      const host = $("[data-body]", root);
      const t = data.totals || {};
      if (!data.days?.length) { setHTML(host, emptyBox("No readings yet", "Run a few hours on the Live grid (press N) and come back.", "reports")); return; }
      const fig = (label, v, note) => html`<div class="kpi"><div class="kpi__label eyebrow">${label}</div><div class="kpi__value">${v}</div><div class="kpi__note">${note}</div></div>`;
      const served = t.demandKwh > 0 ? (t.suppliedKwh / t.demandKwh) * 100 : 100;
      setHTML(host, html`
        <div class="kpis">
          ${fig("Energy supplied", nu(t.suppliedKwh, "kWh"), `of ${n(t.demandKwh)} kWh demanded`)}
          ${fig("Served", nu(served, "%", 1), `${n(t.unmetKwh)} kWh not supplied`)}
          ${fig("Shortage hours", nu(t.shortageHours, "h"), `of ${n(t.hours)} hours recorded`)}
          ${fig("Clean share", nu(t.avgRenewablePercent, "%", 1), "Average per hour")}
          ${fig("Cost", rs(t.costRs), "Battery wear and diesel")}
          ${fig("CO2", nu(t.co2Kg, "kg"), "From diesel")}
        </div>
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Day by day</h2></div><div class="legend"><span style="color:var(--signal)"><i class="ln ln--dash"></i>Demand</span><span style="color:var(--ink)"><i class="ln"></i>Supplied</span></div></div>
          ${data.days.length > 1 ? html`<div class="panel__body"><div data-chart></div></div>` : ""}
          <div class="table-wrap"><table class="table"><thead><tr><th>Day</th><th class="r">Hours</th><th class="r">Demand kWh</th><th class="r">Supplied kWh</th><th class="r">Unmet kWh</th><th class="r">Shortage h</th><th class="r">Clean %</th><th class="r">Min battery</th><th class="r">Cost Rs</th><th class="r">CO2 kg</th></tr></thead><tbody>
            ${data.days.map((d) => html`<tr><td class="mono">Day ${d.day}</td><td class="r">${d.hours}</td><td class="r">${n(d.demandKwh)}</td><td class="r">${n(d.suppliedKwh)}</td><td class="r ${d.unmetKwh > 0 ? "signal" : ""}">${n(d.unmetKwh)}</td><td class="r">${d.shortageHours}</td><td class="r">${n(d.avgRenewablePercent, 1)}</td><td class="r">${n(d.minBatteryPercent, 0)}%</td><td class="r">${n(d.costRs)}</td><td class="r">${n(d.co2Kg, 1)}</td></tr>`)}
          </tbody></table></div>
        </section>
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Buildings by priority</h2></div><span class="eyebrow">JOIN buildings × building_types, GROUP BY priority</span></div>
          <div class="table-wrap"><table class="table"><thead><tr><th>Priority</th><th class="r">Buildings</th><th class="r">Connected</th><th class="r">Rated kW</th></tr></thead><tbody>
            ${(data.buildingsByPriority || []).map((p) => html`<tr><td>${prio(p.priority, p.priorityRank)}</td><td class="r">${p.buildings}</td><td class="r">${p.connected}</td><td class="r">${n(p.ratedKw, 1)}</td></tr>`)}
          </tbody></table></div>
          <div class="panel__foot"><span class="field__hint">Demo buildings seeded ${dateTime(data.buildingsSeededAt)}.</span></div>
        </section>`);
      if (chart) chart.destroy();
      chart = null;
      const el = $("[data-chart]", host);
      if (el) {
        const d = data.days.slice().reverse();
        chart = lineChart(el, { labels: d.map((x) => "Day " + x.day), height: 200, unit: "kWh", aria: "Daily energy",
          series: [{ label: "Supplied", values: d.map((x) => x.suppliedKwh), color: "var(--ink)", width: 2 }, { label: "Demand", values: d.map((x) => x.demandKwh), color: "var(--signal)", dash: "4 3" }] });
      }
    }

    function csv() {
      if (!data?.days?.length) return;
      const cols = ["day", "hours", "demandKwh", "suppliedKwh", "unmetKwh", "shortageHours", "avgRenewablePercent", "minBatteryPercent", "costRs", "co2Kg"];
      const text = [cols.join(","), ...data.days.map((d) => cols.map((c) => d[c]).join(","))].join("\n");
      const a = document.createElement("a");
      a.href = URL.createObjectURL(new Blob([text], { type: "text/csv" }));
      a.download = `microgrid-report-${days}d.csv`;
      a.click();
      setTimeout(() => URL.revokeObjectURL(a.href), 1000);
    }

    const offs = [
      on(root, "click", "[data-d]", (e, el) => { days = Number(el.dataset.d); root.querySelectorAll("[data-d]").forEach((b) => b.setAttribute("aria-pressed", String(b === el))); load(); }),
      on(root, "click", "[data-act=csv]", csv),
    ];
    let lastHour = null;
    const unsub = store.on("state", (s) => { if (s && s.hour !== lastHour) { lastHour = s.hour; load(); } });
    load();
    return () => { offs.forEach((o) => o()); unsub(); if (chart) chart.destroy(); };
  },
};
