#!/usr/bin/env python3
"""Build Nightpage's bundled object-lore file.

The words are written for Nightpage from traditional mythology and
well-known public-domain astronomy facts; no copyrighted text is copied.
Output: app/src/main/assets/lore.json

Run:  python3 tools/build_lore.py
"""

from __future__ import annotations

import json
import sqlite3
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
DB_PATH = ASSETS / "nightpage.db"
CONSTELLATIONS_PATH = ASSETS / "constellations.json"
LORE_PATH = ASSETS / "lore.json"


def norm(text: str) -> str:
    folded = unicodedata.normalize("NFKD", text)
    folded = "".join(ch for ch in folded if not unicodedata.combining(ch))
    return "".join(ch for ch in folded.lower() if ch.isalnum())


CONSTELLATIONS: dict[str, str] = {
    "And": "The princess of Greek myth, chained to a rock and rescued by Perseus. Chained to her constellation is the Andromeda Galaxy (M31), the nearest big spiral galaxy and the most distant thing visible to the naked eye.",
    "Ant": "The air pump, one of the faint southern constellations named by Lacaille in the 18th century for scientific instruments. It has no classical myth and no bright stars.",
    "Aps": "The bird of paradise, a faint southern constellation introduced by the Dutch navigators Keyser and de Houtman in the 1590s. It has no classical myth.",
    "Aql": "The eagle of Zeus, which carried his thunderbolts and brought Ganymede to Olympus. Its brightest star, Altair, forms the Summer Triangle with Vega and Deneb.",
    "Aqr": "The water-bearer, an old constellation found in many ancient cultures and linked with floods and rain. Its stars are faint, but the region is rich in galaxies and holds the Helix Nebula (NGC 7293).",
    "Ara": "The altar on which the Olympian gods swore their oath before the battle against the Titans. It lies in the southern Milky Way and has no very bright stars.",
    "Ari": "The ram with the golden fleece sought by Jason and the Argonauts. Its brightest star, Hamal, marked the vernal equinox in ancient times.",
    "Aur": "The charioteer, often identified with Erechtheus of Athens or with the goatherd who tended the infant Zeus. Its bright star Capella forms a small pentagon with the three Kids.",
    "Boo": "The herdsman or ploughman of the northern sky, driving the Great Bear around the pole. It holds Arcturus, the brightest star of the northern celestial hemisphere, and the pretty double star Izar.",
    "CMa": "The Big Dog, loyal companion of Orion. It holds Sirius, the brightest star in the night sky, and the open cluster M41.",
    "CMi": "The Little Dog, another companion of Orion. Its two notable stars are Procyon, one of our nearest bright neighbours, and the fainter Gomeisa.",
    "CVn": "The hunting dogs of Boötes, introduced by Hevelius in the 17th century. It contains the Whirlpool Galaxy (M51) and the bright globular cluster M3.",
    "Cae": "The chisel, a faint southern constellation devised by Lacaille to honour the sculptor's tools. It has no myth and no bright stars.",
    "Cam": "The giraffe, a faint northern constellation introduced by Petrus Plancius in 1613, filling the quiet space between Cassiopeia and the pole.",
    "Cap": "The sea-goat, a creature of Mesopotamian and Greek myth, often linked with Pan, who leapt into a river to escape the monster Typhon.",
    "Car": "The keel of the ship Argo, sailed by Jason and the Argonauts and once part of the huge constellation Argo Navis. It contains Canopus, the second-brightest star, and the Carina Nebula (NGC 3372).",
    "Cas": "The vain queen of Greek myth, doomed to circle the pole in her chair and spend half the night upside down. Her distinctive W of five stars sits in the northern Milky Way.",
    "Cen": "The wise centaur Chiron, tutor of heroes, often shown holding a wolf on an altar. It contains Alpha and Beta Centauri, the nearest bright stars, and Omega Centauri, the largest globular cluster of the Milky Way.",
    "Cep": "The king of Greek myth, husband of Cassiopeia and father of Andromeda. Its stars form a house shape near the pole, and it holds the red supergiant Mu Cephei, Herschel's Garnet Star.",
    "Cet": "The sea monster sent to devour Andromeda, turned to stone by Perseus. It holds Mira, the first variable star to be noticed, and several bright galaxies including M77.",
    "Cha": "The chameleon, one of the faint southern constellations introduced by the Dutch navigators in the 1590s.",
    "Cir": "The drawing compass, a small southern constellation from Lacaille's 1756 catalogue, lying beside the bright stars of Centaurus.",
    "Cnc": "The crab sent by Hera to distract Heracles during his battle with the Hydra. Faint, but home to the Beehive Cluster (M44); the Sun passes through Cancer at the summer solstice.",
    "Col": "The dove, often said to be the one Noah released from the ark, introduced by Plancius in 1592. It sits just south of Orion's Hare.",
    "Com": "The hair of Queen Berenice II of Egypt, who gave it to the gods for her husband's safe return from war. Its quiet stars surround the North Galactic Pole and the Coma Cluster of galaxies.",
    "CrA": "The Southern Crown, a small arc of stars beside Sagittarius, linked in myth with the wreath of the centaur or the crown of the dead.",
    "CrB": "The northern crown given to Ariadne by Dionysus, or the crown she wore at her wedding. Its brightest star, Alphecca, is also called Gemma.",
    "Crt": "The two-handled cup of Apollo, in one story belonging to the crow Apollo sent for water. It rests on the back of the long water snake Hydra.",
    "Cru": "The Southern Cross, a compact cross of bright stars and the smallest constellation in the sky. It appears on the flags of Australia, New Zealand, Brazil and others, and is seen only from the southern hemisphere and the tropics.",
    "Crv": "The crow of Apollo, sent for water and punished when it returned late with a water snake in its claws. Its four bright stars form a distinct quadrilateral southwest of Virgo.",
    "Cyg": "The swan, in Greek myth Zeus in disguise or the grieving friend Cygnus turned into a bird. It flies down the Milky Way with Deneb and the Northern Cross at its heart.",
    "Del": "The dolphin who persuaded the sea nymph Amphitrite to marry Poseidon, or who saved the poet Arion. Its compact diamond of stars with a tail is often called Job's Coffin.",
    "Dor": "The dolphinfish, one of Plancius's southern constellations. It contains most of the Large Magellanic Cloud, the Milky Way's small companion galaxy.",
    "Dra": "The dragon Ladon, guardian of the golden apples of the Hesperides, or the serpent set against Athena. It coils between the two bears and held the pole star Thuban about 4,000 years ago.",
    "Equ": "The little horse, or foal, one of the smallest constellations and already listed by Ptolemy. Its stars are faint and close to the head of Pegasus.",
    "Eri": "The great river, in myth the river into which Phaethon fell after losing control of the Sun's chariot. It winds from near Orion down to Achernar, the bright star of the far south.",
    "For": "The furnace, originally the chemical furnace, named by Lacaille in the 18th century to honour the scientist Antoine Lavoisier. It contains the Fornax Cluster of galaxies.",
    "Gem": "The twins Castor and Pollux of Greek myth, inseparable brothers of Helen of Troy. The two bright stars bear their names, and the Sun sits near Gemini at the June solstice.",
    "Gru": "The crane, a bird of the southern sky named by the Dutch navigators in the 16th century, one of the 'southern birds' constellations.",
    "Her": "The great hero of Greek myth, set in the sky after his twelve labours. Its keystone of stars hosts the globular cluster M13, the finest in the northern sky.",
    "Hor": "The pendulum clock, a faint southern constellation from Lacaille's catalogue, named in honour of the clockmaker's art.",
    "Hya": "The many-headed water snake killed by Heracles in his second labour, and the longest constellation in the sky. Its stars are faint, but it holds the planetary nebula NGC 3242, the Ghost of Jupiter.",
    "Hyi": "The lesser water snake, a small southern constellation introduced by the Dutch navigators, no relation to the much longer Hydra despite the similar name.",
    "Ind": "The Indian, a faint southern figure from the Dutch navigators of the 16th century, shown holding arrows. It has no classical myth.",
    "LMi": "The little lion, introduced by Hevelius in 1687 to fill the space between Leo and Ursa Major.",
    "Lac": "The lizard, a small faint northern constellation named by Hevelius in the 17th century, sitting in the Milky Way between Cygnus and Andromeda.",
    "Leo": "The lion of Nemea with an invulnerable skin, killed by Heracles in his first labour. Its sickle of stars marks the lion's head, and the Leonid meteors radiate from it.",
    "Lep": "The hare, crouching beneath the feet of Orion the hunter and sometimes said to be hunted by his dogs. It contains the globular cluster M79.",
    "Lib": "The scales, the only zodiac figure that is an instrument rather than a creature. In ancient times its stars were part of Scorpius and marked the scorpion's claws.",
    "Lup": "The wolf, an ancient southern constellation usually shown as a beast held by Centaurus, the centaur.",
    "Lyn": "The lynx, named by Hevelius in the 17th century, who said one needed a lynx's eyes to see its faint stars.",
    "Lyr": "The lyre of Orpheus, whose music charmed even the underworld. It holds Vega, one of the brightest stars of the northern sky, and the Ring Nebula (M57).",
    "Men": "The table, originally Mons Mensae, Table Mountain in South Africa, named by Lacaille. It lies within the Large Magellanic Cloud, which spills across it.",
    "Mic": "The microscope, a faint southern constellation from Lacaille's 1750s catalogue of scientific instruments.",
    "Mon": "The unicorn, a faint northern constellation in the Milky Way between Orion and Canis Major, introduced in the 17th century. It contains the Rosette Nebula.",
    "Mus": "The fly, a tiny southern constellation given its place by the Dutch navigators in the 16th century, near the Southern Cross.",
    "Nor": "The set square and carpenter's rule, from Lacaille's southern catalogue. Its region lies in a bright part of the Milky Way.",
    "Oct": "The octant, a navigational instrument placed at the far south by Lacaille. It contains the south celestial pole, where no bright pole star sits.",
    "Oph": "The serpent-bearer, often identified with Asclepius, the healer who learned to raise the dead. It is the one constellation the zodiac belt touches that has no zodiac sign of its own.",
    "Ori": "The great hunter of Greek myth, slain by a scorpion and set in the sky opposite Scorpius. His belt of three stars and his sword with the Orion Nebula (M42) make him the most recognisable winter figure.",
    "Pav": "The peacock, sacred bird of Hera, whose tail was said to carry the eyes of the hundred-eyed giant Argus. A southern constellation from the Dutch navigators.",
    "Peg": "The winged horse born from the blood of Medusa and later ridden by Bellerophon. The Great Square marks its body; it hosts the globular cluster M15 and the first star found to have a planet, 51 Pegasi.",
    "Per": "The hero who killed Medusa and rescued Andromeda, shown holding the Gorgon's head. Its bright star Algol is the Demon Star, and it hosts the twin clusters NGC 869 and NGC 884.",
    "Phe": "The phoenix, the mythical bird reborn from its own ashes, a southern constellation from Plancius and the Dutch navigators.",
    "Pic": "The painter's easel, named by Lacaille in the 18th century to mark the artist's tools, beside the bright star Canopus.",
    "PsA": "The southern fish, an ancient constellation that in myth is the parent of the two fishes of Pisces, drinking the water poured by Aquarius. It holds Fomalhaut.",
    "Psc": "The two fishes, tied together by a cord, linked with Aphrodite and Eros escaping the monster Typhon. The vernal equinox currently lies in Pisces.",
    "Pup": "The stern of the ship Argo Navis, the Argonauts' vessel and once part of the single huge Argo. It lies in the Milky Way and contains the open cluster M47 and the bright star Naos.",
    "Pyx": "The compass, originally the mariner's compass, a small southern constellation from Lacaille, set where the mast of Argo would be.",
    "Ret": "The reticle, or crosshair of a telescope eyepiece, named by Lacaille. Faint, and lying in the outer rim of the Large Magellanic Cloud.",
    "Scl": "The sculptor's studio, named by Lacaille, a faint southern constellation far from the Milky Way. It contains the Sculptor Galaxy (NGC 253), a bright spiral seen nearly edge-on.",
    "Sco": "The scorpion sent by Hera to kill Orion. Its heart is Antares, and its curved tail with its stinger lies in the Milky Way near the bright clusters M6 and M7.",
    "Sct": "The shield, the only constellation named for a historical figure: the Polish king John III Sobieski, given its place by Hevelius. It lies in a dense part of the Milky Way.",
    "Ser": "Serpens, the serpent, is the only constellation split into two halves, Caput (the head) and Cauda (the tail), held by Ophiuchus. The tail contains the Eagle Nebula (M16).",
    "Sex": "The sextant, named by Hevelius in the 17th century after his own observing instrument, in the faint region south of Leo.",
    "Sge": "The arrow, an ancient small constellation representing the arrow Heracles used against the eagle of Zeus, or an arrow of Apollo.",
    "Sgr": "The archer, a centaur drawing a bow, often identified with Crotus or Chiron. Its stars form the Teapot, and the centre of the Milky Way lies behind it, with the Lagoon and Trifid nebulae.",
    "Tau": "The bull, in myth Zeus in disguise carrying Europa across the sea. It contains Aldebaran, the Hyades, the Pleiades (M45) and the Crab Nebula (M1), left by a supernova.",
    "Tel": "The telescope, one of Lacaille's 18th-century southern constellations, commemorating the new instrument of astronomy.",
    "TrA": "The Southern Triangle, a compact trio of bright stars in the southern Milky Way, introduced by the Dutch navigators.",
    "Tri": "The triangle, a small ancient constellation between Aries and Andromeda. It contains the Triangulum Galaxy (M33), the third-largest member of the Local Group.",
    "Tuc": "The toucan, one of the southern birds from the Dutch navigators. It contains the Small Magellanic Cloud and the bright globular cluster 47 Tucanae.",
    "UMa": "The Great Bear, in Greek myth Callisto, transformed by Zeus and set in the sky by Hera. Its back and tail hold the Big Dipper.",
    "UMi": "The Little Bear, in myth the bear with Polaris at its tail tip, also called the Little Dipper. The pole star sits about a degree from the north celestial pole.",
    "Vel": "The sails of the ship Argo Navis, cut out of the ancient Argo constellation. Lying in the southern Milky Way, it holds the Vela supernova remnant and its pulsar.",
    "Vir": "The maiden, in myth Astraea, goddess of justice, or Persephone, linked with the harvest. Home to the Virgo Cluster of galaxies, giant M87 and the quasar 3C 273.",
    "Vol": "The flying fish, a small southern constellation from the Dutch navigators, shown leaping over the water near Carina.",
    "Vul": "The little fox, introduced by Hevelius, lying in the Milky Way south of Cygnus. It contains the Dumbbell Nebula (M27) and the site of the first pulsar discovered.",
}

