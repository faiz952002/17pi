# Finds candidate photos on Wikimedia Commons (free licences only: public domain, CC0, CC BY, CC BY-SA) for the
# Personal Development cards and saves a 1280 px copy of each with its page, author and licence. Runs in CI
# (.github/workflows/photo-candidates.yml); nothing here goes into the app until a photo is chosen by hand.
import json, os, re, sys, time, urllib.parse, urllib.request

API = 'https://commons.wikimedia.org/w/api.php'
UA = {'User-Agent': '17pi-photo-candidates/1.0 (https://github.com/faiz952002/17pi)'}
TOPICS = {
    'fitness': ['woman running park', 'jogging park morning', 'man running outdoors'],
    'career': ['woman working laptop office', 'office worker laptop', 'businessman laptop'],
    'finance': ['calculator notebook budget', 'calculator money coins', 'budget planning'],
    'relationships': ['family having meal together', 'family picnic park', 'family walking together'],
    'character': ['volunteers helping', 'volunteer cleanup', 'helping elderly'],
    'habits': ['glass of water table', 'morning routine coffee', 'drinking water glass'],
    'journal': ['writing in notebook pen', 'diary writing', 'handwriting notebook'],
    'challenges': ['mountain summit hiker', 'hiker summit', 'climber top mountain'],
    'analytics': ['charts paper desk', 'graph paper analysis', 'business chart paper'],
    'coach': ['mentor conversation', 'two people talking coffee', 'coaching session'],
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
                 'prop': 'imageinfo', 'iiprop': 'url|extmetadata|size|mime', 'iiurlwidth': 1280})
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
            if k >= 6: break
        if k >= 6: break
    print(topic, k)
