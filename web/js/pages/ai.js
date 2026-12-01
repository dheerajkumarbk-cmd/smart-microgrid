// AI & forecasts: 12-hour ridge-regression forecast, the advisor, live weather.
import { html, setHTML, $, on } from "../core/dom.js";
import { icon, levelIcon } from "../core/icons.js";
import { store } from "../core/store.js";
import { n, hh, kw, weatherLabel, dateTime } from "../core/format.js";
import { lineChart } from "../charts/charts.js";
import { setLiveMode, loadLive, loadForecast, loadAdvice } from "../core/sync.js";
import { pageHead, loadingBox, errorBox, emptyBox } from "./common.js";

export default {
  title: "AI & forecasts",
  mount(root) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 05 · Analyse", "AI & forecasts", "A ridge-regression model learns demand and solar/wind output from past hours and predicts the next 12. The advisor turns the forecast into actions.",
        html`<button class="btn" type="button" data-act="refresh">${icon("reset")}Refresh</button>`)}
      <div class="stack">
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Next 12 hours</h2></div><div class="legend"><span style="color:var(--signal)"><i class="ln ln--dash"></i>Demand</span><span style="color:var(--ink)"><i class="ln"></i>Capacity</span><span style="color:var(--solar)"><i class="ln"></i>Solar + wind</span></div></div>
          <div class="panel__body"><div data-chart></div></div>
          <div class="table-wrap" data-table></div>
        </section>
        <div class="grid-12">
          <section class="panel c-7 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Advisor</h2></div></div>
            <div data-advice></div>
          </section>
          <section class="panel c-5 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">C</span><h2>The model</h2></div></div>
            <div class="panel__body" data-model></div>
          </section>
          <section class="panel c-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">D</span><h2>Live weather (Open-Meteo)</h2></div>
              <label class="switch"><input type="checkbox" data-live><span class="switch__track"></span>Grid follows live weather</label></div>
            <div class="panel__body" data-weather></div>
          </section>
        </div>
      </div>
    </div>`);

    const chart = lineChart($("[data-chart]", root));

    function renderForecast() {
      const f = store.get("forecast"), err = store.get("errors").forecast;
      if (!f || !f.points?.length) {
        setHTML($("[data-table]", root), err ? errorBox(err, "Forecast not available") : loadingBox());
        setHTML($("[data-model]", root), err ? errorBox(err) : loadingBox());
        return;
      }
      const p = f.points;
      chart.update({ labels: p.map((x) => hh(x.hour).slice(0, 2)), height: 240, unit: "kW", aria: "Twelve hour forecast",
        fillBetween: { upper: p.map((x) => x.demand), lower: p.map((x) => x.capacity), color: "var(--signal-wash)" },
        series: [
          { label: "Capacity", values: p.map((x) => x.capacity), color: "var(--ink)", width: 2 },
          { label: "Demand", values: p.map((x) => x.demand), color: "var(--signal)", dash: "4 3" },
          { label: "Solar+wind", values: p.map((x) => x.renewable), color: "var(--solar)", width: 1.5 },
        ],
        tooltip: (i) => [hh(p[i].hour), `Demand ${kw(p[i].demand)} kW`, `Capacity ${kw(p[i].capacity)} kW`, `Battery ${n(p[i].batteryPercent, 0)}%`] });
      setHTML($("[data-table]", root), html`<table class="table"><thead><tr><th>Hour</th><th class="r">Demand</th><th class="r">Solar</th><th class="r">Wind</th><th class="r">Capacity</th><th class="r">Battery</th><th class="r">Shortage</th></tr></thead><tbody>
        ${p.map((x) => html`<tr><td class="mono">${hh(x.hour)}</td><td class="r">${kw(x.demand)}</td><td class="r">${kw(x.solar)}</td><td class="r">${kw(x.wind)}</td><td class="r">${kw(x.capacity)}</td><td class="r">${n(x.batteryPercent, 0)}%</td><td class="r ${x.shortage > 0 ? "signal" : ""}">${x.shortage > 0 ? kw(x.shortage) + " kW" : "–"}</td></tr>`)}
      </tbody></table>`);
      const m = f.model || {};
      setHTML($("[data-model]", root), html`<dl class="kv">
        <dt>Method</dt><dd>${m.name || "Ridge regression"}</dd>
        <dt>Trained on</dt><dd>${n(m.trainedOnHours)} hours</dd>
        <dt>Average error</dt><dd>${n(m.maeKw, 1)} kW</dd>
        <dt>Forecast from</dt><dd>${hh(f.fromHour)}, ${f.horizon} hours ahead</dd>
      </dl>
      <p class="field__hint" style="margin-top:12px">Ridge regression is linear regression with a penalty that keeps the weights small, so the model does not over-fit the noise in the training data. Features: hour of day (as sine/cosine), weather and building mix.</p>`);
    }

    function renderAdvice() {
      const a = store.get("advice"), err = store.get("errors").advice;
      const host = $("[data-advice]", root);
      if (!a) { setHTML(host, err ? errorBox(err) : loadingBox()); return; }
      setHTML(host, (a.items || []).length ? html`<ul class="feed">${a.items.map((it) => html`<li class="feed__item" data-level="${it.severity}">${icon(levelIcon(it.severity))}<div><div class="feed__title">${it.title}</div><div class="feed__msg">${it.detail}</div></div><div class="feed__meta">${it.atHour != null ? hh(it.atHour) : ""}</div></li>`)}</ul>`
        : emptyBox("Nothing to act on", "The forecast shows no problems."));
    }

    function renderLive() {
      const w = store.get("live"), err = store.get("errors").live;
      const host = $("[data-weather]", root);
      const box = $("[data-live]", root);
      box.checked = !!(w && w.liveMode);
      if (!w) { setHTML(host, err ? errorBox(err) : loadingBox()); return; }
      if (w.available === false) { setHTML(host, html`<div class="callout callout--signal">${icon("warning")}<div>Live weather is not reachable right now: ${w.error || "no answer"}. The simulation keeps working with the weather you choose.</div></div>`); return; }
      const fig = (label, value) => html`<div class="fig fig--sm c-3 c-md-6"><span class="eyebrow">${label}</span><div class="fig__value">${value}</div></div>`;
      setHTML(host, html`<div class="grid-12">
        ${fig("Temperature", html`${n(w.temperatureC, 1)}<span class="unit">°C</span>`)}
        ${fig("Cloud cover", html`${n(w.cloudCoverPct)}<span class="unit">%</span>`)}
        ${fig("Wind", html`${n(w.windKmh, 1)}<span class="unit">km/h</span>`)}
        ${fig("Sunlight", html`${n(w.solarWm2)}<span class="unit">W/m²</span>`)}
      </div>
      <p class="field__hint" style="margin-top:12px">${w.location?.name || ""} (${n(w.location?.lat, 2)}, ${n(w.location?.lon, 2)}) · mapped to <b>${weatherLabel(w.mappedWeather)}</b> · fetched ${dateTime(w.fetchedAt)} from ${w.source}.</p>`);
    }

    const offs = [
      on(root, "click", "[data-act=refresh]", () => { loadForecast(); loadAdvice(); loadLive(); }),
      on(root, "change", "[data-live]", (e, el) => { setLiveMode(el.checked).catch(() => { el.checked = !el.checked; }); }),
    ];
    const unsubs = [store.on("forecast", renderForecast), store.on("advice", renderAdvice), store.on("live", renderLive),
      store.on("errors", () => { renderForecast(); renderAdvice(); if (!store.get("live")) renderLive(); })];
    renderForecast(); renderAdvice(); renderLive();
    return () => { unsubs.forEach((u) => u()); offs.forEach((o) => o()); chart.destroy(); };
  },
};