STARS: list[tuple[str, str]] = [
    ("Sirius", "The brightest star in the night sky, in Canis Major, and the Dog Star of ancient Egypt whose dawn rising heralded the Nile flood. It is a close binary: brilliant Sirius A and a white-dwarf companion, Sirius B."),
    ("Canopus", "The second-brightest star, in Carina, named for the helmsman of Menelaus's fleet in the Trojan War. Long used as a navigation star, it is a pale yellow supergiant far brighter than the Sun."),
    ("Arcturus", "The brightest star of the northern celestial hemisphere, the orange giant at the base of Boötes. Its name means 'guardian of the bear', and it is racing through the galaxy faster than most nearby stars."),
    ("Vega", "The bright blue-white star of Lyra, whose Arabic name means 'swooping eagle'. It was the pole star around 12,000 BCE, will be again in about 13,700 years, and was the first star besides the Sun to be photographed."),
    ("Capella", "The 'little she-goat' in Auriga, sixth-brightest star in the sky. It looks like one star but is really four: two close pairs of yellow stars orbiting each other."),
    ("Rigel", "The blue supergiant at Orion's foot, seventh-brightest in the sky. One of the most luminous stars known, it shines with tens of thousands of Suns' worth of light."),
    ("Procyon", "The 'before the dog' in Canis Minor, rising just ahead of Sirius and forming the Winter Triangle with it and Betelgeuse. A nearby star with a faint white-dwarf companion."),
    ("Betelgeuse", "The red supergiant shoulder of Orion, an enormous ageing star that varies in brightness and will one day explode as a supernova. Its name comes from Arabic for 'the hand of Orion'."),
    ("Altair", "The bright white star of Aquila and a corner of the Summer Triangle. It spins so quickly that it bulges at its equator."),
    ("Achernar", "The 'end of the river' in Eridanus, the bright beacon of the far southern sky. It is a hot, fast-spinning blue star flattened by its own rotation."),
    ("Aldebaran", "The 'follower' in Taurus, an orange giant that seems to lead the Pleiades across the sky. It lies in front of the Hyades cluster, about 65 light-years away."),
    ("Antares", "The 'rival of Mars', a red supergiant marking the heart of Scorpius. Its colour and brightness are so Mars-like that the two are often confused when the planet passes by."),
    ("Spica", "The 'ear of grain' in Virgo, a hot blue-white binary pair whose brightness varies slightly as the two stars eclipse each other. It lies close to the ecliptic, so the Moon and planets pass near it."),
    ("Pollux", "The orange giant of Gemini, twin to Castor, and the brighter of the two. It is the nearest giant star to us and hosts a confirmed exoplanet."),
    ("Fomalhaut", "The 'mouth of the southern fish' in Piscis Austrinus, the loneliest bright star of the autumn sky. A young star surrounded by a dusty ring, with a directly imaged planet-like companion."),
    ("Deneb", "The tail of the swan in Cygnus and the northern corner of the Summer Triangle. One of the most distant and luminous stars visible to the naked eye, shining across roughly 2,000 light-years."),
    ("Regulus", "The 'little king' at the heart of Leo. A hot, fast-spinning star close to the ecliptic, it is regularly passed by the Moon and occasionally by Venus."),
    ("Castor", "One of the Gemini twins, a remarkable six-star system: two bright blue stars, each with a faint companion, plus a distant pair of red dwarfs. It is a showpiece for small telescopes."),
    ("Polaris", "The North Star, at the tip of the Little Bear's tail and less than a degree from the north celestial pole. It is a yellow supergiant and a Cepheid variable, part of a triple system."),
    ("Bellatrix", "The 'female warrior' at Orion's other shoulder, the right hand of the hunter as seen from Earth. A hot blue star marking the western shoulder."),
    ("Alnitak", "The eastern star of Orion's Belt, at the left as we look at the sky. A hot supergiant, it is the star nearest the Flame Nebula and the famous Horsehead Nebula."),
    ("Alnilam", "The middle star of Orion's Belt, whose Arabic name means 'the string of pearls'. A blue supergiant about 2,000 light-years away, it is the most distant of the three belt stars."),
    ("Mintaka", "The western star of Orion's Belt, the rightmost as seen from the northern hemisphere. Its name means 'the belt', and it is a multiple star near the celestial equator."),
    ("Saiph", "The blue star at Orion's right knee, opposite Rigel. It is another supergiant, though slightly cooler and farther than its more famous companion."),
    ("Albireo", "The beautiful double star at the head of Cygnus, the Northern Cross. In a small telescope it splits into a golden star and a blue one, one of the finest colour contrasts in the sky."),
    ("Mizar", "The middle star of the Big Dipper's handle, with its fainter neighbour Alcor. A telescope reveals Mizar itself to be a double, and it is really a system of at least four stars."),
    ("Alcor", "The faint companion of Mizar in the Big Dipper's handle, said to test a sharp eye. Mizar and Alcor together form the 'Horse and Rider'."),
    ("Dubhe", "The outer pointer star of the Big Dipper's bowl, in Ursa Major. A line from Merak through Dubhe leads straight to Polaris."),
    ("Merak", "The inner pointer star of the Big Dipper's bowl. With Dubhe it forms the famous Pointers used to find the North Star."),
    ("Alkaid", "The star at the tip of the Big Dipper's handle, the end of the bear's tail in Ursa Major. It is the hottest and most distant of the Dipper's seven bright stars."),
    ("Algol", "The 'Demon Star' in Perseus, famous for winking: it is an eclipsing binary that dims from magnitude 2.1 to 3.4 every two days and 21 hours as its dimmer partner passes in front."),
    ("Mira", "The 'Wonderful' star in Cetus, the first periodic variable star ever recognised. A red giant that can swell to visibility with the naked eye and then fade completely from view over about eleven months."),
    ("Mirfak", "The brightest star of Perseus, an older yellow-white supergiant surrounded by a loose moving group of stars called the Alpha Persei cluster."),
    ("Alpheratz", "The star in the corner of the Great Square of Pegasus that actually belongs to Andromeda. A hot blue-white star with a curiously rich spectrum of mercury and manganese."),
    ("Hamal", "The 'lamb' in Aries, an orange giant and the brightest star of the Ram. It once served as a marker of the spring equinox."),
    ("Thuban", "The former pole star in Draco. Around 2800 BCE it stood closest to the north celestial pole, and it will return there after Earth's slow axial wobble cycles around, about 20,000 years later."),
]

