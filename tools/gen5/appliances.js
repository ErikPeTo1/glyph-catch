// Pixel-art icons for Rotom's appliances (PokeAPI has none), saved to items_src/ for items.js.
// Drawn like the Gen 5 bag icons: 24x24, three-quarter view, light from the top left, dark outline.
const fs = require('fs');
const {PNG} = require('pngjs');

const N = 24;
const OUTLINE = [48, 48, 56];
const T = { // tones, lightest first
  white: [[255, 255, 255], [224, 228, 236], [184, 188, 204], [136, 140, 160]],
  steel: [[208, 212, 224], [160, 164, 184], [112, 116, 136], [80, 84, 100]],
  glass: [[96, 88, 112], [64, 56, 80]],
  orange: [[255, 208, 120], [248, 152, 64], [216, 96, 40], [160, 56, 32]],
  blue: [[192, 232, 255], [120, 184, 248], [64, 128, 224], [40, 80, 168]],
  ice: [[240, 252, 255], [200, 236, 248], [152, 204, 232], [104, 160, 200]],
  green: [[168, 232, 112], [104, 192, 72], [64, 144, 48], [40, 96, 40]],
  red: [[255, 144, 128], [232, 72, 64], [176, 40, 48]],
  tyre: [[96, 96, 108], [64, 64, 76]],
};

function canvas() {
  const px = Array.from({length: N}, () => Array(N).fill(null));
  const set = (x, y, c) => { if (x >= 0 && y >= 0 && x < N && y < N) px[y][x] = c; };
  const rect = (x, y, w, h, c) => { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) set(i, j, c); };
  // Front face, top face going up-right and right side face: the bag icons' three-quarter box
  const box = (x, y, w, h, d, tone) => {
    rect(x, y, w, h, tone[1]);
    for (let i = 1; i <= d; i++) {
      for (let k = x + i; k < x + w + i; k++) set(k, y - i, tone[0]);
      for (let k = y - i; k < y + h - i; k++) set(x + w - 1 + i, k, tone[2]);
    }
    rect(x, y, w, 1, tone[0]); // lit front edge
    rect(x, y + h - 1, w, 1, tone[2]); // shaded bottom
    for (let k = y; k < y + h; k++) set(x + w - 1, k, tone[2]);
  };
  // Shaded disc, light from the top left
  const disc = (cx, cy, r, tone, ry = r) => {
    for (let y = Math.floor(cy - ry); y <= Math.ceil(cy + ry); y++) {
      for (let x = Math.floor(cx - r); x <= Math.ceil(cx + r); x++) {
        const dx = (x - cx) / r, dy = (y - cy) / ry;
        if (dx * dx + dy * dy > 1.0) continue;
        const l = (dx + dy) / 2; // -0.7 top left … 0.7 bottom right
        set(x, y, tone[Math.min(tone.length - 1, Math.max(0, Math.round((l + 0.6) * (tone.length - 1) / 1.2)))]);
      }
    }
  };
  const ring = (cx, cy, r, c, ry = r) => {
    for (let a = 0; a < 360; a += 2) {
      set(Math.round(cx + r * Math.cos(a * Math.PI / 180)), Math.round(cy + ry * Math.sin(a * Math.PI / 180)), c);
    }
  };
  const line = (x0, y0, x1, y1, c) => {
    const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
    for (let i = 0; i <= n; i++) set(Math.round(x0 + (x1 - x0) * i / n), Math.round(y0 + (y1 - y0) * i / n), c);
  };
  // Every empty pixel next to the drawing becomes the outline
  const outline = () => {
    const edge = [];
    for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
      if (px[y][x]) continue;
      if ([[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => px[y + b]?.[x + a] && px[y + b][x + a] !== OUTLINE)) {
        edge.push([x, y]);
      }
    }
    edge.forEach(([x, y]) => set(x, y, OUTLINE));
  };
  return {px, set, rect, box, disc, ring, line, outline};
}

