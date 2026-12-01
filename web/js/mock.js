// Mock backend for front-end development. Loaded only with ?mock=1.
// It is a small JavaScript copy of the Java simulation (same 4 steps every
// hour) plus realistic fixtures for every endpoint in docs/API.md, so every
// page can be designed and tested without the Java server.
// Extra flags: &assistant=0 (assistant not configured), &fail=<path part> (force a 500).

const params = new URLSearchParams(location.search);
const SESSION_KEY = "mg.mock.session";

// ------------------------------------------------------------------ catalogue
const TYPES = [
  { type: "Hospital", priority: "Critical", priorityRank: 1, defaultRatedKw: 30, w: 2, h: 2, description: "Needs steady power 24 hours a day" },
  { type: "School", priority: "High", priorityRank: 2, defaultRatedKw: 25, w: 3, h: 2, description: "Full load 08:00 to 16:00, security lights otherwise" },
  { type: "WaterPump", priority: "High", priorityRank: 2, defaultRatedKw: 8, w: 1, h: 1, description: "Runs mornings and evenings to fill the tank" },
  { type: "StreetLights", priority: "High", priorityRank: 2, defaultRatedKw: 5, w: 1, h: 1, description: "On from dusk to dawn" },
  { type: "Home", priority: "Medium", priorityRank: 3, defaultRatedKw: 45, w: 2, h: 2, description: "Peaks in the evening, 18:00 to 22:00" },
  { type: "Shop", priority: "Medium", priorityRank: 3, defaultRatedKw: 6, w: 1, h: 1, description: "Open 09:00 to 21:00" },
  { type: "Factory", priority: "Low", priorityRank: 4, defaultRatedKw: 60, w: 3, h: 3, description: "Heavy load during the 06:00 to 21:00 shift" },
];
const typeOf = (t) => TYPES.find((x) => x.type === t);

/** Demand of one building at an hour (same shapes as the Java Load classes). */
function demandOf(type, rated, hour) {
  switch (type) {
    case "Hospital": return rated;
    case "School": return hour >= 8 && hour < 16 ? rated : rated * 0.12;
    case "Home": return hour >= 18 && hour < 22 ? rated : hour >= 6 && hour < 18 ? rated * 0.444 : rated * 0.222;
    case "Factory": return hour >= 6 && hour < 21 ? rated : rated / 6;
    case "Shop": return hour >= 9 && hour < 21 ? rated : rated * 0.15;
    case "WaterPump": return (hour >= 5 && hour < 8) || (hour >= 17 && hour < 19) ? rated : rated * 0.1;
    case "StreetLights": return hour >= 18 || hour < 6 ? rated : 0;
    default: return rated * 0.5;
  }
}

// ------------------------------------------------------------------ village
const VILLAGE = { name: "Sundarpur", district: "Pune, Maharashtra", lat: 18.52, lon: 73.86, width: 24, height: 16 };
const SUBSTATION = { x: 11, y: 7 };
const ROADS = [
  { x1: 0, y1: 9, x2: 23, y2: 9 },
  { x1: 10, y1: 0, x2: 10, y2: 15 },
  { x1: 11, y1: 4, x2: 23, y2: 4 },
  { x1: 18, y1: 10, x2: 18, y2: 15 },
];
const FEATURES = [
  { kind: "pond", x: 1, y: 1, w: 4, h: 3 },
  { kind: "trees", x: 0, y: 12, w: 3, h: 4 },
  { kind: "trees", x: 21, y: 13, w: 3, h: 3 },
  { kind: "trees", x: 5, y: 4, w: 2, h: 2 },
  { kind: "field", x: 11, y: 11, w: 6, h: 4 },
  { kind: "field", x: 1, y: 5, w: 3, h: 3 },
  { kind: "park", x: 13, y: 6, w: 2, h: 2 },
];
const SOURCE_POS = {
  Solar: { x: 4, y: 11, w: 5, h: 3 },
  Wind: { x: 6, y: 1, w: 2, h: 2 },
  Battery: { x: 11, y: 5, w: 2, h: 1 },
  Diesel: { x: 8, y: 7, w: 1, h: 1 },
};

const SOURCES = [
  { name: "Rooftop Solar Farm", type: "Solar", capacity: 200, costPerKwh: 0, co2PerKwh: 0, renewable: true },
  { name: "Hilltop Wind Turbine", type: "Wind", capacity: 40, costPerKwh: 0, co2PerKwh: 0, renewable: true },
  { name: "Lithium Battery Bank", type: "Battery", capacity: 60, costPerKwh: 1, co2PerKwh: 0, renewable: false },
  { name: "Diesel Backup Generator", type: "Diesel", capacity: 50, costPerKwh: 25, co2PerKwh: 0.8, renewable: false },
];

let nextBuildingId = 1;
function stamp(minutesAgo) { return new Date(Date.now() - minutesAgo * 60000).toISOString().slice(0, 19); }
function mkBuilding(name, type, x, y, ratedKw, notes, minutesAgo) {
  const t = typeOf(type);
  return { id: nextBuildingId++, name, type, x, y, w: t.w, h: t.h, ratedKw, notes, connected: true, createdAt: stamp(minutesAgo) };
}
let buildings = [
  mkBuilding("City Hospital", "Hospital", 15, 1, 30, "24x7 emergency ward and maternity unit", 4320),
  mkBuilding("Government School", "School", 19, 1, 25, "Classes 08:00 to 16:00", 4310),
  mkBuilding("Residential Colony", "Home", 15, 5, 45, "About 120 households", 4300),
  mkBuilding("Textile Factory", "Factory", 19, 10, 60, "Single shift 06:00 to 21:00", 4290),
  mkBuilding("Village Water Pump", "WaterPump", 9, 2, 8, "Fills the overhead tank", 2100),
  mkBuilding("Main Street Lights", "StreetLights", 11, 10, 5, "", 1500),
];

