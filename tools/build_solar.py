#!/usr/bin/env python3
"""Build Nightpage's bundled Solar System guide data.

Facts and moon notes are written for Nightpage from public-domain NASA fact
sheets and well-known astronomy. The "about" paragraph for the Sun, Moon and
planets is taken from lore.json so there is one copy of it.

Output: app/src/main/assets/solarsystem.json
Run:    python3 tools/build_solar.py
"""

from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
LORE_PATH = ASSETS / "lore.json"
OUT_PATH = ASSETS / "solarsystem.json"


def moon(name: str, diameter: str, distance: str, period: str, text: str) -> dict:
    return {
        "name": name,
        "imageKey": name.lower(),
        "facts": [
            ["Diameter", diameter],
            ["Distance from planet", distance],
            ["Orbital period", period],
        ],
        "text": text,
    }


def main() -> None:
    lore = json.loads(LORE_PATH.read_text(encoding="utf-8"))
    solar_text = {item["name"]: item["text"] for item in lore["solar"]}

    bodies = [
        {
            "id": "sun",
            "name": "Sun",
            "kind": "Star",
            "subtitle": "The star at the centre of the Solar System",
            "imageKey": "sun",
            "facts": [
                ["Type", "G2V yellow dwarf"],
                ["Diameter", "1,392,700 km (109 Earths)"],
                ["Mass", "333,000 Earths"],
                ["Surface temperature", "about 5,500 °C"],
                ["Core temperature", "about 15 million °C"],
                ["Distance from Earth", "about 149.6 million km (1 au)"],
                ["Age", "about 4.6 billion years"],
            ],
            "text": solar_text["Sun"],
            "moons": [],
        },
        {
            "id": "mercury",
            "name": "Mercury",
            "kind": "Planet",
            "subtitle": "The swift innermost planet",
            "imageKey": "mercury",
            "facts": [
                ["Diameter", "4,879 km"],
                ["Mass", "0.055 Earths"],
                ["Distance from Sun", "57.9 million km (0.39 au)"],
                ["Year", "88 Earth days"],
                ["Rotation", "58.6 Earth days"],
                ["Temperature", "−173 °C to 427 °C"],
                ["Known moons", "0"],
            ],
            "text": solar_text["Mercury"],
            "moons": [],
        },
        {
            "id": "venus",
            "name": "Venus",
            "kind": "Planet",
            "subtitle": "The cloudy evening and morning star",
            "imageKey": "venus",
            "facts": [
                ["Diameter", "12,104 km"],
                ["Mass", "0.815 Earths"],
                ["Distance from Sun", "108.2 million km (0.72 au)"],
                ["Year", "224.7 Earth days"],
                ["Rotation", "243 Earth days, retrograde"],
                ["Temperature", "about 465 °C at the surface"],
                ["Known moons", "0"],
            ],
            "text": solar_text["Venus"],
            "moons": [],
        },
        {
            "id": "earth",
            "name": "Earth",
            "kind": "Planet",
            "subtitle": "Our home world",
            "imageKey": "earth",
            "facts": [
                ["Diameter", "12,742 km"],
                ["Mass", "5.97 × 10²⁴ kg"],
                ["Distance from Sun", "149.6 million km (1 au)"],
                ["Year", "365.25 days"],
                ["Rotation", "23 h 56 min"],
                ["Average temperature", "about 15 °C"],
                ["Known moons", "1"],
            ],
            "text": "The only world known to carry life, Earth is a rocky planet with liquid water on its surface and a protective magnetic field. Its axis is tilted about 23.4°, which gives the year its seasons. From the sky it is the place every chart in Nightpage is drawn for.",
            "moons": [
                moon(
                    "Moon",
                    "3,475 km",
                    "384,400 km",
                    "27.3 days",
                    "Earth's only natural satellite, probably formed from debris of a giant impact early in Earth's history. It stabilises Earth's tilt and keeps one face toward us.",
                )
            ],
        },
        {
            "id": "moon",
            "name": "Moon",
            "kind": "Moon",
            "subtitle": "Earth's constant companion",
            "imageKey": "moon",
            "facts": [
                ["Diameter", "3,475 km"],
                ["Distance from Earth", "about 384,400 km"],
                ["Orbital period", "27.3 days"],
                ["Surface gravity", "about 1/6 of Earth's"],
                ["Temperature", "−173 °C to 127 °C"],
                ["Orbits", "Earth"],
            ],
            "text": solar_text["Moon"],
            "moons": [],
        },
        {
            "id": "mars",
            "name": "Mars",
            "kind": "Planet",
            "subtitle": "The red planet",
            "imageKey": "mars",
            "facts": [
                ["Diameter", "6,779 km"],
                ["Mass", "0.107 Earths"],
                ["Distance from Sun", "227.9 million km (1.52 au)"],
                ["Year", "687 Earth days"],
                ["Rotation", "24 h 37 min"],
                ["Average temperature", "about −63 °C"],
                ["Known moons", "2"],
            ],
            "text": solar_text["Mars"],
            "moons": [
                moon(
                    "Phobos",
                    "22.2 km",
                    "9,376 km",
                    "7 h 39 min",
                    "A small, dark, potato-shaped moon that orbits closer to its planet than any other moon in the Solar System. It is slowly spiralling inward and will one day break up or strike Mars.",
                ),
                moon(
                    "Deimos",
                    "12.4 km",
                    "23,460 km",
                    "30.3 hours",
                    "The smaller and farther of Mars's two moons, likely a captured asteroid. From the surface of Mars it would look like a bright star moving slowly across the sky.",
                ),
            ],
        },
        {
            "id": "jupiter",
            "name": "Jupiter",
            "kind": "Planet",
            "subtitle": "The giant of the planets",
            "imageKey": "jupiter",
            "facts": [
                ["Diameter", "139,820 km"],
                ["Mass", "317.8 Earths"],
                ["Distance from Sun", "778.5 million km (5.20 au)"],
                ["Year", "11.86 Earth years"],
                ["Rotation", "9 h 56 min"],
                ["Cloud-top temperature", "about −108 °C"],
                ["Known moons", "more than 90"],
            ],
            "text": solar_text["Jupiter"],
            "moons": [
                moon(
                    "Io",
                    "3,643 km",
                    "421,700 km",
                    "1.77 days",
                    "The most volcanically active world in the Solar System, squeezed and heated by Jupiter's tides. Hundreds of volcanoes paint its surface in yellows, reds and blacks.",
                ),
                moon(
                    "Europa",
                    "3,122 km",
                    "671,000 km",
                    "3.55 days",
                    "An ice-covered moon with a global salty ocean beneath its shell, warmed by tidal flexing. It is one of the most promising places to look for life beyond Earth.",
                ),
                moon(
                    "Ganymede",
                    "5,268 km",
                    "1,070,400 km",
                    "7.15 days",
                    "The largest moon in the Solar System, bigger than the planet Mercury, and the only moon known to generate its own magnetic field.",
                ),
                moon(
                    "Callisto",
                    "4,821 km",
                    "1,882,700 km",
                    "16.69 days",
                    "The outermost of the four big Galilean moons, an ancient, heavily cratered mixture of rock and ice with almost no geological activity.",
                ),
            ],
        },
        {
            "id": "saturn",
            "name": "Saturn",
            "kind": "Planet",
            "subtitle": "The ringed planet",
            "imageKey": "saturn",
            "facts": [
                ["Diameter", "116,460 km"],
                ["Mass", "95.2 Earths"],
                ["Distance from Sun", "1.43 billion km (9.58 au)"],
                ["Year", "29.5 Earth years"],
                ["Rotation", "10 h 33 min"],
                ["Cloud-top temperature", "about −139 °C"],
                ["Known moons", "well over 100"],
            ],
            "text": solar_text["Saturn"],
            "moons": [
                moon(
                    "Titan",
                    "5,150 km",
                    "1,221,870 km",
                    "15.95 days",
                    "The second-largest moon in the Solar System and the only one with a thick atmosphere, rich in nitrogen and haze. Methane rain falls and forms lakes and rivers on its surface; the Huygens probe landed there in 2005.",
                ),
                moon(
                    "Enceladus",
                    "504 km",
                    "237,948 km",
                    "1.37 days",
                    "A brilliant white icy moon with geysers of water vapour bursting from its south pole. A hidden ocean lies under its ice, and its spray feeds Saturn's E ring.",
                ),
                moon(
                    "Mimas",
                    "396 km",
                    "185,539 km",
                    "0.94 days",
                    "A small icy moon dominated by the huge Herschel crater, which makes it look a little like a space station from a famous film. Its gravity helps clear the Cassini Division in Saturn's rings.",
                ),
                moon(
                    "Rhea",
                    "1,527 km",
                    "527,108 km",
                    "4.52 days",
                    "Saturn's second-largest moon, a cold, cratered ball of water ice and rock with a very thin oxygen-and-carbon-dioxide exosphere.",
                ),
                moon(
                    "Iapetus",
                    "1,469 km",
                    "3,560,820 km",
                    "79.3 days",
                    "A strange two-toned moon: one hemisphere is as dark as coal and the other as bright as snow, with a ridge like a walnut seam running around its equator.",
                ),
            ],
        },
        {
            "id": "uranus",
            "name": "Uranus",
            "kind": "Planet",
            "subtitle": "The tilted ice giant",
            "imageKey": "uranus",
            "facts": [
                ["Diameter", "50,724 km"],
                ["Mass", "14.5 Earths"],
                ["Distance from Sun", "2.87 billion km (19.2 au)"],
                ["Year", "84 Earth years"],
                ["Rotation", "17 h 14 min, retrograde"],
                ["Cloud-top temperature", "about −197 °C"],
                ["Known moons", "about 28"],
            ],
            "text": solar_text["Uranus"],
            "moons": [
                moon(
                    "Titania",
                    "1,578 km",
                    "435,910 km",
                    "8.71 days",
                    "The largest moon of Uranus, a grey icy world cut by huge canyon systems and scarps.",
                ),
                moon(
                    "Oberon",
                    "1,523 km",
                    "583,520 km",
                    "13.46 days",
                    "The outermost of Uranus's five main moons, dark and ancient with craters and mysterious dark patches on its floor.",
                ),
                moon(
                    "Miranda",
                    "472 km",
                    "129,390 km",
                    "1.41 days",
                    "A small moon with one of the most jumbled surfaces in the Solar System, including Verona Rupes, a cliff perhaps 20 km high.",
                ),
            ],
        },
        {
            "id": "neptune",
            "name": "Neptune",
            "kind": "Planet",
            "subtitle": "The windy blue world",
            "imageKey": "neptune",
            "facts": [
                ["Diameter", "49,244 km"],
                ["Mass", "17.1 Earths"],
                ["Distance from Sun", "4.5 billion km (30.1 au)"],
                ["Year", "164.8 Earth years"],
                ["Rotation", "16 h 6 min"],
                ["Cloud-top temperature", "about −201 °C"],
                ["Known moons", "about 16"],
            ],
            "text": solar_text["Neptune"],
            "moons": [
                moon(
                    "Triton",
                    "2,707 km",
                    "354,759 km",
                    "5.88 days, retrograde",
                    "Neptune's biggest moon orbits backwards, so it was probably captured from the Kuiper Belt. Nitrogen geysers erupt through its thin atmosphere, and its surface is among the coldest measured in the Solar System.",
                ),
                moon(
                    "Proteus",
                    "210 km",
                    "117,647 km",
                    "1.12 days",
                    "A dark, irregularly shaped moon, one of the largest non-spherical bodies known: it is almost as big as a body can be while still holding a lumpy shape.",
                ),
            ],
        },
        {
            "id": "pluto",
            "name": "Pluto",
            "kind": "Dwarf planet",
            "subtitle": "The far world at the edge",
            "imageKey": "pluto",
            "facts": [
                ["Diameter", "2,377 km"],
                ["Mass", "0.0022 Earths"],
                ["Distance from Sun", "about 5.9 billion km average"],
                ["Year", "248 Earth years"],
                ["Rotation", "6.39 days"],
                ["Surface temperature", "about −229 °C"],
                ["Known moons", "5"],
            ],
            "text": "Once counted as the ninth planet, Pluto was reclassified as a dwarf planet in 2006. NASA's New Horizons flew past in 2015 and revealed a startling world of nitrogen-ice plains, water-ice mountains and a heart-shaped glacier.",
            "moons": [
                moon(
                    "Charon",
                    "1,212 km",
                    "19,591 km",
                    "6.39 days",
                    "Half the size of Pluto, Charon is the largest moon relative to its planet in the Solar System. The two are tidally locked, always showing each other the same face, and together form a double world.",
                ),
            ],
        },
    ]

    # Validate that every body has the required shape.
    for body in bodies:
        for key in ("id", "name", "kind", "subtitle", "imageKey", "facts", "text", "moons"):
            if key not in body:
                raise SystemExit(f"missing {key} on {body.get('name')}")
        if len(body["text"]) < 80:
            raise SystemExit(f"text too short for {body['name']}")

    OUT_PATH.write_text(json.dumps({"bodies": bodies}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"bodies: {len(bodies)}")
    print(f"moons: {sum(len(b['moons']) for b in bodies)}")
    print(f"{OUT_PATH.relative_to(ROOT)}: {OUT_PATH.stat().st_size / 1024:.1f} kB")


if __name__ == "__main__":
    main()