DEEP_SKY: list[tuple[str, str]] = [
    ("M 1", "The Crab Nebula in Taurus, the wreck of a star that exploded in 1054 CE and was recorded by Chinese and Japanese astronomers. Its spinning neutron star pulses 30 times a second."),
    ("M 3", "A fine globular cluster in Canes Venatici, a ball of several hundred thousand old stars. It is one of the brightest globulars of the northern sky and a rewarding sight in small telescopes."),
    ("M 4", "A loose globular cluster in Scorpius, sitting near Antares. It is one of the nearest globulars to us and can be glimpsed with binoculars under dark skies."),
    ("M 5", "One of the oldest and finest globular clusters in the sky, in Serpens. Its dense core and sweeping outer stars make it a rival to M13."),
    ("M 6", "The Butterfly Cluster in Scorpius, an open cluster of young blue-white stars whose shape suggests wings in a telescope."),
    ("M 7", "Ptolemy's Cluster in Scorpius, a large bright open cluster known since antiquity. It is a lovely sight in binoculars, low in the south from Europe."),
    ("M 8", "The Lagoon Nebula in Sagittarius, a glowing star-forming cloud with a dark lagoon-shaped lane across its heart. Bright in binoculars on summer nights."),
    ("M 11", "The Wild Duck Cluster in Scutum, a rich compact open cluster in the Milky Way. Smaller telescopes show a V-shaped flock of stars like ducks in flight."),
    ("M 13", "The Great Globular Cluster in Hercules, the finest in the northern sky, with hundreds of thousands of stars. It is just visible to the naked eye from a dark site and stunning in a telescope."),
    ("M 15", "A tight globular cluster in Pegasus, one of the most condensed in the galaxy. It lies about 35,000 light-years away and is visible in binoculars as a fuzzy star."),
    ("M 16", "The Eagle Nebula in Serpens, a star-forming cloud famous for its tall Pillars of Creation seen in Hubble images. The young cluster inside is visible as a faint patch in binoculars."),
    ("M 17", "The Omega Nebula in Sagittarius, also called the Swan or Horseshoe. One of the brightest nebulae in the sky, glowing in the rich summer Milky Way."),
    ("M 20", "The Trifid Nebula in Sagittarius, a bright nebula broken into three lobes by dark dust lanes. A telescope shows both its pink glow and the blue halo beside it."),
    ("M 22", "A large bright globular cluster in Sagittarius, one of the finest low in the southern summer sky. It appears as a round fuzzy star to the naked eye from dark places."),
    ("M 27", "The Dumbbell Nebula in Vulpecula, the first planetary nebula discovered and one of the brightest. A small telescope shows its apple-core or dumbbell shape."),
    ("M 31", "The Andromeda Galaxy, the nearest big spiral to our own Milky Way, about 2.5 million light-years away. Its bright core is visible to the naked eye from a dark site; binoculars begin to show its elongated oval of light."),
    ("M 32", "A small companion galaxy to M31, appearing as a bright round fuzzy star beside Andromeda's core. It is a dense elliptical galaxy."),
    ("M 33", "The Triangulum Galaxy, the third-largest member of the Local Group after M31 and the Milky Way. A large, faint face-on spiral that rewards dark skies and binoculars."),
    ("M 40", "Winnecke 4 in Ursa Major, a faint pair of stars about a millimetre apart in a telescope. Messier catalogued it as a nebula in 1764, but it is simply a double star."),
    ("M 42", "The Orion Nebula, the brightest diffuse nebula in the sky and the nearest large star factory, about 1,350 light-years away. Visible to the naked eye in Orion's sword, binoculars and telescopes reveal its glowing wings and the young stars at its heart."),
    ("M 44", "The Beehive Cluster in Cancer, a loose swarm of stars visible to the naked eye as a small misty patch. Galileo turned his telescope on it in 1609 and found a hive of stars."),
    ("M 45", "The Pleiades, the Seven Sisters, an open cluster of hot young blue stars wrapped in faint reflection nebulosity. Known since antiquity, it is a jewel in binoculars and the first object many people photograph."),
    ("M 51", "The Whirlpool Galaxy in Canes Venatici, the first galaxy recognised as having a spiral structure. A telescope shows its bright core and curling arms reaching toward its small companion galaxy."),
    ("M 57", "The Ring Nebula in Lyra, a planetary nebula: the shell of gas thrown off by a dying star, with a tiny white dwarf at its centre. It looks like a small smoke ring in a telescope."),
    ("M 63", "The Sunflower Galaxy in Canes Venatici, a spiral galaxy with a mottled, petal-like disc. A good target for a modest telescope on a spring night."),
    ("M 64", "The Black Eye Galaxy in Coma Berenices, a spiral galaxy with a striking dark dust lane across its bright core, hence its name."),
    ("M 78", "A reflection nebula in Orion, a patch of dust reflecting the light of young stars. It looks like a soft pale fan beside Orion's belt."),
    ("M 81", "Bode's Galaxy in Ursa Major, a bright grand spiral galaxy. With its neighbour M82 it makes one of the finest galaxy pairs for small telescopes."),
    ("M 82", "The Cigar Galaxy in Ursa Major, an edge-on starburst galaxy with a mottled, explosive look. A telescope shows its cigar shape beside M81."),
    ("M 83", "The Southern Pinwheel Galaxy in Hydra, a bright face-on spiral with a bar and sprawling arms. It is the finest southern sky galaxy for northern observers low in the south."),
    ("M 87", "The giant elliptical galaxy at the centre of the Virgo Cluster, also called Virgo A. The first black hole ever imaged sits at its heart."),
    ("M 101", "The Pinwheel Galaxy in Ursa Major, a big face-on spiral. Large and faint, it asks for dark skies but rewards a telescope with its lopsided, sprawling arms."),
    ("M 102", "Traditionally identified with NGC 5866 in Draco, the Spindle Galaxy: a bright edge-on lenticular galaxy with a prominent dark dust lane. Messier's own notes are ambiguous; some think he meant a repeat observation of M101."),
    ("M 104", "The Sombrero Galaxy in Virgo, an edge-on galaxy with a bright bulge and a dark dust lane that gives it the shape of a wide-brimmed hat. A favourite of telescopes and imagers alike."),
]

