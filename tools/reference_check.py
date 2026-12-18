"""Reference check for Nightpage's astronomy maths.

Compares the truncated algorithms planned for the Kotlin core against
PyEphem (VSOP87) for a spread of dates and bodies, and prints the
greatest error so tolerances in the Kotlin tests are grounded in fact.
"""
import math, ephem, datetime

D2R = math.pi / 180

def norm360(x): return x % 360.0

def jd_from_datetime(dt):
    # dt is UTC
    y, m = dt.year, dt.month
    day = dt.day + (dt.hour + dt.minute/60 + dt.second/3600)/24
    if m <= 2:
        y -= 1; m += 12
    A = y // 100
    B = 2 - A + A // 4
    return int(365.25*(y+4716)) + int(30.6001*(m+1)) + day + B - 1524.5

def sun_pos(jd):
    T = (jd - 2451545.0)/36525.0
    L0 = norm360(280.46646 + 36000.76983*T + 0.0003032*T*T)
    M = norm360(357.52911 + 35999.05029*T - 0.0001537*T*T)
    C = ((1.914602 - 0.004817*T - 0.000014*T*T)*math.sin(M*D2R)
         + (0.019993 - 0.000101*T)*math.sin(2*M*D2R)
         + 0.000289*math.sin(3*M*D2R))
    true_long = L0 + C
    omega = 125.04 - 1934.136*T
    lam = true_long - 0.00569 - 0.00478*math.sin(omega*D2R)
    eps0 = 23.439291 - 0.0130042*T - 0.00000016*T*T + 0.000000504*T**3
    eps = eps0 + 0.00256*math.cos(omega*D2R)
    ra = math.atan2(math.cos(eps*D2R)*math.sin(lam*D2R), math.cos(lam*D2R))/D2R % 360
    dec = math.asin(math.sin(eps*D2R)*math.sin(lam*D2R))/D2R
    return ra, dec, lam

