#!/usr/bin/env python3
"""Build Nightpage's bundled sky catalogues.

Sources (downloaded into tools/.cache on first run; the cache is not committed):

  * OpenNGC — https://github.com/mattiaverga/OpenNGC (CC BY-SA 4.0)
      database_files/NGC.csv, database_files/addendum.csv
  * HYG database v3.6.1 — https://github.com/astronexus/HYG-Database (CC BY-SA 4.0)
      hyg/v3/hyg_v36_1.csv.gz
  * Constellation figures and IAU boundaries — d3-celestial
      https://github.com/Ofrohn/d3-celestial (BSD-3-Clause; derived from Stellarium)
      data/constellations.lines.json, data/constellations.bounds.json,
      data/constellations.json

Outputs, both committed so CI never needs the network:

  app/src/main/assets/nightpage.db        SQLite: stars, deepsky, search
  app/src/main/assets/constellations.json names, figures and boundaries

Run:  python3 tools/build_catalog.py
"""

from __future__ import annotations

import csv
import gzip
import io
import json
import os
import re
import sqlite3
import sys
import unicodedata
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CACHE = ROOT / "tools" / ".cache"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS / "nightpage.db"
CONSTELLATIONS_PATH = ASSETS / "constellations.json"

SOURCES = {
    "NGC.csv": "https://raw.githubusercontent.com/mattiaverga/OpenNGC/master/database_files/NGC.csv",
    "addendum.csv": "https://raw.githubusercontent.com/mattiaverga/OpenNGC/master/database_files/addendum.csv",
    "hyg_v36_1.csv.gz": "https://raw.githubusercontent.com/astronexus/HYG-Database/main/hyg/v3/hyg_v36_1.csv.gz",
    "constellations.lines.json": "https://raw.githubusercontent.com/Ofrohn/d3-celestial/master/data/constellations.lines.json",
    "constellations.bounds.json": "https://raw.githubusercontent.com/Ofrohn/d3-celestial/master/data/constellations.bounds.json",
    "constellations.json": "https://raw.githubusercontent.com/Ofrohn/d3-celestial/master/data/constellations.json",
}

# OpenNGC type codes. Duplicates, non-existent entries, foreground stars and
# novae are not deep-sky objects to draw, so they stay out of the atlas.
DEEP_SKY_TYPES = {
    "G", "GPair", "GTrpl", "GGroup", "OCl", "GCl", "PN", "Neb", "HII", "Cl+N",
    "*Ass", "RfN", "SNR", "EmN", "DrkN", "Other",
}

# HYG colour index and magnitude limits for the bundled stars: everything to
# magnitude 10.5, plus every named or Bayer star however faint.
STAR_MAG_LIMIT = 10.5

GREEK = {
    "Alp": ("α", "Alpha"), "Bet": ("β", "Beta"), "Gam": ("γ", "Gamma"),
    "Del": ("δ", "Delta"), "Eps": ("ε", "Epsilon"), "Zet": ("ζ", "Zeta"),
    "Eta": ("η", "Eta"), "The": ("θ", "Theta"), "Iot": ("ι", "Iota"),
    "Kap": ("κ", "Kappa"), "Lam": ("λ", "Lambda"), "Mu": ("μ", "Mu"),
    "Nu": ("ν", "Nu"), "Xi": ("ξ", "Xi"), "Omi": ("ο", "Omicron"),
    "Pi": ("π", "Pi"), "Rho": ("ρ", "Rho"), "Sig": ("σ", "Sigma"),
    "Tau": ("τ", "Tau"), "Ups": ("υ", "Upsilon"), "Phi": ("φ", "Phi"),
    "Chi": ("χ", "Chi"), "Psi": ("ψ", "Psi"), "Ome": ("ω", "Omega"),
}
SUPERSCRIPT = {"1": "¹", "2": "²", "3": "³", "4": "⁴", "5": "⁵", "6": "⁶",
               "7": "⁷", "8": "⁸", "9": "⁹"}


def fetch(name: str) -> Path:
    CACHE.mkdir(parents=True, exist_ok=True)
    target = CACHE / name
    if not target.exists() or target.stat().st_size == 0:
        print(f"fetching {name} …", flush=True)
        req = urllib.request.Request(SOURCES[name], headers={"User-Agent": "Nightpage-catalog-builder"})
        with urllib.request.urlopen(req, timeout=120) as response:
            target.write_bytes(response.read())
    return target