SOLAR: dict[str, str] = {
    "Sun": "The star at the centre of our solar system, a middle-aged yellow dwarf about 4.6 billion years old. Its light takes a little over eight minutes to reach Earth and drives the day, the seasons and every sky event on these pages.",
    "Moon": "Earth's only natural satellite and our nearest neighbour, probably born from a giant impact early in Earth's history. It keeps one face toward us, and its phases come from the changing geometry of Sun, Earth and Moon.",
    "Mercury": "The smallest planet and the closest to the Sun, racing around it in just 88 days. It is hard to see in the twilight because it never strays far from the Sun in our sky.",
    "Venus": "The brightest planet, wrapped in a thick carbon-dioxide atmosphere and clouds of sulphuric acid. It is the Evening Star after sunset and the Morning Star before dawn.",
    "Mars": "The red planet, coloured by iron oxide dust, with the largest volcano and the deepest canyon in the solar system. It is bright and red when near Earth, and its brightness changes noticeably every two years or so.",
    "Jupiter": "The giant of the planets, more massive than all the others combined, with a Great Red Spot that has swirled for centuries. Binoculars show its four Galilean moons as tiny points on either side.",
    "Saturn": "The ringed planet, its rings made of countless pieces of ice and rock. They show in even a small telescope, and Saturn is often called the finest sight in the sky.",
    "Uranus": "The first planet discovered with a telescope, by William Herschel in 1781. A pale blue-green ice giant just at the edge of naked-eye visibility from a dark site.",
    "Neptune": "The outermost planet, found in 1846 by mathematical prediction from the way it tugged on Uranus. A deep blue ice giant, it needs binoculars or a telescope to see.",
}

