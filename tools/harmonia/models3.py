"""Modelos v3 (redesenho das máquinas) + canos com vidro em volta do fluxo."""
import sys
from PIL import Image
import iso, textures as T, tex2, tex3
from models import shift, extra_textures
from models2 import (C, RIM, BODY, FLOW, PD, SIDES, flange, tube, band, pipe_core, pipe_arm, rot90z, sail,
                     frames_of, sub, singing_frames, gif)

GLASS = C + 'copper_pipe_glass'
CUT = 'minecraft:block/cut_copper'
BRICK = 'minecraft:block/deepslate_bricks'
SPRUCE = 'minecraft:block/stripped_spruce_log'

def glass_shell(axis, lo, hi):
    a, b = 4.75, 11.25
    fs = {'z': ['east', 'west', 'up', 'down'], 'x': ['north', 'south', 'up', 'down'], 'y': SIDES}[axis]
    uv = {f: (0, 0, 16, 16) for f in fs}
    if axis == 'z':
        return iso.box((a, a, lo), (b, b, hi), GLASS, faces=fs, uv=uv)
    if axis == 'x':
        return iso.box((lo, a, a), (hi, b, b), GLASS, faces=fs, uv=uv)
    return iso.box((a, lo, a), (b, hi, b), GLASS, faces=fs, uv=uv)

def pipe_straight(axis, stage=''):
    body = C + stage + 'copper_pipe_body'
    ends = {'z': ('north', 'south'), 'x': ('west', 'east'), 'y': ('down', 'up')}[axis]
    core = tube(axis, 4.5, 11.5, FLOW, rows=(6, 10), inset=1.25, emissive=True)  # fluxo fino no meio
    return [tube(axis, 1, 3.5, body), tube(axis, 12.5, 15, body),
            band(axis, 3.5, 4.5, stage), band(axis, 11.5, 12.5, stage),
            core, glass_shell(axis, 4.5, 11.5),
            flange(ends[0], stage), flange(ends[1], stage)]

# ---------------- Fornalha Rúnica v3 ----------------
def furnace():
    e = []
    for x, z in ((1, 1), (12, 1), (1, 12), (12, 12)):  # pés de cobre
        e.append(iso.box((x, 0, z), (x + 3, 2, z + 3), RIM))
    # fornalha de tijolo com a boca recuada
    back = iso.box((1, 2, 3), (15, 9, 15), {'north': C + 'rune_furnace_ember', 'south': BRICK, 'east': BRICK, 'west': BRICK, 'up': BRICK, 'down': PD},
                   uv={'north': (4, 6, 12, 13)})
    back['emissive'] = False
    e.append(back)
    e.append(iso.box((4, 3, 2.9), (12, 8, 3), C + 'rune_furnace_ember', faces=['north'], emissive=True))
    e += [iso.box((1, 2, 1), (4, 9, 3), BRICK), iso.box((12, 2, 1), (15, 9, 3), BRICK),
          iso.box((4, 2, 1), (12, 3, 3), BRICK), iso.box((4, 8, 1), (12, 9, 3), BRICK)]
    for x in (5.5, 7.75, 10):  # grade
        e.append(iso.box((x, 3, 1.75), (x + 0.5, 8, 2.25), 'minecraft:block/blackstone'))
    # cinta de cobre
    e.append(iso.box((0.5, 9, 0.5), (15.5, 10, 15.5), RIM))
    # câmara de cobre
    e.append(iso.box((2, 10, 2), (14, 14, 14), CUT))
    e.append(iso.box((5, 10.5, 1.75), (11, 13.5, 2), C + 'rune_furnace_plate', faces=['north', 'east', 'west', 'up', 'down'], uv={'north': (2, 9, 14, 14)}))
    e.append(iso.box((5, 10.5, 1.7), (11, 13.5, 1.75), C + 'rune_furnace_plate_glow', faces=['north'], uv={'north': (2, 9, 14, 14)}, emissive=True))
    e.append(iso.box((14, 10.5, 6), (14.5, 13.5, 10), RIM, faces=['east', 'north', 'south', 'up', 'down']))
    e.append(iso.box((14.5, 10.75, 6.25), (14.55, 13.25, 9.75), C + 'vibe_gauge', faces=['east'], uv={'east': (0, 0, 16, 16)}))
    # tampo e chaminé
    e.append(iso.box((3.5, 14, 3.5), (12.5, 15, 12.5), RIM))
    ch = tube('y', 15, 21, BODY)
    ch['from'] = [6, 15, 6]; ch['to'] = [10, 21, 10]
    e.append(ch)
    e.append(iso.box((5.5, 17.5, 5.5), (10.5, 18.5, 10.5), RIM))
    e.append(iso.box((5, 21, 5), (11, 22, 11), {f: RIM for f in SIDES + ['down']} | {'up': C + 'rune_furnace_top'}))
    # entrada do cano atrás
    e.append(iso.box((5, 4, 15), (11, 8, 16), RIM))
    return e

