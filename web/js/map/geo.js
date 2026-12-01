// Geometry helpers for the village map: seeded randomness, smooth organic
// outlines (pond shoreline, contours), tile occupancy and cable routing.

/** Deterministic random numbers so the map looks the same on every load. */
export function seeded(seed) {
  let s = (seed >>> 0) || 1;
  return () => { s = (s * 1664525 + 1013904223) >>> 0; return s / 4294967296; };
}

/** Smooth closed path through points (Catmull-Rom converted to cubic Bezier). */
export function smoothClosed(pts) {
  const n = pts.length;
  let d = `M${pts[0][0].toFixed(1)} ${pts[0][1].toFixed(1)}`;
  for (let i = 0; i < n; i++) {
    const p0 = pts[(i - 1 + n) % n], p1 = pts[i], p2 = pts[(i + 1) % n], p3 = pts[(i + 2) % n];
    const c1 = [p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6];
    const c2 = [p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6];
    d += `C${c1[0].toFixed(1)} ${c1[1].toFixed(1)} ${c2[0].toFixed(1)} ${c2[1].toFixed(1)} ${p2[0].toFixed(1)} ${p2[1].toFixed(1)}`;
  }
  return d + "Z";
}

/** A wobbly ellipse ("blob") around a centre; `noise` is a per-angle offset table so rings can share it. */
export function blob(cx, cy, rx, ry, noise, amp = 0.12, steps = 18) {
  const pts = [];
  for (let i = 0; i < steps; i++) {
    const a = (i / steps) * Math.PI * 2;
    const k = 1 + amp * noise[i % noise.length];
    pts.push([cx + Math.cos(a) * rx * k, cy + Math.sin(a) * ry * k]);
  }
  return smoothClosed(pts);
}

export function noiseTable(seed, n = 18) {
  const r = seeded(seed);
  const raw = Array.from({ length: n }, () => r() * 2 - 1);
  // smooth neighbours so the outline undulates instead of jittering
  return raw.map((v, i) => (raw[(i - 1 + n) % n] + 2 * v + raw[(i + 1) % n]) / 4);
}

/** Tiles covered by a road segment (horizontal or vertical). */
export function roadTiles(r) {
  const out = [];
  const x0 = Math.min(r.x1, r.x2), x1 = Math.max(r.x1, r.x2), y0 = Math.min(r.y1, r.y2), y1 = Math.max(r.y1, r.y2);
  if (y0 === y1) for (let x = x0; x <= x1; x++) out.push([x, y0]);
  else if (x0 === x1) for (let y = y0; y <= y1; y++) out.push([x0, y]);
  else { // diagonal: walk a simple line
    const n = Math.max(x1 - x0, y1 - y0);
    for (let i = 0; i <= n; i++) out.push([Math.round(r.x1 + ((r.x2 - r.x1) * i) / n), Math.round(r.y1 + ((r.y2 - r.y1) * i) / n)]);
  }
  return out;
}

/**
 * Occupancy grid: Map "x,y" -> what is there ({kind, ref}).
 * Used for the add-building validity check and for cable routing.
 */
export function occupancy(map, exceptBuildingId) {
  const occ = new Map();
  const put = (x, y, w, h, kind, ref) => { for (let i = x; i < x + (w || 1); i++) for (let j = y; j < y + (h || 1); j++) occ.set(i + "," + j, { kind, ref }); };
  (map.features || []).forEach((f) => put(f.x, f.y, f.w, f.h, f.kind, f));
  (map.roads || []).forEach((r) => roadTiles(r).forEach(([x, y]) => occ.set(x + "," + y, { kind: "road", ref: r })));
  (map.sources || []).forEach((s) => put(s.x, s.y, s.w || 1, s.h || 1, "source", s));
  if (map.substation) put(map.substation.x, map.substation.y, 1, 1, "substation", map.substation);
  (map.buildings || []).forEach((b) => { if (b.id !== exceptBuildingId) put(b.x, b.y, b.w || 1, b.h || 1, "building", b); });
  return occ;
}

/** Can a w x h footprint go at (x, y)? Returns null if fine, or a reason. */
export function placementProblem(map, x, y, w, h, occ) {
  const V = map.village;
  if (x < 0 || y < 0 || x + w > V.width || y + h > V.height) return "Outside the village boundary";
  for (let i = x; i < x + w; i++) for (let j = y; j < y + h; j++) {
    const o = occ.get(i + "," + j);
    if (o) return o.kind === "road" ? "Overlaps a road" : o.kind === "building" ? "Overlaps " + (o.ref.name || "a building") : o.kind === "source" ? "Overlaps " + (o.ref.name || "a power source") : o.kind === "substation" ? "Overlaps the substation" : "Overlaps the " + o.kind;
  }
  return null;
}

/**
 * Route a cable from the substation tile to a target footprint, preferring
 * roads (cheap) and avoiding buildings, water and woods (expensive).
 * Returns a list of tile coordinates from start to the tile next to the target.
 */
export function routeCable(map, occ, from, target) {
  const W = map.village.width, H = map.village.height;
  const inTarget = (x, y) => x >= target.x && x < target.x + (target.w || 1) && y >= target.y && y < target.y + (target.h || 1);
  const cost = (x, y) => {
    if (inTarget(x, y)) return 1;
    const o = occ.get(x + "," + y);
    if (!o) return 3;
    if (o.kind === "road") return 1;
    if (o.kind === "substation") return 1;
    if (o.kind === "field" || o.kind === "park") return 4;
    if (o.kind === "trees") return 12;
    if (o.kind === "pond") return 80;
    return 60; // buildings / sources
  };
  const key = (x, y) => y * W + x;
  const dist = new Float64Array(W * H).fill(Infinity);
  const prev = new Int32Array(W * H).fill(-1);
  const start = key(from.x, from.y);
  dist[start] = 0;
  const open = [start];
  const seen = new Uint8Array(W * H);
  let goal = -1;
  while (open.length) {
    // tiny grid: linear scan for the minimum is fine
    let bi = 0;
    for (let i = 1; i < open.length; i++) if (dist[open[i]] < dist[open[bi]]) bi = i;
    const cur = open.splice(bi, 1)[0];
    if (seen[cur]) continue;
    seen[cur] = 1;
    const cx = cur % W, cy = (cur / W) | 0;
    if (inTarget(cx, cy)) { goal = cur; break; }
    for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const nx = cx + dx, ny = cy + dy;
      if (nx < 0 || ny < 0 || nx >= W || ny >= H) continue;
      const nk = key(nx, ny);
      const turn = prev[cur] >= 0 && ((prev[cur] % W) - cx !== -dx || (((prev[cur] / W) | 0) - cy) !== -dy) ? 0.3 : 0;
      const d = dist[cur] + cost(nx, ny) + turn;
      if (d < dist[nk]) { dist[nk] = d; prev[nk] = cur; open.push(nk); }
    }
  }
  if (goal < 0) return [[from.x, from.y]];
  const tiles = [];
  for (let k = prev[goal]; k >= 0; k = prev[k]) tiles.push([k % W, (k / W) | 0]);
  return tiles.reverse();
}

/** Keep only the corner points of an orthogonal tile path. */
export function corners(tiles) {
  if (tiles.length < 3) return tiles.slice();
  const out = [tiles[0]];
  for (let i = 1; i < tiles.length - 1; i++) {
    const a = tiles[i - 1], b = tiles[i], c = tiles[i + 1];
    if ((b[0] - a[0]) !== (c[0] - b[0]) || (b[1] - a[1]) !== (c[1] - b[1])) out.push(b);
  }
  out.push(tiles[tiles.length - 1]);
  return out;
}