def moon_pos(jd):
    T = (jd - 2451545.0)/36525.0
    Lp = norm360(218.3164477 + 481267.88123421*T - 0.0015786*T*T + T**3/538841 - T**4/65194000)
    D  = norm360(297.8501921 + 445267.1114034*T - 0.0018819*T*T + T**3/545868 - T**4/113065000)
    M  = norm360(357.5291092 + 35999.0502909*T - 0.0001536*T*T + T**3/24490000)
    Mp = norm360(134.9633964 + 477198.8675055*T + 0.0087414*T*T + T**3/69699 - T**4/14712000)
    F  = norm360(93.2720950 + 483202.0175233*T - 0.0036539*T*T - T**3/3526000 + T**4/863310000)
    A1 = norm360(119.75 + 131.849*T)
    A2 = norm360(53.09 + 479264.290*T)
    A3 = norm360(313.45 + 481266.484*T)
    E = 1 - 0.002516*T - 0.0000074*T*T
    # Table 47.A main terms (D, M, M', F, l coefficient, r coefficient)
    termsA = [
        (0,0,1,0, 6288774, -20905355),
        (2,0,-1,0, 1274027, -3699111),
        (2,0,0,0, 658314, -2955968),
        (0,0,2,0, 213618, -569925),
        (0,1,0,0, -185116, 48888),
        (0,0,0,2, -114332, -3149),
        (2,0,-2,0, 58793, 246158),
        (2,-1,-1,0, 57066, -152138),
        (2,0,1,0, 53322, -170733),
        (2,-1,0,0, 45758, -204586),
        (0,1,-1,0, -40923, -129620),
        (1,0,0,0, -34720, 108743),
        (0,1,1,0, -30383, 104755),
        (2,0,0,-2, 15327, 10321),
        (0,0,1,2, -12528, 0),
        (0,0,1,-2, 10980, 79661),
        (4,0,-1,0, 10675, -34782),
        (0,0,3,0, 10034, -23210),
        (4,0,-2,0, 8548, -21636),
        (2,1,-1,0, -7888, 24208),
        (2,1,0,0, -6766, 30824),
        (1,0,-1,0, -5163, -8379),
        (1,1,0,0, 4987, -16675),
        (2,-1,1,0, 4036, -12831),
        (2,0,2,0, 3994, -10445),
        (4,0,0,0, 3861, -11650),
        (2,0,-3,0, 3665, 14403),
        (0,1,-2,0, -2689, -7003),
        (2,0,-1,2, -2602, 0),
        (2,-1,-2,0, 2390, 10056),
        (1,0,1,0, -2348, 6322),
        (2,-2,0,0, 2236, -9884),
        (0,1,2,0, -2120, 5751),
        (0,2,0,0, -2069, 0),
        (2,-2,-1,0, 2048, -4950),
        (2,0,1,-2, -1773, 4130),
        (2,0,0,2, -1595, 0),
        (4,-1,-1,0, 1215, -3958),
        (0,0,2,2, -1110, 0),
        (3,0,-1,0, -892, 3258),
        (2,1,1,0, -810, 2616),
        (4,-1,-2,0, 759, -1897),
        (0,2,-1,0, -713, -2117),
        (2,2,-1,0, -700, 2354),
        (2,1,-2,0, 691, 0),
        (2,-1,0,-2, 596, 0),
        (4,0,1,0, 549, -1423),
        (0,0,4,0, 537, -1117),
        (4,-1,0,0, 520, -1571),
        (1,0,-2,0, -487, -1739),
        (2,1,0,-2, -399, 0),
        (0,0,2,-2, -381, -4421),
        (1,1,1,0, 351, 0),
        (3,0,-2,0, -340, 0),
        (4,0,-3,0, 330, 0),
        (2,-1,2,0, 327, 0),
        (0,2,1,0, -323, 1165),
        (1,1,-1,0, 299, 0),
        (2,0,3,0, 294, 0),
        (2,0,-1,-2, 0, 8752),
    ]
    termsB = [
        (0,0,0,1, 5128122),
        (0,0,1,1, 280602),
        (0,0,1,-1, 277693),
        (2,0,0,-1, 173237),
        (2,0,-1,1, 55413),
        (2,0,-1,-1, 46271),
        (2,0,0,1, 32573),
        (0,0,2,1, 17198),
        (2,0,1,-1, 9266),
        (0,0,2,-1, 8822),
        (2,-1,0,-1, 8216),
        (2,0,-2,-1, 4324),
        (2,0,1,1, 4200),
        (2,1,0,-1, -3359),
        (2,-1,-1,1, 2463),
        (2,-1,0,1, 2211),
        (2,-1,-1,-1, 2065),
        (0,1,-1,-1, -1870),
        (4,0,-1,-1, 1828),
        (0,1,0,1, -1794),
        (0,0,0,3, -1749),
        (0,1,-1,1, -1565),
        (1,0,0,1, -1491),
        (0,1,1,1, -1475),
        (0,1,1,-1, -1410),
        (0,1,0,-1, -1344),
        (1,0,0,-1, -1335),
        (0,0,3,1, 1107),
        (4,0,0,-1, 1021),
        (4,0,-1,1, 833),
        (0,0,1,-3, 777),
        (4,0,-2,1, 671),
        (2,0,0,-3, 607),
        (2,0,2,-1, 596),
        (2,-1,1,-1, 491),
        (2,0,-2,1, -451),
        (0,0,3,-1, 439),
        (2,0,2,1, 422),
        (2,0,-3,-1, 421),
        (2,1,-1,1, -366),
        (2,1,0,1, -351),
        (4,0,0,1, 331),
        (2,-1,1,1, 315),
        (2,-2,0,-1, 302),
        (0,0,1,3, -283),
        (2,1,1,-1, -229),
        (1,1,0,-1, 223),
        (1,1,0,1, 223),
        (0,1,-2,-1, -220),
        (2,1,-1,-1, -220),
        (1,0,1,1, -185),
        (2,-1,-2,-1, 181),
        (0,1,2,1, -177),
        (4,0,-2,-1, 176),
        (4,-1,-1,-1, 166),
        (1,0,1,-1, -164),
        (4,0,1,-1, 132),
        (1,0,-1,-1, -119),
        (4,-1,0,-1, 115),
        (2,-2,0,1, 107),
    ]
    sl = sr = 0.0
    for d, m, mp, f, cl, cr in termsA:
        arg = (d*D + m*M + mp*Mp + f*F) * D2R
        e = E if abs(m) == 1 else (E*E if abs(m) == 2 else 1.0)
        sl += cl * e * math.sin(arg)
        sr += cr * e * math.cos(arg)
    sb = 0.0
    for d, m, mp, f, cb in termsB:
        arg = (d*D + m*M + mp*Mp + f*F) * D2R
        e = E if abs(m) == 1 else (E*E if abs(m) == 2 else 1.0)
        sb += cb * e * math.sin(arg)
    lam = Lp + (sl + 3958*math.sin(A1*D2R) + 1962*math.sin((Lp-F)*D2R) + 318*math.sin(A2*D2R))/1e6
    bet = (sb + (-2235*math.sin(Lp*D2R) + 382*math.sin(A3*D2R)
                 + 175*math.sin((A1-F)*D2R) + 175*math.sin((A1+F)*D2R)
                 + 127*math.sin((Lp-Mp)*D2R) - 115*math.sin((Lp+Mp)*D2R)))/1e6
    dist = 385000.56 + sr/1000.0
    # ecliptic -> equatorial
    eps = 23.439291 - 0.0130042*T
    l = lam*D2R; b = bet*D2R; e = eps*D2R
    ra = math.atan2(math.sin(l)*math.cos(e) - math.tan(b)*math.sin(e), math.cos(l))/D2R % 360
    dec = math.asin(math.sin(b)*math.cos(e) + math.cos(b)*math.sin(e)*math.sin(l))/D2R
    return ra, dec, dist, lam % 360, bet, (lam - 0)  # second return of lam

