# Changelog

Notable changes to Nightpage, newest first. Versions follow `versionName` in
`version.properties`; stable releases are also tagged `vX.Y.Z` on GitHub.

## [0.2.2]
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
