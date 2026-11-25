// Draws the mine's rock tiles (own pixel art, 16×16) into drawable-nodpi:
// mine_ground (dug out), mine_rock_soft, mine_rock_medium, mine_rock_hard.
// Run: node tools/gen5/mine_tiles.js
const fs = require("fs");
const path = require("path");
const { PNG } = require("./node_modules/pngjs");

const OUT = path.join(__dirname, "../../app/src/main/res/drawable-nodpi");
const N = 16;
const hex = (h) => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
// Fixed noise so the tiles come out the same every run
const noise = (x, y, seed) => {
  let h = (x * 374761393 + y * 668265263 + seed * 2147483647) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
};

function tile(name, { base, light, dark, speck, seed, bevel, specks }) {
  const png = new PNG({ width: N, height: N });
  for (let y = 0; y < N; y++) {
    for (let x = 0; x < N; x++) {
      let c = base;
      const n = noise(x, y, seed);
      if (n < specks) c = speck;
      else if (n > 1 - specks / 2) c = light;
      if (bevel) {
        // A raised block: lit from the top left, shadowed bottom right
        if (x === 0 || y === 0) c = light;
        if (x === N - 1 || y === N - 1) c = dark;
      }
      const i = (y * N + x) * 4;
      const [r, g, b] = hex(c);
      png.data[i] = r;
      png.data[i + 1] = g;
      png.data[i + 2] = b;
      png.data[i + 3] = 255;
    }
  }
  fs.writeFileSync(path.join(OUT, name + ".png"), PNG.sync.write(png));
  console.log(name);
}

tile("mine_ground", { base: "#2b211b", light: "#3a2d24", dark: "#1f1813", speck: "#221a15", seed: 1, bevel: false, specks: 0.18 });
tile("mine_rock_soft", { base: "#c8a26b", light: "#e0c08c", dark: "#9c7a48", speck: "#b08b56", seed: 2, bevel: true, specks: 0.16 });
tile("mine_rock_medium", { base: "#8a6646", light: "#a8845f", dark: "#5e432c", speck: "#755538", seed: 3, bevel: true, specks: 0.2 });
tile("mine_rock_hard", { base: "#5b6370", light: "#7f8895", dark: "#353b44", speck: "#4b525d", seed: 4, bevel: true, specks: 0.22 });
