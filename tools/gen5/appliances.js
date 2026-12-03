// Pixel-art icons for Rotom's appliances (PokeAPI has none), saved to items_src/ for items.js.
const fs = require('fs');
const {PNG} = require('pngjs');
const P = {k: [40, 40, 48], w: [248, 248, 248], g: [200, 200, 208], d: [120, 120, 128], o: [240, 120, 48], O: [200, 72, 32],
  b: [72, 136, 232], B: [40, 88, 184], c: [176, 224, 248], y: [248, 208, 64], Y: [208, 152, 32], G: [96, 192, 72], H: [48, 128, 48], r: [224, 64, 64]};
const ICONS = {
  microwave: [
    '................',
    '................',
    '.kkkkkkkkkkkkkk.',
    '.kwwwwwwwwwwwwk.',
    '.kwkkkkkkkkwgwk.',
    '.kwkooooooOkwwk.',
    '.kwkoyoooOOkgwk.',
    '.kwkooooOOOkwwk.',
    '.kwkoooOOOOkdwk.',
    '.kwkooOOOOOkdwk.',
    '.kwkkkkkkkkwwwk.',
    '.kggggggggggggk.',
    '.kkkkkkkkkkkkkk.',
    '..kk........kk..',
    '................',
    '................'],
  washing_machine: [
    '..kkkkkkkkkkkk..',
    '..kwwwwwwwwddk..',
    '..kwgwgwwwwwwk..',
    '..kkkkkkkkkkkk..',
    '..kwwwwwwwwwwk..',
    '..kwwwkkkkwwwk..',
    '..kwwkbbbbkwwk..',
    '..kwkbcbbBBkwk..',
    '..kwkbbbbBBkwk..',
    '..kwkbbBBBBkwk..',
    '..kwwkBBBBkwwk..',
    '..kwwwkkkkwwwk..',
    '..kwwwwwwwwwwk..',
    '..kggggggggggk..',
    '..kkkkkkkkkkkk..',
    '................'],
  fridge: [
    '...kkkkkkkkkk...',
    '...kccccccccck..',
    '...kcwwwwwwkck..',
    '...kcwwwwwwkck..',
    '...kccccccccck..',
    '...kkkkkkkkkkk..',
    '...kcwwwwwwccck.',
    '...kcwwwwwwkcck.',
    '...kcwwwwwwkcck.',
    '...kcwwwwwwkcck.',
    '...kcwwwwwwccck.',
    '...kcccccccccck.',
    '...kggggggggggk.',
    '...kkkkkkkkkkkk.',
    '....kk......kk..',
    '................'],
  electric_fan: [
    '.....kkkkkk.....',
    '....kyyyyyyk....',
    '...kyywwddyyk...',
    '..kyywwwdddyyk..',
    '..kyddwwddwwyk..',
    '.kyydddkkwwwyyk.',
    '.kyddddkkddddyk.',
    '.kyywwwkkdddyyk.',
    '..kywwddwwddyk..',
    '..kyydddwwwyyk..',
    '...kyyddwwyyk...',
    '....kyyyyyyk....',
    '.....kkkkkk.....',
    '.......kk.......',
    '....kYYYYYYk....',
    '....kkkkkkkk....'],
  lawn_mower: [
    '..........kkk...',
    '...........kk...',
    '..........kk....',
    '.........kk.....',
    '........kk......',
    '.......kk.......',
    '..kkkkkkkkkkk...',
    '.kGGGGGGGGGGGk..',
    '.kGGwGGGGGGGHk..',
    '.kGGGGGGGGGHHk..',
    '.kHHHHHHHHHHHk..',
    '.kkkkkkkkkkkkkk.',
    '.kkdk....kkdkk..',
    '.kdgdk..kdgdk...',
    '..kdk....kdk....',
    '................']
};
for (const [name, rows] of Object.entries(ICONS)) {
  const png = new PNG({width: 16, height: 16});
  rows.forEach((row, y) => [...row].forEach((ch, x) => {
    if (ch === '.') return;
    const i = (y * 16 + x) * 4;
    [png.data[i], png.data[i + 1], png.data[i + 2]] = P[ch];
    png.data[i + 3] = 255;
  }));
  fs.writeFileSync(`items_src/${name.replace(/_/g, '-')}.png`, PNG.sync.write(png));
}
console.log(Object.keys(ICONS).join(' '));
