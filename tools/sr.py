# Upscale the home-screen pictures 4x with EDSR (OpenCV dnn_superres), then a gentle sharpen; writes out/*.webp
import cv2, glob, os
from PIL import Image
sr = cv2.dnn_superres.DnnSuperResImpl_create()
sr.readModel('EDSR_x4.pb'); sr.setModel('edsr', 4)
os.makedirs('out', exist_ok=True)
for f in sorted(glob.glob('src/*.png')):
    name = os.path.basename(f)[:-4]
    im = cv2.imread(f)
    im = cv2.fastNlMeansDenoisingColored(im, None, 3, 3, 7, 21)  # remove compression noise first
    up = sr.upsample(im)
    if name == 'hero':
        up = cv2.resize(up, (up.shape[1] // 2, up.shape[0] // 2), interpolation=cv2.INTER_AREA)  # 1682 wide is plenty
    bl = cv2.GaussianBlur(up, (0, 0), 1.2)
    up = cv2.addWeighted(up, 1.25, bl, -0.25, 0)
    Image.fromarray(cv2.cvtColor(up, cv2.COLOR_BGR2RGB)).save(f'out/home_{name}.webp', 'WEBP', quality=90)
    print(name, im.shape, '->', up.shape)
