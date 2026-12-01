// Hand-rolled SVG charts in a newspaper data-graphics style:
// light horizontal gridlines, a dark baseline, direct labels at line ends,
// no boxes, no legends unless needed. Each chart re-renders on resize.
import { esc } from "../core/dom.js";

/** "Nice" tick values between min and max. */
export function niceTicks(min, max, count = 4) {
  if (!(max > min)) max = min + 1;
  const span = max - min;
  const step0 = span / count;
  const mag = Math.pow(10, Math.floor(Math.log10(step0)));
  const step = [1, 2, 2.5, 5, 10].map((m) => m * mag).find((s) => span / s <= count) || 10 * mag;
  const lo = Math.floor(min / step) * step, hi = Math.ceil(max / step) * step;
  const ticks = [];
  for (let v = lo; v <= hi + step / 2; v += step) ticks.push(Math.round(v * 1e6) / 1e6);
  return ticks;
}

function fmtTick(v) {
  const a = Math.abs(v);
  if (a >= 1e7) return (v / 1e7).toFixed(a % 1e7 ? 1 : 0) + "Cr";
  if (a >= 1e5) return (v / 1e5).toFixed(a % 1e5 ? 1 : 0) + "L";
  if (a >= 1e3) return (v / 1e3).toFixed(a % 1e3 ? 1 : 0) + "k";
  return String(Math.round(v * 10) / 10);
}

/** Attach a renderer to an element; it re-runs on width changes. */
function responsive(el, draw) {
  let opts = null, lastW = 0;
  const ro = new ResizeObserver(() => { const w = el.clientWidth; if (w && Math.abs(w - lastW) > 2 && opts) { lastW = w; draw(w, opts); } });
  ro.observe(el);
  return {
    update(o) { opts = o; lastW = el.clientWidth || 600; draw(lastW, o); },
    destroy() { ro.disconnect(); },
  };
}

const path = (pts) => pts.map((p, i) => (i ? "L" : "M") + p[0].toFixed(1) + " " + p[1].toFixed(1)).join("");

/**
 * Line / area chart.
 * opts: { labels[], series:[{label, values[], color, width, dash, area, labelOffset}], height, unit,
 *         yMax, yMin, fillBetween:{upper[], lower[], color, label}, now (index), xEvery, tooltip(i) -> lines[] }
 */