# ---------------- Cata-vento v3 ----------------
def vane():
    e = [iso.box((3, 0, 3), (13, 2, 13), PD), iso.box((5, 2, 5), (11, 3, 11), RIM)]
    y = 3
    for top in (8, 15, 22):  # mastro de madeira com anéis de cobre
        e.append(iso.box((7, y, 7), (9, top, 9), SPRUCE))
        if top < 22:
            e.append(iso.box((6.5, top, 6.5), (9.5, top + 1, 9.5), RIM))
            y = top + 1
    e.append(iso.box((6, 22, 5), (10, 26, 11), CUT))  # casa das engrenagens
    e.append(iso.box((5.5, 26, 4.5), (10.5, 27, 11.5), RIM))
    e.append(iso.box((10, 23, 6.5), (10.05, 25, 9.5), FLOW, faces=['east'], uv={'east': (0, 6, 8, 10)}, emissive=True))
    e.append(iso.box((5.95, 23, 6.5), (6, 25, 9.5), FLOW, faces=['west'], uv={'west': (0, 6, 8, 10)}, emissive=True))
    e.append(iso.box((7.5, 23.5, 11), (8.5, 24.5, 16), SPRUCE))  # rabo
    e.append(iso.box((7.75, 21.5, 16), (8.25, 27.5, 18.5), C + 'vane_cloth_lavender'))
    e.append(iso.box((7.6, 21, 18.5), (8.4, 28, 19), SPRUCE))
    e.append(iso.box((7, 23, 4), (9, 25, 5), RIM))  # eixo
    rotor = [iso.box((6.5, 22.5, 3), (9.5, 25.5, 4), RIM), iso.box((7.25, 23.25, 2.25), (8.75, 24.75, 3), RIM)]
    cloths = [C + 'vane_cloth_lavender', C + 'vane_cloth_chamomile']
    for k in range(4):
        for b in sail(cloths[k % 2]):
            b = dict(b)
            b['from'] = [b['from'][0], b['from'][1] - 0.5, b['from'][2] - 0.6]
            b['to'] = [b['to'][0], b['to'][1] - 0.5, b['to'][2] - 0.6]
            rotor.append(rot90z(b, k, c=(8, 24)))
    for r in rotor:
        r['rot'] = ('z', 22.5, (8, 24, 3.5))
    return e + rotor

# ---------------- Pedestal de Cristal v3 ----------------
def pedestal(charge=3):
    e = [iso.box((2, 0, 2), (14, 1, 14), PD), iso.box((3, 1, 3), (13, 2, 13), CUT), iso.box((5, 2, 5), (11, 3, 11), PD)]
    for k, f in enumerate(['north', 'east', 'south', 'west']):
        tex = C + ('charge_rune_lit' if k < charge else 'charge_rune_dim')
        box = {'north': ((7, 1.1, 2.95), (9, 1.9, 3)), 'south': ((7, 1.1, 13), (9, 1.9, 13.05)),
               'west': ((2.95, 1.1, 7), (3, 1.9, 9)), 'east': ((13, 1.1, 7), (13.05, 1.9, 9))}[f]
        e.append(iso.box(box[0], box[1], tex, faces=[f], uv={f: (2, 2, 14, 14)}, emissive=k < charge))
    for x, z in ((3, 3), (12, 3), (3, 12), (12, 12)):  # colunas finas da gaiola
        e.append(iso.box((x, 2, z), (x + 1, 13, z + 1), RIM))
        e.append(iso.box((x - 0.25, 13, z - 0.25), (x + 1.25, 14, z + 1.25), RIM))
    for y in (6,):  # aro do meio só nas quinas de trás, deixa a frente aberta
        e += [iso.box((4, y, 12), (12, y + 0.5, 13), RIM), iso.box((12, y, 4), (13, y + 0.5, 12), RIM)]
    cr = C + 'vibe_crystal'
    rot = ('y', 45, (8, 8, 8))
    e.append(iso.box((6.5, 5, 6.5), (9.5, 11, 9.5), cr, rot=rot, emissive=True))
    e.append(iso.box((7.1, 11, 7.1), (8.9, 12.5, 8.9), cr, rot=rot, emissive=True))
    e.append(iso.box((7.1, 3.5, 7.1), (8.9, 5, 8.9), cr, rot=rot, emissive=True))
    return e

def preview(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    sf = singing_frames()
    cubes = [shift([iso.box((0, 0, 0), (16, 16, 16), C + 'SC')], dx=dx, dy=dy) for dx, dy in ((-8, -8), (8, -8), (-8, 8), (8, 8))]
    cf = [iso.render(sub(sum(cubes, []), {C + 'SC': f}), size=360).resize((300, 300), Image.NEAREST) for f in sf]
    gif(cf, outdir + '/cobre_cantante.gif', 150)
    net = []
    net += shift(pipe_straight('x'), dx=-16)
    net += pipe_core() + pipe_arm('west') + pipe_arm('east') + pipe_arm('up') + pipe_arm('south')
    net += shift(pipe_straight('x', 'weathered_'), dx=16)
    net += shift(pipe_straight('z'), dz=16)
    net += shift(pipe_straight('y'), dy=16)
    pf = [iso.render(sub(net, {FLOW: f}), size=460, offset=(0, -4, 0)) for f in frames_of('copper_pipe_flow')]
    gif(pf, outdir + '/canos.gif', 100)
    pf[0].save(outdir + '/canos.png')
    imgs = [iso.render(furnace(), size=380, offset=(0, -3, 0), yaw=150),
            iso.render(furnace(), size=380, offset=(0, -3, 0), yaw=50),
            iso.render(vane(), size=460, offset=(0, -10, 2), yaw=-35),
            iso.render(pedestal(), size=340, offset=(0, -1, 0))]
    iso.sheet(imgs, ['Fornalha Runica (frente)', 'Fornalha (lado e fundo)', 'Cata-vento de Sintonia', 'Pedestal de Cristal (3/4)']).save(outdir + '/maquinas_v3.png')

if __name__ == '__main__':
    preview(sys.argv[1])
    print('ok')
