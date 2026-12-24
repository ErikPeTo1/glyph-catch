// Whole-wall rock textures (13x10 cells of 16 px) that wrap around at the edges, so each wall can
// start at a different point. Usage: node mine_wall.js
const fs = require('fs');
const path = require('path');
const { PNG } = require('pngjs');

const OUT = path.join(__dirname, '../../app/src/main/res/drawable-nodpi');
const PW = 208;
const PH = 160;
let seed = 7;
const rnd = () => {
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};
const ri = (a, b) => a + Math.floor(rnd() * (b - a + 1));
const mod = (a, b) => ((a % b) + b) % b;
const at = (x, y) => mod(y, PH) * PW + mod(x, PW);
const hex = h => [0, 2, 4].map(i => parseInt(h.substr(i, 2), 16));

/** Smooth noise with lumps about [size] px wide, wrapping around. */
function noise(size) {
  const w = Math.round(PW / size);
  const h = Math.round(PH / size);
  const g = Array.from({ length: w * h }, rnd);
  const f = t => t * t * (3 - 2 * t);
  return (px, py) => {
    const x = (mod(px, PW) * w) / PW;
    const y = (mod(py, PH) * h) / PH;
    const [i, j] = [Math.floor(x), Math.floor(y)];
    const [u, v] = [f(x - i), f(y - j)];
    const p = (a, b) => g[mod(b, h) * w + mod(a, w)];
    return (p(i, j) * (1 - u) + p(i + 1, j) * u) * (1 - v) + (p(i, j + 1) * (1 - u) + p(i + 1, j + 1) * u) * v;
  };
}

/** Stones of mixed [sizes] packed on a grid of [ux]x[uy] px. ramp: mortar, then dark to light. */
function masonry(ux, uy, sizes, ramp, cracks) {
  const gw = PW / ux;
  const gh = PH / uy;
  const taken = new Uint8Array(gw * gh);
  const t = new Array(PW * PH);
  const blocks = [];
  const cells = (x, y, [w, h]) =>
    Array.from({ length: w * h }, (_, i) => mod(y + Math.floor(i / w), gh) * gw + mod(x + (i % w), gw));
  for (let y = 0; y < gh; y++) {
    for (let x = 0; x < gw; x++) {
      if (taken[y * gw + x]) continue;
      const order = sizes.map(s => [rnd(), s]).sort((a, b) => a[0] - b[0]).map(e => e[1]);
      const size = order.find(s => cells(x, y, s).every(c => !taken[c])) || [1, 1];
      cells(x, y, size).forEach(c => (taken[c] = 1));
      blocks.push([x * ux, y * uy, size[0] * ux, size[1] * uy]);
    }
  }
  const n = noise(5);
  const m = noise(2.2);
  for (const [bx, by, bw, bh] of blocks) {
    const tone = [-0.6, -0.25, 0, 0, 0.2, 0.45][ri(0, 5)];
    const cut = [0, 1, 2, 3].map(() => ri(1, 2) + (rnd() < 0.15 ? 2 : 0));
    for (let y = 0; y < bh; y++) {
      for (let x = 0; x < bw; x++) {
        const r = bw - 2 - x;
        const b = bh - 2 - y;
        const i = at(bx + x, by + y);
        if (r < 0 || b < 0 || x + y < cut[0] - 1 || r + y < cut[1] || x + b < cut[2] || r + b < cut[3]) {
          t[i] = ramp[0];
          continue;
        }
        let v = 3 + tone + (n(bx + x, by + y) - 0.5) * 1.5 + (m(bx + x, by + y) - 0.5) * 0.9;
        if (y === 0 || x === 0) v = Math.max(v, 3) + 1;
        else if (b === 0 || r === 0) v = 1.2;
        else if (b === 1 || r === 1) v -= 0.8;
        t[i] = ramp[Math.max(1, Math.min(5, Math.round(v)))];
      }
    }
    if (rnd() < cracks && bw >= 12) {
      let x = bx + ri(4, bw - 5);
      for (let y = by + 1; y < by + bh - 2 && rnd() > 0.06; y++) {
        t[at(x, y)] = ramp[1];
        if (rnd() < 0.6) t[at(x + 1, y)] = ramp[4];
        if (rnd() < 0.55) x += rnd() < 0.5 ? 1 : -1;
      }
    }
  }
  return t;
}

