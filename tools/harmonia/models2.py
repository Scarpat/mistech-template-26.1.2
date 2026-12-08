"""Modelos v2 da fatia 1 da Harmonia + prévias (PNG e GIF animado)."""
import sys
from PIL import Image
import iso, textures as T, tex2, tex3
from models import shift, extra_textures

C = 'mistech:block/'
RIM = C + 'copper_pipe_flange'
BODY = C + 'copper_pipe_body'
FLOW = C + 'copper_pipe_flow'
PD = 'minecraft:block/polished_deepslate'
SIDES = ['north', 'south', 'east', 'west']

# ---------------- Cano ----------------
def flange(d, stage=''):
    r = C + stage + 'copper_pipe_flange'
    a, b = 4.5, 11.5
    return {
        'north': iso.box((a, a, 0), (b, b, 1), r, cull=['north']),
        'south': iso.box((a, a, 15), (b, b, 16), r, cull=['south']),
        'west': iso.box((0, a, a), (1, b, b), r, cull=['west']),
        'east': iso.box((15, a, a), (16, b, b), r, cull=['east']),
        'down': iso.box((a, 0, a), (b, 1, b), r, cull=['down']),
        'up': iso.box((a, 15, a), (b, 16, b), r, cull=['up']),
    }[d]

def tube(axis, lo, hi, tex, rows=(5, 11), inset=0.0, emissive=False):
    a, b = 5 + inset, 11 - inset
    uvs = lambda fs: {f: (lo, rows[0], hi, rows[1]) for f in fs}
    if axis == 'z':
        return iso.box((a, a, lo), (b, b, hi), tex, faces=['east', 'west', 'up', 'down'], uv=uvs(['east', 'west', 'up', 'down']),
                       frot={'up': 90, 'down': 90}, emissive=emissive)
    if axis == 'x':
        return iso.box((lo, a, a), (hi, b, b), tex, faces=['north', 'south', 'up', 'down'], uv=uvs(['north', 'south', 'up', 'down']), emissive=emissive)
    return iso.box((a, lo, a), (b, hi, b), tex, faces=SIDES, uv=uvs(SIDES), frot={f: 90 for f in SIDES}, emissive=emissive)

def band(axis, lo, hi, stage=''):
    r = C + stage + 'copper_pipe_flange'
    a, b = 4.75, 11.25
    if axis == 'z':
        return iso.box((a, a, lo), (b, b, hi), r)
    if axis == 'x':
        return iso.box((lo, a, a), (hi, b, b), r)
    return iso.box((a, lo, a), (b, hi, b), r)

def pipe_straight(axis, stage='', flow=FLOW):
    body = C + stage + 'copper_pipe_body'
    ends = {'z': ('north', 'south'), 'x': ('west', 'east'), 'y': ('down', 'up')}[axis]
    return [tube(axis, 1, 4, body), tube(axis, 12, 15, body),
            tube(axis, 4, 12, flow, rows=(6, 10), inset=0.25, emissive=True),
            band(axis, 3.5, 4.5, stage), band(axis, 11.5, 12.5, stage),
            flange(ends[0], stage), flange(ends[1], stage)]

def pipe_core(stage=''):
    return [iso.box((4.5, 4.5, 4.5), (11.5, 11.5, 11.5), C + stage + 'copper_pipe_flange')]

def pipe_arm(d, stage=''):
    body = C + stage + 'copper_pipe_body'
    axis = {'north': 'z', 'south': 'z', 'west': 'x', 'east': 'x', 'up': 'y', 'down': 'y'}[d]
    lo, hi = (1, 4.5) if d in ('north', 'west', 'down') else (11.5, 15)
    return [tube(axis, lo, hi, body), flange(d, stage)]