def norm(text: str) -> str:
    """Search key: lowercase, accents folded, spaces and punctuation removed."""
    folded = unicodedata.normalize("NFKD", text)
    folded = "".join(ch for ch in folded if not unicodedata.combining(ch))
    return "".join(ch for ch in folded.lower() if ch.isalnum())


def bayer_parts(raw: str) -> tuple[str, str] | None:
    """HYG bayer code ("Alp", "Alp-1") -> (symbol, greek name)."""
    if not raw:
        return None
    base, _, suffix = raw.partition("-")
    if base not in GREEK:
        return None
    symbol, name = GREEK[base]
    if suffix:
        sup = "".join(SUPERSCRIPT.get(ch, ch) for ch in suffix)
        return symbol + sup, name + " " + suffix
    return symbol, name


def parse_ra_dec(ra_text: str, dec_text: str) -> tuple[float, float] | None:
    try:
        rh, rm, rs = ra_text.strip().split(":")
        rh, rm, rs = float(rh), float(rm), float(rs)
        ra = (rh + rm / 60.0 + rs / 3600.0) * 15.0
        sign = -1.0 if dec_text.strip().startswith("-") else 1.0
        dd, dm, ds = dec_text.strip().lstrip("+-").split(":")
        dec = sign * (float(dd) + float(dm) / 60.0 + float(ds) / 3600.0)
        if not (-90.0 <= dec <= 90.0):
            return None
        return ra % 360.0, dec
    except (ValueError, AttributeError):
        return None


def number(text: str) -> float | None:
    text = (text or "").strip()
    if not text:
        return None
    try:
        return float(text)
    except ValueError:
        return None


def integer(text: str) -> int | None:
    text = (text or "").strip()
    if not text:
        return None
    try:
        return int(text)
    except ValueError:
        return None


def create_schema(conn: sqlite3.Connection) -> None:
    conn.executescript(
        """
        CREATE TABLE stars (
            id INTEGER PRIMARY KEY,
            ra REAL NOT NULL,
            dec REAL NOT NULL,
            mag REAL NOT NULL,
            name TEXT NOT NULL DEFAULT '',
            bayer TEXT NOT NULL DEFAULT '',
            flam INTEGER,
            con TEXT NOT NULL DEFAULT '',
            spec TEXT NOT NULL DEFAULT '',
            ci REAL,
            dist REAL,
            hip INTEGER,
            hd INTEGER,
            hr INTEGER,
            pmra REAL,
            pmdec REAL,
            var TEXT NOT NULL DEFAULT ''
        );
        CREATE TABLE deepsky (
            id INTEGER PRIMARY KEY,
            name TEXT NOT NULL,
            type TEXT NOT NULL,
            ra REAL NOT NULL,
            dec REAL NOT NULL,
            con TEXT NOT NULL DEFAULT '',
            maj REAL,
            min REAL,
            posang REAL,
            bmag REAL,
            vmag REAL,
            surfbr REAL,
            hubble TEXT NOT NULL DEFAULT '',
            messier INTEGER,
            common TEXT NOT NULL DEFAULT '',
            identifiers TEXT NOT NULL DEFAULT '',
            notes TEXT NOT NULL DEFAULT ''
        );
        CREATE TABLE search (
            term TEXT NOT NULL,
            kind TEXT NOT NULL,
            ref INTEGER NOT NULL,
            label TEXT NOT NULL,
            sub TEXT NOT NULL DEFAULT '',
            rank INTEGER NOT NULL DEFAULT 3
        );
        """
    )


def create_indexes(conn: sqlite3.Connection) -> None:
    conn.executescript(
        """
        CREATE INDEX idx_stars_pos ON stars(ra, dec);
        CREATE INDEX idx_deepsky_pos ON deepsky(ra, dec);
        CREATE INDEX idx_search_term ON search(term);
        """
    )


def constellation_names() -> dict[str, dict[str, str]]:
    with open(fetch("constellations.json"), encoding="utf-8") as fh:
        data = json.load(fh)
    return {
        feature["id"]: {
            "name": feature["properties"].get("name", feature["id"]),
            "gen": feature["properties"].get("gen", feature["properties"].get("name", feature["id"])),
            "rank": feature["properties"].get("rank", "3"),
        }
        for feature in data["features"]
    }