// ------------------------------------------------------------------ live grid
const BATTERY_KWH = 300, BATTERY_KW = 60;
let hour = 8, weather = "SUNNY", liveMode = false;
let charge = 0.40 * BATTERY_KWH;
let report = null, lastOutputs = {}, history = [], dieselRunning = false;
let cfg = { solarKw: 200, batteryKwh: 300, dieselKw: 50 };
let dayLog = [];   // finished hours for reports

const SOLAR_F = { SUNNY: 1, CLOUDY: 0.35, STORMY: 0.1 };
const WIND_F = { SUNNY: 0.25, CLOUDY: 0.5, STORMY: 0.95 };
function solarAt(h, w, cap = cfg.solarKw) { return h < 6 || h > 18 ? 0 : cap * Math.sin((Math.PI * (h - 6)) / 12) * SOLAR_F[w]; }
function windAt(h, w) { return 40 * WIND_F[w] * (0.85 + 0.15 * Math.sin((h / 24) * 2 * Math.PI + 1.2)); }

/** The 4 steps of one hour (same as Microgrid.simulateHour in Java). */
function simulateHour() {
  const avail = {
    Solar: solarAt(hour, weather),
    Wind: windAt(hour, weather),
    Battery: Math.min(BATTERY_KW, charge),
    Diesel: cfg.dieselKw,
  };
  const capacity = avail.Solar + avail.Wind + avail.Battery + avail.Diesel;
  // Step 2: load balancing by priority
  let left = capacity, demand = 0;
  const decisions = [];
  const order = buildings.slice().sort((a, b) => typeOf(a.type).priorityRank - typeOf(b.type).priorityRank || a.id - b.id);
  for (const b of order) {
    const need = demandOf(b.type, b.ratedKw, hour);
    const pr = typeOf(b.type);
    if (!b.connected) { b.powered = false; b.demand = need; decisions.push({ building: b.name, priority: pr.priority, need: r2(need), leftBefore: r2(left), result: "OFF" }); continue; }
    demand += need;
    const fits = need <= left + 1e-9;
    decisions.push({ building: b.name, priority: pr.priority, need: r2(need), leftBefore: r2(left), result: fits ? "POWERED" : "CUT" });
    if (fits) left -= need;
    b.powered = fits; b.demand = need;
  }
  const supplied = buildings.filter((b) => b.connected && b.powered).reduce((s, b) => s + b.demand, 0);
  // Step 3: merit order
  let rest = supplied, cost = 0, co2 = 0;
  const dispatches = [];
  lastOutputs = {};
  for (const s of SOURCES) {
    const take = Math.min(avail[s.type], rest);
    rest -= take;
    lastOutputs[s.type] = take;
    if (take > 0.005) {
      const c = take * s.costPerKwh;
      cost += c; co2 += take * s.co2PerKwh;
      dispatches.push({ source: s.name, type: s.type, kw: r2(take), cost: r2(c) });
    }
  }
  const events = [];
  charge -= lastOutputs.Battery;
  if (lastOutputs.Battery > 0.5) events.push("Lithium Battery Bank supplying " + Math.round(lastOutputs.Battery) + " kW");
  const wasDiesel = dieselRunning;
  dieselRunning = lastOutputs.Diesel > 0.005;
  if (dieselRunning) events.push("Diesel generator running at " + Math.round(lastOutputs.Diesel) + " kW");
  // Step 4: store the surplus
  const renewUsed = lastOutputs.Solar + lastOutputs.Wind;
  const surplus = avail.Solar + avail.Wind - renewUsed;
  const room = BATTERY_KWH - charge;
  const stored = Math.max(0, Math.min(surplus, BATTERY_KW, room));
  charge += stored;
  const wasted = Math.max(0, surplus - stored);
  if (stored > 0.5) events.push("Battery charging with " + Math.round(stored) + " kW of extra clean power");
  if (wasted > 0.5) events.push(Math.round(wasted) + " kW of clean power wasted (battery full)");
  const cut = decisions.filter((d) => d.result === "CUT");
  cut.forEach((d) => events.push(d.building + " CUT OFF: needs " + Math.round(d.need) + " kW, only " + Math.round(d.leftBefore) + " kW left"));

  const prevCut = report ? report.decisions.filter((d) => d.result === "CUT").map((d) => d.building) : [];
  const prevBattery = report ? report.battery : 100;
  report = {
    hour, demand: r2(demand), supplied: r2(supplied), unmet: r2(demand - supplied), capacity: r2(capacity),
    renewable: r2(renewUsed), renewablePercent: supplied > 0 ? r2((renewUsed / supplied) * 100) : 0,
    cost: r2(cost), co2: r2(co2), battery: r2((charge / BATTERY_KWH) * 100), stored: r2(stored), wasted: r2(wasted),
    events, decisions, dispatches,
  };
  history.push({ hour, demand: report.demand, supplied: report.supplied, renewable: report.renewable, battery: report.battery, cost: report.cost, co2: report.co2 });
  if (history.length > 24) history.shift();
  dayLog.push({ ...report, weather });

  // notifications from transitions
  const newCut = cut.map((d) => d.building).filter((n) => !prevCut.includes(n));
  newCut.forEach((n) => {
    const d = cut.find((x) => x.building === n);
    notify("WARN", "Load shedding started", `${n} cut off at ${hh(hour)}: needs ${Math.round(d.need)} kW, only ${Math.round(d.leftBefore)} kW left.`);
  });
  if (prevCut.length && !cut.length) notify("INFO", "Load shedding ended", `All connected buildings powered again at ${hh(hour)}.`);
  if (report.battery < 20 && prevBattery >= 20) notify("CRITICAL", "Battery low", `Battery at ${Math.round(report.battery)}% at ${hh(hour)}. Evening load will lean on diesel.`);
  if (report.battery >= 99.5 && prevBattery < 99.5) notify("INFO", "Battery full", `Battery reached 100% at ${hh(hour)}. Extra solar is now curtailed.`);
  if (dieselRunning && !wasDiesel) notify("WARN", "Diesel started", `Diesel generator started at ${hh(hour)} to cover ${Math.round(lastOutputs.Diesel)} kW.`);
}

