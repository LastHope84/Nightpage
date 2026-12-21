# Nightpage

A sky atlas and almanac for Android, in the spirit of the 1990s planetarium
programs: a sky you can browse, layers you can switch on and off, and an
information panel for anything you tap. Around that core, small optional modules
bring tonight's highlights, the ISS, the aurora, launches, near-Earth objects
and a daily picture.

Companion to **LivreCat**, not an extension of it: separate repository, separate
package and separate signing key, so the reader stays untouched.

The plan — the atlas, the catalogues, the module contract and the phases — is in
[PLAN.md](PLAN.md). The launcher icon drafts are in [`art/`](art/); the tiny mascot
is the logcat himself, a wood log with cat ears and whiskers.

<p align="center">
  <img src="art/logcat.png" width="140" alt="Logcat mascot: a wooden log with cat ears and whiskers">
</p>

## Status

**Stable release: 1.0.0** — Android 8.0 or later, arm64-v8a.

**The atlas and the almanac modules.** The core is the offline atlas: Horizon dome
and Sky Area chart, drag and zoom, layers, Find, an information panel with object
lore, a Messier catalogue browser and a zoomable Milky Way with constellation
artwork. Inside the Catalogue, Solar System and Lore open illustrated offline pages
for the planets and their satellites, constellations, deep sky, bright stars and
asterisms. The modules are Tonight (with an Aurora panel), ISS passes, Picture
(NASA EPIC and a NASA image gallery) and Events (Launches and Near Earth).

## Building

The build is the same shape as LivreCat's, and runs in GitHub Actions on every
push and tag:

```sh
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

`app/build.gradle.kts` reads the version from `version.properties`. A release
is prepared by changing that file; the CI workflow tags it, signs it with the
project keystore (kept in repository secrets, never in the source) and
publishes the APK. Experimental builds use a different applicationId and are
published as pre-releases:

- GitHub releases: <https://github.com/LastHope84/Nightpage/releases>
- Mirror: <https://rhealyn.clodhost.com/downloads/Nightpage-latest.apk>

## Licence

GNU General Public License, version 3 or later — see [LICENSE](LICENSE).
