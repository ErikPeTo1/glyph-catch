// Draws items_src/sphere.png: a polished green Sphere from the Sinnoh Underground. Then run items.js sphere.
const fs = require('fs');
const {PNG} = require('pngjs');
const N = 15, C = 7, R = 7.3;
const TONES = [[208, 255, 216], [120, 232, 144], [56, 184, 104], [24, 128, 88], [16, 88, 72]];
const p = new PNG({width: N, height: N});
for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
  const dx = x - C, dy = y - C, d = Math.hypot(dx, dy);
  if (d > R) continue;
  // Lit from the top left, with a glint and a dark outline
  const lit = Math.hypot(dx + 2.5, dy + 2.5);
  let c = TONES[lit < 2.6 ? 1 : lit < 5.6 ? 2 : lit < 8 ? 3 : 4];
  if (d > R - 1.1) c = [16, 48, 48];
  else if (lit < 1.5) c = [255, 255, 255];
  else if (dx + dy > 5 && d > 4.4 && d < 5.7) c = TONES[1];
  p.data.set([...c, 255], (y * N + x) * 4);
}
fs.writeFileSync(`${__dirname}/items_src/sphere.png`, PNG.sync.write(p));
