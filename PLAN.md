# Nightpage — a sky atlas that is also an almanac

A revised plan for the second Android app. Originally "tonight's sky, the ISS, space
weather, launches and one good picture"; revised after remembering SkyMap, the Windows
3.11 program whose orbits, layers and object data boxes were a childhood favourite.

The heart of Nightpage is now the atlas: a sky you can drag about, tick layers on and
off, and tap any object for its information. The almanac parts — tonight, ISS, aurora,
launches — become modules around it, and so can anything added later.

Companion to LivreCat, not an extension of it — separate repo, separate package, separate
keystore, so the reader stays untouched.

---

## The idea in one paragraph

One pocket sky you can browse like a book: a horizon dome and a zoomable sky area drawn
on the phone, with layers you switch on and off (constellation names, lines and
boundaries, star names, planets, deep-sky objects) and an information panel for anything
you tap — a star's magnitude and distance, a galaxy's type and size, a planet's position
and phase. On top of that core, small modules bring tonight's highlights, the ISS, the
aurora, launches, near-Earth objects and a daily picture. Everything that can be computed
on the phone is computed on the phone, so the atlas opens instantly and works without a
network. The network is for looking up an object beyond the bundled catalogues and for
fresh orbital elements, launch schedules and pictures — and each module is optional.

---

## The core: the atlas

**Views**

- **Horizon** — the dome above the observer for a chosen place and time: a circular
  horizon with the cardinal points, the sky turning to the time of day, stars sized by
  magnitude and coloured by class, the Milky Way band if the layer is on.
- **Sky Area** — a detailed, scrollable, zoomable chart of a patch of sky, zoomable to a
  handful of degrees, for reading a constellation properly.
- **Orrery** — a simple top-down view of the planets circling the Sun, with orbits drawn
  and inner/outer scale toggles. The SkyMap memory's other half; optional, later.
- **Find** — a search box that jumps to any named object, the way SkyMap's Find command
  did: "M31", "Albireo", "Jupiter", "Crab Nebula".
- **Date and time** — "now" by default, with a slider or picker to move the sky through
  the night or any date (the old program went from 4000 BC to 8000 AD; a sensible range
  and a "reset to now" is enough).
- **Place** — a bundled list of Italian comuni, with "use my location" as an opt-in.

**Layers you can switch on and off** (a simple list with switches, remembered):

- the sky itself (plain background, day/night tint)
- constellations: names, figures (lines), IAU boundaries
- stars: proper names, Bayer letters, Flamsteed numbers; magnitude limit slider
- planets and Moon: symbols, names, the ecliptic, the Moon's phase
- deep sky: galaxies, nebulae, clusters, double stars; filter by type and magnitude
- grids: horizon/alt-az, equatorial, cardinal points
- object list / search results

**Tap an object → an information panel.** The data box is the point:

- **Stars** — proper name(s), Bayer/Flamsteed, constellation, apparent magnitude, colour
  index / spectral class, distance in light-years, proper motion, notes for notable
  stars.
- **Deep-sky objects** — catalogue numbers (NGC, IC, Messier, common name), type
  (galaxy, open cluster, globular cluster, planetary nebula, supernova remnant…),
  apparent size, magnitude, constellation, distance where known, a one-line description.
- **Planets and Moon** — right ascension and declination, altitude and azimuth now, rise
  and set, distance, magnitude, phase, light-time, elongation; the numbers SkyMap
  showed, computed here.
- **Anything else** — tapped with network available: the server helper asks SIMBAD and
  shows identifiers, type, spectral type and distance; gracefully offers "look up" only
  when online.

**Data the atlas carries and where it comes from**