# ---------------- Fornalha Rúnica (frente = norte) ----------------
def furnace():
    e = []
    e.append(iso.box((0, 0, 0), (16, 2, 16), PD))
    e.append(iso.box((1, 2, 1), (15, 13, 15), 'minecraft:block/deepslate_bricks'))
    for x, z in ((0, 0), (14, 0), (0, 14), (14, 14)):
        e.append(iso.box((x, 2, z), (x + 2, 13, z + 2), RIM))
    e.append(iso.box((0, 13, 0), (16, 14, 16), RIM))
    e.append(iso.box((0.5, 14, 0.5), (15.5, 15, 15.5), PD))
    e.append(iso.box((3, 15, 3), (13, 15.5, 13), C + 'rune_furnace_top', faces=['up', 'north', 'south', 'east', 'west'], emissive=True))
    # boca da fornalha: moldura saliente, fundo em brasa, grade
    e += [iso.box((3.5, 3, -0.75), (4.5, 9.5, 1), RIM), iso.box((11.5, 3, -0.75), (12.5, 9.5, 1), RIM),
          iso.box((4.5, 8.5, -0.75), (11.5, 9.5, 1), RIM), iso.box((4.5, 3, -0.75), (11.5, 4, 1), RIM)]
    e.append(iso.box((4.5, 4, 0.5), (11.5, 8.5, 1), C + 'rune_furnace_ember', faces=['north'], emissive=True))
    for x in (5.75, 7.75, 9.75):
        e.append(iso.box((x, 4, -0.5), (x + 0.5, 8.5, 0), 'minecraft:block/blackstone'))
    # placa da runa no tampo
    e.append(iso.box((5, 10.25, 0.25), (11, 12.75, 1), C + 'rune_furnace_plate', uv={'north': (2, 9, 14, 14)}))
    g = iso.box((5, 10.25, 0.2), (11, 12.75, 0.25), C + 'rune_furnace_plate_glow', faces=['north'], uv={'north': (2, 9, 14, 14)}, emissive=True)
    e.append(g)
    # mostrador de Vibe na lateral leste
    e.append(iso.box((15, 6, 5.5), (15.75, 11, 10.5), RIM))
    e.append(iso.box((15.75, 6, 5.5), (15.8, 11, 10.5), C + 'vibe_gauge', faces=['east'], uv={'east': (0, 0, 16, 16)}))
    # chaminé atrás, à direita
    e.append(tube('y', 15, 22, BODY))
    e[-1]['from'][0] += 4; e[-1]['to'][0] += 4; e[-1]['from'][2] += 4; e[-1]['to'][2] += 4
    for y in (16, 19.5):
        b = band('y', y, y + 1)
        b['from'][0] += 4; b['to'][0] += 4; b['from'][2] += 4; b['to'][2] += 4
        e.append(b)
    e.append(iso.box((8.5, 22, 8.5), (15.5, 23, 15.5), RIM))
    e.append(iso.box((10, 23, 10), (14, 23.5, 14), C + 'rune_furnace_top', faces=['up', 'north', 'east', 'south', 'west'], emissive=True))
    # encaixe do cano atrás
    e.append(iso.box((4.5, 4.5, 15), (11.5, 11.5, 16.5), RIM))
    return e

# ---------------- Cata-vento ----------------
def rot90z(b, k, c=(8, 24.5)):
    """Gira uma caixa k*90° no plano XY em volta do cubo do rotor."""
    (x0, y0, z0), (x1, y1, z1) = b['from'], b['to']
    pts = [(x0, y0), (x1, y1)]
    for _ in range(k):
        pts = [(c[0] + (y - c[1]), c[1] - (x - c[0])) for x, y in pts]
    nb = dict(b)
    nb['from'] = [min(p[0] for p in pts), min(p[1] for p in pts), z0]
    nb['to'] = [max(p[0] for p in pts), max(p[1] for p in pts), z1]
    return nb

