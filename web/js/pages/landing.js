// Public landing page: value proposition, product preview, use cases,
// how it works, the algorithms, sign-in call to action. No invented numbers.
import { html, setHTML, $ } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { BRAND_MARK } from "../components/shell.js";
import { VillageMap } from "../map/village-map.js";
import { DEMO_MAP } from "../map/demo.js";
import { toggleTheme } from "../core/theme.js";

const USE_CASES = [
  { ico: "home", title: "Village electrification", problem: "An off-grid village runs on solar by day and an expensive generator by night; evenings end in unplanned blackouts.",
    does: "Forecasts the evening peak, saves solar in the battery, and when power is short cuts the least important load first.", outcome: "Homes stay lit through the evening and diesel runs only when nothing cheaper is left." },
  { ico: "hospital", title: "Hospital and critical-load backup", problem: "A clinic shares a small grid with other users; any shortage risks the emergency ward.",
    does: "Gives critical loads absolute priority, keeps a battery reserve for the night and warns ahead of predicted shortages.", outcome: "Critical outage hours are tracked and driven towards zero, with an audit trail of every decision." },
  { ico: "factory", title: "Campus or industrial-park microgrid", problem: "Rooftop solar, storage and backup gensets are sized by guesswork and dispatched by hand.",
    does: "Simulates thousands of random days and uses a genetic algorithm to size solar, battery and diesel for cost and reliability.", outcome: "A sizing plan with its cost and loss-of-load probability, compared against the current setup." },
];

const STEPS = [
  { t: "Forecast", d: "Ridge regression predicts the next 12 hours of demand, solar and wind from the hour of day and the weather." },
  { t: "Decide", d: "Every hour the controller adds up what is available and serves buildings strictly in priority order." },
  { t: "Dispatch", d: "Power is drawn in merit order: free solar and wind first, then the battery, diesel last." },
  { t: "Learn", d: "Every hour is stored in the database; anomalies are flagged and the models are retrained on the history." },
];

const ALGOS = [
  { t: "Ridge regression forecasting", d: "Hour-of-day and weather features, regularised least squares; reports its own mean absolute error." },
  { t: "Anomaly detection", d: "Flags demand that is far from what the model expects for that hour, as a warning in the alert feed." },
  { t: "Monte Carlo risk", d: "Hundreds of random weeks with weather, demand noise and breakdowns give cost spread and loss-of-load probability." },
  { t: "Genetic-algorithm sizing", d: "Evolves solar, battery and diesel sizes towards the best trade-off of yearly cost against reliability." },
  { t: "Grounded assistant", d: "A language model answers questions using the live grid state and this hour's decisions, not general knowledge." },
];

