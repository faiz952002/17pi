# Minimal float TFLite interpreter in numpy, enough for 17π's model (GantMan nsfw_model v1.1.0, MobileNet v2, float16
# weights). Used by eval_folder.py where no TFLite runtime can be installed. Set NSFW_TFLITE to the model path.
# It was checked by hand on screenshots (Dec 2026); compare with the real runtime before trusting small differences.
import flatbuffers, numpy as np, sys
from flatbuffers import table, number_types as N
import os
B = open(os.environ.get('NSFW_TFLITE', 'nsfw.tflite'),'rb').read()
def root(buf):
    n = flatbuffers.encode.Get(N.UOffsetTFlags.packer_type, buf, 0); t = table.Table(buf, n); return t
def fld(t, i): return t.Offset(4 + 2*i)
def scalar(t, i, fl, d=0):
    o = fld(t, i); return t.Get(fl, o + t.Pos) if o else d
def vec_tables(t, i):
    o = fld(t, i)
    if not o: return []
    n = t.VectorLen(o); s = t.Vector(o); out = []
    for k in range(n):
        x = t.Indirect(s + 4*k); out.append(table.Table(t.Bytes, x))
    return out
def vec_np(t, i, dt):
    o = fld(t, i)
    if not o: return np.array([], dt)
    return t.GetVectorAsNumpy(N.Int32Flags if dt == np.int32 else N.Uint8Flags, o)
def sub(t, i):
    o = fld(t, i)
    if not o: return None
    return table.Table(t.Bytes, t.Indirect(o + t.Pos))
def string(t, i):
    o = fld(t, i); return t.String(o + t.Pos).decode() if o else ''
M = root(B)
codes = [max(scalar(c, 0, N.Int8Flags), scalar(c, 3, N.Int32Flags)) for c in vec_tables(M, 1)]
bufs = [vec_np(b, 0, np.uint8) for b in vec_tables(M, 4)]
G = vec_tables(M, 2)[0]
T = vec_tables(G, 0)
tensors = []
for x in T:
    shape = vec_np(x, 0, np.int32); typ = scalar(x, 1, N.Int8Flags); bi = scalar(x, 2, N.Uint32Flags)
    data = bufs[bi] if bi < len(bufs) else np.array([], np.uint8)
    tensors.append(dict(shape=tuple(shape), type=typ, name=string(x, 3), data=data))
ins = list(vec_np(G, 1, np.int32)); outs = list(vec_np(G, 2, np.int32)); ops = vec_tables(G, 3)
def const(i):
    t = tensors[i]; d = t['data']
    if len(d) == 0: return None
    dt = {0: np.float32, 1: np.float16, 2: np.int32}[t['type']]
    return np.frombuffer(d.tobytes(), dt).reshape(t['shape'])
