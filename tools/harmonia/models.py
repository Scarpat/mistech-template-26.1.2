"""Modelos da fatia 1 da Harmonia + prévias."""
import json, os, sys
from PIL import Image
import iso, textures as T

MODELS = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/mistech/models/block/')
TEXB = T.OUT

def extra_textures():
    wool = T.V('white_wool')
    wp = T.palette('white_wool')
    lav = [(70, 44, 110, 255), (96, 62, 150, 255), (124, 86, 184, 255), (150, 112, 208, 255), (176, 140, 226, 255), (200, 170, 238, 255)]
    cham = [(150, 110, 30, 255), (190, 146, 40, 255), (222, 182, 60, 255), (240, 206, 92, 255), (250, 224, 130, 255), (255, 240, 176, 255)]
    T.recolor(wool, wp, lav).save(TEXB + 'vane_cloth_lavender.png')
    T.recolor(wool, wp, cham).save(TEXB + 'vane_cloth_chamomile.png')
    # cristal: facetas a partir da paleta da ametista, mais clara e com brilho no meio
    am = T.palette('amethyst_block')
    c = Image.new('RGBA', (16, 16))
    p = c.load()
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) + abs(y - 7.5) * 0.6
            band = (x + y // 2) % 6
            i = max(0, min(len(am) - 1, len(am) - 1 - int(d / 2.2) - (1 if band == 0 else 0)))
            p[x, y] = am[i]
    sat = [(52, 26, 96, 255), (78, 42, 140, 255), (108, 62, 182, 255), (140, 90, 218, 255), (176, 124, 240, 255), (214, 170, 255, 255)]
    for y in range(16):
        for x in range(16):
            d = abs(x - 7.5) * 0.9 + abs(((y * 3) % 16) - 7.5) * 0.25
            p[x, y] = sat[max(0, min(5, 5 - int(d / 1.4)))]
    for x, y in ((7, 3), (8, 4), (6, 9), (9, 11), (7, 13)):
        p[x, y] = (240, 220, 255, 255)
    c.save(TEXB + 'vibe_crystal.png')

C = 'mistech:block/'
FL = C + 'copper_pipe_flange'
PIPE = C + 'copper_pipe'

def pipe_core(stage=''):
    return [iso.box((4.75, 4.75, 4.75), (11.25, 11.25, 11.25), C + stage + 'copper_pipe_flange')]

def pipe_straight(axis, stage=''):
    """Cano reto: tubo inteiro, com flanges nas duas pontas."""
    pt, ft = C + stage + 'copper_pipe', C + stage + 'copper_pipe_flange'
    if axis == 'z':
        t = iso.box((5, 5, 1), (11, 11, 15), pt, faces=['east', 'west', 'up', 'down'],
                    uv={f: (1, 5, 15, 11) for f in ['east', 'west', 'up', 'down']}, frot={'up': 90, 'down': 90})
        return [t, pipe_arm('north', stage)[1], pipe_arm('south', stage)[1]]
    if axis == 'x':
        t = iso.box((1, 5, 5), (15, 11, 11), pt, faces=['north', 'south', 'up', 'down'],
                    uv={f: (1, 5, 15, 11) for f in ['north', 'south', 'up', 'down']})
        return [t, pipe_arm('west', stage)[1], pipe_arm('east', stage)[1]]
    t = iso.box((5, 1, 5), (11, 15, 11), pt, faces=['north', 'south', 'east', 'west'],
                uv={f: (1, 5, 15, 11) for f in ['north', 'south', 'east', 'west']}, frot={f: 90 for f in ['north', 'south', 'east', 'west']})
    return [t, pipe_arm('up', stage)[1], pipe_arm('down', stage)[1]]

def pipe_arm(d, stage=''):
    """Braço do cano do núcleo até a borda, com flange na borda."""
    pt, ft = C + stage + 'copper_pipe', C + stage + 'copper_pipe_flange'
    a, b = 5, 11
    if d == 'north':
        tube = iso.box((a, a, 1), (b, b, 4.5), pt, faces=['east', 'west', 'up', 'down'],
                       uv={f: (1, 5, 4.5, 11) for f in ['east', 'west', 'up', 'down']}, frot={'up': 90, 'down': 90})
        fl = iso.box((4.5, 4.5, 0), (11.5, 11.5, 1), ft, faces=['east', 'west', 'up', 'down', 'south', 'north'], cull=['north'])
    elif d == 'south':
        tube = iso.box((a, a, 11.5), (b, b, 15), pt, faces=['east', 'west', 'up', 'down'],
                       uv={f: (11.5, 5, 15, 11) for f in ['east', 'west', 'up', 'down']}, frot={'up': 90, 'down': 90})
        fl = iso.box((4.5, 4.5, 15), (11.5, 11.5, 16), ft, faces=['east', 'west', 'up', 'down', 'north', 'south'], cull=['south'])
    elif d == 'west':
        tube = iso.box((1, a, a), (4.5, b, b), pt, faces=['north', 'south', 'up', 'down'],
                       uv={f: (1, 5, 4.5, 11) for f in ['north', 'south', 'up', 'down']})
        fl = iso.box((0, 4.5, 4.5), (1, 11.5, 11.5), ft, faces=['north', 'south', 'up', 'down', 'east', 'west'], cull=['west'])
    elif d == 'east':
        tube = iso.box((11.5, a, a), (15, b, b), pt, faces=['north', 'south', 'up', 'down'],
                       uv={f: (11.5, 5, 15, 11) for f in ['north', 'south', 'up', 'down']})
        fl = iso.box((15, 4.5, 4.5), (16, 11.5, 11.5), ft, faces=['north', 'south', 'up', 'down', 'west', 'east'], cull=['east'])
    elif d == 'up':
        tube = iso.box((a, 11.5, a), (b, 15, b), pt, faces=['north', 'south', 'east', 'west'],
                       uv={f: (1, 5, 4.5, 11) for f in ['north', 'south', 'east', 'west']},
                       frot={f: 90 for f in ['north', 'south', 'east', 'west']})
        fl = iso.box((4.5, 15, 4.5), (11.5, 16, 11.5), ft, faces=['north', 'south', 'east', 'west', 'down', 'up'], cull=['up'])
    else:
        tube = iso.box((a, 1, a), (b, 4.5, b), pt, faces=['north', 'south', 'east', 'west'],
                       uv={f: (11.5, 5, 15, 11) for f in ['north', 'south', 'east', 'west']},
                       frot={f: 90 for f in ['north', 'south', 'east', 'west']})
        fl = iso.box((4.5, 0, 4.5), (11.5, 1, 11.5), ft, faces=['north', 'south', 'east', 'west', 'up', 'down'], cull=['down'])
    return [tube, fl]

def furnace():
    side, front, top = C + 'rune_furnace_side', C + 'rune_furnace_front', C + 'rune_furnace_top'
    body = iso.box((0, 0, 0), (16, 16, 16), {'north': front, 'south': side, 'east': side, 'west': side, 'up': top, 'down': top})
    chim = iso.box((10, 16, 10), (14, 22, 14), C + 'copper_pipe', faces=['north', 'south', 'east', 'west'],
                   uv={f: (2, 5, 8, 11) for f in ['north', 'south', 'east', 'west']}, frot={f: 90 for f in ['north', 'south', 'east', 'west']})
    cap = iso.box((9, 22, 9), (15, 23, 15), FL)
    hat = iso.box((10, 23.5, 10), (14, 24.5, 14), FL)
    legs = [iso.box((x, 23, z), (x + 1, 23.5, z + 1), FL) for x in (10, 13) for z in (10, 13)]
    sock = iso.box((1, 9, 5), (2, 13, 11), FL, faces=['west', 'up', 'down', 'north', 'south'])  # encaixe do cristal na lateral
    return [body, chim, cap, hat, sock] + legs

def vane():
    """Cata-vento de Sintonia. Coordenadas podem passar de 16: o rotor gira por renderer."""
    st, cu, wood = 'minecraft:block/polished_deepslate', FL, 'minecraft:block/stripped_oak_log'
    base = [iso.box((3, 0, 3), (13, 2, 13), st), iso.box((4, 2, 4), (12, 3, 12), cu), iso.box((6, 3, 6), (10, 5, 10), st)]
    pole = [iso.box((7, 5, 7), (9, 26, 9), cu, uv={f: (7, 0, 9, 16) for f in ['north', 'south', 'east', 'west']})]
    head = [iso.box((6.5, 24, 6), (9.5, 27, 10.5), cu)]
    tail = [iso.box((7.75, 24.5, 10.5), (8.25, 25.5, 16), cu), iso.box((7.75, 23, 14), (8.25, 29, 17.5), 'mistech:block/vane_cloth_lavender')]
    hub = iso.box((7, 24.5, 4.5), (9, 26.5, 6), cu)
    rotor = []
    cols = ['mistech:block/vane_cloth_lavender', 'mistech:block/vane_cloth_chamomile']
    # 4 pás em cruz no plano XY, em z 4.8..5.6
    specs = [((7.5, 26.5), (8.5, 35.5), (8.5, 28), (11.5, 35.5)),
             ((9, 25), (18, 26), (10.5, 22), (18, 25)),
             ((7.5, 15.5), (8.5, 24.5), (4.5, 15.5), (7.5, 23)),
             ((-2, 25), (7, 26), (-2, 26), (5.5, 29))]
    for k, (s0, s1, c0, c1) in enumerate(specs):
        rotor.append(iso.box((s0[0], s0[1], 4.9), (s1[0], s1[1], 5.6), wood))
        rotor.append(iso.box((c0[0], c0[1], 5.0), (c1[0], c1[1], 5.4), cols[k % 2], faces=['north', 'south', 'east', 'west', 'up', 'down']))
    for r in rotor:
        r['rot'] = ('z', 20, (8, 25.5, 5))
    return base + pole + head + tail + [hub] + rotor

def pedestal(charge=1.0):
    cu = FL
    base = [iso.box((3, 0, 3), (13, 2, 13), 'minecraft:block/polished_deepslate'), iso.box((4, 2, 4), (12, 3, 12), cu)]
    claws = []
    for x, z in ((5, 5), (10, 5), (5, 10), (10, 10)):
        claws.append(iso.box((x, 3, z), (x + 1, 9, z + 1), cu))
        dx = 0.5 if x < 8 else -0.5
        dz = 0.5 if z < 8 else -0.5
        claws.append(iso.box((x + dx, 9, z + dz), (x + dx + 1, 11, z + dz + 1), cu))
    crystal = iso.box((6, 4, 6), (10, 13, 10), 'mistech:block/vibe_crystal', rot=('y', 45, (8, 8, 8)), emissive=True)
    tip = iso.box((6.8, 13, 6.8), (9.2, 15, 9.2), 'mistech:block/vibe_crystal', rot=('y', 45, (8, 8, 8)), emissive=True)
    return base + claws + [crystal, tip]

def shift(elems, dx=0, dy=0, dz=0):
    out = []
    for e in elems:
        e = dict(e)
        e['from'] = [e['from'][0] + dx, e['from'][1] + dy, e['from'][2] + dz]
        e['to'] = [e['to'][0] + dx, e['to'][1] + dy, e['to'][2] + dz]
        if e['rot']:
            a, ang, o = e['rot']
            e['rot'] = (a, ang, (o[0] + dx, o[1] + dy, o[2] + dz))
        out.append(e)
    return out

def preview():
    extra_textures()
    iso._cache.clear()
    imgs, labels = [], []
    # Cobre Cantante: os 4 estágios lado a lado
    row = [iso.render([iso.box((0, 0, 0), (16, 16, 16), C + s + 'singing_copper')], size=200) for s in T.STAGES]
    imgs.append(iso.sheet(row))
    labels.append('Cobre Cantante (novo > oxidado)')
    # rede de canos: curva + T + subida
    net = []
    net += shift(pipe_straight('x'), dx=-16)
    net += pipe_core() + pipe_arm('west') + pipe_arm('east') + pipe_arm('up') + pipe_arm('south')
    net += shift(pipe_straight('x', 'weathered_'), dx=16)
    net += shift(pipe_straight('z'), dz=16)
    net += shift(pipe_core() + pipe_arm('down') + pipe_arm('north'), dy=16)
    net += shift(pipe_straight('z'), dy=16, dz=-16)
    imgs.append(iso.render(net, size=520, offset=(0, -6, 0)))
    labels.append('Canos de cobre (vidro roxo pulsando)')
    imgs.append(iso.render(furnace(), size=420, offset=(0, -4, 0), yaw=145))
    labels.append('Fornalha Runica (frente)')
    imgs.append(iso.render(vane(), size=420, offset=(0, -10, 0), yaw=-35))
    labels.append('Cata-vento de Sintonia')
    imgs.append(iso.render(pedestal(), size=420, offset=(0, -2, 0)))
    labels.append('Pedestal de Cristal (bateria)')
    return imgs, labels

if __name__ == '__main__':
    imgs, labels = preview()
    out = sys.argv[1] if len(sys.argv) > 1 else '/tmp/harmonia_preview.png'
    iso.sheet(imgs[:2], labels[:2]).save(out.replace('.png', '_a.png'))
    iso.sheet(imgs[2:], labels[2:]).save(out.replace('.png', '_b.png'))
    print('ok')