def build_stars(conn: sqlite3.Connection, conn_names: dict[str, dict[str, str]]) -> int:
    with gzip.open(fetch("hyg_v36_1.csv.gz"), "rt", encoding="utf-8", newline="") as fh:
        rows = csv.DictReader(fh)
        count = 0
        for row in rows:
            if row["proper"] == "Sol":
                continue
            try:
                mag = float(row["mag"])
                ra = float(row["ra"]) * 15.0
                dec = float(row["dec"])
            except (TypeError, ValueError):
                continue
            if not (-90.0 <= dec <= 90.0):
                continue
            if mag > STAR_MAG_LIMIT and not row["proper"] and not row["bayer"]:
                continue
            dist = number(row["dist"])
            if dist is not None and dist >= 100_000.0:
                dist = None
            star_id = int(row["id"])
            con = row["con"].strip()
            name = row["proper"].strip()
            bayer = row["bayer"].strip()
            flam = integer(row["flam"])
            conn.execute(
                "INSERT INTO stars VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                (
                    star_id, ra, dec, mag, name, bayer, flam, con,
                    row["spect"].strip(), number(row["ci"]), dist,
                    integer(row["hip"]), integer(row["hd"]), integer(row["hr"]),
                    number(row["pmra"]), number(row["pmdec"]), row["var"].strip(),
                ),
            )
            count += 1

            # Search terms for the stars worth finding by name. Catalogue
            # numbers (HIP/HD/HR) are answered straight from the stars table.
            constellation = conn_names.get(con, {})
            con_name = constellation.get("name", con)
            con_gen = constellation.get("gen", con_name)
            label = name
            if bayer:
                parts = bayer_parts(bayer)
                if parts:
                    symbol, greek = parts
                    bayer_display = f"{symbol} {con}"
                    bayer_full = f"{greek} {con_gen}"
                    if not label:
                        label = bayer_display
                    conn.execute(
                        "INSERT INTO search VALUES (?,?,?,?,?,?)",
                        (norm(bayer_display), "star", star_id, label, f"{con_name}", 1),
                    )
                    conn.execute(
                        "INSERT INTO search VALUES (?,?,?,?,?,?)",
                        (norm(bayer_full), "star", star_id, label, f"{con_name}", 1),
                    )
                    conn.execute(
                        "INSERT INTO search VALUES (?,?,?,?,?,?)",
                        (norm(bayer + " " + con), "star", star_id, label, f"{con_name}", 2),
                    )
            if flam is not None:
                flam_display = f"{flam} {con}"
                flam_full = f"{flam} {con_gen}"
                if not label:
                    label = flam_display
                conn.execute(
                    "INSERT INTO search VALUES (?,?,?,?,?,?)",
                    (norm(flam_display), "star", star_id, label, f"{con_name}", 2),
                )
                conn.execute(
                    "INSERT INTO search VALUES (?,?,?,?,?,?)",
                    (norm(flam_full), "star", star_id, label, f"{con_name}", 2),
                )
            if name:
                conn.execute(
                    "INSERT INTO search VALUES (?,?,?,?,?,?)",
                    (norm(name), "star", star_id, name, f"{con_name}", 0),
                )
    return count


def deep_sky_display_name(raw_name: str) -> str:
    raw_name = raw_name.strip()
    match = re.match(r"^(NGC|IC)0*(\d+)(.*)$", raw_name)
    if match:
        return f"{match.group(1)} {match.group(2)}{match.group(3)}".strip()
    return raw_name