export function lineChart(el, initial) {
  el.classList.add("chart");
  const tip = document.createElement("div");
  tip.className = "chart-tip"; tip.hidden = true;
  const draw = (W, o) => {
    const H = o.height || 220;
    const m = { l: 40, r: o.noDirect ? 12 : 86, t: 14, b: 26 };
    const n = o.labels.length;
    const all = o.series.flatMap((s) => s.values).filter((v) => typeof v === "number");
    const yMin = o.yMin ?? 0;
    const ticks = niceTicks(yMin, Math.max(o.yMax ?? 0, ...all, yMin + 1), o.yTicks || 4);
    const yTop = ticks[ticks.length - 1], yBot = ticks[0];
    const iw = W - m.l - m.r, ih = H - m.t - m.b;
    const X = (i) => m.l + (n <= 1 ? iw / 2 : (i / (n - 1)) * iw);
    const Y = (v) => m.t + ih - ((v - yBot) / (yTop - yBot)) * ih;
    let s = `<svg viewBox="0 0 ${W} ${H}" width="${W}" height="${H}" role="img" aria-label="${esc(o.aria || "Chart")}">`;
    // gridlines + y labels
    ticks.forEach((t, k) => {
      const y = Math.round(Y(t)) + 0.5;
      s += `<line class="${k === 0 ? "baseline" : "gridline"}" x1="${m.l}" x2="${W - m.r + (o.noDirect ? 0 : 8)}" y1="${y}" y2="${y}"/>`;
      s += `<text x="${m.l - 8}" y="${y + 3.5}" text-anchor="end">${fmtTick(t)}${k === ticks.length - 1 && o.unit ? " " + esc(o.unit) : ""}</text>`;
    });
    // x labels
    const every = o.xEvery || Math.max(1, Math.ceil(n / Math.max(2, Math.floor(iw / 56))));
    o.labels.forEach((lb, i) => {
      if (i % every !== 0 && i !== n - 1) return;
      if (i === n - 1 && i % every !== 0 && (i % every) < every * 0.6) return;
      s += `<line x1="${X(i)}" x2="${X(i)}" y1="${m.t + ih}" y2="${m.t + ih + 4}" stroke="var(--ink)" />`;
      s += `<text x="${X(i)}" y="${H - 6}" text-anchor="middle">${esc(lb)}</text>`;
    });
    // shaded gap between two series (e.g. shortage)
    if (o.fillBetween) {
      const { upper, lower, color } = o.fillBetween;
      let run = [];
      const flush = () => {
        if (run.length) {
          const top = run.map((i) => [X(i), Y(upper[i])]);
          const bot = run.slice().reverse().map((i) => [X(i), Y(lower[i])]);
          if (run.length === 1) { const i = run[0]; const d = iw / Math.max(1, n - 1) / 3; top.unshift([X(i) - d, Y(lower[i])]); top.push([X(i) + d, Y(lower[i])]); }
          s += `<path d="${path(top.concat(bot))}Z" fill="${color}" opacity=".9"/>`;
        }
        run = [];
      };
      for (let i = 0; i < n; i++) { if (upper[i] > lower[i] + 0.01) run.push(i); else { if (run.length) { run.push(i); flush(); } } }
      flush();
    }
    // now marker
    if (typeof o.now === "number" && o.now >= 0 && o.now < n) {
      s += `<line class="now" x1="${X(o.now)}" x2="${X(o.now)}" y1="${m.t - 4}" y2="${m.t + ih}"/>`;
      s += `<text x="${X(o.now) + 4}" y="${m.t + 4}" class="lbl-strong">${esc(o.nowLabel || "now")}</text>`;
    }
    // series
    const ends = [];
    o.series.forEach((ser) => {
      const pts = ser.values.map((v, i) => (typeof v === "number" ? [X(i), Y(v)] : null)).filter(Boolean);
      if (!pts.length) return;
      if (ser.area) s += `<path d="${path(pts)}L${pts[pts.length - 1][0]} ${Y(yBot)}L${pts[0][0]} ${Y(yBot)}Z" fill="${ser.color}" opacity="${ser.areaOpacity ?? 0.12}"/>`;
      if (ser.step) {
        let d = "";
        pts.forEach((p, i) => { d += i ? `H${p[0].toFixed(1)}V${p[1].toFixed(1)}` : `M${p[0].toFixed(1)} ${p[1].toFixed(1)}`; });
        s += `<path d="${d}" fill="none" stroke="${ser.color}" stroke-width="${ser.width || 1.75}" ${ser.dash ? `stroke-dasharray="${ser.dash}"` : ""}/>`;
      } else {
        s += `<path d="${path(pts)}" fill="none" stroke="${ser.color}" stroke-width="${ser.width || 1.75}" stroke-linejoin="round" stroke-linecap="round" ${ser.dash ? `stroke-dasharray="${ser.dash}"` : ""}/>`;
      }
      if (ser.dots) pts.forEach((p) => { s += `<circle cx="${p[0]}" cy="${p[1]}" r="2.2" fill="${ser.color}"/>`; });
      const last = pts[pts.length - 1];
      if (ser.label && !o.noDirect) ends.push({ y: last[1], x: last[0], label: ser.label, color: ser.color });
    });
    // direct labels: nudge apart so they do not overlap
    ends.sort((a, b) => a.y - b.y);
    for (let k = 1; k < ends.length; k++) if (ends[k].y - ends[k - 1].y < 13) ends[k].y = ends[k - 1].y + 13;
    ends.forEach((e) => {
      s += `<circle cx="${e.x}" cy="${e.y}" r="0" />`;
      s += `<text x="${W - m.r + 12}" y="${e.y + 3.5}" style="fill:${e.color};font-family:var(--f-sans);font-size:11.5px;font-weight:700">${esc(e.label)}</text>`;
    });
    // hover layer
    if (o.tooltip) {
      s += `<line data-hover x1="0" x2="0" y1="${m.t}" y2="${m.t + ih}" stroke="var(--ink)" stroke-width="1" visibility="hidden"/>`;
      s += `<rect data-hit x="${m.l}" y="${m.t}" width="${iw}" height="${ih}" fill="transparent"/>`;
    }
    s += "</svg>";
    el.innerHTML = s;
    if (o.tooltip) {
      el.appendChild(tip);
      const svgEl = el.querySelector("svg"), hover = el.querySelector("[data-hover]");
      const hit = el.querySelector("[data-hit]");
      hit.addEventListener("pointermove", (ev) => {
        const r = svgEl.getBoundingClientRect();
        const x = ((ev.clientX - r.left) / r.width) * W;
        const i = Math.max(0, Math.min(n - 1, Math.round(((x - m.l) / iw) * (n - 1))));
        hover.setAttribute("x1", X(i)); hover.setAttribute("x2", X(i)); hover.setAttribute("visibility", "visible");
        tip.hidden = false;
        tip.innerHTML = o.tooltip(i).map((l) => esc(l)).join("<br>");
        tip.style.left = (X(i) / W) * r.width + "px";
        tip.style.top = (m.t / H) * r.height + "px";
      });
      hit.addEventListener("pointerleave", () => { hover.setAttribute("visibility", "hidden"); tip.hidden = true; });
    }
  };
  const c = responsive(el, draw);
  if (initial) c.update(initial);
  return c;
}

