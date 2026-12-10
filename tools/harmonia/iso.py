"""Kit da Harmonia: modelos em elementos (formato JSON do Minecraft) + prévia isométrica."""
import json, math, os
from PIL import Image, ImageDraw

VAN = '/tmp/van/assets/minecraft/textures/'
MOD = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/mistech/textures/')
_cache = {}

def tex(name):
    """'minecraft:block/x' ou 'mistech:block/x' ou caminho/Image."""
    if isinstance(name, Image.Image):
        return name.convert('RGBA')
    if name in _cache:
        return _cache[name]
    if name.endswith('@g'):  # folhagem cinza vanilla: pinta de verde como o bioma faria
        base = tex(name[:-2]).copy()
        px = base.load()
        for y in range(base.height):
            for x in range(base.width):
                r, g, b, a = px[x, y]
                px[x, y] = (r * 110 // 255, g * 165 // 255, b * 75 // 255, a)
        _cache[name] = base
        return base
    ns, path = name.split(':')
    base = VAN if ns == 'minecraft' else (MOD if ns == 'mistech' else ns)
    im = Image.open(base + path + '.png').convert('RGBA')
    if im.height > im.width:
        im = im.crop((0, 0, im.width, im.width))
    _cache[name] = im
    return im

def box(fr, to, tex, faces='all', uv=None, rot=None, shade=True, frot=None, emissive=False, cull=None):
    """tex: str ou dict face->str. uv: dict face->(u0,v0,u1,v1). rot: (axis, angle, origin). frot: dict face->90/180/270."""
    fs = ['north', 'south', 'east', 'west', 'up', 'down'] if faces == 'all' else list(faces)
    t = tex if isinstance(tex, dict) else {f: tex for f in fs}
    return {'from': list(fr), 'to': list(to), 'tex': t, 'faces': fs, 'uv': uv or {}, 'rot': rot, 'shade': shade,
            'frot': frot or {}, 'emissive': emissive, 'cull': cull or []}

def auto_uv(e, f):
    (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
    if f in ('up', 'down'):
        return (x0, z0, x1, z1)
    if f in ('north', 'south'):
        return (x0, 16 - y1, x1, 16 - y0) if f == 'south' else (16 - x1, 16 - y1, 16 - x0, 16 - y0)
    return (z0, 16 - y1, z1, 16 - y0) if f == 'west' else (16 - z1, 16 - y1, 16 - z0, 16 - y0)

def corners(e, f):
    """4 cantos 3D na ordem da textura: topo-esq, topo-dir, base-dir, base-esq."""
    (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
    c = {
        'up': [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        'down': [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
        'south': [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        'north': [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        'east': [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        'west': [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
    }[f]
    if e['rot']:
        ax, ang, o = e['rot']
        a = math.radians(ang)
        out = []
        for p in c:
            q = [p[i] - o[i] for i in range(3)]
            i, j = {'x': (1, 2), 'y': (2, 0), 'z': (0, 1)}[ax]
            qi, qj = q[i], q[j]
            q[i], q[j] = qi * math.cos(a) - qj * math.sin(a), qi * math.sin(a) + qj * math.cos(a)
            out.append(tuple(q[k] + o[k] for k in range(3)))
        c = out
    return c

NORMAL_SHADE = {'up': 1.0, 'down': 0.5, 'north': 0.8, 'south': 0.8, 'east': 0.6, 'west': 0.6}

def render(elems, size=512, yaw=45, pitch=30, bg=(42, 40, 48, 255), offset=(0, 0, 0), scale=None):
    """Prévia isométrica. Cada texel vira um polígono; ordem do pintor por profundidade."""
    s = scale or size / 34.0
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    def proj(p):
        x, y, z = p[0] - 8 + offset[0], p[1] - 8 + offset[1], p[2] - 8 + offset[2]
        rx = x * cy - z * sy
        rz = x * sy + z * cy
        ry = y * cp - rz * sp
        d = y * sp + rz * cp
        return (size / 2 + rx * s, size / 2 - ry * s, d)
    view = (sy * cp, sp, cy * cp)  # direção para a câmera em coords do mundo (aprox.)
    polys = []
    for e in elems:
        for f in e['faces']:
            c = corners(e, f)
            # normal da face
            ax = [c[1][i] - c[0][i] for i in range(3)]
            bx = [c[3][i] - c[0][i] for i in range(3)]
            n = (ax[1] * bx[2] - ax[2] * bx[1], ax[2] * bx[0] - ax[0] * bx[2], ax[0] * bx[1] - ax[1] * bx[0])
            n = tuple(-v for v in n)
            ln = math.sqrt(sum(v * v for v in n)) or 1
            n = tuple(v / ln for v in n)
            vis = n[0] * sy * cp + n[1] * sp + n[2] * cy * cp
            if vis <= 0.01 and f not in e.get('both', ()):
                continue
            light = 0.5 + 0.5 * max(0, n[1]) + 0.3 * abs(n[2]) * 0 + (0.3 * abs(n[2]) + 0.1 * abs(n[0]) if n[1] < 0.5 else 0)
            light = min(1.0, 0.55 + 0.45 * max(n[1], 0) + 0.25 * abs(n[2])) if e['shade'] else 1.0
            im = tex(e['tex'][f])
            u0, v0, u1, v1 = e['uv'].get(f, auto_uv(e, f))
            W = im.width / 16.0
            r = e['frot'].get(f, 0)
            nu = max(1, int(round(abs(u1 - u0))))
            nv = max(1, int(round(abs(v1 - v0))))
            if r in (90, 270):
                nu, nv = nv, nu
            for iu in range(nu):
                for iv in range(nv):
                    fu, fv = (iu + 0.5) / nu, (iv + 0.5) / nv
                    r = e['frot'].get(f, 0)
                    for _ in range(r // 90):
                        fu, fv = fv, 1 - fu
                    tu = u0 + (u1 - u0) * fu
                    tv = v0 + (v1 - v0) * fv
                    px = im.getpixel((int(math.floor(tu * W)) % im.width, int(math.floor(tv * W)) % im.height))
                    if px[3] < 8:
                        continue
                    def lerp(a, b, t):
                        return tuple(a[k] + (b[k] - a[k]) * t for k in range(3))
                    def at(fu, fv):
                        top = lerp(c[0], c[1], fu)
                        bot = lerp(c[3], c[2], fu)
                        return lerp(top, bot, fv)
                    q = [at(iu / nu, iv / nv), at((iu + 1) / nu, iv / nv), at((iu + 1) / nu, (iv + 1) / nv), at(iu / nu, (iv + 1) / nv)]
                    pq = [proj(p) for p in q]
                    depth = sum(p[2] for p in pq) / 4
                    emissive = e.get('emissive', False)
                    L = 1.0 if emissive else light
                    col = tuple(min(255, int(px[k] * L)) for k in range(3)) + (px[3],)
                    polys.append((depth, [(p[0], p[1]) for p in pq], col))
    polys.sort(key=lambda t: t[0])
    img = Image.new('RGBA', (size, size), bg)
    d = ImageDraw.Draw(img)
    layer = None
    for _, pts, col in polys:
        if col[3] == 255:
            if layer is not None:
                img.alpha_composite(layer)
                layer = None
                d = ImageDraw.Draw(img)
            d.polygon(pts, fill=col, outline=col)
        else:
            if layer is None:
                layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
                ld = ImageDraw.Draw(layer)
            ld.polygon(pts, fill=col, outline=col)  # contorno: sem frestas entre texels do vidro
    if layer is not None:
        img.alpha_composite(layer)
    return img

def to_json(elems, textures, parent='minecraft:block/block', extra=None):
    """Exporta para o formato de modelo do Minecraft. textures: dict nome->id; elementos usam ids, convertidos em #nome."""
    inv = {v: k for k, v in textures.items() if k != 'particle'}
    out = {'parent': parent, 'textures': textures, 'elements': []}
    for e in elems:
        je = {'from': e['from'], 'to': e['to'], 'faces': {}}
        if not e['shade']:
            je['shade'] = False
        if e.get('emissive'):
            je['light_emission'] = 15
        if e['rot']:
            ax, ang, o = e['rot']
            je['rotation'] = {'angle': ang, 'axis': ax, 'origin': list(o)}
        for f in e['faces']:
            fd = {'texture': '#' + inv[e['tex'][f]] if not isinstance(e['tex'][f], Image.Image) else '#missing'}
            if f in e['uv']:
                fd['uv'] = list(e['uv'][f])
            if e['frot'].get(f):
                fd['rotation'] = e['frot'][f]
            if e.get('cull') and f in e['cull']:
                fd['cullface'] = f
            je['faces'][f] = fd
        out['elements'].append(je)
    if extra:
        out.update(extra)
    return out

def sheet(images, labels=None, pad=8, bg=(30, 28, 36, 255)):
    w = sum(i.width for i in images) + pad * (len(images) + 1)
    h = max(i.height for i in images) + pad * 2 + (24 if labels else 0)
    out = Image.new('RGBA', (w, h), bg)
    x = pad
    d = ImageDraw.Draw(out)
    for k, i in enumerate(images):
        out.paste(i, (x, pad), i)
        if labels:
            d.text((x + 6, pad + i.height + 4), labels[k], fill=(230, 220, 240, 255))
        x += i.width + pad
    return out