def build_deep_sky(conn: sqlite3.Connection, conn_names: dict[str, dict[str, str]]) -> int:
    rows: list[dict[str, str]] = []
    for filename in ("NGC.csv", "addendum.csv"):
        with open(fetch(filename), encoding="utf-8-sig", newline="") as fh:
            reader = csv.DictReader(fh, delimiter=";")
            if filename == "addendum.csv":
                # The addendum has one more field in its header than some rows
                # carry; pad short rows.
                width = len(reader.fieldnames)
                for row in reader:
                    if None in row:
                        extra = row.pop(None)
                        if extra and len(extra) == 1:
                            row[reader.fieldnames[-1]] = extra[0]
                    rows.append(row)
            else:
                rows.extend(reader)

    # Messier 40 is Winnecke 4, a double star OpenNGC does not carry (its
    # double-star entries are not part of the atlas's deep-sky types). Added
    # by hand so the Messier catalogue in the app has all 110 objects.
    rows.append({
        "Name": "Winnecke 4",
        "Type": "**",
        "RA": "12:22:12.4",
        "Dec": "+58:04:58",
        "Const": "UMa",
        "MajAx": "0.85",
        "MinAx": "",
        "PosAng": "",
        "B-Mag": "9.3",
        "V-Mag": "8.4",
        "SurfBr": "",
        "Hubble": "",
        "M": "40",
        "Common names": "Winnecke 4",
        "Identifiers": "",
        "NED notes": "Double star; Messier took it for a nebula.",
        "OpenNGC notes": "",
    })

    count = 0
    for row in rows:
        obj_type = (row.get("Type") or "").strip()
        raw_name = (row.get("Name") or "").strip()
        if obj_type not in DEEP_SKY_TYPES and raw_name != "Winnecke 4":
            continue
        coords = parse_ra_dec(row.get("RA") or "", row.get("Dec") or "")
        if coords is None:
            continue
        ra, dec = coords
        name = deep_sky_display_name(raw_name)
        con = (row.get("Const") or "").strip()
        messier = integer(row.get("M") or "")
        # OpenNGC leaves M102 unassigned ("This may be M102" on NGC 5866). The
        # atlas follows the common identification: M102 is NGC 5866.
        if raw_name == "NGC5866" and messier is None:
            messier = 102
        common = (row.get("Common names") or "").strip()
        notes = "; ".join(
            part.strip() for part in (row.get("NED notes") or "", row.get("OpenNGC notes") or "")
            if part and part.strip()
        )
        if len(notes) > 400:
            notes = notes[:397].rstrip() + "…"
        identifiers = (row.get("Identifiers") or "").strip()
        if len(identifiers) > 300:
            identifiers = identifiers[:297].rstrip() + "…"

        deep_id = count + 1
        conn.execute(
            "INSERT INTO deepsky VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            (
                deep_id, name, obj_type, ra, dec, con,
                number(row.get("MajAx") or ""), number(row.get("MinAx") or ""),
                number(row.get("PosAng") or ""), number(row.get("B-Mag") or ""),
                number(row.get("V-Mag") or ""), number(row.get("SurfBr") or ""),
                (row.get("Hubble") or "").strip(), messier, common,
                identifiers, notes,
            ),
        )
        count += 1

        constellation = conn_names.get(con, {})
        con_name = constellation.get("name", con)
        first_common = common.split(",")[0].strip() if common else ""
        if messier is not None:
            label = f"M {messier}"
            if name != label:
                label = f"M {messier} · {name}"
        elif first_common:
            label = first_common
        else:
            label = name
        sub = f"{con_name}" if con_name else ""
        terms: list[tuple[str, int]] = []
        if messier is not None:
            terms.append((f"m{messier}", 0))
            terms.append((f"messier{messier}", 0))
        terms.append((norm(name), 0))
        if raw_name != name:
            terms.append((norm(raw_name), 1))
        if common:
            for common_name in common.split(","):
                common_name = common_name.strip()
                if not common_name:
                    continue
                terms.append((norm(common_name), 0))
                for word in common_name.split():
                    if len(word) >= 4:
                        terms.append((norm(word), 2))
        # Cross-identifications that are usually searched by name: UGC/PGC/MCG
        # and a few catalogues. Keep it to the first handful to bound the index.
        for ident in identifiers.split(","):
            ident = ident.strip()
            prefix = ident.split(" ")[0] if ident else ""
            if prefix in {"UGC", "PGC", "MCG", "ESO", "Ced", "Sh2", "Barnard", "LDN", "LBN"}:
                terms.append((norm(ident), 3))
        seen: set[str] = set()
        for term, rank in terms:
            if not term or term in seen:
                continue
            seen.add(term)
            conn.execute(
                "INSERT INTO search VALUES (?,?,?,?,?,?)",
                (term, "deepsky", deep_id, label, sub, rank),
            )
    return count


