#!/usr/bin/env python3
"""Build Nightpage's Milky Way glow map from NASA's public star map.

Source: NASA/Goddard Space Flight Center Scientific Visualization Studio,
"Deep Star Maps 2020" (public domain), 1024x512 print frame:
  https://svs.gsfc.nasa.gov/vis/a000000/a004800/a004851/starmap_2020_4k_print.jpg

The map is median-filtered and blurred to remove point stars, leaving the
diffuse glow of the Milky Way and the Magellanic Clouds. It is resampled onto
a coarse equirectangular grid (RA 0..360 left to right, Dec +90 at the top),
background-subtracted, and written as a small JSON asset:

  {"cols": 72, "rows": 36, "values": [0..255, ...]}

At runtime the app turns each screen mesh vertex into a sky direction, looks
up this grid bilinearly and draws a smooth coloured mesh — no bitmap needed.

Run:  python3 tools/build_milkyway.py
"""

from __future__ import annotations

import json
import urllib.request
from pathlib import Path

from PIL import Image, ImageFilter, ImageStat

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
OUT = ROOT / "app" / "src" / "main" / "assets" / "milkyway.json"
SOURCE_URL = "https://svs.gsfc.nasa.gov/vis/a000000/a004800/a004851/starmap_2020_4k_print.jpg"
CACHE_NAME = "starmap_2020_4k_print.jpg"

COLS = 72
ROWS = 36
BACKGROUND = 0.050
PEAK = 0.430


def fetch() -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    target = CACHE / CACHE_NAME
    if not target.exists() or target.stat().st_size == 0:
        print("fetching NASA Deep Star Maps 2020 …", flush=True)
        req = urllib.request.Request(SOURCE_URL, headers={"User-Agent": "Nightpage-milkyway-builder"})
        with urllib.request.urlopen(req, timeout=120) as response:
            target.write_bytes(response.read())
    return target


def main() -> None:
    image = Image.open(fetch()).convert("RGB")
    width, height = image.size
    # Remove the point stars, keep the diffuse sky.
    diffuse = image.filter(ImageFilter.MedianFilter(5)).filter(ImageFilter.GaussianBlur(6))

    values: list[int] = []
    peak_cell = (0.0, 0.0, 0.0)
    for row in range(ROWS):
        for col in range(COLS):
            box = (
                int(col * width / COLS),
                int(row * height / ROWS),
                int((col + 1) * width / COLS),
                int((row + 1) * height / ROWS),
            )
            mean = ImageStat.Stat(diffuse.crop(box).convert("L")).mean[0] / 255.0
            if mean > peak_cell[0]:
                peak_cell = (
                    mean,
                    (col + 0.5) / COLS * 360.0,
                    90.0 - (row + 0.5) / ROWS * 180.0,
                )
            normalized = max(0.0, min(1.0, (mean - BACKGROUND) / (PEAK - BACKGROUND)))
            values.append(int(round(normalized * 255.0)))

    # Orientation sanity check: the brightest cell must be the galactic centre
    # in Sagittarius (RA ~266°, Dec ~-29°), not a corner of the map.
    assert 250.0 <= peak_cell[1] <= 285.0 and -40.0 <= peak_cell[2] <= -15.0, peak_cell

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(
        json.dumps({"cols": COLS, "rows": ROWS, "values": values}, separators=(",", ":")),
        encoding="utf-8",
    )
    nonzero = sum(1 for v in values if v > 8)
    print(f"grid: {COLS}×{ROWS}, {nonzero} cells above threshold")
    print(f"brightest cell: mean={peak_cell[0]:.3f} at RA {peak_cell[1]:.1f}°, Dec {peak_cell[2]:.1f}°")
    print(f"{OUT.relative_to(ROOT)}: {OUT.stat().st_size / 1024:.1f} kB")


if __name__ == "__main__":
    main()