PLANETS = {
    'mercury': (0.38709927,0.20563593,7.00497902,252.25032350,77.45779628,48.33076593,
                0.00000037,0.00001906,-0.00594749,149472.67411175,0.16047689,-0.12534081),
    'venus':   (0.72333566,0.00677672,3.39467605,181.97909950,131.60246718,76.67984255,
                0.00000390,-0.00004107,-0.00078890,58517.81538729,0.00268329,-0.27769418),
    'earth':   (1.00000261,0.01671123,-0.00001531,100.46457166,102.93768193,0.0,
                0.00000562,-0.00004392,-0.01294668,35999.37244981,0.32327364,0.0),
    'mars':    (1.52371034,0.09339410,1.84969142,-4.55343205,-23.94362959,49.55953891,
                0.00001847,0.00007882,-0.00813131,19140.30268499,0.44441088,-0.29257343),
    'jupiter': (5.20288700,0.04838624,1.30439695,34.39644051,14.72847983,100.47390909,
                -0.00011607,-0.00013253,-0.00183714,3034.74612775,0.21252668,0.20469106),
    'saturn':  (9.53667594,0.05386179,2.48599187,49.95424423,92.59887831,113.66242448,
                -0.00125060,-0.00050991,0.00193609,1222.49362201,-0.41897216,-0.28867794),
    'uranus':  (19.18916464,0.04725744,0.77263783,313.23810451,170.95427630,74.01692503,
                -0.00196176,-0.00004397,-0.00242939,428.48202785,0.40805281,0.04240589),
    'neptune': (30.06992276,0.00859048,1.77004347,-55.12002969,44.96476227,131.78422574,
                0.00026291,0.00005105,0.00035372,218.45945325,-0.32241464,-0.00508664),
}

def planet_helio(name, jd):
    T = (jd - 2451545.0)/36525.0
    a0,e0,I0,L0,w0,n0,ad,ed,Id,Ld,wd,nd = PLANETS[name]
    a = a0 + ad*T; e = e0 + ed*T; I = I0 + Id*T
    L = L0 + Ld*T; wbar = w0 + wd*T; node = n0 + nd*T
    M = norm360(L - wbar)
    w = (wbar - node)
    Mr = M*D2R
    E = Mr
    for _ in range(20):
        dE = (E - e*math.sin(E) - Mr)/(1 - e*math.cos(E))
        E -= dE
        if abs(dE) < 1e-12: break
    xp = a*(math.cos(E) - e)
    yp = a*math.sqrt(1-e*e)*math.sin(E)
    O = node*D2R; inc = I*D2R; om = w*D2R
    xe = (math.cos(om)*math.cos(O) - math.sin(om)*math.sin(O)*math.cos(inc))*xp + (-math.sin(om)*math.cos(O) - math.cos(om)*math.sin(O)*math.cos(inc))*yp
    ye = (math.cos(om)*math.sin(O) + math.sin(om)*math.cos(O)*math.cos(inc))*xp + (-math.sin(om)*math.sin(O) + math.cos(om)*math.cos(O)*math.cos(inc))*yp
    ze = (math.sin(om)*math.sin(inc))*xp + (math.cos(om)*math.sin(inc))*yp
    return xe, ye, ze

def planet_geo(name, jd):
    px,py,pz = planet_helio(name, jd)
    ex,ey,ez = planet_helio('earth', jd)
    x,y,z = px-ex, py-ey, pz-ez
    r = math.sqrt(x*x+y*y+z*z)
    T = (jd - 2451545.0)/36525.0
    eps = (23.439291 - 0.0130042*T)*D2R
    lam = (math.atan2(y,x)/D2R + 1.396971*T + 0.0003086*T*T) % 360
    bet = math.asin(z/r)/D2R
    l = lam*D2R; b = bet*D2R
    ra = math.atan2(math.sin(l)*math.cos(eps) - math.tan(b)*math.sin(eps), math.cos(l))/D2R % 360
    dec = math.asin(math.sin(b)*math.cos(eps) + math.cos(b)*math.sin(eps)*math.sin(l))/D2R
    return ra, dec, r