function r2(v) { return Math.round(v * 100) / 100; }
function hh(h) { return String(h).padStart(2, "0") + ":00"; }

function stateJson() {
  const srcs = SOURCES.map((s) => {
    const base = {
      name: s.name, type: s.type, renewable: s.renewable,
      capacity: s.type === "Solar" ? cfg.solarKw : s.type === "Diesel" ? cfg.dieselKw : s.capacity,
      available: r2(s.type === "Solar" ? solarAt(hour, weather) : s.type === "Wind" ? windAt(hour, weather) : s.type === "Battery" ? Math.min(BATTERY_KW, charge) : cfg.dieselKw),
      output: r2(lastOutputs[s.type] || 0), costPerKwh: s.costPerKwh, co2PerKwh: s.co2PerKwh,
    };
    if (s.type === "Battery") Object.assign(base, { chargePercent: r2((charge / BATTERY_KWH) * 100), storageKwh: BATTERY_KWH, chargingKw: report ? report.stored : 0 });
    if (s.type === "Diesel") base.running = dieselRunning;
    return base;
  });
  const loads = buildings.map((b) => {
    const t = typeOf(b.type);
    return { id: b.id, name: b.name, type: b.type, priority: t.priority, priorityRank: t.priorityRank, ratedKw: b.ratedKw, demand: r2(b.demand ?? demandOf(b.type, b.ratedKw, hour)), connected: b.connected, powered: !!b.powered };
  });
  return { hour, weather, liveMode, report, sources: srcs, loads, history: history.slice() };
}

function mapJson() {
  const st = stateJson();
  return {
    village: VILLAGE, substation: SUBSTATION, roads: ROADS, features: FEATURES,
    sources: st.sources.map((s) => ({ name: s.name, type: s.type, ...SOURCE_POS[s.type], output: s.output, available: s.available, capacity: s.capacity, running: !!s.running, chargePercent: s.chargePercent ?? null })),
    buildings: buildings.map((b) => {
      const t = typeOf(b.type);
      return { id: b.id, name: b.name, type: b.type, x: b.x, y: b.y, w: b.w, h: b.h, ratedKw: b.ratedKw, demand: r2(b.demand ?? 0), priority: t.priority, priorityRank: t.priorityRank, connected: b.connected, powered: !!b.powered, notes: b.notes, createdAt: b.createdAt };
    }),
  };
}

// ------------------------------------------------------------------ notifications
let notifications = [], notifId = 0;
function notify(level, title, message) {
  notifications.unshift({ id: ++notifId, level, title, message, hour, createdAt: new Date().toISOString().slice(0, 19), read: false });
  if (notifications.length > 200) notifications.pop();
}

// ------------------------------------------------------------------ boot: play the day up to the evening peak
(function boot() {
  notify("INFO", "Live weather connected", "Open-Meteo reachable. Live mode is off; weather is set by the operator.");
  for (let i = 0; i < 12; i++) { simulateHour(); if (i < 11) hour = (hour + 1) % 24; }
  notify("WARN", "AI predicted shortage", "Forecast shows demand above capacity from 21:00 to 23:00. Consider keeping battery reserve.");
  notify("WARN", "Unusual demand", "Residential Colony drew 18% more than its usual 19:00 load (z-score 2.4).");
  notifications.slice(3).forEach((n) => (n.read = true));
})();

// ------------------------------------------------------------------ AI
function forecastJson() {
  const pts = [];
  let soc = charge;
  for (let i = 1; i <= 12; i++) {
    const h = (hour + i) % 24;
    const demand = buildings.filter((b) => b.connected).reduce((s, b) => s + demandOf(b.type, b.ratedKw, h), 0) * (1 + 0.03 * Math.sin(i * 1.7));
    const solar = solarAt(h, weather), wind = windAt(h, weather);
    const batt = Math.min(BATTERY_KW, soc);
    const capacity = solar + wind + batt + cfg.dieselKw;
    const shortage = Math.max(0, demand - capacity);
    const surplus = solar + wind - demand;
    soc = surplus > 0 ? Math.min(BATTERY_KWH, soc + Math.min(surplus, BATTERY_KW)) : Math.max(0, soc - Math.min(BATTERY_KW, -surplus));
    pts.push({ hour: h, demand: r2(demand), solar: r2(solar), wind: r2(wind), renewable: r2(solar + wind), capacity: r2(capacity), shortage: r2(shortage), batteryPercent: r2((soc / BATTERY_KWH) * 100) });
  }
  return { fromHour: hour, horizon: 12, model: { name: "Ridge regression on hour-of-day + weather features", trainedOnHours: 720, maeKw: 3.4 }, points: pts };
}

