// Typed incenses that don't exist in the games: the Sea Incense recolored with each type's Gem palette.
// Reads items_src/sea-incense.png and items_src/<type>-gem.png, writes items_src/<type>-incense.png for items.js.
const fs = require('fs');
const {PNG} = require('pngjs');

const TYPES = ['normal', 'fire', 'ice', 'fighting', 'poison', 'ground', 'flying', 'bug', 'ghost', 'dragon', 'dark', 'steel', 'fairy'];
const lum = (r, g, b) => 0.299 * r + 0.587 * g + 0.114 * b;
const read = f => PNG.sync.read(fs.readFileSync(f));

// Colored pixels of an image, sorted dark to light (outline and near-greys left out)
function palette(png) {
  const cols = [];
  for (let i = 0; i < png.data.length; i += 4) {
    if (png.data[i + 3] < 128) continue;
    const c = [png.data[i], png.data[i + 1], png.data[i + 2]];
    if (lum(...c) < 60) continue; // outline
    cols.push(c);
  }
  return cols.sort((a, b) => lum(...a) - lum(...b));
}

const base = read('items_src/sea-incense.png');
const baseCols = palette(base);
const lo = lum(...baseCols[0]), hi = lum(...baseCols[baseCols.length - 1]);

for (const type of TYPES) {
  const gem = palette(read(`items_src/${type}-gem.png`));
  const out = new PNG({width: base.width, height: base.height});
  base.data.copy(out.data);
  for (let i = 0; i < out.data.length; i += 4) {
    if (out.data[i + 3] < 128) continue;
    const c = [out.data[i], out.data[i + 1], out.data[i + 2]];
    const l = lum(...c);
    if (l < 60) continue; // keep the outline and the dark holes
    // Same place in the gem's light range as in the incense's
    const t = Math.min(1, Math.max(0, (l - lo) / (hi - lo)));
    [out.data[i], out.data[i + 1], out.data[i + 2]] = gem[Math.round(t * (gem.length - 1))];
  }
  fs.writeFileSync(`items_src/${type}-incense.png`, PNG.sync.write(out));
}
console.log(TYPES.join(' '));
