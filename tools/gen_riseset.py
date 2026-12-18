import math, ephem, datetime
from zoneinfo import ZoneInfo
ns={}
exec(open('reference_check.py').read().split('# ---------------- comparisons')[0], ns)
lat, lon = 41.9028, 12.4964
rome = ZoneInfo('Europe/Rome')

H0 = {'sun': -0.833, 'moon': 0.125}
def ephem_events(name, local_date):
    cls = {'sun': ephem.Sun, 'moon': ephem.Moon}.get(name, getattr(ephem, name.capitalize()))
    b = cls()
    start_local = datetime.datetime.combine(local_date, datetime.time(0,0), tzinfo=rome)
    obs = ephem.Observer(); obs.lat=str(lat); obs.lon=str(lon); obs.elevation=0; obs.pressure=0
    obs.date = start_local.astimezone(datetime.timezone.utc)
    obs.horizon = str(H0.get(name, -0.5667))
    out=[]
    try:
        r = obs.next_rising(b, use_center=True)
        s = obs.next_setting(b, use_center=True)
        for kind, d in [('rise', r), ('set', s)]:
            utc = d.datetime().replace(tzinfo=datetime.timezone.utc)
            loc = utc.astimezone(rome)
            if loc.date() == local_date:
                out.append((kind, loc.strftime('%H:%M:%S')))
    except Exception as ex:
        out.append(('err', str(ex)))
    return out

for name in ['sun','moon','jupiter','mars']:
    for d in [datetime.date(2026,1,15), datetime.date(2026,6,21), datetime.date(2026,12,18)]:
        print(name, d, ephem_events(name, d))
