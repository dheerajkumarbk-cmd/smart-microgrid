// Simulation lab: Monte Carlo risk study (smart vs naive operator) and the
// genetic-algorithm design optimiser.
import { html, setHTML, $, on } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { api } from "../core/api.js";
import { n, nu, rs, rsCompact } from "../core/format.js";
import { histogram, pairedBars, lineChart, scatter } from "../charts/charts.js";
import { toast } from "../components/toast.js";
import { pageHead, loadingBox, errorBox, emptyBox } from "./common.js";

export default {
  title: "Simulation lab",
  mount(root) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 04 · Analyse", "Simulation lab", "Test the controller against hundreds of random weeks, then let a genetic algorithm search for better equipment sizes.")}
      <div class="stack">
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Monte Carlo risk study</h2></div><span class="eyebrow">Smart controller vs manual operator</span></div>
          <div class="panel__body">
            <form class="form-grid" data-mc style="grid-template-columns:repeat(4,minmax(0,1fr))">
              <div class="field"><label for="mc-runs">Random runs</label><input class="input input--num" id="mc-runs" name="runs" type="number" min="10" max="2000" value="300"></div>
              <div class="field"><label for="mc-days">Days per run</label><input class="input input--num" id="mc-days" name="days" type="number" min="1" max="60" value="7"></div>
              <div class="field"><label for="mc-noise">Demand noise %</label><input class="input input--num" id="mc-noise" name="demandNoisePct" type="number" min="0" max="50" value="8"></div>
              <div class="field"><label for="mc-fail">Breakdowns % / day</label><input class="input input--num" id="mc-fail" name="failureRatePct" type="number" min="0" max="50" value="2"></div>
              <div class="field"><label for="mc-sunny">Sunny share</label><input class="input input--num" id="mc-sunny" name="sunny" type="number" min="0" max="1" step="0.05" value="0.6"></div>
              <div class="field"><label for="mc-cloudy">Cloudy share</label><input class="input input--num" id="mc-cloudy" name="cloudy" type="number" min="0" max="1" step="0.05" value="0.3"></div>
              <div class="field"><label for="mc-stormy">Stormy share</label><input class="input input--num" id="mc-stormy" name="stormy" type="number" min="0" max="1" step="0.05" value="0.1"></div>
              <div class="form-actions" style="align-self:end"><button class="btn btn--primary" type="submit">${icon("play")}Run simulation</button></div>
            </form>
          </div>
          <div data-mc-out></div>
        </section>
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Design optimiser (genetic algorithm)</h2></div><span class="eyebrow">Solar · battery · diesel sizes</span></div>
          <div class="panel__body">
            <form class="form-grid" data-opt style="grid-template-columns:repeat(4,minmax(0,1fr))">
              <div class="field"><label for="op-obj">Objective</label><select class="select" id="op-obj" name="objective"><option value="balanced">Balanced</option><option value="cost">Lowest cost</option><option value="reliability">Reliability first</option></select></div>
              <div class="field"><label for="op-gen">Generations</label><input class="input input--num" id="op-gen" name="generations" type="number" min="1" max="100" value="30"></div>
              <div class="field"><label for="op-pop">Population</label><input class="input input--num" id="op-pop" name="population" type="number" min="4" max="60" value="24"></div>
              <div class="form-actions" style="align-self:end"><button class="btn btn--primary" type="submit">${icon("target")}Find best design</button></div>
            </form>
          </div>
          <div data-opt-out></div>
        </section>
      </div>
    </div>`);

    const charts = [];
    const destroyCharts = () => { charts.splice(0).forEach((c) => c.destroy()); };

    async function runMc(form) {
      const f = new FormData(form);
      const num = (k) => Number(f.get(k));
      const body = { runs: num("runs"), days: num("days"), demandNoisePct: num("demandNoisePct"), failureRatePct: num("failureRatePct"),
        weather: { sunny: num("sunny"), cloudy: num("cloudy"), stormy: num("stormy") } };
      const out = $("[data-mc-out]", root);
      setHTML(out, loadingBox(`Simulating ${body.runs} random ${body.days}-day periods`));
      try {
        const r = await api.post("/api/sim/montecarlo", body);
        renderMc(out, r);
      } catch (e) { setHTML(out, errorBox(e.message, "Simulation failed")); }
    }

    function renderMc(out, r) {
      const s = r.smart, b = r.baseline, im = r.improvement || {};
      const row = (label, a, c, unit, digits = 0, lowerBetter = true) => {
        const win = lowerBetter ? a <= c : a >= c;
        return html`<tr><td>${label}</td><td class="r ${win ? "win" : "lose"}">${n(a, digits)} ${unit}</td><td class="r ${win ? "lose" : "win"}">${n(c, digits)} ${unit}</td></tr>`;
      };
      setHTML(out, html`<div class="split">
        <div class="panel__body">
          <p class="eyebrow">${r.runs} runs × ${r.days} days · ${n(r.elapsedMs)} ms</p>
          <table class="table cmp"><thead><tr><th>Average per run</th><th class="r">Smart</th><th class="r">Manual</th></tr></thead><tbody>
            ${row("Hours with power cuts (LOLP)", s.lolpPct, b.lolpPct, "%", 1)}
            ${row("Energy not supplied", s.unservedKwhMean, b.unservedKwhMean, "kWh")}
            ${row("Hospital dark", s.criticalOutageHoursMean, b.criticalOutageHoursMean, "h", 1)}
            ${row("Running cost", s.costRsMean, b.costRsMean, "Rs")}
            ${row("Diesel running", s.dieselHoursMean, b.dieselHoursMean, "h", 1)}
            ${row("CO2", s.co2KgMean, b.co2KgMean, "kg")}
            ${row("Clean energy share", s.renewableSharePct, b.renewableSharePct, "%", 1, false)}
          </tbody></table>
          <p class="field__hint" style="margin-top:12px">Cost range (5th to 95th percentile), smart: Rs ${n(s.costRsP5)} to Rs ${n(s.costRsP95)}.
          ${im.criticalOutageHoursAvoided > 0 ? ` The smart controller keeps the hospital powered ${n(im.criticalOutageHoursAvoided, 1)} more hours per run.` : ""}</p>
        </div>
        <div class="panel__body stack">
          <div><p class="eyebrow">Running cost per run (dark = smart, light = manual)</p><div data-hist></div></div>
          <div><p class="eyebrow">Outage hours per building (smart / manual)</p><div data-bars></div></div>
        </div>
      </div>`);
      destroyCharts();
      const bins = s.costHistogram || [];
      if (bins.length) {
        // put the baseline counts on the smart bins by range overlap of bin starts
        const bCounts = bins.map((bin) => (b.costHistogram || []).filter((x) => x.from >= bin.from && x.from < bin.to).reduce((m, x) => m + x.count, 0));
        charts.push(histogram($("[data-hist]", out), { bins, a: { label: "Smart", counts: bins.map((x) => x.count), color: "var(--ink)" },
          b: { label: "Manual", counts: bCounts, color: "var(--rule-2)" }, xFmt: (v) => rsCompact(v), aria: "Cost histogram" }));
      }
      const pb = (s.perBuildingOutageHours || []).map((x) => ({ label: x.name, a: x.hoursMean, b: (b.perBuildingOutageHours || []).find((y) => y.name === x.name)?.hoursMean ?? 0 }));
      if (pb.length) charts.push(pairedBars($("[data-bars]", out), { rows: pb, aColor: "var(--ink)", bColor: "var(--signal)", aria: "Outage hours per building" }));
    }

    async function runOpt(form) {
      const f = new FormData(form);
      const body = { objective: f.get("objective"), generations: Number(f.get("generations")), population: Number(f.get("population")) };
      const out = $("[data-opt-out]", root);
      setHTML(out, loadingBox("Evolving designs, this takes a few seconds"));
      try {
        const r = await api.post("/api/sim/optimize", body);
        renderOpt(out, r);
      } catch (e) { setHTML(out, errorBox(e.message, "Optimiser failed")); }
    }

    function renderOpt(out, r) {
      const best = r.best, cur = r.current;
      const col = (title, d, highlight) => html`<div class="fig ${highlight ? "" : "muted"}"><span class="eyebrow">${title}</span>
        <div class="fig__value">${rs(d.costRsPerYear)}</div><div class="fig__note">per year · ${n(d.lolpPct, 1)}% hours with cuts · hospital dark ${n(d.criticalOutageHours, 1)} h/yr</div>
        <table class="table" style="margin-top:8px"><tbody><tr><td>Solar</td><td class="r">${n(d.solarKw)} kW</td></tr><tr><td>Battery</td><td class="r">${n(d.batteryKwh)} kWh</td></tr><tr><td>Diesel</td><td class="r">${n(d.dieselKw)} kW</td></tr></tbody></table></div>`;
      setHTML(out, html`<div class="split">
        <div class="panel__body">
          <div class="grid-12">${html`<div class="c-6">${col("Current design", cur, false)}</div><div class="c-6">${col("Best design found", best, true)}</div>`}</div>
          <p class="field__hint" style="margin-top:12px">Yearly cost = equipment price spread over its lifetime + fuel and battery wear + a penalty for every kWh not supplied (bigger for the hospital). ${n(r.elapsedMs)} ms.</p>
          <div class="form-actions" style="justify-content:flex-start;margin-top:12px"><button class="btn" type="button" data-apply>${icon("check")}Apply best design to the live grid</button></div>
        </div>
        <div class="panel__body stack">
          <div><p class="eyebrow">Convergence: best and average fitness per generation</p><div data-conv></div></div>
          ${(r.pareto || []).length > 1 ? html`<div><p class="eyebrow">Trade-off: yearly cost vs % hours with cuts</p><div data-pareto></div></div>` : ""}
        </div>
      </div>`);
      destroyCharts();
      const cv = r.convergence || [];
      if (cv.length) charts.push(lineChart($("[data-conv]", out), { labels: cv.map((c) => String(c.generation)), height: 200, aria: "Convergence",
        series: [{ label: "Best", values: cv.map((c) => c.bestFitness), color: "var(--ink)", width: 2 }, { label: "Average", values: cv.map((c) => c.meanFitness), color: "var(--ink-3)", dash: "4 3" }] }));
      const pe = $("[data-pareto]", out);
      if (pe) charts.push(scatter(pe, { points: r.pareto.map((p) => ({ x: p.costRsPerYear, y: p.lolpPct, label: `${n(p.solarKw)} kW solar, ${n(p.batteryKwh)} kWh, ${n(p.dieselKw)} kW diesel` })),
        line: true, xLabel: "Rs / year", yLabel: "% hours with cuts", xFmt: rsCompact,
        highlights: [{ x: best.costRsPerYear, y: best.lolpPct, label: "Best", color: "var(--signal)" }] }));
      $("[data-apply]", out).addEventListener("click", async () => {
        try { await api.post("/api/sim/apply", { solarKw: best.solarKw, batteryKwh: best.batteryKwh, dieselKw: best.dieselKw }); toast({ level: "OK", title: "Design applied", message: "The live grid now uses the new sizes." }); }
        catch (e) { toast({ level: "WARN", title: "Could not apply", message: e.message }); }
      });
    }

    const offs = [on(root, "submit", "form", (e, form) => {
      e.preventDefault();
      if (form.hasAttribute("data-mc")) runMc(form); else runOpt(form);
    })];
    setHTML($("[data-mc-out]", root), emptyBox("No simulation yet", "Press Run simulation. 300 runs take well under a second.", "lab"));
    setHTML($("[data-opt-out]", root), emptyBox("No design study yet", "Press Find best design.", "target"));
    return () => { offs.forEach((o) => o()); destroyCharts(); };
  },
};