export default {
  title: "Smart microgrid power manager",
  mount(root, ctx) {
    const authNone = ctx.authMode === "none";
    const ctaHref = authNone ? "#/overview" : "#/login";
    const ctaText = authNone ? "Open the dashboard" : "Sign in";
    setHTML(root, html`
    <div class="pub">
      <header class="pub-nav">
        <a class="brand" href="#/">${BRAND_MARK}<span class="brand__text"><span class="brand__name">Microgrid</span><span class="brand__sub">Power manager</span></span></a>
        <nav class="pub-nav__links" aria-label="Sections">
          <a href="#use-cases" data-jump="use-cases">Use cases</a>
          <a href="#how" data-jump="how">How it works</a>
          <a href="#smart" data-jump="smart">Algorithms</a>
          <button class="icon-btn" type="button" data-theme-btn aria-label="Switch theme">${icon("moon")}</button>
          <a class="btn btn--primary" href="${ctaHref}">${ctaText}${icon("arrowRight")}</a>
        </nav>
      </header>
      <main class="wrap">
        <section class="hero">
          <div>
            <p class="plate">Energy management for small grids</p>
            <h1 style="margin-top:16px">Every hour, decide <em>who gets power</em> and where it comes from.</h1>
            <p class="hero__lede">A controller for village, hospital and campus microgrids. It forecasts the next twelve hours, dispatches solar, wind, battery and diesel in cost order, and when supply runs short it protects critical loads first, explaining every decision.</p>
            <div class="hero__cta">
              <a class="btn btn--primary btn--lg" href="${ctaHref}">${ctaText}${icon("arrowRight")}</a>
              <a class="btn btn--lg" href="#how" data-jump="how">See how it works</a>
            </div>
            <div class="hero__meta">
              <div><span class="eyebrow">Sources</span><strong>Solar, wind, battery, diesel</strong></div>
              <div><span class="eyebrow">Decision cycle</span><strong>Every simulated hour</strong></div>
              <div><span class="eyebrow">Runs</span><strong>Offline, in Java</strong></div>
            </div>
          </div>
          <figure class="preview" style="margin:0" aria-label="Illustration of the village map with the power network">
            <div class="preview__bar"><span>Sundarpur · plan view · illustration</span><span>19:00 · evening peak</span></div>
            <div class="preview__map" data-preview></div>
            <div class="preview__card" aria-hidden="true">
              <div class="row row--between"><span class="eyebrow">Status at 19:00</span><span class="tag tag--signal">Shedding</span></div>
              <div class="row" style="display:block"><div class="big">Factory cut</div><div class="muted" style="margin-top:4px">Needs 60 kW, only 40 kW left after the hospital, school and homes.</div></div>
              <div class="row row--between"><span class="muted">Hospital</span><span class="mono" style="font-size:11px">Powered · Critical</span></div>
            </div>
          </figure>
        </section>

        <section class="section" id="use-cases">
          <div class="section__head"><p class="plate">01 · Use cases</p><h2>Built for grids where every kilowatt has to be rationed.</h2></div>
          <div class="usecases">
            ${USE_CASES.map((u) => html`<article class="usecase">
              <div class="usecase__ico">${icon(u.ico)}</div>
              <h3>${u.title}</h3>
              <dl><div><dt>Problem</dt><dd>${u.problem}</dd></div><div><dt>What it does</dt><dd>${u.does}</dd></div><div><dt>Outcome</dt><dd>${u.outcome}</dd></div></dl>
            </article>`)}
          </div>
        </section>

        <section class="section" id="how">
          <div class="section__head"><p class="plate">02 · How it works</p><h2>A four-stage loop, run every hour.</h2></div>
          <div class="steps4">${STEPS.map((s, i) => html`<div class="step4"><span class="step4__n">0${i + 1}</span><h3>${s.t}</h3><p>${s.d}</p></div>`)}</div>
        </section>

        <section class="section" id="smart">
          <div class="section__head"><p class="plate">03 · What makes it smart</p><h2>Five algorithms, all running on the operator's machine.</h2></div>
          <div class="smart">${ALGOS.map((a, i) => html`<div><span class="eyebrow">A${i + 1}</span><h3>${a.t}</h3><p>${a.d}</p></div>`)}</div>
        </section>

        <section class="section cta-band">
          <h2>Sign in to run the village through a day.</h2>
          <a class="btn btn--primary btn--lg" href="${ctaHref}">${ctaText}${icon("arrowRight")}</a>
        </section>
        <footer class="pub-foot"><span>Smart Microgrid Power Manager · student OOP, DBMS and AI project</span><span>Java · H2 database · no external libraries</span></footer>
      </main>
    </div>`);

    const map = new VillageMap($("[data-preview]", root), { interactive: false, layers: { labels: false } });
    map.setData(DEMO_MAP);
    map.setHour(19);
    map.zoomAt(1.0);

    root.addEventListener("click", (e) => {
      const j = e.target.closest("[data-jump]");
      if (j) { e.preventDefault(); document.getElementById(j.dataset.jump)?.scrollIntoView({ behavior: "smooth" }); }
      if (e.target.closest("[data-theme-btn]")) toggleTheme();
    });
  },
};