function adviceJson() {
  const f = forecastJson().points;
  const items = [];
  const short = f.filter((p) => p.shortage > 0);
  if (short.length) {
    const p = short[0];
    items.push({ severity: "CRITICAL", title: `Shortage expected at ${hh(p.hour)}`, detail: `Forecast demand ${Math.round(p.demand)} kW vs ${Math.round(p.capacity)} kW available. Keep the battery above 80% before sunset or move the factory shift earlier.`, atHour: p.hour });
  }
  const sunset = f.find((p) => p.hour === 17);
  if (sunset) items.push({ severity: "WARN", title: "Charge the battery before sunset", detail: `Battery is projected at ${Math.round(sunset.batteryPercent)}% by 17:00. Avoid discretionary loads until then so solar fills it.`, atHour: 17 });
  const surplusHour = f.find((p) => p.renewable > p.demand + 20);
  if (surplusHour) items.push({ severity: "INFO", title: `Clean surplus at ${hh(surplusHour.hour)}`, detail: `About ${Math.round(surplusHour.renewable - surplusHour.demand)} kW of solar and wind will be spare. A good time to run the water pump.`, atHour: surplusHour.hour });
  if (dieselRunning) items.push({ severity: "WARN", title: "Diesel is running", detail: `The generator is covering ${Math.round(lastOutputs.Diesel)} kW at Rs 25 per kWh. Shedding the factory one hour earlier would save about Rs ${Math.round(lastOutputs.Diesel * 25)}.`, atHour: hour });
  items.push({ severity: "INFO", title: "Hospital fully protected", detail: "City Hospital (Critical) is powered in every hour of the 12-hour forecast.", atHour: null });
  return { items };
}

// ------------------------------------------------------------------ Monte Carlo
function rng(seed) { let s = seed >>> 0 || 1; return () => { s ^= s << 13; s ^= s >>> 17; s ^= s << 5; return ((s >>> 0) % 1e9) / 1e9; }; }

function runMonteCarlo(o, smart) {
  const R = rng((o.seed || 42) + (smart ? 0 : 7));
  const runs = Math.max(10, Math.min(2000, o.runs || 500)), days = Math.max(1, Math.min(30, o.days || 7));
  const solarCap = o.solarKw ?? cfg.solarKw, battKwh = o.batteryKwh ?? 300, dieselKw = o.dieselKw ?? cfg.dieselKw;
  const mix = o.weather || { sunny: 0.6, cloudy: 0.3, stormy: 0.1 };
  const noise = (o.demandNoisePct ?? 8) / 100, fail = (o.failureRatePct ?? 2) / 100;
  const battKw = Math.min(60, battKwh / 3 || 0);
  const loads = buildings.map((b) => ({ ...b, rank: typeOf(b.type).priorityRank }));
  const byRank = loads.slice().sort((a, b) => a.rank - b.rank);
  // baseline: a fixed rota that ignores priority (rotates the serving order every day)
  const rota = (k) => loads.map((_, i) => loads[(i + k) % loads.length]);
  const res = { cost: [], unserved: [], crit: [], diesel: [], co2: [], renew: 0, served: 0, lossHours: 0, hours: 0, outage: Object.fromEntries(loads.map((l) => [l.name, 0])) };
  for (let r = 0; r < runs; r++) {
    let soc = battKwh * 0.4, cost = 0, uns = 0, crit = 0, dh = 0, co2 = 0;
    let w = "SUNNY";
    for (let d = 0; d < days; d++) {
      const x = R(); w = x < mix.sunny ? "SUNNY" : x < mix.sunny + mix.cloudy ? "CLOUDY" : "STORMY";
      const dieselUp = R() > fail, solarUp = R() > fail;
      const order = smart ? byRank : rota(d + r);
      for (let h = 0; h < 24; h++) {
        const sol = solarUp ? solarAt(h, w, solarCap) : 0, wnd = windAt(h, w);
        const bat = Math.min(battKw, soc);
        let cap = sol + wnd + bat + (dieselUp ? dieselKw : 0);
        let left = cap, served = 0, lost = false;
        const baseLeft = smart ? cap : sol + wnd + (dieselUp ? dieselKw : 0) + Math.min(bat, Math.max(0, soc - battKwh * 0.5));
        left = baseLeft;
        for (const l of order) {
          const need = demandOf(l.type, l.ratedKw, h) * (1 + (R() * 2 - 1) * noise);
          if (need <= left) { left -= need; served += need; }
          else { uns += need; lost = true; res.outage[l.name] += 1; if (l.rank === 1) crit += 1; }
        }
        let rest = served;
        const useR = Math.min(sol + wnd, rest); rest -= useR;
        let fromD, fromB;
        if (smart) { fromB = Math.min(bat, rest); rest -= fromB; fromD = Math.min(dieselUp ? dieselKw : 0, rest); }
        else { fromD = Math.min(dieselUp ? dieselKw : 0, rest); rest -= fromD; fromB = Math.min(bat, rest); }
        soc -= fromB;
        const surplus = sol + wnd - useR;
        if (smart || soc < battKwh * 0.5) soc = Math.min(battKwh, soc + Math.min(surplus, battKw));
        cost += fromB * 1 + fromD * 25; co2 += fromD * 0.8; if (fromD > 0.01) dh++;
        res.renew += useR; res.served += served; res.hours++; if (lost) res.lossHours++;
      }
    }
    res.cost.push(cost); res.unserved.push(uns); res.crit.push(crit); res.diesel.push(dh); res.co2.push(co2);
  }
  const mean = (a) => a.reduce((s, v) => s + v, 0) / a.length;
  const sorted = res.cost.slice().sort((a, b) => a - b);
  const q = (p) => sorted[Math.min(sorted.length - 1, Math.floor(p * sorted.length))];
  return {
    lolpPct: r2((res.lossHours / res.hours) * 100), unservedKwhMean: Math.round(mean(res.unserved)), criticalOutageHoursMean: r2(mean(res.crit)),
    costRsMean: Math.round(mean(res.cost)), costRsP5: Math.round(q(0.05)), costRsP95: Math.round(q(0.95)), dieselHoursMean: r2(mean(res.diesel)),
    co2KgMean: Math.round(mean(res.co2)), renewableSharePct: r2((res.renew / Math.max(1, res.served)) * 100),
    costs: res.cost, perBuildingOutageHours: Object.entries(res.outage).map(([name, v]) => ({ name, hoursMean: r2(v / runs) })).sort((a, b) => b.hoursMean - a.hoursMean),
  };
}

