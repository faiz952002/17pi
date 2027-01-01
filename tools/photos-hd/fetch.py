"""Downloads the Personal Development photos again at full size (same Commons files as docs/PHOTOS.md) and saves
1600 x 900 banner crops as pd_<name>_wide.webp. Runs in GitHub Actions (the workspace has no web access)."""
import io, sys, time, urllib.parse, urllib.request
from PIL import Image
UA = {"User-Agent": "17pi-photos/1.0 (https://github.com/faiz952002/17pi)"}
out = sys.argv[1]
for line in open("tools/photos-hd/list.txt"):
    name, file = line.rstrip("\n").split("\t")
    import os
    if os.path.exists(f"{out}/{name}_orig.jpg") and name != "pd_challenges": continue
    file = urllib.parse.unquote(file)
    url = "https://commons.wikimedia.org/w/index.php?title=Special:Redirect/file/" + urllib.parse.quote(file) + "&width=2400"
    for attempt in range(4):
        try:
            data = urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60).read(); break
        except Exception as e:
            print("retry", name, e); time.sleep(5 * (attempt + 1))
    im = Image.open(io.BytesIO(data)).convert("RGB")
    im.save(f"{out}/{name}_orig.jpg", quality=92)
    print(name, im.size)
    time.sleep(1)
