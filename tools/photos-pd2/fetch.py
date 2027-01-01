"""Gets chosen Commons files (free licences only) at up to 2400 px with their licence data, for review."""
import io, json, os, re, sys, time, urllib.parse, urllib.request
from PIL import Image
UA = {"User-Agent": "17pi-photos/1.0 (https://github.com/faiz952002/17pi)"}
FREE = re.compile(r'^(cc0|public domain|pd|cc by(-sa)? [0-9.]+( [a-z]+)?|cc by(-sa)?)$', re.I)
out = sys.argv[1]; os.makedirs(out, exist_ok=True)
for line in open("tools/photos-pd2/list.txt"):
    if not line.strip(): continue
    name, title = line.rstrip("\n").split("\t")
    q = urllib.parse.urlencode({"action": "query", "titles": "File:" + title, "prop": "imageinfo", "iiprop": "url|extmetadata|size", "iiurlwidth": 2400, "format": "json"})
    d = None
    for i in range(5):
        try:
            d = json.load(urllib.request.urlopen(urllib.request.Request("https://commons.wikimedia.org/w/api.php?" + q, headers=UA), timeout=40)); break
        except Exception as e:
            print("retry", name, e, flush=True); time.sleep(5 * (i + 1))
    page = next(iter(d["query"]["pages"].values()))
    ii = (page.get("imageinfo") or [{}])[0]; m = ii.get("extmetadata", {})
    lic = m.get("LicenseShortName", {}).get("value", "")
    meta = {"title": title, "page": ii.get("descriptionurl"), "licence": lic, "licence_url": m.get("LicenseUrl", {}).get("value", ""),
            "author": re.sub("<[^>]+>", "", m.get("Artist", {}).get("value", "")).strip(), "size": [ii.get("width"), ii.get("height")], "free": bool(FREE.match(lic))}
    print(name, meta, flush=True)
    json.dump(meta, open(f"{out}/{name}.json", "w"), ensure_ascii=False, indent=1)
    if not meta["free"] or not ii.get("thumburl"): continue
    data = urllib.request.urlopen(urllib.request.Request(ii["thumburl"], headers=UA), timeout=60).read()
    Image.open(io.BytesIO(data)).convert("RGB").save(f"{out}/{name}.jpg", quality=92)
    time.sleep(1)