function histogram(values, lo, hi, bins = 16) {
  const step = Math.max(1, (hi - lo) / bins);
  const out = [];
  for (let i = 0; i < bins; i++) out.push({ from: Math.round(lo + i * step), to: Math.round(lo + (i + 1) * step), count: 0 });
  values.forEach((v) => { const i = Math.min(bins - 1, Math.max(0, Math.floor((v - lo) / step))); out[i].count++; });
  return out;
}

function montecarloJson(body) {
  const t0 = performance.now();
  const smart = runMonteCarlo(body, true), base = runMonteCarlo(body, false);
  const lo = Math.min(...smart.costs, ...base.costs), hi = Math.max(...smart.costs, ...base.costs);
  for (const r of [smart, base]) { r.costHistogram = histogram(r.costs, lo, hi); delete r.costs; }
  return {
    runs: body.runs || 500, days: body.days || 7, elapsedMs: Math.round(performance.now() - t0), smart, baseline: base,
    improvement: {
      costRsSaved: base.costRsMean - smart.costRsMean, unservedKwhAvoided: base.unservedKwhMean - smart.unservedKwhMean,
      criticalOutageHoursAvoided: r2(base.criticalOutageHoursMean - smart.criticalOutageHoursMean), co2KgAvoided: base.co2KgMean - smart.co2KgMean,
      dieselHoursAvoided: r2(base.dieselHoursMean - smart.dieselHoursMean),
    },
  };
}

function scoreConfig(c, objective, seed) {
  const r = runMonteCarlo({ runs: 14, days: 4, solarKw: c.solarKw, batteryKwh: c.batteryKwh, dieselKw: c.dieselKw, seed }, true);
  const capex = c.solarKw * 2250 + c.batteryKwh * 1800 + c.dieselKw * 1667;
  const opex = (r.costRsMean / 4) * 365;
  const costRsPerYear = Math.round(capex + opex);
  const unservedYear = (r.unservedKwhMean / 4) * 365;
  const w = objective === "cost" ? 10 : objective === "reliability" ? 120 : 45;
  const fitness = costRsPerYear + w * unservedYear + 200000 * r.criticalOutageHoursMean;
  return { ...c, costRsPerYear, lolpPct: r.lolpPct, criticalOutageHours: r.criticalOutageHoursMean, fitness };
}

function optimizeJson(body) {
  const t0 = performance.now();
  const R = rng(body.seed || 7);
  const gens = Math.max(5, Math.min(80, body.generations || 40)), pop = Math.max(8, Math.min(60, body.population || 30));
  const sR = body.solarKwRange || [50, 400], bR = body.batteryKwhRange || [0, 800], dR = body.dieselKwRange || [0, 120];
  const rnd = (r) => Math.round((r[0] + R() * (r[1] - r[0])) / 10) * 10;
  const clamp = (v, r) => Math.max(r[0], Math.min(r[1], Math.round(v / 10) * 10));
  let P = Array.from({ length: pop }, () => scoreConfig({ solarKw: rnd(sR), batteryKwh: rnd(bR), dieselKw: rnd(dR) }, body.objective, 3));
  const convergence = [], all = [];
  for (let g = 0; g < gens; g++) {
    P.sort((a, b) => a.fitness - b.fitness);
    convergence.push({ generation: g, bestFitness: Math.round(P[0].fitness), meanFitness: Math.round(P.reduce((s, p) => s + p.fitness, 0) / P.length) });
    all.push(...P.slice(0, 6));
    const elite = P.slice(0, Math.max(2, Math.floor(pop / 5)));
    const next = elite.slice();
    while (next.length < pop) {
      const a = elite[Math.floor(R() * elite.length)], b = P[Math.floor(R() * pop / 2)];
      const child = {
        solarKw: clamp((R() < 0.5 ? a.solarKw : b.solarKw) + (R() - 0.5) * 60, sR),
        batteryKwh: clamp((R() < 0.5 ? a.batteryKwh : b.batteryKwh) + (R() - 0.5) * 120, bR),
        dieselKw: clamp((R() < 0.5 ? a.dieselKw : b.dieselKw) + (R() - 0.5) * 20, dR),
      };
      next.push(scoreConfig(child, body.objective, 3));
    }
    P = next;
  }
  P.sort((a, b) => a.fitness - b.fitness);
  const best = P[0];
  const current = scoreConfig({ solarKw: cfg.solarKw, batteryKwh: 300, dieselKw: cfg.dieselKw }, body.objective, 3);
  // Pareto front over cost vs LOLP
  const uniq = new Map(); all.forEach((p) => uniq.set(p.solarKw + "/" + p.batteryKwh + "/" + p.dieselKw, p));
  const cand = [...uniq.values()];
  const pareto = cand.filter((p) => !cand.some((q) => q !== p && q.costRsPerYear <= p.costRsPerYear && q.lolpPct <= p.lolpPct && (q.costRsPerYear < p.costRsPerYear || q.lolpPct < p.lolpPct)))
    .sort((a, b) => a.costRsPerYear - b.costRsPerYear)
    .map(({ fitness, criticalOutageHours, ...p }) => p);
  const strip = ({ fitness, ...p }) => p;
  return { best: strip(best), current: strip(current), convergence, pareto, elapsedMs: Math.round(performance.now() - t0) };
}