def build_constellations() -> int:
    names = constellation_names()
    with open(fetch("constellations.lines.json"), encoding="utf-8") as fh:
        lines_data = json.load(fh)
    with open(fetch("constellations.bounds.json"), encoding="utf-8") as fh:
        bounds_data = json.load(fh)

    def fix_ra(ra: float) -> float:
        return round(ra % 360.0, 4)

    lines_by_id = {}
    for feature in lines_data["features"]:
        segments = []
        for line in feature["geometry"]["coordinates"]:
            segments.append([[fix_ra(point[0]), round(point[1], 4)] for point in line])
        lines_by_id[feature["id"]] = segments

    bounds_by_id = {}
    for feature in bounds_data["features"]:
        rings = []
        for ring in feature["geometry"]["coordinates"]:
            rings.append([[fix_ra(point[0]), round(point[1], 4)] for point in ring])
        bounds_by_id[feature["id"]] = rings

    result = []
    for abbr in sorted(names):
        info = names[abbr]
        result.append({
            "abbr": abbr,
            "name": info["name"],
            "genitive": info["gen"],
            "rank": int(info.get("rank", "3")),
            "lines": lines_by_id.get(abbr, []),
            "bounds": bounds_by_id.get(abbr, []),
        })
    CONSTELLATIONS_PATH.parent.mkdir(parents=True, exist_ok=True)
    CONSTELLATIONS_PATH.write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    return len(result)


def main() -> None:
    ASSETS.mkdir(parents=True, exist_ok=True)
    names = constellation_names()

    if DB_PATH.exists():
        DB_PATH.unlink()
    conn = sqlite3.connect(DB_PATH)
    create_schema(conn)
    stars = build_stars(conn, names)
    deep = build_deep_sky(conn, names)
    create_indexes(conn)
    conn.execute("VACUUM")
    search_rows = conn.execute("SELECT COUNT(*) FROM search").fetchone()[0]
    conn.close()

    constellations = build_constellations()
    print(f"stars: {stars}")
    print(f"deep-sky: {deep}")
    print(f"search rows: {search_rows}")
    print(f"constellations: {constellations}")
    print(f"{DB_PATH.relative_to(ROOT)}: {DB_PATH.stat().st_size / 1024 / 1024:.2f} MB")
    print(f"{CONSTELLATIONS_PATH.relative_to(ROOT)}: {CONSTELLATIONS_PATH.stat().st_size / 1024:.1f} kB")

    # Sanity checks that must hold for the atlas to be usable offline.
    conn = sqlite3.connect(DB_PATH)
    assert conn.execute("SELECT COUNT(*) FROM stars WHERE name='Polaris'").fetchone()[0] == 1
    assert conn.execute("SELECT COUNT(*) FROM deepsky WHERE messier=31").fetchone()[0] == 1
    assert conn.execute("SELECT COUNT(*) FROM deepsky WHERE messier IS NOT NULL").fetchone()[0] == 110
    assert conn.execute("SELECT COUNT(*) FROM deepsky WHERE messier=40").fetchone()[0] == 1
    assert conn.execute(
        "SELECT COUNT(*) FROM deepsky WHERE messier=102 AND name='NGC 5866'"
    ).fetchone()[0] == 1
    assert conn.execute(
        "SELECT COUNT(*) FROM search WHERE term='m40' AND kind='deepsky'"
    ).fetchone()[0] == 1
    assert conn.execute("SELECT COUNT(*) FROM search WHERE term='m31' AND kind='deepsky'").fetchone()[0] == 1
    # Polaris (HIP 11767): RA 2h31m49s = 37.95°, Dec +89.26°.
    ra, dec, mag = conn.execute(
        "SELECT ra, dec, mag FROM stars WHERE name='Polaris'"
    ).fetchone()
    assert abs(ra - 37.954) < 0.05 and abs(dec - 89.264) < 0.05 and mag < 2.1, (ra, dec, mag)
    # M31 (NGC 224): RA 00h42m44s = 10.685°, Dec +41.269°.
    ra, dec = conn.execute("SELECT ra, dec FROM deepsky WHERE messier=31").fetchone()
    assert abs(ra - 10.685) < 0.01 and abs(dec - 41.269) < 0.01, (ra, dec)
    conn.close()


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:  # pragma: no cover - build script
        print(f"build_catalog failed: {exc}", file=sys.stderr)
        raise
