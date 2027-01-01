# Finds candidate photos on Wikimedia Commons (free licences only: public domain, CC0, CC BY, CC BY-SA) for the
# Personal Development cards and saves a 1280 px copy of each with its page, author and licence. Runs in CI
# (.github/workflows/photo-candidates.yml); nothing here goes into the app until a photo is chosen by hand.
import json, os, re, sys, time, urllib.parse, urllib.request

API = 'https://commons.wikimedia.org/w/api.php'
UA = {'User-Agent': '17pi-photo-candidates/1.0 (https://github.com/faiz952002/17pi)'}
TOPICS = {
    'self': ['man reading book sunrise', 'person reading book park', 'woman reading book bench'],
    'communication': ['public speaking podium speaker audience', 'presentation speaker audience', 'two people talking conversation cafe'],
    'spiritual': ['Quran open book rehal', 'Quran reading', 'mosque interior prayer hall'],
    'creativity': ['paint brushes palette colors', 'artist painting canvas', 'watercolor paints brushes'],
}
FREE = re.compile(r'^(cc0|public domain|pd|cc by(-sa)? [0-9.]+|cc by(-sa)?)', re.I)

def get(params):
    q = urllib.parse.urlencode({**params, 'format': 'json'})
    for i in range(8):   # the search answers "too busy" now and then
        with urllib.request.urlopen(urllib.request.Request(f'{API}?{q}', headers=UA), timeout=60) as r:
            d = json.load(r)
        if 'too-busy' not in str(d.get('error', {}).get('code', '')): return d
        time.sleep(15 * (i + 1))
    return d

out = sys.argv[1]; os.makedirs(out, exist_ok=True)
for topic, queries in TOPICS.items():
    k = 0
    for q in queries:
        d = get({'action': 'query', 'generator': 'search', 'gsrnamespace': 6, 'gsrsearch': f'{q} filetype:bitmap', 'gsrlimit': 40,
                 'prop': 'imageinfo', 'iiprop': 'url|extmetadata|size|mime', 'iiurlwidth': 2000})
        pages = sorted(d.get('query', {}).get('pages', {}).values(), key=lambda p: p.get('index', 0))
        print(q, 'results', len(pages), [((p.get('imageinfo') or [{}])[0].get('extmetadata', {}).get('LicenseShortName', {}).get('value'), (p.get('imageinfo') or [{}])[0].get('mime'), (p.get('imageinfo') or [{}])[0].get('width')) for p in pages[:4]], (d.get('error') or ''))
        for p in pages:
            ii = (p.get('imageinfo') or [{}])[0]; m = ii.get('extmetadata', {})
            lic = m.get('LicenseShortName', {}).get('value', '')
            if not FREE.match(lic) or ii.get('mime') != 'image/jpeg' or ii.get('width', 0) < 1600 or ii.get('width', 0) < ii.get('height', 1): continue
            k += 1; name = f'{topic}-{k:02d}'
            urllib.request.urlretrieve if False else None
            with urllib.request.urlopen(urllib.request.Request(ii['thumburl'], headers=UA), timeout=60) as r: open(f'{out}/{name}.jpg', 'wb').write(r.read())
            meta = {'title': p['title'], 'page': ii.get('descriptionurl'), 'licence': lic, 'licence_url': m.get('LicenseUrl', {}).get('value', ''),
                    'author': re.sub('<[^>]+>', '', m.get('Artist', {}).get('value', '')).strip(), 'credit': re.sub('<[^>]+>', '', m.get('Credit', {}).get('value', '')).strip(),
                    'description': re.sub('<[^>]+>', '', m.get('ImageDescription', {}).get('value', '')).strip()[:300], 'size': [ii.get('width'), ii.get('height')]}
            json.dump(meta, open(f'{out}/{name}.json', 'w'), ensure_ascii=False, indent=1)
            time.sleep(0.5)
            if k >= 8: break
        if k >= 8: break
    print(topic, k)