let impactCache = null;
function impactJson() {
  if (!impactCache) {
    const mc = montecarloJson({ runs: 120, days: 30, seed: 11 });
    const dieselKwhSaved = (mc.baseline.dieselHoursMean - mc.smart.dieselHoursMean) * 22;
    impactCache = {
      period: "30 days",
      dieselLitresSaved: Math.max(0, Math.round(dieselKwhSaved / 3.6)),
      rupeesSaved: Math.max(0, mc.improvement.costRsSaved),
      criticalOutageHoursAvoided: Math.max(0, Math.round(mc.improvement.criticalOutageHoursAvoided)),
      unservedKwhAvoided: Math.max(0, mc.improvement.unservedKwhAvoided),
      co2KgAvoided: Math.max(0, mc.improvement.co2KgAvoided),
      operatorHoursSaved: 60,
      assumptions: [
        "Baseline is a naive operator: fixed cut order, diesel before battery, no battery strategy",
        "120 Monte Carlo runs of 30 days on the current grid and buildings",
        "Operator would spend 2 minutes per manual switching decision, about 60 decisions a day",
        "Diesel Rs 90.5 per litre, 3.6 kWh per litre",
      ],
    };
  }
  return impactCache;
}

// ------------------------------------------------------------------ assistant
function assistantReply(message) {
  const m = message.toLowerCase();
  const r = report;
  const cut = r.decisions.filter((d) => d.result === "CUT");
  if (/factory|cut|shed/.test(m)) {
    if (!cut.length) return `Right now (${hh(hour)}) nobody is cut. Total demand is ${Math.round(r.demand)} kW and ${Math.round(r.capacity)} kW is available, so every connected building fits.\n\nThe factory is the first to be cut when supply is short because it has Low priority.`;
    const d = cut[0];
    return `At ${hh(hour)} the controller had ${Math.round(r.capacity)} kW available against ${Math.round(r.demand)} kW of demand.\n\nIt served buildings in priority order. When it reached ${d.building} (${d.priority} priority) only ${Math.round(d.leftBefore)} kW was left but it needs ${Math.round(d.need)} kW, so it was cut.\n\n- The hospital (Critical) was served first and stays on.\n- Cutting the lowest priority load keeps homes and the school powered.`;
  }
  if (/sunset|before|evening|prepare/.test(m)) {
    return `Before sunset, aim to have the battery as full as possible.\n\n- Battery is at ${Math.round(r.battery)}% now.\n- Evening demand peaks 18:00 to 22:00 when homes reach 45 kW.\n- Keep optional loads (water pump, factory overtime) to sunny hours.\n- If the battery is below 80% by 17:00, expect diesel to run and the factory to be cut around 19:00.`;
  }
  if (/monte|simulat|lolp|risk/.test(m)) {
    return `Monte Carlo runs the same grid hundreds of times with random weather, demand noise and equipment failures, once with the smart controller and once with a naive baseline.\n\n- LOLP is the share of hours when some demand could not be met.\n- Unserved energy is the kWh that buildings wanted but did not get.\n- Critical outage hours count hours the hospital lost power. The smart controller keeps this at zero because it always serves Critical loads first.`;
  }
  return `Here is the grid at ${hh(hour)}: demand ${Math.round(r.demand)} kW, supplied ${Math.round(r.supplied)} kW, clean share ${Math.round(r.renewablePercent)}%, battery ${Math.round(r.battery)}%, cost Rs ${Math.round(r.cost)} this hour.\n\nAsk me why a building was cut, what to do before sunset, or how to read the simulation results.`;
}