def sail(cloth):
    w = 'minecraft:block/stripped_spruce_log'
    s = [iso.box((7.5, 26, 3.8), (8.5, 37, 4.7), w)]  # mastro
    s.append(iso.box((8.5, 28, 4.05), (12.5, 36.5, 4.45), cloth))  # pano
    s.append(iso.box((12.5, 28, 3.9), (13.2, 37, 4.6), w))  # borda
    s.append(iso.box((8.5, 36.5, 3.9), (12.5, 37, 4.6), w))
    for y in (30.5, 33.5):
        s.append(iso.box((8.5, y, 3.85), (12.5, y + 0.5, 4.65), w))
    return s

def vane():
    e = [iso.box((2, 0, 2), (14, 2, 14), PD), iso.box((3, 2, 3), (13, 3, 13), RIM)]
    for x, z in ((2, 7), (13, 7), (7, 2), (7, 13)):
        e.append(iso.box((x, 2, z), (x + 1, 4, z + 2), RIM))
    e.append(tube('y', 3, 22.5, BODY))
    e[-1]['from'] = [7, 3, 7]; e[-1]['to'] = [9, 22.5, 9]
    for y in (6, 12, 18):
        e.append(iso.box((6.5, y, 6.5), (9.5, y + 1, 9.5), RIM))
    e.append(iso.box((5.5, 22, 5), (10.5, 27, 12), RIM))  # caixa de engrenagens
    e.append(iso.box((10.5, 23.5, 7), (10.75, 25.5, 10), FLOW, faces=['east'], emissive=True, uv={'east': (0, 6, 8, 10)}))
    e.append(iso.box((7.5, 24, 12), (8.5, 25, 17), 'minecraft:block/stripped_spruce_log'))
    e.append(iso.box((7.75, 21.5, 15), (8.25, 28.5, 18.5), C + 'vane_cloth_lavender'))
    e.append(iso.box((7.6, 21, 18.5), (8.4, 29, 19), 'minecraft:block/stripped_spruce_log'))
    e.append(iso.box((6.5, 23, 3.5), (9.5, 26, 5), RIM))
    e.append(iso.box((7.25, 23.75, 2.5), (8.75, 25.25, 3.5), RIM))
    cloths = [C + 'vane_cloth_lavender', C + 'vane_cloth_chamomile']
    rotor = []
    for k in range(4):
        rotor += [rot90z(b, k) for b in sail(cloths[k % 2])]
    for r in rotor:
        r['rot'] = ('z', 22.5, (8, 24.5, 4))
    return e + rotor

# ---------------- Pedestal de Cristal ----------------
def pedestal(charge=3):
    e = [iso.box((2, 0, 4), (14, 2, 12), PD), iso.box((4, 0, 2), (12, 2, 14), PD),
         iso.box((3.5, 2, 3.5), (12.5, 3, 12.5), RIM), iso.box((5.5, 3, 5.5), (10.5, 4.5, 10.5), RIM)]
    for k, (x, z, f) in enumerate(((7, 2, 'north'), (13, 7, 'east'), (7, 13, 'south'), (2, 7, 'west'))):
        lit = C + ('charge_rune_lit' if k < charge else 'charge_rune_dim')
        if f in ('north', 'south'):
            e.append(iso.box((x, 0.5, z - (0.1 if f == 'north' else -0.9)), (x + 2, 1.5, z + (0.1 if f == 'north' else 1.1)), lit, faces=[f], uv={f: (0, 0, 16, 16)}, emissive=k < charge))
        else:
            e.append(iso.box((x - (0.1 if f == 'west' else -0.9), 0.5, z), (x + (0.1 if f == 'west' else 1.1), 1.5, z + 2), lit, faces=[f], uv={f: (0, 0, 16, 16)}, emissive=k < charge))
    for x, z in ((4, 4), (11, 4), (4, 11), (11, 11)):
        dx = 0.75 if x < 8 else -0.75
        dz = 0.75 if z < 8 else -0.75
        e.append(iso.box((x, 3, z), (x + 1, 8, z + 1), RIM))
        e.append(iso.box((x + dx, 7.5, z + dz), (x + dx + 1, 10.5, z + dz + 1), RIM))
        e.append(iso.box((x + 2 * dx, 10, z + 2 * dz), (x + 2 * dx + 1, 12, z + 2 * dz + 1), RIM))
    cr = C + 'vibe_crystal'
    rot = ('y', 45, (8, 8, 8))
    e.append(iso.box((6.25, 6, 6.25), (9.75, 13, 9.75), cr, rot=rot, emissive=True))
    e.append(iso.box((7, 13, 7), (9, 15, 9), cr, rot=rot, emissive=True))
    e.append(iso.box((7, 4.75, 7), (9, 6, 9), cr, rot=rot, emissive=True))
    return e

