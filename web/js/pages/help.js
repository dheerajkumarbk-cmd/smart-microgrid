// Help: how the controller works, keyboard shortcuts, glossary.
import { html, setHTML, on } from "../core/dom.js";
import { icon } from "../core/icons.js";
import { startTour } from "../components/tour.js";
import { pageHead } from "./common.js";

const KEYS = [
  ["Ctrl K or /", "Command palette"], ["N", "Next hour"], ["P or Space", "Auto-play on / off"], ["T", "Light / dark theme"],
  ["C", "Open the AI assistant"], ["G then O, G, M, L, A, R, B, E, S, H", "Go to a page"], ["?", "This help page"],
];
const TERMS = [
  ["Microgrid", "A small, local power network (here: one village) with its own sources, able to run on its own."],
  ["Load shedding", "Switching some buildings off on purpose when there is not enough power, so the important ones stay on."],
  ["Priority", "Critical (hospital) > High (school, water pump, street lights) > Medium (homes, shops) > Low (factory)."],
  ["Merit order", "Using the cheapest source first: solar and wind (free), then battery (small wear cost), then diesel."],
  ["Night reserve", "Battery energy the controller keeps for later hours, worked out by looking ahead."],
  ["Ridge regression", "Linear regression with a penalty on large weights; used for the 12-hour forecast."],
  ["Monte Carlo", "Running the same grid through hundreds of random weeks to measure risk, not just one lucky day."],
  ["LOLP", "Loss of load probability: the share of hours in which some demand was not supplied."],
  ["Genetic algorithm", "A search that breeds, mixes and mutates candidate designs, keeping the fittest each generation."],
  ["Grounding", "Giving the chatbot the live grid data in its prompt so it answers about this grid, not in general."],
];

export default {
  title: "Help",
  mount(root) {
    setHTML(root, html`<div class="page">
      ${pageHead("Plate 11 · Help", "How it works", "", html`<button class="btn btn--primary" type="button" data-act="tour">${icon("tour")}Take the guided tour</button>`)}
      <div class="stack">
        <section class="panel">
          <div class="panel__head"><div class="panel__title"><span class="panel__idx">A</span><h2>Every hour, four steps</h2></div></div>
          <div class="algos">
            <div class="algo"><span class="algo__n">STEP 1</span><h4>Measure supply</h4><p>Each source says what it can give now: solar depends on the hour and the weather, wind gusts, the battery is limited by its charge and its rate, the diesel has a fixed size.</p></div>
            <div class="algo"><span class="algo__n">STEP 2</span><h4>Rank buildings</h4><p>Buildings are served in priority order. One that does not fit in the power left is cut; smaller, less important ones after it may still fit.</p></div>
            <div class="algo"><span class="algo__n">STEP 3</span><h4>Cheapest first</h4><p>The power needed is taken from the cheapest sources first, keeping a battery reserve for the night when the look-ahead says it will be needed.</p></div>
            <div class="algo"><span class="algo__n">STEP 4</span><h4>Store the rest</h4><p>Spare solar and wind charge the battery. Every hour is saved to the database and checked for alerts.</p></div>
          </div>
        </section>
        <div class="grid-12">
          <section class="panel c-6 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">B</span><h2>Keyboard shortcuts</h2></div></div>
            <div class="panel__body"><div class="shortcut-list">${KEYS.map(([k, d]) => html`<kbd class="mono">${k}</kbd><span>${d}</span>`)}</div></div>
          </section>
          <section class="panel c-6 c-md-12">
            <div class="panel__head"><div class="panel__title"><span class="panel__idx">C</span><h2>Glossary</h2></div></div>
            <div class="panel__body"><dl class="glossary">${TERMS.map(([t, d]) => html`<dt>${t}</dt><dd>${d}</dd>`)}</dl></div>
          </section>
        </div>
      </div>
    </div>`);
    const off = on(root, "click", "[data-act=tour]", () => startTour());
    return off;
  },
};