// ------------------------------------------------------------------ reports
function reportsJson() {
  const days = [];
  for (let d = 6; d >= 1; d--) {
    const date = new Date(Date.now() - d * 86400000).toISOString().slice(0, 10);
    const R = rng(d * 97);
    const demand = 2650 + R() * 380, unserved = R() < 0.3 ? 0 : 60 + R() * 260;
    const renew = demand * (0.48 + R() * 0.3), diesel = 120 + R() * 260;
    days.push({ date, hours: 24, demandKwh: Math.round(demand), suppliedKwh: Math.round(demand - unserved), unservedKwh: Math.round(unserved), renewableKwh: Math.round(renew), renewablePct: r2((renew / (demand - unserved)) * 100), dieselKwh: Math.round(diesel), costRs: Math.round(diesel * 25 + 140), co2Kg: Math.round(diesel * 0.8), sheddingHours: Math.round(unserved / 55) });
  }
  const today = dayLog;
  if (today.length) {
    const sum = (k) => today.reduce((s, h) => s + (h[k] || 0), 0);
    const dieselK = today.reduce((s, h) => s + (h.dispatches.find((x) => x.type === "Diesel")?.kw || 0), 0);
    days.push({ date: new Date().toISOString().slice(0, 10), hours: today.length, demandKwh: Math.round(sum("demand")), suppliedKwh: Math.round(sum("supplied")), unservedKwh: Math.round(sum("unmet")), renewableKwh: Math.round(sum("renewable")), renewablePct: r2((sum("renewable") / Math.max(1, sum("supplied"))) * 100), dieselKwh: Math.round(dieselK), costRs: Math.round(sum("cost")), co2Kg: Math.round(sum("co2")), sheddingHours: today.filter((h) => h.unmet > 0.01).length });
  }
  return { days };
}

// ------------------------------------------------------------------ building CRUD validation
function occupied(exceptId) {
  const set = new Set();
  const mark = (x, y, w = 1, h = 1) => { for (let i = x; i < x + w; i++) for (let j = y; j < y + h; j++) set.add(i + "," + j); };
  ROADS.forEach((r) => { for (let x = Math.min(r.x1, r.x2); x <= Math.max(r.x1, r.x2); x++) for (let y = Math.min(r.y1, r.y2); y <= Math.max(r.y1, r.y2); y++) mark(x, y); });
  FEATURES.forEach((f) => mark(f.x, f.y, f.w, f.h));
  Object.values(SOURCE_POS).forEach((s) => mark(s.x, s.y, s.w, s.h));
  mark(SUBSTATION.x, SUBSTATION.y);
  buildings.forEach((b) => { if (b.id !== exceptId) mark(b.x, b.y, b.w, b.h); });
  return set;
}
function validatePlacement(x, y, w, h, exceptId) {
  if (x < 0 || y < 0 || x + w > VILLAGE.width || y + h > VILLAGE.height) return "Building is outside the village boundary.";
  const occ = occupied(exceptId);
  for (let i = x; i < x + w; i++) for (let j = y; j < y + h; j++) if (occ.has(i + "," + j)) return "That spot overlaps a road, feature, source or another building.";
  return null;
}

// ------------------------------------------------------------------ router
const ok = (body, status = 200) => ({ status, body });
const err = (status, error) => ({ status, body: { error } });
const authed = () => { try { return sessionStorage.getItem(SESSION_KEY) === "1"; } catch { return true; } };
const USER = { username: "operator", displayName: "Asha Kulkarni", role: "Operator" };