| Source | Provides | Bundled? | Licence |
| --- | --- | --- | --- |
| OpenNGC (open NGC/IC catalogue) | ~14,000 galaxies, nebulae and clusters: type, RA/Dec, magnitude, size, constellation | Yes, converted to a compact local database | CC BY-SA 4.0, attribution in About |
| HYG database (Hipparcos/Yale/Gliese) | ~120,000 stars: names, magnitude, colour, distance, proper motion | Yes, trimmed to a compact local database | CC BY-SA, attribution in About |
| A hand-checked list of proper star names and constellation names/figures | The pretty labels | Yes, small | own |
| Meeus *Astronomical Algorithms* (truncated VSOP87) | Planet, Sun and Moon positions; rise/set; phase | Computed on phone | algorithms, no data licence |
| JPL Horizons / SBDB | Accuracy reference for tests; full orbit data for an object on demand | Network | NASA/JPL, open |
| SIMBAD (CDS) | Look-ups beyond the bundled catalogues | Via server helper | attribution required |
| NASA Exoplanet Archive | Exoplanet systems (later area) | Via server helper | public |

The two bundled catalogues give the offline, instant feel. SIMBAD is only ever the
"more about this object" layer, never the source of something the atlas needs to draw.

---

## Modules: how something new gets added

The almanac parts are modules, and they're the pattern for anything added later.

**The core is the atlas**, always present. A module is one more optional page/card in the
app that can be switched off without leaving a hole.

**What a module is:**

- an id, a title, a one-line summary, an icon, a `defaultEnabled` flag;
- a `@Composable` screen of its own, given what the core already knows (place, time,
  settings);
- optionally a background refresh it can ask for (`refresh`), cached so a failed refresh
  falls back to the last data quietly;
- a settings sheet if it has controls.

**How they plug in:**

- one `SkyModule` interface in the core; each module is its own file (or folder) under
  `modules/`, registered in a single list;
- the home screen is a vertical set of cards for the enabled modules, the atlas being
  always first;
- **Settings → Modules** is just the list with a switch each. A disabled module is never
  started: no screen, no refresh, no network, no storage.
- the same `SkyModule` contract means a future module — eclipse map, meteor showers, moon
  calendar, constellation tour — is a new file and one line in the registry, not a pile
  of changes across the app.
- modules are stored as small per-module data classes; they don't hold shared state in
  singletons, so one failing or disabled module can't take another down.

**The first modules, in order:**

1. **Tonight** — the calm card: which planets are up and when, Moon phase, darkness
   window, a plain-language "look south-east around 21:00". (The original plan's heart,
   now a module.)
2. **ISS** — visible passes in the next 48 hours, filtered so only passes a person could
   see are shown; a countdown and an optional notification shortly before.
3. **Aurora** — tonight's chance for your latitude from NOAA's forecast grid, as a
   number and a sentence.
4. **Launches** — the next few launches, what/when/from where, countdown in local time.
5. **Near Earth** — close approaches this week and the last detected fireball, written
   as "look up", not a doom feed.
6. **One Picture** — EPIC's latest view of Earth or an APOD pick, with the credit line
   the licence requires.

Later candidates that fit the contract without changes: eclipses, meteor shower calendar,
moon calendar, constellation tours, exoplanet systems.

---

## Where the data comes from (the almanac modules)

| Source | Provides | Status | Licence |
| --- | --- | --- | --- |
| CelesTrak | Two-line elements for the ISS | 200, 1 s | Free, credit requested |
| NOAA SWPC | Kp index, aurora probability grid | 200, 23–45 ms | US Government, public domain |
| Launch Library 2 | Upcoming launches | 200, 15 req/hour anonymous | Free, attribution |
| NASA EPIC | Daily Earth imagery from L1 | 200 | Public domain |
| NASA Images | Searchable image/video library | 200 | Public domain, credit |
| NASA APOD | Picture of the day | needs a **free** key | Public domain |
| JPL Close Approach Data | Asteroids passing near Earth, seven-day window | 200, 21 objects, 542 ms | NASA/JPL, open |
| JPL Fireball API | Detected atmospheric impacts | 200, 520 ms | NASA/JPL, open |
| JPL SBDB | Full orbital data for one object | 200, 606 ms | NASA/JPL, open |

