// Japanese Pokémon names, types and Pokédex texts from the PokeAPI cache that tools/pokedex/fetch.js
// fills (run that first). Writes res/values-ja/pokemon_names.xml and res/raw-ja/pokedex_text.json.
//
//   node tools/pokedex/japanese.js
const fs = require('fs');
const path = require('path');

const RES = path.join(__dirname, '..', '..', 'app', 'src', 'main', 'res');
const CACHE = path.join(__dirname, 'cache');
const COUNT = 649;
// Black and White first, like the other languages; PokeAPI has Japanese texts from X and Y on
const VERSIONS = [
  'black', 'white', 'black-2', 'white-2', 'x', 'y', 'omega-ruby', 'alpha-sapphire', 'sun', 'moon',
  'ultra-sun', 'ultra-moon', 'lets-go-pikachu', 'lets-go-eevee', 'sword', 'shield'
];
const TYPES = {
  normal: 'ノーマル', fighting: 'かくとう', flying: 'ひこう', poison: 'どく', ground: 'じめん', rock: 'いわ',
  bug: 'むし', ghost: 'ゴースト', steel: 'はがね', fire: 'ほのお', water: 'みず', grass: 'くさ',
  electric: 'でんき', psychic: 'エスパー', ice: 'こおり', dragon: 'ドラゴン', dark: 'あく', fairy: 'フェアリー'
};

const species = id => JSON.parse(fs.readFileSync(path.join(CACHE, `pokemon-species-${id}.json`), 'utf8'));
const esc = s => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
// Japanese line breaks join without a space; the full-width space between phrases stays
const clean = text => text.replace(/[\f\n\r]+/g, '').replace(/ +/g, ' ').trim();
const pick = (list, lang) => list.find(x => x.language.name === lang);

const names = [];
const text = {};
let missing = 0;
for (let id = 1; id <= COUNT; id++) {
  const s = species(id);
  names.push(`        <item>${esc((pick(s.names, 'ja-hrkt') || pick(s.names, 'ja')).name)}</item>`);
  const entries = s.flavor_text_entries.filter(f => f.language.name === 'ja');
  const entry = VERSIONS.map(v => entries.find(f => f.version.name === v)).find(Boolean) || entries[0];
  const genus = pick(s.genera, 'ja') || pick(s.genera, 'ja-hrkt');
  if (!entry) missing++;
  text[id] = { c: genus ? genus.genus : '', d: entry ? clean(entry.flavor_text) : '' };
}

const types = Object.entries(TYPES).map(([k, v]) => `    <string name="type_${k}">${v}</string>`);
fs.mkdirSync(path.join(RES, 'values-ja'), { recursive: true });
fs.writeFileSync(path.join(RES, 'values-ja', 'pokemon_names.xml'),
  `<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated from PokeAPI (tools/pokedex/japanese.js) -->\n<resources>\n    <string-array name="pokemon_names">\n${names.join('\n')}\n    </string-array>\n${types.join('\n')}\n</resources>\n`);
fs.mkdirSync(path.join(RES, 'raw-ja'), { recursive: true });
fs.writeFileSync(path.join(RES, 'raw-ja', 'pokedex_text.json'), JSON.stringify(text));
console.log(`ja: ${names.length} names, ${missing} without a description, #25 ${text[25].c}: ${text[25].d}`);
