import re,base64,os
d={}
for l in open('pi17shot.txt',errors='ignore'):
    m=re.search(r'PI17SHOT\S*\s*:?\s*(\w+) (\d+)/(\d+) ([A-Za-z0-9+/=]+)',l)
    if m: d.setdefault(m[1],{})[int(m[2])]=(int(m[3]),m[4])
os.makedirs('tools/ad/out',exist_ok=True)
for n,c in d.items():
    t=next(iter(c.values()))[0]
    if len(c)!=t: print(n,'incomplete',len(c),t); continue
    open(f'tools/ad/out/{n}.jpg','wb').write(base64.b64decode(''.join(c[i][1] for i in range(1,t+1)))); print(n,'ok')
