#!/usr/bin/env python3
"""Build Nightpage's illustrated Guide pictures.

Each Guide page uses the lead picture of its Wikipedia article (usually NASA,
ESA or amateur astronomy images hosted on Wikimedia Commons). The script
fetches a 900-pixel version, converts it to a small WebP and records the
author, licence and source URL, which the app shows under the picture and in
the Guide's credits.

Outputs (committed, so CI never needs the network):
  app/src/main/assets/guide/<key>.webp
  app/src/main/assets/guide_images.json

Run:  python3 tools/build_guide_images.py [--refresh] [key ...]
"""

from __future__ import annotations

import html
import io
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
GUIDE_DIR = ASSETS / "guide"
INDEX_PATH = ASSETS / "guide_images.json"
UA = "NightpageGuideBuilder/1.0 (https://github.com/LastHope84/Nightpage)"

# key -> Wikipedia article whose lead image illustrates the page
ARTICLES: dict[str, str] = {
    "sun": "Sun",
    "mercury": "Mercury (planet)",
    "venus": "Venus",
    "earth": "The Blue Marble",
    "moon": "Moon",
    "mars": "Mars",
    "jupiter": "Jupiter",
    "saturn": "Saturn",
    "uranus": "Uranus",
    "neptune": "Neptune",
    "pluto": "Pluto",
    "phobos": "Phobos (moon)",
    "deimos": "Deimos (moon)",
    "io": "Io (moon)",
    "europa": "Europa (moon)",
    "ganymede": "Ganymede (moon)",
    "callisto": "Callisto (moon)",
    "titan": "Titan (moon)",
    "enceladus": "Enceladus",
    "mimas": "Mimas (moon)",
    "rhea": "Rhea (moon)",
    "iapetus": "Iapetus (moon)",
    "titania": "Titania (moon)",
    "oberon": "Oberon (moon)",
    "miranda": "Miranda (moon)",
    "triton": "Triton (moon)",
    "proteus": "Proteus (moon)",
    "charon": "Charon (moon)",
    "m1": "Crab Nebula",
    "m8": "Lagoon Nebula",
    "m13": "Messier 13",
    "m16": "Eagle Nebula",
    "m17": "Omega Nebula",
    "m20": "Trifid Nebula",
    "m27": "Dumbbell Nebula",
    "m31": "Andromeda Galaxy",
    "m33": "Triangulum Galaxy",
    "m42": "Orion Nebula",
    "m45": "Pleiades",
    "m51": "Whirlpool Galaxy",
    "m57": "Ring Nebula",
    "m63": "Sunflower Galaxy",
    "m64": "Black Eye Galaxy",
    "m81": "Messier 81",
    "m82": "Messier 82",
    "m83": "Messier 83",
    "m87": "Messier 87",
    "m101": "Pinwheel Galaxy",
    "m104": "Sombrero Galaxy",
}

ALLOWED_LICENSE_PREFIXES = ("public domain", "pd", "cc0", "cc by", "cc-by", "cc by-sa", "cc-by-sa")


def strip_html(value: str) -> str:
    text = re.sub(r"<[^>]+>", " ", value or "")
    text = html.unescape(text)
    return " ".join(text.split())


def fetch_json(url: str) -> dict:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    return json.loads(urllib.request.urlopen(req, timeout=30).read())


def summary_image(article: str) -> tuple[str, str]:
    """Return (original image URL, image filename) of an article's lead image."""
    url = "https://en.wikipedia.org/api/rest_v1/page/summary/" + urllib.parse.quote(article)
    data = fetch_json(url)
    image_url = (data.get("originalimage") or {}).get("source") or (data.get("thumbnail") or {}).get("source")
    if not image_url:
        raise RuntimeError("article has no image")
    filename = urllib.parse.unquote(urllib.parse.urlparse(image_url).path.split("/")[-1])
    filename = re.sub(r"^\d+px-", "", filename)
    return image_url, filename


