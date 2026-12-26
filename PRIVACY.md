# Privacy

Glyph Catch doesn't need an account and keeps your game on your phone. The only thing it can
send anywhere is a small set of anonymous stats, and only if you turn them on.

## Anonymous stats

They're **off unless you turn them on**: when a call asks you, or in
**Settings > Data & privacy**. They help me see which phones and settings people use, so I know
what to improve.

**What's sent**, once a day at most, when you open the app:

- **App:** its version.
- **Phone:** maker and model (like `Nothing A024`), system build, Android version, and whether it
  has a Glyph Matrix.
- **Language** of the app.
- **Settings:** spawn pace, how many Pokémon can wait, sprite style (color, black and white or Glyph), what the Glyph Matrix shows
  while idle, lower brightness, live weather on or off (not the place), how many regions you've turned off, the cry when
  you tap a Pokémon, list or grid in the PC, and how many of each widget you've placed.
- **Progress:** Pokédex entries, shinies registered, Pokémon caught and released, days since your first
  catch and since you installed the app, and which characters you've met (Breeder, Collector, Miner, Scientist, the Eevee gift).
- **Usage:** all-time counts of what you do in the game, like Pokémon caught, Eggs hatched, missions completed,
  digs in the mine, catches by button (Glyph button, app, widget or notification), and how often you use
  each PC filter, sort order, "Select all" and releases. Only totals: no times, no list of what you did.
- **Fleeing:** the three species you've passed on ("Flee") the most, and how many times each.
- **Bag:** how many Incenses, evolution stones and Linking Cords you have.

**What's never sent:** your name or the name you gave Professor Oak, nicknames, your location,
your contacts, your Google account, your phone's identifiers, or anything else on your phone.

"See what's sent" in **Settings > Data & privacy** shows exactly what goes, as it will be sent.

### How it works

- Each install gets a random id from Firebase's anonymous sign-in. It isn't linked to you, your
  account or your phone, and you never sign in to anything.
- The stats are a single document per install in Google's Firebase (Cloud Firestore), stored in
  Europe (Madrid). Each new send replaces the last one, so there's no history.
- Only I can read them. The app itself can't read anyone's stats, its own included.
- I use them only to improve Glyph Catch. They're never sold, shared or used for ads.

### Deleting them

Turn the stats off in **Settings > Data & privacy**: the app deletes its document and the random
id right away. If you turn them on again later, you start over with a new id.

Uninstalling the app doesn't delete them, so turn them off first. Since they aren't linked to
you, there's no way to tell which ones were yours afterwards.

## Everything else

- **Weather:** if you turn on live weather, the app asks Open-Meteo for the weather, sunrise and
  sunset near the place you chose, with its coordinates rounded to about 11 km. No account or key, and
  nothing else goes with it.
- **Sprites and cries:** the animated sprites and the Pokémon cries are downloaded from PokeAPI's
  public files on GitHub the first time they're needed. Only the file is requested.
- **Updates:** the app checks GitHub Releases for a newer version. Only the public release
  information is requested.
- **Backups** are files you export yourself and keep wherever you like.

## Questions

Ask on the [Discord server](https://discord.gg/MXMttXBfeF).
