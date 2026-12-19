#!/usr/bin/env python3
"""Build Nightpage's constellation artwork from Stellarium's sky culture.

Source: Stellarium's "modern" sky culture, illustrations:
  https://github.com/stellarium/stellarium/tree/master/skycultures/modern
  index.json + illustrations/*.png  (85 of the 88 constellations)
License (per description.md): illustrations under the Free Art License;
text and data CC BY-SA 4.0. Authors: Stellarium's team. Credit is shown in
Settings and in app/src/main/assets/art/CREDITS.txt.

Each PNG is greyscale line art on black. It is converted here to a small
tinted transparent WebP (alpha from luminance) and paired with the three
star anchors Stellarium gives, resolved to J2000 RA/Dec from the bundled
HYG star database, so the app can place the drawing on the sky with an
affine transform.

Outputs:
  app/src/main/assets/art/<Abbr>.webp
  app/src/main/assets/constellation_art.json
  app/src/main/assets/art/CREDITS.txt

Run:  python3 tools/build_constellation_art.py
"""

from __future__ import annotations

import json
import math
import sqlite3
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
ART_CACHE = CACHE / "stellarium_art"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
OUT_DIR = ASSETS / "art"
OUT_JSON = ASSETS / "constellation_art.json"
DB = ASSETS / "nightpage.db"

INDEX_URL = "https://raw.githubusercontent.com/stellarium/stellarium/master/skycultures/modern/index.json"
ART_BASE = "https://raw.githubusercontent.com/stellarium/stellarium/master/skycultures/modern/"

TINT = (232, 221, 196)


def fetch(url: str, target: Path) -> Path:
    target.parent.mkdir(parents=True, exist_ok=True)
    if not target.exists() or target.stat().st_size == 0:
        req = urllib.request.Request(url, headers={"User-Agent": "Nightpage-art-builder"})
        with urllib.request.urlopen(req, timeout=120) as response:
            target.write_bytes(response.read())
    return target


def main() -> None:
    index_path = fetch(INDEX_URL, CACHE / "stellarium_modern_index.json")
    index = json.loads(index_path.read_text(encoding="utf-8"))

    conn = sqlite3.connect(DB)
    hip_to_radec: dict[int, tuple[float, float]] = {}
    for hip, ra, dec in conn.execute("SELECT hip, ra, dec FROM stars WHERE hip IS NOT NULL"):
        hip_to_radec[int(hip)] = (float(ra), float(dec))
    conn.close()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    entries = []
    total_bytes = 0
    for constellation in index["constellations"]:
        image = constellation.get("image")
        if not image:
            continue
        abbr = constellation["id"].split()[-1]
        file_remote = image["file"]
        basename = file_remote.split("/")[-1]
        cached = fetch(ART_BASE + file_remote, ART_CACHE / basename)

        anchors = []
        for anchor in image["anchors"]:
            hip = int(anchor["hip"])
            if hip not in hip_to_radec:
                raise SystemExit(f"anchor HIP {hip} for {abbr} missing from HYG database")
            ra, dec = hip_to_radec[hip]
            pos = anchor["pos"]
            anchors.append([float(pos[0]), float(pos[1]), round(ra, 5), round(dec, 5)])
        if len(anchors) < 3:
            continue

        source = Image.open(cached).convert("L")
        max_lum = max(1, source.getextrema()[1])
        alpha = Image.new("L", source.size)
        src_px = source.load()
        dst_px = alpha.load()
        for y in range(source.size[1]):
            for x in range(source.size[0]):
                value = src_px[x, y] / max_lum
                dst_px[x, y] = int(min(1.0, value ** 0.9) * 245.0)
        rgba = Image.new("RGBA", source.size, (TINT[0], TINT[1], TINT[2], 0))
        rgba.putalpha(alpha)
        out_file = OUT_DIR / f"{abbr}.webp"
        rgba.save(out_file, "WEBP", quality=82, method=4)
        total_bytes += out_file.stat().st_size

        entries.append({
            "abbr": abbr,
            "file": f"art/{abbr}.webp",
            "width": source.size[0],
            "height": source.size[1],
            "anchors": anchors,
        })

    entries.sort(key=lambda e: e["abbr"])
    OUT_JSON.write_text(json.dumps(entries, separators=(",", ":")), encoding="utf-8")

    (OUT_DIR / "CREDITS.txt").write_text(
        "Constellation illustrations in this folder are from the 'modern' sky culture of\n"
        "Stellarium (https://stellarium.org/), by Stellarium's team.\n"
        "License: Free Art License (https://artlibre.org/licence/lal/en/)\n"
        "Source: https://github.com/stellarium/stellarium/tree/master/skycultures/modern\n"
        "Converted to tinted transparent WebP for Nightpage by tools/build_constellation_art.py.\n",
        encoding="utf-8",
    )

    assert len(entries) == 85, len(entries)
    assert any(e["abbr"] == "Ori" for e in entries)
    print(f"artwork: {len(entries)} constellations")
    print(f"webp total: {total_bytes / 1024:.0f} kB")
    print(f"{OUT_JSON.relative_to(ROOT)}: {OUT_JSON.stat().st_size / 1024:.1f} kB")


if __name__ == "__main__":
    main()