ASTERISMS: list[dict] = [
    {"id": "orions-belt", "name": "Orion's Belt", "con": "Ori", "ra": 84.1, "dec": -1.2, "fov": 35,
     "text": "Three bright stars in a short straight row — Alnitak, Alnilam and Mintaka — cinching the hunter's waist. The belt is the easiest signpost in the winter sky: follow it down and left to Sirius, and up and right to Aldebaran. In photographs it sits beside the Flame and Horsehead nebulae."},
    {"id": "orions-sword", "name": "Orion's Sword", "con": "Ori", "ra": 83.8, "dec": -5.4, "fov": 22,
     "text": "A fainter string of stars hanging below Orion's Belt. The middle 'star' is really the Orion Nebula (M42), a glowing star factory visible to the naked eye as a small fuzzy patch."},
    {"id": "big-dipper", "name": "Big Dipper", "con": "UMa", "ra": 185.0, "dec": 55.6, "fov": 55,
     "text": "Seven bright stars forming a saucepan: an asterism within the Great Bear. The two stars at the end of the bowl, Merak and Dubhe, point to Polaris. Its handle shows the naked-eye pair Mizar and Alcor."},
    {"id": "little-dipper", "name": "Little Dipper", "con": "UMi", "ra": 195.0, "dec": 78.0, "fov": 55,
     "text": "A small ladle in the Little Bear, ending at Polaris on the tip of its handle. Once found, it is a useful check that you have the right star at the north."},
    {"id": "summer-triangle", "name": "Summer Triangle", "con": "Lyr", "ra": 296.0, "dec": 30.0, "fov": 70,
     "text": "Vega in Lyra, Deneb in Cygnus and Altair in Aquila make a big bright triangle high overhead on summer evenings. The Milky Way runs straight through it, splitting the summer sky like a river."},
    {"id": "winter-triangle", "name": "Winter Triangle", "con": "Ori", "ra": 101.0, "dec": -1.0, "fov": 70,
     "text": "Betelgeuse in Orion, Sirius in Canis Major and Procyon in Canis Minor form an almost equilateral triangle that lights up February and January nights. It sits inside the larger Winter Hexagon."},
    {"id": "winter-hexagon", "name": "Winter Hexagon", "con": "Ori", "ra": 96.0, "dec": 10.0, "fov": 90,
     "text": "A big ring of six bright stars: Sirius, Procyon, Pollux, Capella, Aldebaran and Rigel. It marks the brightest part of the winter sky and holds Orion, the Hyades and the Pleiades inside it."},
    {"id": "cassiopeia-w", "name": "Cassiopeia's W", "con": "Cas", "ra": 14.0, "dec": 60.0, "fov": 45,
     "text": "Five bright stars make a clear W (or M) when the queen is upright in autumn, and turn upside down through the rest of the night as they circle the pole. It is one of the easiest guides to the northern sky."},
    {"id": "northern-cross", "name": "Northern Cross", "con": "Cyg", "ra": 306.0, "dec": 41.0, "fov": 45,
     "text": "The brightest stars of Cygnus the Swan form a cross flying down the Milky Way: Deneb at the tail and Albireo at the beak. On summer nights it stands nearly overhead."},
    {"id": "great-square-of-pegasus", "name": "Great Square of Pegasus", "con": "Peg", "ra": 7.5, "dec": 25.0, "fov": 55,
     "text": "Four stars mark the square body of the winged horse, with Alpheratz at one corner actually belonging to Andromeda. It is the autumn signpost: the Andromeda Galaxy lies just beyond its upper corner."},
    {"id": "keystone", "name": "The Keystone", "con": "Her", "ra": 250.5, "dec": 33.0, "fov": 35,
     "text": "The four central stars of Hercules form a slightly skewed square called the Keystone. The left side of the Keystone points the way to the great globular cluster M13."},
    {"id": "sickle-of-leo", "name": "The Sickle of Leo", "con": "Leo", "ra": 155.0, "dec": 16.0, "fov": 45,
     "text": "Six stars curve like a sickle or a backward question mark, marking the lion's head, with the bright Regulus at the base. It marks the spring sky in the evening."},
    {"id": "teapot", "name": "The Teapot", "con": "Sgr", "ra": 283.0, "dec": -26.0, "fov": 40,
     "text": "The brightest stars of Sagittarius form a teapot with a spout and lid, low in the south on summer nights. The centre of our Milky Way lies just above its spout, in a cloud of stars."},
    {"id": "jobs-coffin", "name": "Job's Coffin", "con": "Del", "ra": 310.5, "dec": 15.5, "fov": 22,
     "text": "A small diamond of four stars with a fifth at one corner, forming the body and tail of Delphinus the Dolphin. A neat binocular sight in the summer Milky Way."},
    {"id": "circlet-of-pisces", "name": "The Circlet of Pisces", "con": "Psc", "ra": 15.5, "dec": 8.0, "fov": 25,
     "text": "A little ring of faint stars marking the head of the western fish in Pisces. It sits just south of the Great Square of Pegasus and is best seen in autumn."},
    {"id": "kembles-cascade", "name": "Kemble's Cascade", "con": "Cam", "ra": 59.0, "dec": 63.0, "fov": 25,
     "text": "A pretty chain of about twenty faint stars cascading in a straight line across Camelopardalis, ending near the cluster NGC 1502. It was popularised by the amateur astronomer Lucian Kemble and is a gem for binoculars on a winter night."},
    {"id": "hyades", "name": "The Hyades", "con": "Tau", "ra": 66.7, "dec": 15.9, "fov": 30,
     "text": "A V-shaped open cluster marking the face of Taurus, with the orange star Aldebaran at one end. It is the nearest major cluster to us, and its V is the best guide to the Pleiades just to the west."},
    {"id": "southern-cross", "name": "The Southern Cross", "con": "Cru", "ra": 187.5, "dec": -60.0, "fov": 40,
     "text": "A compact cross of four bright stars, with a fifth star tucked inside, marking the southern sky and the flags of several southern nations. Seen only from the southern hemisphere and the tropics; its long axis points toward the south celestial pole."},
    {"id": "spring-triangle", "name": "The Spring Triangle", "con": "Boo", "ra": 197.0, "dec": 7.5, "fov": 75,
     "text": "Arcturus in Boötes, Spica in Virgo and Denebola in Leo form a wide triangle on spring evenings. It is a convenient frame for the spring sky, with the curve of the Big Dipper's handle leading to Arcturus."},
]