# ---------------- prévias ----------------
def frames_of(path, n=16):
    im = Image.open(T.OUT + path + '.png').convert('RGBA')
    return [im.crop((0, 16 * i, 16, 16 * i + 16)) for i in range(im.height // 16)]

def sub(elems, mapping):
    """Troca texturas por imagens (para quadros de animação na prévia)."""
    out = []
    for e in elems:
        e = dict(e)
        e['tex'] = {f: mapping.get(t, t) for f, t in e['tex'].items()}
        out.append(e)
    return out

def singing_frames(stage=''):
    base = Image.open(T.OUT + stage + 'singing_copper.png').convert('RGBA')
    out = []
    for g in frames_of('singing_copper_glow'):
        out.append(Image.alpha_composite(base, g))
    return out

def gif(frames, path, ms=100):
    frames[0].save(path, save_all=True, append_images=frames[1:], duration=ms, loop=0, disposal=2)

def preview(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    # Cobre Cantante: parede 2x2 + 4 estágios estáticos
    wall = []
    sf = singing_frames()
    cubes = [shift([iso.box((0, 0, 0), (16, 16, 16), C + 'SC')], dx=dx, dy=dy) for dx, dy in ((-8, -8), (8, -8), (-8, 8), (8, 8))]
    copper_frames = []
    for f in sf:
        els = sub(sum(cubes, []), {C + 'SC': f})
        for el in els:
            el['emissive'] = False
        copper_frames.append(iso.render(els, size=360, offset=(0, 0, 0)))
    # escala menor: renderizar com size maior equivale a zoom, então reduzimos
    copper_frames = [im.resize((300, 300), Image.NEAREST) for im in copper_frames]
    gif(copper_frames, outdir + '/cobre_cantante.gif', 70)
    # canos
    net = []
    net += shift(pipe_straight('x'), dx=-16)
    net += pipe_core() + pipe_arm('west') + pipe_arm('east') + pipe_arm('up') + pipe_arm('south')
    net += shift(pipe_straight('x', 'weathered_'), dx=16)
    net += shift(pipe_straight('z'), dz=16)
    net += shift(pipe_straight('y'), dy=16)
    flow = frames_of('copper_pipe_flow')
    pipe_frames = [iso.render(sub(net, {FLOW: f}), size=460, offset=(0, -4, 0)) for f in flow]
    gif(pipe_frames, outdir + '/canos.gif', 50)
    # máquinas
    imgs = [iso.render(furnace(), size=420, offset=(0, -4, 0), yaw=150),
            iso.render(furnace(), size=420, offset=(0, -4, 0), yaw=40),
            iso.render(vane(), size=460, offset=(0, -10, 2), yaw=-35),
            iso.render(pedestal(), size=380, offset=(0, -2, 0))]
    iso.sheet(imgs, ['Fornalha Runica (frente)', 'Fornalha (lateral: mostrador)', 'Cata-vento de Sintonia', 'Pedestal de Cristal (3/4 de carga)']).save(outdir + '/maquinas_v2.png')
    pipe_frames[0].save(outdir + '/canos.png')
    copper_frames[6].save(outdir + '/cobre_cantante.png')

if __name__ == '__main__':
    preview(sys.argv[1])
    print('ok')