const ICONS = {
  microwave(c) {
    const {white: w, orange: o, glass: g} = T;
    c.box(2, 8, 17, 11, 3, w);
    // Door window with the light on, and the control panel
    c.rect(4, 10, 10, 7, OUTLINE);
    for (let y = 11; y <= 15; y++) for (let x = 5; x <= 12; x++) c.set(x, y, o[Math.min(3, Math.floor((x - 5 + y - 11) / 3))]);
    c.set(6, 12, o[0]); c.set(7, 12, o[0]); c.set(6, 13, o[0]); // shine
    c.rect(5, 15, 8, 1, g[0]); // turntable
    c.rect(15, 10, 3, 2, g[1]); c.set(16, 10, T.green[0]);
    [[15, 13], [17, 13], [15, 15], [17, 15]].forEach(([x, y]) => c.set(x, y, w[3]));
    c.rect(14, 10, 1, 8, w[2]); // door seam
    c.rect(4, 19, 2, 1, w[3]); c.rect(16, 19, 2, 1, w[3]); // feet
  },
  washing_machine(c) {
    const {white: w, blue: b, steel: s} = T;
    c.box(3, 5, 15, 17, 3, w);
    // Control strip: dial and a little display
    c.rect(4, 6, 13, 3, w[1]);
    c.rect(3, 8, 15, 1, w[2]);
    c.disc(14.5, 6.5, 1.3, s);
    c.rect(5, 6, 5, 2, T.glass[1]); c.set(6, 6, b[1]);
    // Round door: chrome ring, water and suds
    c.disc(10, 15, 5.5, s);
    c.disc(10, 15, 4.2, b);
    c.rect(7, 13, 6, 1, b[0]);
    c.set(8, 12, w[0]); c.set(7, 13, w[0]); c.set(12, 16, b[3]);
    c.ring(10, 15, 4.6, s[3]);
    c.rect(15, 14, 1, 3, s[2]); // door handle
  },
  fridge(c) {
    const {ice: i, steel: s} = T;
    c.box(5, 4, 12, 18, 3, i);
    // Freezer above, fridge below, with their handles
    c.rect(5, 10, 12, 1, i[3]);
    c.rect(5, 11, 11, 1, i[0]);
    c.rect(7, 6, 1, 3, s[1]); c.rect(7, 13, 1, 6, s[1]);
    c.set(7, 6, s[0]); c.set(7, 13, s[0]);
    c.rect(8, 6, 1, 3, s[3]); c.rect(8, 13, 1, 6, s[3]);
    // Frost on the top corner
    c.set(9, 2, [255, 255, 255]); c.set(13, 3, [255, 255, 255]); c.set(11, 1, [255, 255, 255]);
    c.rect(6, 22, 2, 1, s[2]); c.rect(15, 22, 2, 1, s[2]);
  },
  electric_fan(c) {
    const {white: w, blue: b, steel: s} = T;
    // Base and stand
    c.disc(12, 20.5, 6, w, 1.8);
    c.rect(11, 12, 3, 8, w[1]); c.rect(11, 12, 1, 8, w[0]); c.rect(13, 12, 1, 8, w[2]);
    c.rect(15, 20, 2, 1, b[1]); // switch
    // Head: cage, three blades and the hub
    c.disc(12, 9, 8.5, w);
    c.disc(12, 9, 7.2, [[232, 240, 252], [208, 220, 240], [184, 200, 228]]);
    // Blades: three elliptical petals, lit from the top left
    for (const deg of [-80, 40, 160]) {
      const a = deg * Math.PI / 180, cx = 12 + 3.6 * Math.cos(a), cy = 9 + 3.6 * Math.sin(a);
      for (let y = 1; y <= 17; y++) {
        for (let x = 4; x <= 20; x++) {
          const dx = x - cx, dy = y - cy;
          const u = (dx * Math.cos(a) + dy * Math.sin(a)) / 3.4, v = (-dx * Math.sin(a) + dy * Math.cos(a)) / 2.3;
          if (u * u + v * v > 1) continue;
          const l = (dx + dy) / 5;
          c.set(x, y, b[l < -0.5 ? 0 : l < 0.1 ? 1 : l < 0.6 ? 2 : 3]);
        }
      }
    }
    c.ring(12, 9, 7.6, s[2]);
    c.disc(12, 9, 1.8, s);
    c.set(11, 8, w[0]);
  },
  lawn_mower(c) {
    const {green: g, steel: s, tyre: t, red: r} = T;
    // Handle going up to the left, with its grip
    c.line(4, 4, 10, 13, s[2]); c.line(5, 4, 11, 13, s[1]);
    c.rect(1, 2, 7, 2, r[1]); c.rect(1, 2, 7, 1, r[0]); c.rect(7, 2, 1, 2, r[2]);
    // Deck in three-quarter view, engine on top
    c.box(5, 15, 15, 4, 3, g);
    c.rect(5, 15, 15, 1, g[0]);
    c.box(10, 11, 6, 4, 2, r);
    c.rect(11, 12, 3, 1, r[0]);
    c.disc(18.5, 11.5, 1.2, s); // fuel cap
    // Wheels
    for (const [x, y] of [[7, 19], [17, 19]]) {
      c.disc(x, y, 2.4, t);
      c.set(x, y, s[0]); c.set(x + 1, y, s[2]);
    }
    c.set(8, 16, g[0]); c.set(9, 16, g[0]); // shine
  },
};

for (const [name, draw] of Object.entries(ICONS)) {
  const c = canvas();
  draw(c);
  c.outline();
  const png = new PNG({width: N, height: N});
  c.px.forEach((row, y) => row.forEach((col, x) => {
    if (!col) return;
    const i = (y * N + x) * 4;
    [png.data[i], png.data[i + 1], png.data[i + 2]] = col;
    png.data[i + 3] = 255;
  }));
  fs.writeFileSync(`items_src/${name.replace(/_/g, '-')}.png`, PNG.sync.write(png));
}
console.log(Object.keys(ICONS).join(' '));
