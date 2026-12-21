# Changelog

Notable changes to Nightpage, newest first. Versions follow `versionName` in
`version.properties`; stable releases are also tagged `vX.Y.Z` on GitHub.

## [1.0.0]
### Note
- **Nightpage 1.0.0 — the first stable release.** The full pocket sky: an offline atlas you can drag, zoom, search and read; a Messier catalogue and an illustrated Solar System with its satellites; and the small almanac modules around it. Everything computed on the phone is computed on the phone, and the catalogues, lore and pictures all ship in the APK.
### Highlights
- **Atlas** — Horizon dome with drag and pinch, zoomable Sky Area chart, Milky Way glow, constellation artwork, deep-sky glows, live Sun/Moon/planets, Find, info panels with "About" lore, and a Catalogue sheet with Messier (M 1–M 110), Lore (all 88 constellations, bright stars, deep sky, asterisms) and Solar System (planets, moons, facts and pictures).
- **Tonight** — the calm what's-up card: sky dome, Moon phase and rise/set, planets, Sun times, darkness window, and an Aurora panel with NOAA's K-index and a latitude guide.
- **ISS** — current position and visible passes for your place over 48 hours from CelesTrak elements, computed on the device.
- **Picture** — NASA EPIC's latest Earth from L1, plus a random NASA Image Library gallery with categories.
- **Events** — upcoming launches and near-Earth close approaches, together in one tab.
- **Shared** — places, themes (light/dark/OLED), layer and module switches, daily update check, and credits in Settings.
## [0.5.6]
### Changed
- **Bottom bar is bigger and evenly spaced.** Each tab now takes an equal fifth of the width (instead of bunching at the left), with larger 28 dp icons, slightly bigger labels and a roomier selected pill.
## [0.5.5]
### Changed
- **All bottom-bar tabs fit now.** Aurora moved into **Tonight** as an Aurora card (Kp, sentence for your latitude, last-24-hours bars), and Launches and Near Earth merged into one **Events** module with pills at the top. The bar holds Atlas, Tonight, ISS, Picture and Events — all visible on the phone without sideways scrolling.
- Removed the separate Aurora, Launches and Near Earth entries from Settings → Modules; the Tonight switch covers Aurora and the Events switch covers Launches and Near Earth.
### Fixed
- **Moon and Sun cards are now the same height.** The two cards in Tonight had different heights because their contents differ; they now stretch to match the taller one.
### Tests
- Existing suite and release build pass.
## [0.5.4]
### Fixed
- **Earth from L1 explains when NASA's archive is behind.** The EPIC camera's newest published image can be a few days old (a few days' gap in NASA's archive is normal). The card now says "Latest available from NASA · <date>" and adds a note when the newest image is more than a day and a half old, so it is clear the app is showing the freshest picture NASA has released rather than a stale cache.
## [0.5.3]
### Note
- Picture is no longer just one Earth photo: it now has a **NASA gallery** tab that pulls a random picture from NASA's public image library each time, with category pills and an "Another picture" button.
### Added
- **NASA gallery in the Picture module.** Uses the public NASA Image Library API (no key needed) to fetch a batch of pictures for the chosen category — Any, Earth, Nebulae, Galaxies, Planets, Moons or Missions — picks one at random, downloads a medium-size copy and shows its title, NASA centre, date, description and a link to its NASA page. "Any" draws from a mixed set of topics so every tap gives something different.
- Pills switch between **Earth from L1** (the NASA EPIC daily full-disk Earth, unchanged) and **NASA gallery**; each source keeps its own last saved picture, so both still work offline.
- Cached gallery metadata and image are stored beside the EPIC cache; the refresh button fetches another gallery picture when that tab is open.
### Tests
- Existing suite and release build pass.
## [0.5.2]
### Fixed
- **Illustrated pages in the Catalogue now scroll.** Solar System, Lore, star, deep-sky and planet pages in the Catalogue sheet could run off the bottom of the screen with no way to reach their lower half. The sheet now opens fully expanded and the page content scrolls inside it.
## [0.5.1]
### Note
- The Guide is no longer a separate bottom-bar tab: it has moved inside the Atlas, where it belongs. The Catalogue sheet now has a third tab, **Solar System**, and the Lore rows open the illustrated pages with pictures and moon notes.
### Changed
- **Catalogue → Solar System.** Lists the Sun, planets, our Moon and Pluto; tapping a page opens its picture, facts, about paragraph and satellites (with each moon's picture, facts and paragraph) right inside the sheet. Sun, Moon and planets carry a "Show on chart" button.
- **Lore rows open illustrated pages.** Tapping a constellation, star, deep-sky object, asterism or planet in the Lore tab now shows its illustrated page first — picture with credit, facts where they exist, text and moons — with a "Show on chart" button to jump to it in the atlas and open its information panel.
- Removed the Guide module from the bottom bar; the bar now holds Atlas, Tonight, ISS, Picture, Aurora, Launches and Near Earth (still scrollable, still switchable in Settings → Modules).
### Tests
- The full suite and release build pass unchanged; the Guide content is now loaded through a shared `GuideStore` used by the Catalogue.
## [0.5.0]
### Note
- A big one: a browsable **Guide** (the text + pictures lore atlas), a fuller **Solar System with its satellites**, and the first real almanac modules — **One Picture**, **ISS**, **Aurora**, **Launches** and **Near Earth** — all reachable from a scrollable bar at the bottom.
### Added
- **Guide module — an illustrated book of the sky, offline.** Five chapters: Solar System (11 pages), Constellations (88, with Stellarium's illustrations), Deep sky (34), Bright stars (36) and Asterisms (19). Each page has a picture where available, readable text, Previous/Next buttons and a search box on the home screen that searches titles and full text.
- **Solar System pages with satellites.** Every page lists physical facts (diameter, mass, distance, year, day, temperature) and an illustrated section for its major moons with diameter, distance, orbital period and a short paragraph — Phobos and Deimos, Io, Europa, Ganymede and Callisto, Titan, Enceladus, Mimas, Rhea, Iapetus, Titania, Oberon, Miranda, Triton, Proteus and Charon, plus Earth's Moon and Pluto.
- **49 Guide pictures.** NASA, ESA, ESO and Wikimedia Commons pictures, converted to compact WebP files by `tools/build_guide_images.py`; each page shows its own credit and licence (tap the credit for the source), and the Guide's data files are committed.
- **One Picture module.** NASA EPIC's latest full-disk picture of Earth from the Sun–Earth L1 point, cached on the device so the last picture stays available offline.
- **ISS module.** Fetches fresh orbit elements from CelesTrak (cached six hours), shows where the station is right now and lists visible passes over your chosen place in the next 48 hours (rise/set times, maximum elevation, direction). Passes are computed on the phone with a compact J2/Kepler propagator and labelled approximate to a minute or two.
- **Aurora module.** NOAA SWPC planetary K-index: latest reading, last 24 hours as a little bar chart, and a plain-language answer for your latitude.
- **Launches module.** The next few launches from Launch Library 2 in local time, with provider, pad and status.
- **Near Earth module.** Asteroids passing within 0.1 au in the next seven days from NASA/JPL CNEOS, with distance in au and lunar distances, speed and a rough size estimate — written calmly.
- **Scrollable bottom bar** that fits any number of enabled modules; every module remains a switch in Settings → Modules.
### Tests
- New tests for the TLE parser and approximate ISS orbit (altitude, period, pass ordering), EPIC, NOAA K-index, Launch Library and JPL close-approach parsing, plus asset guards for the Solar System data and all Guide pictures.
## [0.4.10]
### Note
- The catalogue can be searched now: one box at the top of the Catalogue sheet finds Messier objects by number, name, type or constellation and lore entries by title or by words in their story.
### Added
- **Search in the Catalogue sheet.** Works on both tabs and combines with the existing pills: type "m42", "orion", "galaxy" or "scorpion" and the list narrows as you type. Switching between Messier and Lore clears the query so a search for one doesn't silently hide the other.
## [0.4.9]
### Note
- Lore! The catalogue has a second tab, **Lore**, with short "About" stories for all 88 constellations, 36 bright stars, 34 deep-sky highlights, 19 asterisms such as Orion's Belt and the Big Dipper, and the Sun, Moon and planets. The same paragraph appears at the top of the information panel whenever you tap an object that has one.
### Added
- **Lore tab in the Catalogue sheet.** Category pills filter to Asterisms, Stars, Deep sky, Constellations or Solar system. Tap a star, deep-sky object or planet to find it on the chart and open its information panel; tap an asterism or constellation to read its story in a quiet detail view with a "Show on chart" button that centres the Sky Area chart on it at a sensible zoom.
- **"About" in the information panel.** Stars, deep-sky objects, the Sun, Moon and planets now open with a short paragraph about what they are and the myth or history behind their name, above the numbers.
- `app/src/main/assets/lore.json`, built by `tools/build_lore.py` from original text written for Nightpage; the builder checks every constellation, star and Messier object against the bundled catalogues. Credit line added to Settings → Data.
### Tests
- Lore lookup tests (stars, deep sky by Messier or catalogue name, constellations, solar system) and an asset guard checking the lore file covers all 88 constellations and the main categories.
## [0.4.8]
### Note
- The catalogue gets a door: a Messier browser, opened from the little book icon beside Find in the atlas header. All 110 Messier objects are listed offline, filterable by type or by what is above the horizon right now, and tapping one finds it on the chart and opens its information panel.
### Added
- **Catalogue sheet (Messier M 1–M 110).** Each row shows the Messier number with its common name or NGC number, type, constellation, magnitude, apparent size and — for your place and the current moment — how high it is and in which direction, or that it is below the horizon. Type pills filter to galaxies, clusters, nebulae, planetary nebulae or other objects; the "Up now" pill keeps only what is above the horizon and orders it highest first.
### Fixed
- **M 40 and M 102 are now in the bundled catalogue.** OpenNGC does not list M 40 (Winnecke 4, a double star), and leaves M 102 unassigned; the catalogue builder now adds M 40 by hand and identifies M 102 as NGC 5866, so the Messier list has all 110 objects and searching "M 40" or "M 102" works. The bundled database is refreshed once after the update.
### Tests
- Messier row titles and metadata lines (including the double-star type label), and builder assertions that all 110 Messier objects are present and searchable.
## [0.4.7]
### Fixed
- **Milky Way glow is smooth again — no more horizontal banding.** Drawing the glow as per-vertex-coloured triangles (`drawVertices`) was unreliable on device GPUs: first a hard cut, then alternating bright horizontal stripes after the strip workaround. The glow is now drawn as a dense hex-staggered field of soft overlapping tinted blobs sampled from the same brightness grid, blended with ordinary bitmap drawing. It looks the same — cool blue-white outer band, warmer toward the galactic centre — but renders identically on every device.
## [0.4.6]
### Fixed
- **Milky Way glow no longer cuts off at a hard horizontal line.** The glow mesh was drawn in one `drawVertices` call; on some GPUs everything past roughly a thousand vertex indices was dropped, leaving a sharp bright-to-dark edge about halfway down the chart as you panned. The mesh is now drawn in short strips of a few rows each, so the whole visible sky keeps its glow.
## [0.4.5]
### Fixed
- **Constellation artwork no longer spills over the header.** When a constellation's anchor stars were off-screen, its illustration could be drawn outside the chart and appear as a sharp translucent section under the Horizon / Sky Area pills and behind the top bar. The chart area is now clipped so artwork and every other chart element stay inside it.
## [0.4.4]
### Note
- The constellation module, first try: real constellation artwork now appears on the charts — Stellarium's illustrated figures, anchored to the stars, fading in as you zoom in. It is a layer and can be switched off.
### Added
- **Constellation artwork layer.** 85 of the 88 constellations carry an illustration from Stellarium's "modern" sky culture, converted to small tinted transparent WebP images by `tools/build_constellation_art.py` (about 1.8 MB in total) and paired with the three star anchors Stellarium provides. In the app each drawing is placed on the sky with an affine transform built from those three anchors, under the stars, lines and labels, and under the horizon wash in the dome view.
- The artwork is hidden on whole-sky views and fades in as you zoom past about 85°, fully visible by 55°: pinch into a constellation on Sky Area, or zoom the Horizon dome in, to see the figures.
- New layer: Layers → Constellations → "Artwork" (on by default).
- The credits in Settings name Stellarium's team and the Free Art License for the illustrations; the licence notice also ships in `assets/art/CREDITS.txt`. Constellations without art: Puppis, Serpens (both halves), Vela.
### Tests
- Fade-in threshold tests and an asset guard for the artwork list, Orion's image and the credits file.

## [0.4.3]
### Note
- A small step toward a more real sky: the Milky Way now glows faintly behind the stars, and the brightest nebulae and galaxies get a soft smudge of colour instead of only a symbol. Both are layers you can switch off.
### Added
- **Milky Way band.** A brightness map of the diffuse sky, built by `tools/build_milkyway.py` from NASA's public "Deep Star Maps 2020" (stars blurred away, background subtracted), is drawn as a smooth tinted mesh in both the Horizon and Sky Area views: cool blue-white in the thin outer band, warmer toward the galactic centre. It follows the sky as you drag and zoom and slides under the horizon wash when you look below the ground. New layer: Layers → Sky → "Milky Way band" (on by default).
- **Soft glow for bright deep-sky objects.** Bright, large objects (nebulae, galaxies, clusters down to about magnitude 9.5) now carry a faint soft-edged oval tinted by type, sized from their real major/minor axes, with the outline symbol still on top. New layer: Layers → Deep sky → "Soft glow for bright objects" (on by default).
- Credit for the NASA/Goddard Scientific Visualization Studio star map added to the Data section in Settings.
### Tests
- Unit tests for the Milky Way brightness map (bilinear interpolation, wrap at 0h, pole clamping) and an asset guard for `milkyway.json`.

## [0.4.2]
### Note
- The horizon dome is now a globe you can turn: drag anywhere on it and the sky moves with your finger, pinch to zoom in on a part of the sky, and look even below the horizon for objects that are under the ground right now.
### Added
- **Drag and pinch on the Horizon view.** The dome is no longer fixed on the zenith: sliding a finger turns the sky under it, and a pinch zooms around the pinch point. The horizon stays a circle across the chart, the side below it is washed darker and the cardinal points travel with it. A "Reset view" button appears beside the view switcher once the view has been moved, returning to the full dome looking straight up with north at the top.
- **Below the horizon is browsable.** Stars, constellations, deep-sky highlights, the ecliptic, the Sun, Moon and planets are all drawn wherever the view points; dragging down past the horizon shows what is underneath, still tappable for its information.
- The Horizon view's camera is a free orientation of the sky (not locked to north-up), so dragging across the zenith turns the dome naturally instead of stalling at the pole. Dragging and zooming use exact rotation anchored on the finger and pinch point.
### Tests
- Unit tests for the horizon camera: default orientation (zenith centre, north up, east left, circular horizon), projection round trip, anchored drag, focal zoom, clamping and frame orthonormality.

## [0.4.1]
### Note
- The horizon dome was too loud: a whole catalogued sky crammed onto one small circle. It now shows a calmer, planisphere-like sky, and the Sky Area chart thins its stars and deep-sky objects at wide fields, letting them fill in as you zoom.
### Changed
- **Horizon view decluttered.** The dome caps at magnitude 4.6 stars with smaller dots, shows only the curated deep-sky highlights (Messier objects and bright named objects) as small quiet symbols, names only the 22 major constellations, the brightest handful of stars, and a few deep-sky names. Day and twilight tints are deeper and less bright.
- **Sky Area adapts to zoom.** Effective ceilings thin stars and deep-sky objects when the field of view is wide and lift to your chosen layer limits as you zoom in. The initial Sky Area opens at a 90° field.
- A star or deep-sky object chosen from Find stays drawn even if it sits below the chart's current magnitude ceiling, and Find picks a sensible zoom for its type (10° for stars, 12° for deep sky, 30° for planets).
### Added
- Constellation data carries the major/minor rank used by the horizon view's name filter.
### Tests
- Tests for the zoom-dependent magnitude ceilings.
### Fixed
- Searching for a faint catalogue star no longer centres the chart on an invisible point.

## [0.4.0]
### Note
- Phase 2: the atlas. The star and deep-sky catalogues are bundled on the phone, with a horizon dome, a zoomable sky chart, layer switches, Find and an information panel for anything tapped. The app is now a shell: the atlas is the core, and modules (Tonight first) sit beside it with switches in Settings.
### Added
- **Bundled catalogues.** Every star in HYG v3.6.1 down to magnitude 10.5 (plus every named and Bayer star), about 113,000 in all, and about 12,600 deep-sky objects from OpenNGC, stored in a compact SQLite database inside the APK; plus the 88 constellation figures, names and IAU boundaries. Built by `tools/build_catalog.py`; first open copies the database out of the APK once.
- **Horizon view.** The whole sky above the chosen place, drawn as a dome: stars coloured by colour index and sized by magnitude, constellation figures and names, deep-sky symbols, the ecliptic, the Sun, Moon (with its phase) and planets, and a day/twilight/night sky tint from the Sun's altitude. Tap anything to read it.
- **Sky Area view.** A scrollable, pinch-zoomable stereographic chart from the whole sky down to half a degree, with an equatorial grid, an optional alt-az grid, IAU boundaries, constellation figures, deep-sky symbols sized by their real extent, stars down to a chosen magnitude limit, and labels that stay out of each other's way.
- **Layers.** Constellations (names, figures, boundaries), stars (proper names, Bayer letters, Flamsteed numbers, magnitude limit), planets and Moon, ecliptic, deep sky by group with its own magnitude limit, equatorial and alt-az grids, cardinal points. Everything is remembered.
- **Find.** Search stars by proper name, Bayer or Flamsteed designation or HIP/HD/HR number; deep-sky objects by Messier, NGC, IC, common name or cross-identification; and the Sun, Moon and planets. Picking a result opens the Sky Area chart on it and shows its information.
- **Information panel.** Stars: names, designation, constellation, magnitude, colour index, spectral class, distance, proper motion, variable designation, catalogue numbers and J2000 coordinates. Deep sky: type, constellation, magnitude, surface brightness, apparent size, position angle, Hubble type, other names, notes and cross-identifications. Sun, Moon and planets: right ascension and declination, altitude and azimuth, rise and set, distance, light time, approximate magnitude, phase and elongation, computed on the device.
- **Modules.** A small `SkyModule` registry and a Settings → Modules list. The atlas is always the core; Tonight is the first module, switchable off. Modules live beside the atlas in a bottom bar; switching one off means its screen is never composed.
- **Credits** for the bundled data are in Settings.
### Changed
- Choosing an observing place moved out of Tonight into a shared control, and the atlas has its own place sheet with the same cities, "Use my location" and typed coordinates.
- The daily update check now belongs to the app shell rather than to the Tonight screen, so it still runs when Tonight is switched off.
### Fixed
- The pitch-black OLED switch is disabled (and explained) while the app is in a light theme, since it only applies in dark themes.
### Tests
- Unit tests for the chart projection (centre, round trip, RA wrap, pan angle, focal zoom, clamping, horizon dome) and for the J2000↔date precession against a PyEphem value; text-formatting tests for RA/Dec, distances, sizes, Bayer codes and catalogue titles; and a guard that the committed catalogue assets are present.

## [0.3.1]
### Note
- Appearance moves into Settings: Light, Dark or Auto (follow the system), plus a pitch-black OLED switch for when the app is dark.
### Added
- **Theme choice in Settings.** Light, Dark and Auto as pills; Auto follows the system's dark mode. A "Pitch-black background (OLED)" switch turns the dark theme's background and surfaces pure black so an OLED panel switches those pixels off. Both are remembered between launches.
- The Tonight screen and Settings now take their colours from the Material theme, so the whole screen follows the choice; the sky panel keeps its own night palette in every theme, being a chart of the night sky.
- A softer, paper-toned light palette: cream background, warm white cards, deep blue accents.

## [0.3.0]
### Note
- An updater joins the Tonight screen, and the chosen place shows its coordinates. Built together; 0.2.2 was prepared but not released.
### Added
- **The updater.** The gear beside "Tonight" opens Settings: a "Check for updates" switch (on by default), a manual "Check now", and the result. Once a day the app reads the small update.json committed to the repository (github's raw host, awake around the clock) and, when a newer build exists, offers a button that names the download host. Nothing about the device, the place or the sky is sent — only that one file is fetched. The download opens in the browser; the APK installs over the current build.
### Fixed
- **A chosen place shows its coordinates.** "My location" and typed places now carry their degrees on the selected chip itself — "My location · 41.90° N, 12.50° E" — and in the footer, so it is always visible where the sky is computed from. Cities keep their names alone.

## [0.2.1]
### Note
- The dome's crowded labels are readable now, and the observing place can be the phone's own position or typed coordinates — all optional.
### Fixed
- **Crowded sky labels no longer pile up.** When several bodies shared a patch of azimuth (the Sun and Mercury, the Moon with Saturn and Neptune) their names landed on top of one another. Labels now take lanes: first below its marker, the next above it, then higher still.
### Added
- **Use my location.** Tapping the button asks for location permission (never at launch) and takes the device's fix. Refusing it or getting no fix changes nothing: cities and coordinates remain.
- **Enter coordinates.** A small dialog for a name (optional) and latitude/longitude in decimal degrees, accepting a comma decimal mark. The chosen place is remembered between launches.
- Tests for the coordinate parser.

## [0.2.0]
### Note
- Phase 1: the astronomy core and the first face of the app. The Sun, Moon and planets are computed on the device, with rise and set, moon phase and astronomical twilight, and shown on a Tonight screen with a horizon dome and object cards. Tested against PyEphem reference values.
### Added
- The Phase 1 maths: Meeus solar coordinates, the lunar periodic tables, JPL Keplerian elements for the planets, the horizon projection with the Moon's parallax, moon phase, and rise/set by sampling and bisection.
- The Tonight screen: a gradient sky dome with the bodies above the horizon placed by azimuth and altitude, a drawn Moon disc for the phase, Sun and Moon cards with rise, set and astronomical darkness, and a planet list with altitude, direction and rise/set times. Five cities to pick from for now.
### Tests
- Kotlin unit tests for the maths: reference positions for the Sun, Moon and seven planets at four dates, horizon coordinates, lunar parallax, phase and illumination, rise/set times, and the Tonight snapshot.

## [0.1.0]
### Note
- Phase 0. The scaffolding of a new app: a signed build that installs and shows a hello screen. No atlas or modules yet — see PLAN.md.