ACT = {0: lambda x: x, 1: lambda x: np.maximum(x, 0), 3: lambda x: np.clip(x, 0, 6)}
def pad_same(x, kh, kw, sh, sw):
    H, W = x.shape[1:3]
    oh, ow = -(-H // sh), -(-W // sw)
    ph = max((oh - 1) * sh + kh - H, 0); pw = max((ow - 1) * sw + kw - W, 0)
    return np.pad(x, ((0,0),(ph//2, ph-ph//2),(pw//2, pw-pw//2),(0,0))), oh, ow
def conv(x, w, b, sh, sw, same, depthwise=False):
    # w: conv [O,kh,kw,I]; depthwise [1,kh,kw,C]
    kh, kw = w.shape[1:3]
    if same: x, oh, ow = pad_same(x, kh, kw, sh, sw)
    else: oh, ow = (x.shape[1]-kh)//sh+1, (x.shape[2]-kw)//sw+1
    cols = np.stack([x[:, i:i+sh*oh:sh, j:j+sw*ow:sw, :] for i in range(kh) for j in range(kw)], axis=3)  # N,oh,ow,K,C
    if depthwise:
        y = np.einsum('nhwkc,kc->nhwc', cols, w.reshape(kh*kw, -1))
    else:
        y = np.einsum('nhwkc,okc->nhwo', cols, w.reshape(w.shape[0], kh*kw, -1))
    return y + (b if b is not None else 0)
def run(img):
    v = {ins[0]: img}
    get = lambda i: v[i] if i in v else const(i)
    for op in ops:
        code = codes[scalar(op, 0, N.Uint32Flags)]
        I = list(vec_np(op, 1, np.int32)); O = list(vec_np(op, 2, np.int32)); opt = sub(op, 4)
        if code == 3:  # CONV_2D
            same = scalar(opt, 0, N.Int8Flags) == 0; sw = scalar(opt, 1, N.Int32Flags); sh = scalar(opt, 2, N.Int32Flags); a = scalar(opt, 3, N.Int8Flags)
            y = ACT[a](conv(get(I[0]), get(I[1]), get(I[2]) if len(I) > 2 and I[2] >= 0 else None, sh, sw, same))
        elif code == 4:  # DEPTHWISE_CONV_2D
            same = scalar(opt, 0, N.Int8Flags) == 0; sw = scalar(opt, 1, N.Int32Flags); sh = scalar(opt, 2, N.Int32Flags); a = scalar(opt, 4, N.Int8Flags)
            y = ACT[a](conv(get(I[0]), get(I[1]), get(I[2]) if len(I) > 2 and I[2] >= 0 else None, sh, sw, same, True))
        elif code == 0:  # ADD
            a = scalar(opt, 0, N.Int8Flags) if opt else 0; y = ACT[a](get(I[0]) + get(I[1]))
        elif code == 9:  # FULLY_CONNECTED
            a = scalar(opt, 0, N.Int8Flags) if opt else 0; x = get(I[0]).reshape(1, -1); w = get(I[1])
            y = x @ w.T + (get(I[2]) if len(I) > 2 and I[2] >= 0 else 0); y = ACT[a](y)
        elif code == 25:  # SOFTMAX
            x = get(I[0]); e = np.exp(x - x.max(-1, keepdims=True)); y = e / e.sum(-1, keepdims=True)
        elif code == 40:  # MEAN
            y = get(I[0]).mean(axis=tuple(int(a) for a in np.atleast_1d(get(I[1]).astype(int) if get(I[1]).dtype != np.int32 else get(I[1]))), keepdims=bool(scalar(opt, 0, N.BoolFlags)) if opt else False)
        elif code == 1:  # AVERAGE_POOL_2D (global in this model)
            x = get(I[0]); fw = scalar(opt, 3, N.Int32Flags); fh = scalar(opt, 4, N.Int32Flags); assert (fh, fw) == x.shape[1:3], (fh, fw, x.shape)
            y = x.mean(axis=(1, 2), keepdims=True)
        elif code == 6:  # DEQUANTIZE (float16 weights)
            y = get(I[0]).astype(np.float32)
        elif code == 18:  # MUL
            a = scalar(opt, 0, N.Int8Flags) if opt else 0; y = ACT[a](get(I[0]) * get(I[1]))
        elif code == 41:  # SUB
            a = scalar(opt, 0, N.Int8Flags) if opt else 0; y = ACT[a](get(I[0]) - get(I[1]))
        elif code == 22:  # RESHAPE
            shp = tensors[O[0]]['shape']; y = get(I[0]).reshape(shp)
        elif code == 34:  # PAD
            p = get(I[1]); y = np.pad(get(I[0]), [tuple(r) for r in p.astype(int)])
        elif code == 21:  # RELU6
            y = np.clip(get(I[0]), 0, 6)
        elif code == 19:  # RELU
            y = np.maximum(get(I[0]), 0)
        else:
            raise SystemExit(f'op {code} not supported')
        v[O[0]] = y.astype(np.float32)
    return v[outs[0]]

def classify(pil):
    im = pil.convert('RGB').resize((224, 224), 2)  # bilinear, like Bitmap scaling
    x = (np.asarray(im, np.float32) / 255.0)[None]
    p = run(x)[0]; return dict(zip(['drawings','hentai','neutral','porn','sexy'], [round(float(a), 3) for a in p]))