/**
 * Histogram with two overlaid series (e.g. smart vs baseline).
 * opts: { bins:[{from,to}], a:{label, counts[], color}, b:{label, counts[], color}, height, xFmt }
 */
export function histogram(el, initial) {
  el.classList.add("chart");
  const draw = (W, o) => {
    const H = o.height || 200;
    const m = { l: 36, r: 12, t: 14, b: 26 };
    const n = o.bins.length;
    const max = Math.max(1, ...o.a.counts, ...(o.b ? o.b.counts : []));
    const ticks = niceTicks(0, max, 3);
    const top = ticks[ticks.length - 1];
    const iw = W - m.l - m.r, ih = H - m.t - m.b;
    const bw = iw / n;
    const Y = (v) => m.t + ih - (v / top) * ih;
    let s = `<svg viewBox="0 0 ${W} ${H}" width="${W}" height="${H}" role="img" aria-label="${esc(o.aria || "Histogram")}">`;
    ticks.forEach((t, k) => { const y = Math.round(Y(t)) + 0.5; s += `<line class="${k ? "gridline" : "baseline"}" x1="${m.l}" x2="${W - m.r}" y1="${y}" y2="${y}"/><text x="${m.l - 8}" y="${y + 3.5}" text-anchor="end">${fmtTick(t)}</text>`; });
    for (let i = 0; i < n; i++) {
      const x = m.l + i * bw;
      if (o.b) { const v = o.b.counts[i] || 0; if (v) s += `<rect x="${x + 1}" y="${Y(v)}" width="${Math.max(1, bw - 2)}" height="${Y(0) - Y(v)}" fill="${o.b.color}"><title>${esc(o.b.label)}: ${v}</title></rect>`; }
      const v = o.a.counts[i] || 0;
      if (v) s += `<rect x="${x + bw * 0.25}" y="${Y(v)}" width="${Math.max(1, bw * 0.5)}" height="${Y(0) - Y(v)}" fill="${o.a.color}"><title>${esc(o.a.label)}: ${v}</title></rect>`;
    }
    const labelEvery = Math.max(1, Math.ceil(n / Math.floor(iw / 64)));
    o.bins.forEach((b, i) => { if (i % labelEvery === 0) s += `<text x="${m.l + i * bw}" y="${H - 6}" text-anchor="start">${esc((o.xFmt || fmtTick)(b.from))}</text>`; });
    s += "</svg>";
    el.innerHTML = s;
  };
  const c = responsive(el, draw);
  if (initial) c.update(initial);
  return c;
}

/**
 * Horizontal paired bars per row (e.g. outage hours per building).
 * opts: { rows:[{label, a, b}], aColor, bColor, aLabel, bLabel, unit }
 */
export function pairedBars(el, initial) {
  el.classList.add("chart");
  const draw = (W, o) => {
    const rowH = 30, labelW = Math.min(170, W * 0.36), m = { t: 4, r: 48 };
    const H = m.t + o.rows.length * rowH + 4;
    const max = Math.max(1, ...o.rows.flatMap((r) => [r.a || 0, r.b || 0]));
    const iw = W - labelW - m.r;
    const Xw = (v) => (v / max) * iw;
    let s = `<svg viewBox="0 0 ${W} ${H}" width="${W}" height="${H}" role="img" aria-label="${esc(o.aria || "Bar chart")}">`;
    o.rows.forEach((r, i) => {
      const y = m.t + i * rowH;
      s += `<text x="0" y="${y + 17}" style="font-family:var(--f-sans);font-size:12px;fill:var(--ink-2)">${esc(r.label.length > 24 ? r.label.slice(0, 23) + "…" : r.label)}</text>`;
      s += `<line x1="${labelW}" x2="${labelW}" y1="${y + 3}" y2="${y + rowH - 3}" class="baseline"/>`;
      if (r.b !== undefined) s += `<rect x="${labelW}" y="${y + 6}" width="${Math.max(0, Xw(r.b))}" height="7" fill="${o.bColor}"/>`;
      s += `<rect x="${labelW}" y="${y + 14}" width="${Math.max(0, Xw(r.a))}" height="9" fill="${o.aColor}"/>`;
      s += `<text x="${labelW + Math.max(Xw(r.a), Xw(r.b || 0)) + 6}" y="${y + 21}">${fmtTick(r.a)}${r.b !== undefined ? " / " + fmtTick(r.b) : ""}</text>`;
    });
    s += "</svg>";
    el.innerHTML = s;
  };
  const c = responsive(el, draw);
  if (initial) c.update(initial);
  return c;
}