def gmst(jd):
    T = (jd - 2451545.0)/36525.0
    return norm360(280.46061837 + 360.98564736629*(jd - 2451545.0) + 0.000387933*T*T - T*T*T/38710000)

def altaz(ra, dec, jd, lat, lon):
    lst = gmst(jd) + lon
    H = ((lst - ra + 180) % 360) - 180
    Hr = H*D2R; dr = dec*D2R; pr = lat*D2R
    alt = math.asin(math.sin(pr)*math.sin(dr) + math.cos(pr)*math.cos(dr)*math.cos(Hr))/D2R
    az = math.atan2(math.sin(Hr), math.cos(Hr)*math.sin(pr) - math.tan(dr)*math.cos(pr))/D2R + 180
    return alt, az % 360

def angdiff(a, b):
    d = (a - b + 180) % 360 - 180
    return d

def sep_angle(ra1,dec1,ra2,dec2):
    # angular separation
    r1,r2 = ra1*D2R, ra2*D2R
    d1,d2 = dec1*D2R, dec2*D2R
    c = math.sin(d1)*math.sin(d2) + math.cos(d1)*math.cos(d2)*math.cos(r1-r2)
    return math.acos(max(-1,min(1,c)))/D2R

# ---------------- comparisons against ephem ----------------
def ephem_body(name):
    if name == 'sun': return ephem.Sun()
    if name == 'moon': return ephem.Moon()
    return getattr(ephem, name.capitalize())()

def to_ephem_date(dt):
    return ephem.Date(dt)

lat, lon = 41.9028, 12.4964  # Rome
times = [datetime.datetime(2026,1,15,22,0), datetime.datetime(2026,6,21,21,0),
         datetime.datetime(2026,12,18,21,0), datetime.datetime(2027,3,20,2,0)]
print("== Geocentric RA/Dec comparison (ephem epoch-of-date) ==")
for name in ['sun','moon','mercury','venus','mars','jupiter','saturn','uranus','neptune']:
    worst_ra = worst_dec = 0
    worst_t = None
    for dt in times:
        dt_utc = dt.replace(tzinfo=datetime.timezone.utc)
        jd = jd_from_datetime(dt.replace(tzinfo=None))
        obs = ephem.Observer(); obs.lat=str(lat); obs.lon=str(lon); obs.date=dt_utc
        b = ephem_body(name); b.compute(obs.date, epoch=obs.date)
        e_ra = math.degrees(b.g_ra) if hasattr(b,'g_ra') else None
        # ephem epoch-of-date apparent RA/Dec via a_ra? Compute with epoch=date gives astrometric. Use ra/dec for apparent:
        b.compute(obs)  # apparent topocentric? compute(observer) gives apparent alt-az plus ra/dec (apparent)
        e_ra = math.degrees(b.ra); e_dec = math.degrees(b.dec)
        if name == 'sun': ra, dec, _ = sun_pos(jd)
        elif name == 'moon': ra, dec, *_ = moon_pos(jd)
        else: ra, dec, _ = planet_geo(name, jd)
        dra = angdiff(ra, e_ra); ddec = dec - e_dec
        if abs(dra) > worst_ra: worst_ra = abs(dra); worst_t = dt
        worst_dec = max(worst_dec, abs(ddec))
    print(f"{name:8s} worst dRA {worst_ra:6.2f} deg  dDec {worst_dec:6.2f} deg")

print("== Parallax note: ephem 'compute(observer)' is topocentric/apparent; expected few arcmin to ~1 deg for Moon ==")

print("== Moon phase ==")
for dt in times:
    jd = jd_from_datetime(dt)
    ra_s, dec_s, lam_s = sun_pos(jd)
    ra_m, dec_m, dist, lam_m, lat_m, _ = moon_pos(jd)
    elong = (lam_m - lam_s) % 360
    illum = (1 - math.cos(math.radians(110 if False else 0)))  # placeholder
    # angular separation
    d = sep_angle(ra_m, dec_m, ra_s, dec_s)
    k = (1 - math.cos(d*D2R))/2
    obs = ephem.Observer(); obs.date = dt.replace(tzinfo=datetime.timezone.utc); obs.lat=str(lat); obs.lon=str(lon)
    m = ephem.Moon(); m.compute(obs.date)
    print(dt.date(), f"our illum {k*100:5.1f}%  ephem {m.moon_phase*100:5.1f}%  elong {elong:5.1f}")
