// Turns PokeAPI item icons (items_src/<name>.png) into the app's color icon and Glyph Matrix sprite.
// Usage: node items.js helix-fossil dome-fossil ...
const fs = require('fs');
const {convert, preview, PNG} = require('./conv');
const RES = 'C:/Users/Paku/eclipse-workspace/GlyphCatch/app/src/main/res/';

for (const name of process.argv.slice(2)) {
  const file = `items_src/${name}.png`;
  const id = name.replace(/-/g, '_');
  const p = PNG.sync.read(fs.readFileSync(file));
  let x0 = 1e9, y0 = 1e9, x1 = -1, y1 = -1;
  for (let y = 0; y < p.height; y++) for (let x = 0; x < p.width; x++) {
    if (p.data[(y * p.width + x) * 4 + 3] > 0) { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }
  }
  const w = x1 - x0 + 1, h = y1 - y0 + 1, S = Math.max(w, h) + 2;
  const o = new PNG({width: S, height: S});
  const ox = Math.floor((S - w) / 2), oy = Math.floor((S - h) / 2);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const i = ((y0 + y) * p.width + x0 + x) * 4, j = ((oy + y) * S + ox + x) * 4;
    for (let k = 0; k < 4; k++) o.data[j + k] = p.data[i + k];
  }
  fs.writeFileSync(`${RES}drawable-nodpi/item_color_${id}.png`, PNG.sync.write(o));
  fs.writeFileSync(`${RES}drawable/matrix_item_${id}.png`, PNG.sync.write(preview(convert(file, {size: 22, maxScale: 2}))));
  console.log(id, `${S}x${S}`);
}