/**
 * Scatter plot (Pareto front). opts: { points:[{x,y,label?,kind?}], xLabel, yLabel, line: bool, xFmt, yFmt, highlights:[{x,y,label,color}] }
 */
export function scatter(el, initial) {
  el.classList.add("chart");
  const draw = (W, o) => {
    const H = o.height || 260;
    const m = { l: 44, r: 16, t: 16, b: 38 };
    const pts = o.points.concat(o.highlights || []);
    const xs = pts.map((p) => p.x), ys = pts.map((p) => p.y);
    const xt = niceTicks(Math.min(...xs) * 0.96, Math.max(...xs) * 1.02, 4), yt = niceTicks(0, Math.max(1, ...ys) * 1.05, 4);
    const iw = W - m.l - m.r, ih = H - m.t - m.b;
    const X = (v) => m.l + ((v - xt[0]) / (xt[xt.length - 1] - xt[0])) * iw;
    const Y = (v) => m.t + ih - ((v - yt[0]) / (yt[yt.length - 1] - yt[0])) * ih;
    let s = `<svg viewBox="0 0 ${W} ${H}" width="${W}" height="${H}" role="img" aria-label="${esc(o.aria || "Scatter plot")}">`;
    yt.forEach((t, k) => { const y = Math.round(Y(t)) + 0.5; s += `<line class="${k ? "gridline" : "baseline"}" x1="${m.l}" x2="${W - m.r}" y1="${y}" y2="${y}"/><text x="${m.l - 8}" y="${y + 3.5}" text-anchor="end">${(o.yFmt || fmtTick)(t)}</text>`; });
    xt.forEach((t) => { s += `<text x="${X(t)}" y="${m.t + ih + 16}" text-anchor="middle">${(o.xFmt || fmtTick)(t)}</text>`; });
    s += `<text x="${m.l + iw}" y="${H - 4}" text-anchor="end">${esc(o.xLabel || "")}</text>`;
    s += `<text x="${m.l}" y="${m.t - 4}" text-anchor="start">${esc(o.yLabel || "")}</text>`;
    if (o.line && o.points.length > 1) {
      const sorted = o.points.slice().sort((a, b) => a.x - b.x);
      s += `<path d="${path(sorted.map((p) => [X(p.x), Y(p.y)]))}" fill="none" stroke="var(--ink-3)" stroke-width="1" stroke-dasharray="3 3"/>`;
    }
    o.points.forEach((p) => { s += `<circle cx="${X(p.x)}" cy="${Y(p.y)}" r="3.5" fill="var(--panel)" stroke="var(--ink)" stroke-width="1.25"><title>${esc(p.label || "")}</title></circle>`; });
    (o.highlights || []).forEach((h) => {
      s += `<circle cx="${X(h.x)}" cy="${Y(h.y)}" r="6" fill="${h.color}" stroke="var(--panel)" stroke-width="2"><title>${esc(h.label)}</title></circle>`;
      const right = X(h.x) < m.l + iw * 0.7;
      s += `<text x="${X(h.x) + (right ? 11 : -11)}" y="${Y(h.y) + 4}" text-anchor="${right ? "start" : "end"}" style="fill:${h.color};font-family:var(--f-sans);font-size:12px;font-weight:700;paint-order:stroke;stroke:var(--panel);stroke-width:3px">${esc(h.label)}</text>`;
    });
    s += "</svg>";
    el.innerHTML = s;
  };
  const c = responsive(el, draw);
  if (initial) c.update(initial);
  return c;
}

/** Tiny inline sparkline as an SVG string (fixed size). */
export function sparkline(values, { w = 120, h = 28, color = "var(--ink)", fill } = {}) {
  const v = values.filter((x) => typeof x === "number");
  if (v.length < 2) return "";
  const min = Math.min(...v), max = Math.max(...v);
  const X = (i) => (i / (v.length - 1)) * (w - 2) + 1, Y = (x) => h - 2 - ((x - min) / (max - min || 1)) * (h - 4);
  const d = path(v.map((x, i) => [X(i), Y(x)]));
  return `<svg viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" aria-hidden="true">${fill ? `<path d="${d}L${X(v.length - 1)} ${h}L1 ${h}Z" fill="${fill}"/>` : ""}<path d="${d}" fill="none" stroke="${color}" stroke-width="1.5"/><circle cx="${X(v.length - 1)}" cy="${Y(v[v.length - 1])}" r="2" fill="${color}"/></svg>`;
}