Deliberately *not* used for almanac work: Gaia and the exoplanet archive as nightly
sources (science-grade, not a nightly habit); ESA Hubble (no clean API); JAXA and ISRO
(nothing usable exists); **asterank** — it answers fast, but its orbital epochs stop in
2019, and JPL is the source it was built from. Gaia may enter later as an optional
look-up module, not as a core requirement.

---

## Computed on the phone, not fetched

- **Planets, sun and moon** — positions from Meeus's *Astronomical Algorithms* (truncated
  VSOP87), a few hundred lines of arithmetic, accurate to a couple of arcminutes. This
  drives the atlas, the orrery and the Tonight module alike.
- **Rise and set** — the same algorithms with the standard altitude corrections.
- **Moon phase and illumination** — trivial once the positions are there.
- **Where everything sits on screen** — the horizon projection and the chart projection
  are the app's own maths, unit-tested.
- **ISS passes** — SGP4 propagation of CelesTrak elements, then a visibility test against
  the sun's position. The hardest maths in the app, and the one that needs the most
  testing; it lives only in the ISS module, never in the core.

CelesTrak elements are cached for up to a day; a failed refresh uses yesterday's file and
says so quietly rather than showing an error.

---

## A small helper on your server

The catalogues are bundled; what needs the network is the almanac and look-ups.

- `GET /sky/lookups?q=...` — SIMBAD look-up for an object, cached, so the APK never talks
  to CDS directly and a rate limit never surfaces in the reading experience.
- `GET /sky/launches.json` — the next ten launches, refreshed every 30 minutes by a
  systemd timer, cached to disk.
- `GET /sky/picture.json` — today's picture and its credit; the APOD key lives on the
  server, never in the APK: a key shipped in an app is a key anyone can read, and this one
  is rate-limited per key.
- `GET /sky/iss-tle.txt` — the current orbital elements, refreshed daily.

Same pattern as the book mirror: the app talks to `rhealyn.clodhost.com`, the server does
the rate-limited talking, and the JSON files are static enough to be served from anywhere.
If the helper is down, the app falls back to calling the sources directly (where no key
is needed) or to what it has bundled.

---

## Phases

**Phase 0 — decisions and scaffolding (a day).**
Name and package, new GitHub repo, CI workflow copied from LivreCat's, new keystore and
secrets. A build that installs and shows one screen saying "hello".

**Phase 1 — the core maths (the foundation).**
Meeus positions for planets/sun/moon, rise and set, phase, the horizon and chart
projections — with reference-value tests (USNO, IMCCE) and tolerances. Nothing visible yet
except a debug page; this is where being quietly wrong is prevented.

**Phase 2 — the atlas, the heart.**
Bundled OpenNGC and HYG databases (converted to a compact SQLite asset), the Horizon and
Sky Area views, drag and zoom, the layer switches, Find, and the tap-for-info panel with
its per-type data boxes. The module registry and Settings → Modules appear here too, with
the atlas as the always-present core.

**Phase 3 — the first module: Tonight.**
The calm card over the same maths: planets up, Moon, darkness, "look south-east around
21:00". It proves the module contract end to end.

**Phase 4 — the rest of the almanac modules.**
ISS (SGP4, visibility filter, countdown, notification), then Aurora, Launches, Near
Earth, One Picture — each behind its switch. The server helper grows alongside.

**Phase 5 — the optional views.**
The orrery, and the SIMBAD "more about this object" look-up. Both optional; neither
blocks a release.

**Phase 6 — release.**
Icons, guide, and the same three-place publishing routine as LivreCat: GitHub release, the
mirror on this server, and `update.json` for in-app updates. Sideload only.

---

## Decisions I would make, and why

- **Kotlin + Compose, Material 3**, the same stack as LivreCat, so nothing is learned
  twice.
- **The atlas is the core; everything else is a module.** A module that is off costs
  nothing, and adding one later is a file plus a registry line.