/** Rounded stones packed in dirt. */
function rubble(step, ramp) {
  const cols = Math.round(PW / step);
  const rows = 2 * Math.round(PH / step / 2);
  const stones = [];
  for (let y = 0; y < rows; y++) {
    for (let x = 0; x < cols; x++) {
      const jitter = () => rnd() * 0.7 - 0.35;
      stones.push([((x + (y % 2) * 0.5 + jitter()) * PW) / cols, ((y + jitter()) * PH) / rows, rnd()]);
    }
  }
  const near = (d, size) => mod(d + size / 2, size) - size / 2;
  const n = noise(4);
  return Array.from({ length: PW * PH }, (_, i) => {
    const x = i % PW;
    const y = Math.floor(i / PW);
    let [a, b, lit, tone] = [1e9, 1e9, 0, 0];
    for (const [sx, sy, st] of stones) {
      const dx = near(sx - x, PW);
      const dy = near(sy - y, PH);
      const d = Math.hypot(dx * 0.85, dy);
      if (d < a) [a, b, lit, tone] = [d, a, dx + dy, st];
      else if (d < b) b = d;
    }
    if (b - a < 1.3) return ramp[0];
    const v = 2.3 + (lit / step) * 1.9 + (tone - 0.5) * 1.2 + (n(x, y) - 0.5);
    return ramp[Math.max(1, Math.min(4, Math.round(v)))];
  });
}

/**
 * Cut crystals packed together, about [w]x[h] px and leaning around [lean] radians. Each has a lit face, a
 * front one and a shaded one, and a tip that catches the light. ramp: gap, then dark to light.
 */
function crystals(w, h, lean, ramp) {
  const cols = Math.round(PW / w);
  const rows = 2 * Math.round(PH / h / 2);
  const list = [];
  for (let y = 0; y < rows; y++) {
    for (let x = 0; x < cols; x++) {
      const jitter = () => rnd() * 0.8 - 0.4;
      const angle = lean + (rnd() - 0.5) * 0.35;
      list.push({
        x: ((x + (y % 2) * 0.5 + jitter()) * PW) / cols,
        y: ((y + jitter()) * PH) / rows,
        sin: Math.sin(angle),
        cos: Math.cos(angle),
        tone: (rnd() - 0.5) * 1.3,
        ridge: rnd() * 0.3 - 0.25,
        tip: 0.12 + rnd() * 0.2
      });
    }
  }
  const near = (d, size) => mod(d + size / 2, size) - size / 2;
  return Array.from({ length: PW * PH }, (_, i) => {
    let [a, b, best, across, along] = [1e9, 1e9, null, 0, 0];
    for (const c of list) {
      const dx = near((i % PW) - c.x, PW);
      const dy = near(Math.floor(i / PW) - c.y, PH);
      const u = (dx * c.cos + dy * c.sin) / w;
      const v = (dy * c.cos - dx * c.sin) / h;
      const d = Math.hypot(u, v);
      if (d < a) [a, b, best, across, along] = [d, a, c, u, v];
      else if (d < b) b = d;
    }
    if ((b - a) * Math.min(w, h) < 1.2) return ramp[0];
    const side = across - best.ridge;
    let v = side < 0 ? 4.4 : side < 0.3 ? 3.2 : 1.9;
    // The tip is cut at a slant, so its faces take the light the other way
    if (along + Math.abs(side) * 0.6 < -best.tip) v = side < 0 ? 5 : 4.2;
    if (Math.abs(side) * w < 0.55) v = 5;
    return ramp[Math.max(1, Math.min(5, Math.round(v + best.tone)))];
  });
}

/** Near-black floor with a few pebbles, so the treasures stand out. */
function floor([dark, light, pebble, shade]) {
  const n = noise(9);
  const t = Array.from({ length: PW * PH }, (_, i) => (n(i % PW, Math.floor(i / PW)) > 0.62 ? light : dark));
  for (let k = 0; k < 150; k++) {
    const x = ri(0, PW - 1);
    const y = ri(0, PH - 1);
    t[at(x, y)] = pebble;
    t[at(x + 1, y)] = shade;
    if (rnd() < 0.4) t[at(x, y + 1)] = shade;
  }
  return t;
}

function save(name, t) {
  const png = new PNG({ width: PW, height: PH });
  t.forEach((c, i) => png.data.set([...c, 255], i * 4));
  fs.writeFileSync(path.join(OUT, `mine_${name}.png`), PNG.sync.write(png));
}

const colors = list => list.split(' ').map(hex);
save('crypt_ground', floor(colors('0c1113 10171a 232e32 151e21')));
save('crypt_rock_soft', rubble(7, colors('151e21 1c2629 232e32 324145 47575a')));
save('crypt_rock_medium', masonry(4, 5, [[2, 1], [3, 1], [2, 1], [3, 2], [4, 1]],
  colors('151e21 324145 47575a 60706f 7d8b86 9da69e'), 0.1));
save('crypt_rock_hard', masonry(8, 8, [[2, 1], [3, 2], [2, 2], [3, 1], [2, 2], [4, 2]],
  colors('151e21 60706f 7d8b86 9da69e bcc2b8 d7dbd0'), 0.35));

save('crystal_ground', floor(colors('09131a 0d1a23 1b3948 122530')));
save('crystal_rock_soft', rubble(7, colors('10222d 17323f 1d4153 255468 3b85a3')));
save('crystal_rock_medium', crystals(9, 12, 0.5, colors('17323f 24526b 2d6883 3b85a3 56a6be 74c7da')));
save('crystal_rock_hard', crystals(14, 30, 0.45, colors('1d4153 3b85a3 56a6be 74c7da a5e2ee d6f9ff')));