function route(method, path, body) {
  const url = new URL(path, location.origin);
  const p = url.pathname, q = url.searchParams;
  if (params.get("fail") && p.includes(params.get("fail"))) return err(500, "Mock failure for " + p);

  // auth
  if (p === "/api/auth/login" && method === "POST") {
    if ((body?.username || "").trim() === "operator" && body?.password === "microgrid123") { try { sessionStorage.setItem(SESSION_KEY, "1"); } catch {} return ok({ user: USER }); }
    return err(401, "Wrong username or password");
  }
  if (p === "/api/auth/logout") { try { sessionStorage.removeItem(SESSION_KEY); } catch {} return ok({ ok: true }); }
  if (!authed()) return err(401, "Please sign in");
  if (p === "/api/auth/me") return ok({ user: USER });

  // simulation
  if (p === "/api/state") return ok(stateJson());
  if (p === "/api/next") { hour = (hour + 1) % 24; if (hour === 0) dayLog = []; if (liveMode) weather = "CLOUDY"; simulateHour(); return ok(stateJson()); }
  if (p === "/api/reset") { hour = 8; charge = 0.4 * BATTERY_KWH; history = []; dayLog = []; report = null; dieselRunning = false; simulateHour(); return ok(stateJson()); }
  if (p === "/api/weather") { const v = q.get("value"); if (!SOLAR_F[v]) return err(400, "Unknown weather"); weather = v; liveMode = false; history.pop(); dayLog.pop(); simulateHour(); return ok(stateJson()); }
  if (p === "/api/toggle") { const b = buildings.find((x) => x.name === q.get("name")); if (!b) return err(404, "No such building"); b.connected = !b.connected; history.pop(); dayLog.pop(); simulateHour(); return ok(stateJson()); }

  // map + buildings
  if (p === "/api/map") return ok(mapJson());
  if (p === "/api/building-types") return ok(TYPES);
  if (p === "/api/buildings" && method === "POST") {
    const t = typeOf(body?.type);
    if (!t) return err(400, "Unknown building type.");
    const name = String(body.name || "").trim();
    if (!name) return err(400, "Name is required.");
    if (name.length > 60) return err(400, "Name must be 60 characters or fewer.");
    if (buildings.some((b) => b.name.toLowerCase() === name.toLowerCase())) return err(400, `A building named "${name}" already exists.`);
    const kwv = Number(body.ratedKw);
    if (!(kwv > 0 && kwv <= 500)) return err(400, "Rated kW must be more than 0 and at most 500.");
    const bad = validatePlacement(body.x, body.y, t.w, t.h);
    if (bad) return err(400, bad);
    const b = mkBuilding(name, t.type, body.x, body.y, kwv, String(body.notes || ""), 0);
    buildings.push(b);
    history.pop(); dayLog.pop(); simulateHour();
    notify("INFO", "Building added", `${name} (${t.type}, ${kwv} kW) added to the map.`);
    return ok(mapJson().buildings.find((x) => x.id === b.id), 201);
  }
  const m = p.match(/^\/api\/buildings\/(\d+)(\/toggle)?$/);
  if (m) {
    const b = buildings.find((x) => x.id === Number(m[1]));
    if (!b) return err(404, "Building not found.");
    if (m[2] && method === "POST") { b.connected = !b.connected; history.pop(); dayLog.pop(); simulateHour(); return ok(mapJson().buildings.find((x) => x.id === b.id)); }
    if (method === "DELETE") { buildings = buildings.filter((x) => x !== b); history.pop(); dayLog.pop(); simulateHour(); notify("INFO", "Building removed", `${b.name} removed from the map.`); return ok({ ok: true }); }
    if (method === "PUT") {
      if (body.name !== undefined) {
        const name = String(body.name).trim();
        if (!name) return err(400, "Name is required.");
        if (buildings.some((x) => x !== b && x.name.toLowerCase() === name.toLowerCase())) return err(400, `A building named "${name}" already exists.`);
        b.name = name;
      }
      if (body.ratedKw !== undefined) { const v = Number(body.ratedKw); if (!(v > 0 && v <= 500)) return err(400, "Rated kW must be more than 0 and at most 500."); b.ratedKw = v; }
      if (body.x !== undefined || body.y !== undefined) { const bad = validatePlacement(body.x ?? b.x, body.y ?? b.y, b.w, b.h, b.id); if (bad) return err(400, bad); b.x = body.x ?? b.x; b.y = body.y ?? b.y; }
      if (body.notes !== undefined) b.notes = String(body.notes);
      history.pop(); dayLog.pop(); simulateHour();
      notify("INFO", "Building edited", `${b.name} updated.`);
      return ok(mapJson().buildings.find((x) => x.id === b.id));
    }
  }

  // notifications
  if (p === "/api/notifications") {
    const after = Number(q.get("after") || 0);
    return ok({ unread: notifications.filter((x) => !x.read).length, items: notifications.filter((x) => x.id > after).slice(0, 50) });
  }
  if (p === "/api/notifications/read-all") { notifications.forEach((x) => (x.read = true)); return ok({ ok: true }); }

  // AI
  if (p === "/api/ai/forecast") return ok(forecastJson());
  if (p === "/api/ai/advice") return ok(adviceJson());

  // live
  const liveBody = () => ({ available: true, source: "Open-Meteo", location: { name: VILLAGE.name, lat: VILLAGE.lat, lon: VILLAGE.lon }, temperatureC: 27.4, cloudCoverPct: 40, windKmh: 12.0, solarWm2: 610.0, mappedWeather: "CLOUDY", fetchedAt: new Date().toISOString(), liveMode });
  if (p === "/api/live/weather") return ok(liveBody());
  if (p === "/api/live/mode") { liveMode = q.get("enabled") === "true"; if (liveMode) { weather = "CLOUDY"; history.pop(); dayLog.pop(); simulateHour(); notify("INFO", "Live weather on", "Grid weather now follows Open-Meteo: Cloudy, 40% cloud cover."); } return ok(liveBody()); }
  if (p === "/api/live/prices") return ok({ dieselRsPerLitre: 90.5, dieselRsPerKwh: 25.0, gridTariffRsPerKwh: 8.5, source: "Configured values (no free live price API)", asOf: new Date().toISOString().slice(0, 10) });

  // simulation lab
  if (p === "/api/sim/montecarlo") return ok(montecarloJson(body || {}));
  if (p === "/api/sim/optimize") return ok(optimizeJson(body || {}));
  if (p === "/api/sim/apply") {
    if (params.get("apply") === "501") return err(501, "Applying sizes to the live grid is not supported yet.");
    cfg = { solarKw: body.solarKw, batteryKwh: body.batteryKwh, dieselKw: body.dieselKw }; impactCache = null;
    notify("INFO", "Configuration applied", `Solar ${body.solarKw} kW, battery ${body.batteryKwh} kWh, diesel ${body.dieselKw} kW.`);
    return ok({ ok: true, applied: cfg });
  }
  if (p === "/api/sim/impact") return ok(impactJson());

  // assistant
  const configured = params.get("assistant") !== "0";
  if (p === "/api/assistant/status") return ok({ configured, model: configured ? "gemini-2.5-flash" : null });
  if (p === "/api/assistant/chat") {
    if (!configured) return ok({ reply: null, error: "Gemini API key not set. Add it to config/gemini.properties." });
    return ok({ reply: assistantReply(String(body?.message || "")), model: "gemini-2.5-flash", grounded: true });
  }

  // reports
  if (p === "/api/reports/summary") return ok(reportsJson());

  return err(404, "Not found: " + p);
}

/** Entry point used by core/api.js. Adds a small realistic delay. */
export async function handle(method, path, body) {
  const slow = /sim\/(montecarlo|optimize)|assistant\/chat/.test(path) ? 500 : 90;
  await new Promise((r) => setTimeout(r, slow + Math.random() * 120));
  const res = route(method, path, body ? JSON.parse(JSON.stringify(body)) : body);
  return { status: res.status, body: JSON.parse(JSON.stringify(res.body)) };
}
