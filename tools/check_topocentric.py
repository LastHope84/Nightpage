import math, ephem, datetime
ns = {}
exec(open('reference_check.py').read().split('# ---------------- comparisons')[0], ns)
jd_of, sun_pos, moon_pos, planet_geo = ns['jd_from_datetime'], ns['sun_pos'], ns['moon_pos'], ns['planet_geo']
altaz, gmst = ns['altaz'], ns['gmst']
D2R = math.pi/180

def body_ra_dec(name, jd):
    if name == 'sun': return sun_pos(jd)[:2]
    if name == 'moon': return moon_pos(jd)[:2]
    return planet_geo(name, jd)[:2]

def ephem_body(name):
    return {'sun': ephem.Sun, 'moon': ephem.Moon}.get(name, getattr(ephem, name.capitalize()))

lat, lon = 41.9028, 12.4964
times = [datetime.datetime(2026,1,15,22,0), datetime.datetime(2026,6,21,21,0),
         datetime.datetime(2026,12,18,21,0), datetime.datetime(2027,3,20,2,0)]
print('== geocentric vs ephem g_ra/g_dec ==')
for name in ['sun','moon','mercury','venus','mars','jupiter','saturn','uranus','neptune']:
    worst = 0
    for dt in times:
        jd = jd_of(dt)
        b = ephem_body(name)(); b.compute(dt.replace(tzinfo=datetime.timezone.utc), epoch=dt.replace(tzinfo=datetime.timezone.utc))
        ra, dec = body_ra_dec(name, jd)
        e_ra, e_dec = math.degrees(b.g_ra), math.degrees(b.g_dec)
        dra = ((ra-e_ra+180)%360)-180
        worst = max(worst, abs(dra)*math.cos(math.radians(dec)), abs(dec-e_dec))
    print(f'{name:8s} worst sep {worst:.3f} deg')

print('== topocentric alt/az vs ephem ==')
for name in ['sun','moon','mars','jupiter']:
    worst = 0; worst_t=None
    for dt in times:
        jd = jd_of(dt)
        ra, dec = body_ra_dec(name, jd)
        alt, az = altaz(ra, dec, jd, lat, lon)
        obs = ephem.Observer(); obs.lat=str(lat); obs.lon=str(lon); obs.date=dt.replace(tzinfo=datetime.timezone.utc); obs.pressure=0
        b = ephem_body(name)(); b.compute(obs)
        e_alt, e_az = math.degrees(b.alt), math.degrees(b.az)
        d = max(abs(alt-e_alt), abs(((az-e_az+180)%360)-180)*math.cos(math.radians(alt)))
        if d > worst: worst = d; worst_t = dt
    print(f'{name:8s} worst alt/az {worst:.3f} deg at {worst_t}')

print('== rise/set via numeric search vs ephem ==')
def alt_at(name, instant_local, tz_offset=1):
    # instant_local datetime in local time; convert to UTC
    utc = instant_local - datetime.timedelta(hours=tz_offset)
    jd = jd_of(utc)
    ra, dec = body_ra_dec(name, jd)
    return altaz(ra, dec, jd, lat, lon)[0]

def rise_set(name, day, h0):
    # day: local date; scan local 00:00..24:00 step 10 min, bisect crossings
    t0 = datetime.datetime(day.year, day.month, day.day)
    step = 10/1440
    events = []
    prev_t = t0; prev_a = alt_at(name, t0) - h0
    for i in range(1, 145):
        t = t0 + datetime.timedelta(minutes=10*i)
        a = alt_at(name, t) - h0
        if (prev_a < 0) != (a < 0):
            lo, hi = prev_t, t
            for _ in range(40):
                mid = lo + (hi-lo)/2
                if (alt_at(name, mid)-h0 < 0) == (prev_a < 0): lo = mid
                else: hi = mid
            e = lo + (hi-lo)/2
            events.append(('rise' if a > 0 else 'set', e))
        prev_t, prev_a = t, a
    return events

def ephem_rs(name, day, tz_offset=1, h0=None):
    obs = ephem.Observer(); obs.lat=str(lat); obs.lon=str(lon)
    obs.elevation = 0
    b = ephem_body(name)()
    start = datetime.datetime(day.year, day.month, day.day) - datetime.timedelta(hours=tz_offset)
    obs.date = start.replace(tzinfo=datetime.timezone.utc) if start.tzinfo is None else start
    if h0 is not None: obs.horizon = str(h0)
    res = []
    try:
        r = obs.next_rising(b, use_center=True)
        s = obs.next_setting(b, use_center=True)
        res = [('rise', r.datetime().replace(tzinfo=datetime.timezone.utc) + datetime.timedelta(hours=tz_offset)),
               ('set', s.datetime().replace(tzinfo=datetime.timezone.utc) + datetime.timedelta(hours=tz_offset))]
    except Exception as ex:
        res = [('err', str(ex))]
    return res

for name, h0 in [('sun', -0.833), ('moon', 0.125), ('jupiter', -0.5667)]:
    for day in [datetime.date(2026,1,15), datetime.date(2026,6,21), datetime.date(2026,12,18)]:
        ours = rise_set(name, day, h0)
        mine_rise = ours[0][1] if ours else None
        mine_set = ours[1][1] if len(ours) > 1 else None
        eph = ephem_rs(name, day)
        print(name, day, 'ours', [(k, t.strftime('%H:%M')) for k,t in ours], 'ephem', [(k, t.strftime('%H:%M') if hasattr(t,'strftime') else t) for k,t in eph])