SOLAR_ORDER = ["Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune"]


def main() -> None:
    const_list = json.loads(CONSTELLATIONS_PATH.read_text(encoding="utf-8"))
    abbrs = {c["abbr"] for c in const_list}
    missing_constellations = abbrs - set(CONSTELLATIONS)
    extra_constellations = set(CONSTELLATIONS) - abbrs
    if missing_constellations or extra_constellations:
        raise SystemExit(
            f"constellation lore mismatch: missing {sorted(missing_constellations)}, extra {sorted(extra_constellations)}"
        )

    conn = sqlite3.connect(DB_PATH)
    star_names = {row[0] for row in conn.execute("SELECT DISTINCT name FROM stars WHERE name != ''")}
    for name, _ in STARS:
        if name not in star_names:
            raise SystemExit(f"lore star not in catalogue: {name}")

    messier_numbers = {
        row[0] for row in conn.execute("SELECT messier FROM deepsky WHERE messier IS NOT NULL")
    }
    for key, _ in DEEP_SKY:
        number = int("".join(ch for ch in key if ch.isdigit()))
        if number not in messier_numbers:
            raise SystemExit(f"lore Messier object not in catalogue: {key}")

    for item in ASTERISMS:
        if not (-90 <= item["dec"] <= 90) or not (0 <= item["ra"] <= 360):
            raise SystemExit(f"asterism coordinates out of range: {item['id']}")
        if item["con"] not in abbrs:
            raise SystemExit(f"asterism constellation unknown: {item['id']}")
        if not (5 <= item["fov"] <= 140):
            raise SystemExit(f"asterism fov out of range: {item['id']}")

    if set(SOLAR) != set(SOLAR_ORDER):
        raise SystemExit("solar lore must cover exactly the nine bodies")

    lore = {
        "constellations": CONSTELLATIONS,
        "stars": [{"name": name, "text": text} for name, text in STARS],
        "deepsky": [{"key": key, "text": text} for key, text in DEEP_SKY],
        "asterisms": ASTERISMS,
        "solar": [{"name": name, "text": SOLAR[name]} for name in SOLAR_ORDER],
    }
    LORE_PATH.write_text(json.dumps(lore, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"constellations: {len(CONSTELLATIONS)}")
    print(f"stars: {len(STARS)}")
    print(f"deep sky: {len(DEEP_SKY)}")
    print(f"asterisms: {len(ASTERISMS)}")
    print(f"solar: {len(SOLAR)}")
    print(f"{LORE_PATH.relative_to(ROOT)}: {LORE_PATH.stat().st_size / 1024:.1f} kB")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:  # pragma: no cover - build script
        print(f"build_lore failed: {exc}", file=sys.stderr)
        raise