- **No location permission by default.** A bundled list of Italian comuni to pick from,
  with "use my location" as an opt-in extra. A sky app that demands location at first
  launch gets deleted at first launch.
- **Offline first.** The atlas draws from bundled catalogues and computes its positions;
  network features are enhancements with a visible "data as of…" line.
- **No account, no analytics, no ads** — the same promise as the reader.
- **Android 8.0 and later, arm64-v8a**, matching the reader's floor.
- **The maths is unit-tested against published reference values** (USNO, IMCCE,
  CelesTrak's own pass predictions) with tolerances, in Python at the source level, the
  way LivreCat's tests already work. An astronomy app that is quietly wrong is worse than
  no app.
- **Attribution where a licence asks for it** — OpenNGC and HYG in an About/Credits page,
  NASA/NOAA/Launch Library on their cards. Same care as LivreCat's Credits screen.

---

## What it deliberately is not

- Not an AR app — no camera, no "point at the sky and see labels". That is a different
  project, and a permission I do not want to ask for.
- Not a telescope tool — no mount control, no imaging session planner. (Deep-sky
  *browsing* is now very much in; controlling a telescope is not.)
- Not a social network, a news feed or a subscription.
- Not connected to LivreCat in any way.

---

## Honest risks

1. **The maths.** Planets, projections and passes are fiddly, and "it looks roughly
   right" is how these apps get their bad reviews. Mitigation: reference-value tests, and
   a "why am I seeing this" debug screen showing the numbers behind each line.
2. **Catalogue size.** HYG at full ~120k stars is a few MB of data; trimmed and stored as
   a compact SQLite asset (or floats in a baked binary file) it stays small enough for a
   sideloaded APK. Measure early; keep the full HYG optional.
3. **Crowding.** ISS pass apps are a well-served market (ISS Detector, Heavens-Above),
   and star-chart apps are too. This only earns its place as a calm almanac-with-atlas
   rather than a detector — the SkyMap joy, with today's data.
4. **Scope.** The atlas is now the Phase 2 heart rather than a Phase 4 maybe, so the first
   real release is a little later but much more like the thing you actually loved. The
   module boundary is what keeps each later addition small.
5. **Data rot.** Free APIs die; the bundled catalogues never do. The "data as of…" line
   and the fallbacks are the answer.
6. **A close neighbour.** *Space Cat: Mission Terminal* already covers launches, the ISS
   and aurora. Nightpage has to be the calm atlas and almanac, not a launch-first
   dashboard.

---

## Decisions so far

1. **The name: *Nightpage*, as the first probable pick.** A page about the sky each night;
   the bookish sibling to LivreCat without repeating the cat. Checked: no astronomy app
   uses it — the only holder is a clip-on reading light, a different product and a fitting
   neighbour. Kept as probable rather than final, because a name is easy to change before
   the first commit and expensive after.
2. **The atlas is the core, the almanac is modular.** Chosen after remembering SkyMap:
   browsing the sky and reading off objects is the evening worth recreating; tonight, ISS,
   aurora, launches, near-Earth and the picture become modules with switches, and later
   additions are new modules.
3. **The daily picture is the reader's choice.** A setting: Earth from EPIC (always real,
   always today) or APOD (varied). Both are then available, which is better than choosing
   for everyone.
4. **English**, like LivreCat. No string duplication until there is a reason for it.
5. **Sideload only.** GitHub releases plus the mirror on this server, the same routine as
   the reader. No Play Store, no developer fee, no policy emails.

### Name candidates

| Name | Why | Concern |
| --- | --- | --- |
| **Nightpage** | Bookish sibling to LivreCat — a page about the sky each night | Available; first probable pick |
| **Notturna** | Italian for "night-time"; short, warm, unique-looking | Italian word in an English app |
| **Lantern** | What you take outside to see in the dark | Likely taken by several apps |
| **Stellina** | Little star | Taken — it is a commercial smart telescope |

The cat theme can survive in the icon without being in the name: a cat in a helmet works
whatever the app is called.