def commons_metadata(filename: str) -> dict:
    url = "https://commons.wikimedia.org/w/api.php?" + urllib.parse.urlencode({
        "action": "query",
        "titles": "File:" + filename,
        "prop": "imageinfo",
        "iiprop": "url|extmetadata",
        "iiurlwidth": "900",
        "format": "json",
    })
    data = fetch_json(url)
    pages = data.get("query", {}).get("pages", {})
    for page in pages.values():
        infos = page.get("imageinfo") or []
        if not infos:
            continue
        info = infos[0]
        meta = info.get("extmetadata") or {}
        return {
            "thumburl": info.get("thumburl") or info.get("url"),
            "source": info.get("descriptionurl") or "",
            "license": strip_html((meta.get("LicenseShortName") or {}).get("value", "")),
            "artist": strip_html((meta.get("Artist") or {}).get("value", "")),
            "credit": strip_html((meta.get("Credit") or {}).get("value", "")),
            "description": strip_html((meta.get("ImageDescription") or {}).get("value", "")),
        }
    raise RuntimeError("file not found on Commons: " + filename)


def download(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    return urllib.request.urlopen(req, timeout=60).read()


def main() -> None:
    refresh = "--refresh" in sys.argv
    only = [a for a in sys.argv[1:] if not a.startswith("--")]
    GUIDE_DIR.mkdir(parents=True, exist_ok=True)
    existing: dict = {}
    if INDEX_PATH.exists():
        existing = json.loads(INDEX_PATH.read_text(encoding="utf-8")).get("items", {})

    items: dict[str, dict] = {}
    failed: list[str] = []
    for key, article in ARTICLES.items():
        if only and key not in only:
            if key in existing:
                items[key] = existing[key]
            continue
        if not refresh and key in existing and (GUIDE_DIR / existing[key]["file"]).exists():
            items[key] = existing[key]
            continue
        try:
            original_url, filename = summary_image(article)
            meta = commons_metadata(filename)
            license_name = meta["license"]
            lower = license_name.lower()
            if not any(lower.startswith(p) for p in ALLOWED_LICENSE_PREFIXES):
                raise RuntimeError(f"licence not accepted: {license_name or 'unknown'}")
            thumb_url = meta.get("thumburl") or original_url
            raw = download(thumb_url)
            image = Image.open(io.BytesIO(raw))
            image.load()
            if image.width < 250 or image.height < 180:
                raise RuntimeError(f"image too small ({image.width}x{image.height})")
            image = image.convert("RGB")
            max_side = 1000
            if max(image.size) > max_side:
                scale = max_side / max(image.size)
                image = image.resize(
                    (max(1, round(image.width * scale)), max(1, round(image.height * scale))),
                    Image.LANCZOS,
                )
            out_path = GUIDE_DIR / f"{key}.webp"
            image.save(out_path, "WEBP", quality=80, method=6)
            credit_parts = [p for p in [meta["artist"], meta["credit"]] if p]
            credit = " / ".join(dict.fromkeys(credit_parts)) or "Wikimedia Commons"
            if len(credit) > 140:
                credit = credit[:137].rstrip() + "…"
            entry = {
                "file": out_path.name,
                "title": filename,
                "credit": credit,
                "license": license_name or "see source",
                "source": meta["source"],
            }
            items[key] = entry
            print(f"{key}: {filename} [{entry['license']}] {out_path.stat().st_size // 1024} kB")
            time.sleep(0.2)
        except Exception as exc:
            print(f"{key}: FAILED {exc}", file=sys.stderr)
            failed.append(key)
            if key in existing:
                items[key] = existing[key]

    INDEX_PATH.write_text(
        json.dumps({"items": items}, ensure_ascii=False, indent=1), encoding="utf-8"
    )
    total_kb = sum((GUIDE_DIR / item["file"]).stat().st_size for item in items.values()
                   if (GUIDE_DIR / item["file"]).exists()) // 1024
    print(f"images: {len(items)}, {total_kb} kB on disk, {INDEX_PATH.stat().st_size // 1024} kB index")
    if failed:
        print(f"failed: {', '.join(failed)}")
        sys.exit(1)


if __name__ == "__main__":
    main()
