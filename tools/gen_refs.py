import math, ephem, datetime, json
from zoneinfo import ZoneInfo
ns={}
exec(open('reference_check.py').read().split('# ---------------- comparisons')[0], ns)
D2R=math.pi/180
lat, lon = 41.9028, 12.4964
rome = ZoneInfo('Europe/Rome')

def ephem_geocentric(name, dt):
    b = {'sun': ephem.Sun, 'moon': ephem.Moon}.get(name, getattr(ephem, name.capitalize()))()
    b.compute(dt.replace(tzinfo=datetime.timezone.utc), epoch=dt.replace(tzinfo=datetime.timezone.utc))
    return math.degrees(b.g_ra), math.degrees(b.g_dec)

def ephem_altaz(name, dt, pressure=0.0):
    obs = ephem.Observer(); obs.lat=str(lat); obs.lon=str(lon); obs.date=dt.replace(tzinfo=datetime.timezone.utc); obs.pressure=pressure
    b = {'sun': ephem.Sun, 'moon': ephem.Moon}.get(name, getattr(ephem, name.capitalize()))()
    b.compute(obs)
    return math.degrees(b.alt), math.degrees(b.az)

times = ['2026-01-15T22:00:00','2026-06-21T21:00:00','2026-12-18T21:00:00','2027-03-20T02:00:00']
out = {'bodies': {}}
for t in times:
    dt = datetime.datetime.fromisoformat(t)
    row = {'utc': t}
    for name in ['sun','moon','mercury','venus','mars','jupiter','saturn','uranus','neptune']:
        ra, dec = ephem_geocentric(name, dt)
        alt, az = ephem_altaz(name, dt)
        d = {'ra': round(ra,4), 'dec': round(dec,4), 'alt': round(alt,3), 'az': round(az,3)}
        if name == 'moon':
            m = ephem.Moon(); m.compute(dt.replace(tzinfo=datetime.timezone.utc))
            d['illum'] = round(m.moon_phase*100, 2)
            d['distanceKm'] = round(m.earth_distance*149597870.7, 0)
        row[name] = d
    out['bodies'][t] = row
print(json.dumps(out, indent=1)[:4000])
