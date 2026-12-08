"""Propostas novas (3 por máquina), com detalhes naturais da fase anterior."""
import sys
from PIL import Image
import iso, tex2, tex3
from models import extra_textures
from models2 import C, RIM, BODY, FLOW, rot90z, sail
B = 'minecraft:block/'
SIDES = ['north', 'south', 'east', 'west']
CUT = B + 'cut_copper'

def bx(a, b, t, **k):
    return iso.box(a, b, t, **k)

def plant(x, y, z, t, h=6, w=6):
    """Planta em X (dois planos cruzados), como as flores vanilla."""
    r = []
    for ang in (45, -45):
        e = bx((x - w / 2, y, z), (x + w / 2, y + h, z), t, faces=['north', 'south'], uv={'north': (8 - w / 2 * 16 / w * w / 16 * 0 + 0, 16 - h * 16 / h, 16, 16), 'south': (0, 0, 16, 16)},
               rot=('y', ang, (x, y, z)), shade=False)
        e['uv'] = {'north': (0, 0, 16, 16), 'south': (0, 0, 16, 16)}
        r.append(e)
    return r

def glow(a, b, t, f, uv=(0, 0, 16, 16)):
    return bx(a, b, t, faces=[f], uv={f: uv}, emissive=True)

# =================== FORNALHA ===================
def furnace_clay():
    """A: Forno de barro em colmeia, sobre pedra musgosa, com cinta rúnica de cobre e chaminé."""
    T, T2, MC = B + 'terracotta', B + 'packed_mud', B + 'mossy_cobblestone'
    e = [bx((1, 0, 1), (15, 3, 15), MC)]
    # anel 1 com a boca em arco
    e += [bx((2, 3, 5), (14, 7, 14), {'north': C + 'rune_furnace_ember', 'south': T, 'east': T, 'west': T, 'up': T, 'down': T}, uv={'north': (4, 6, 12, 14)}),
          bx((2, 3, 2), (5, 7, 5), T), bx((11, 3, 2), (14, 7, 5), T), bx((5, 6, 2), (11, 7, 5), T),
          bx((5, 5.5, 2), (6, 6, 5), T), bx((10, 5.5, 2), (11, 6, 5), T)]
    e.append(glow((5, 3, 4.95), (11, 6, 5), C + 'rune_furnace_ember', 'north', (2, 8, 14, 16)))
    e += [bx((2.5, 3, 1.5), (5, 3.5, 2), B + 'mud_bricks'), bx((11, 3, 1.5), (13.5, 3.5, 2), B + 'mud_bricks')]
    e.append(bx((3, 7, 3), (13, 10, 13), T2))
    e.append(bx((2.75, 8, 2.75), (13.25, 9, 13.25), RIM))  # cinta rúnica
    e.append(bx((6, 7.5, 2.5), (10, 9.5, 2.75), C + 'rune_furnace_plate', uv={'north': (2, 9, 14, 14)}))
    e.append(glow((6, 7.5, 2.45), (10, 9.5, 2.5), C + 'rune_furnace_plate_glow', 'north', (2, 9, 14, 14)))
    e.append(bx((4.5, 10, 4.5), (11.5, 12, 11.5), T))
    e.append(bx((6, 12, 6), (10, 13, 10), T2))
    e.append(bx((5, 10, 9), (9, 10.3, 12), B + 'moss_block'))  # musgo no domo
    e.append(bx((7, 13, 7), (9, 18, 9), BODY, uv={f: (1, 5, 6, 11) for f in SIDES}, frot={f: 90 for f in SIDES}))
    e.append(bx((6.5, 18, 6.5), (9.5, 19, 9.5), RIM))
    e += plant(13.5, 3, 2.5, 'mistech:block/lavender_7', 5, 4) + plant(2.5, 3, 13, B + 'fern@g', 5, 5)
    return e

def furnace_stump():
    """B: Fornalha dentro de um toco oco, raízes como pés, placa rúnica pregada e chaminé de cobre."""
    L, LT = B + 'oak_log', B + 'oak_log_top'
    log = {'north': L, 'south': L, 'east': L, 'west': L, 'up': LT, 'down': LT}
    e = [bx((2, 0, 5), (14, 13, 14), log | {'north': C + 'rune_furnace_ember'}, uv={'north': (4, 3, 12, 14)}),
         bx((2, 0, 2), (5, 13, 5), log), bx((11, 0, 2), (14, 13, 5), log), bx((5, 9, 2), (11, 13, 5), log), bx((5, 0, 2), (11, 2, 5), log)]
    e.append(glow((5, 2, 4.95), (11, 9, 5), C + 'rune_furnace_ember', 'north'))
    e += [bx((4.5, 1.5, 1.6), (5, 9.5, 2), RIM), bx((11, 1.5, 1.6), (11.5, 9.5, 2), RIM), bx((5, 9, 1.6), (11, 9.5, 2), RIM)]
    for x in (6.5, 8.75):
        e.append(bx((x, 2, 3), (x + 0.5, 9, 3.5), B + 'blackstone'))
    e += [bx((0, 0, 6), (2, 2, 9), L), bx((14, 0, 7), (16, 1.5, 10), L), bx((6, 0, 14), (9, 2, 16), L),
          bx((0.5, 0, 1), (2, 1.5, 3), L), bx((13.5, 0, 12.5), (15.5, 1, 14.5), L)]
    e.append(bx((1.75, 10.5, 1.75), (14.25, 11.5, 14.25), RIM))
    e.append(bx((6, 9.6, 1.6), (10, 10.4, 1.75), RIM))
    e.append(bx((6.5, 11.6, 1.5), (9.5, 12.9, 1.75), C + 'rune_furnace_plate', uv={'north': (2, 9, 14, 14)}))
    e.append(glow((6.5, 11.6, 1.45), (9.5, 12.9, 1.5), C + 'rune_furnace_plate_glow', 'north', (2, 9, 14, 14)))
    e.append(bx((2, 13, 2), (8, 13.3, 9), B + 'moss_block'))
    e.append(bx((9, 13, 9), (12, 18, 12), BODY, uv={f: (1, 5, 6, 11) for f in SIDES}, frot={f: 90 for f in SIDES}))
    e.append(bx((8.5, 18, 8.5), (12.5, 19, 12.5), RIM))
    e += plant(14.5, 0, 4, B + 'red_mushroom', 4, 4) + plant(4, 13.3, 12, B + 'short_grass@g', 4, 4)
    return e

def furnace_totem():
    """C: Fornalha-Totem: cabeça de totem entalhada; a boca é a fornalha, os olhos brilham roxo, chifres de cobre soltam fumaça."""
    W, WD, WL = C + 'totem_wood', C + 'totem_wood_dark', C + 'totem_wood_light'
    e = [bx((1, 0, 1), (15, 2, 15), B + 'mossy_stone_bricks')]
    e += [bx((2, 2, 5), (14, 14, 14), {'north': C + 'rune_furnace_ember', 'south': W, 'east': W, 'west': W, 'up': C + 'totem_top', 'down': W}, uv={'north': (3, 8, 13, 15)}),
          bx((2, 2, 2), (4, 14, 5), W), bx((12, 2, 2), (14, 14, 5), W), bx((4, 7, 2), (12, 14, 5), W), bx((4, 2, 2), (12, 3, 5), W)]
    e.append(glow((4, 3, 4.95), (12, 7, 5), C + 'rune_furnace_ember', 'north', (0, 6, 16, 16)))
    for x in (4.5, 6.5, 8.5, 10.5):  # dentes
        e.append(bx((x, 6, 2.5), (x + 1, 7, 3), B + 'calcite'))
    e += [bx((3, 11.5, 1), (7, 12.5, 2), WD), bx((9, 11.5, 1), (13, 12.5, 2), WD), bx((7, 8, 1), (9, 11, 2), WL)]
    e += [glow((4, 9.5, 1.95), (6, 11, 2), C + 'totem_eye_glow', 'north'), glow((10, 9.5, 1.95), (12, 11, 2), C + 'totem_eye_glow', 'north')]
    e.append(bx((1.75, 12.75, 1.75), (14.25, 13.75, 14.25), RIM))  # faixa de cobre (testeira)
    e.append(bx((6, 12.6, 1.6), (10, 13.9, 1.75), C + 'rune_furnace_plate', uv={'north': (2, 9, 14, 14)}))
    e.append(glow((6, 12.6, 1.55), (10, 13.9, 1.6), C + 'rune_furnace_plate_glow', 'north', (2, 9, 14, 14)))
    e += [bx((1, 13, 7), (2, 17, 9), BODY, uv={f: (1, 5, 5, 11) for f in SIDES}, frot={f: 90 for f in SIDES}), bx((0.5, 17, 6.5), (2.5, 18, 9.5), RIM),
          bx((14, 13, 7), (15, 17, 9), BODY, uv={f: (1, 5, 5, 11) for f in SIDES}, frot={f: 90 for f in SIDES}), bx((13.5, 17, 6.5), (15.5, 18, 9.5), RIM)]
    e += plant(8, 14, 10, 'minecraft:item/feather', 5, 4)
    return e

# =================== CATA-VENTO ===================
def petal_rotor(c=(8, 23.5), z=(6.2, 6.6)):
    r = []
    cl = [C + 'vane_cloth_lavender', C + 'vane_cloth_chamomile']
    for k in range(4):
        p = bx((7, c[1] + 2, z[0]), (9, c[1] + 8, z[1]), cl[k % 2], uv={f: (4, 0, 12, 16) for f in ['north', 'south']})
        tip = bx((7.5, c[1] + 8, z[0]), (8.5, c[1] + 9, z[1]), cl[k % 2])
        r += [rot90z(p, k, c), rot90z(tip, k, c)]
    for k in range(4):
        p = bx((7.25, c[1] + 2, z[0] + 0.1), (8.75, c[1] + 6.5, z[1] + 0.1), cl[(k + 1) % 2])
        q = rot90z(p, k, c)
        q['rot'] = ('z', 45, (c[0], c[1], 6))
        r.append(q)
    return r

def vane_flower():
    """A: Flor de Vento: vaso de barro com terra, caule de bambu com folhas, a flor gira."""
    e = [bx((4, 0, 4), (12, 5, 12), {f: B + 'terracotta' for f in SIDES + ['down']} | {'up': B + 'rooted_dirt'}), bx((3.5, 4, 3.5), (12.5, 5.5, 12.5), B + 'terracotta', faces=SIDES + ['down']),
         bx((4, 5.4, 4), (12, 5.5, 12), B + 'grass_block_top@g', faces=['up'])]
    e.append(bx((7.25, 5.5, 7.25), (8.75, 22, 8.75), B + 'bamboo_stalk', uv={f: (0, 0, 2, 16) for f in SIDES}))
    e.append(bx((8.75, 6, 7.75), (9.5, 21, 8.25), RIM))  # fio de cobre descendo o caule
    e += plant(9.5, 10, 8, B + 'bamboo_large_leaves', 6, 6) + plant(6, 15, 8, B + 'bamboo_large_leaves', 6, 6)
    e.append(bx((6.5, 21.5, 7), (9.5, 25.5, 9.5), CUT))
    e.append(bx((5.5, 20.5, 6.6), (10.5, 26.5, 7), B + 'sunflower_front', uv={'north': (0, 0, 16, 16), 'south': (0, 0, 16, 16)}, faces=['north', 'south']))
    e.append(glow((7, 22, 6.55), (9, 24, 6.6), 'mistech:block/vibe_crystal', 'north'))
    rot = petal_rotor()
    for r in rot:
        r['rot'] = ('z', r['rot'][1] + 15 if r['rot'] else 15, (8, 23.5, 6))
    return e + rot

def vane_chimes():
    """B: Turbina de Sinos: pás verticais de madeira giram num eixo de cobre; sinos pendurados no telhado tocam com o vento."""
    S, MC = B + 'spruce_planks', B + 'mossy_cobblestone'
    e = [bx((2, 0, 2), (14, 2, 14), MC), bx((5, 2, 5), (11, 3, 11), RIM), bx((7.5, 3, 7.5), (8.5, 24, 8.5), RIM)]
    e += [bx((3, 5, 3), (13, 6, 13), S), bx((3, 19, 3), (13, 20, 13), S)]
    e += [bx((3, 6, 8.5), (7.5, 19, 9.25), S), bx((3, 6, 9.25), (3.75, 19, 12), S),
          bx((8.5, 6, 6.75), (13, 19, 7.5), S), bx((12.25, 6, 4), (13, 19, 6.75), S)]
    e += [bx((6, 11, 6), (10, 12, 10), RIM), glow((7, 11.9, 7), (9, 12, 9), 'mistech:block/vibe_crystal', 'up')]
    e += [bx((1, 24, 1), (15, 25, 15), RIM), bx((3, 25, 3), (13, 26, 13), CUT), bx((5, 26, 5), (11, 27, 11), CUT), bx((7, 27, 7), (9, 28.5, 9), RIM)]
    for (x, z, h) in ((1.5, 1.5, 6), (13.75, 1.5, 4), (1.5, 13.75, 4.5), (13.75, 13.75, 5.5), (7.6, 1.2, 3), (1.2, 7.6, 3.5)):
        e.append(bx((x + 0.3, 24 - 1.5, z + 0.3), (x + 0.45, 24, z + 0.45), 'minecraft:item/string'))
        e.append(bx((x, 24 - 1.5 - h, z), (x + 0.75, 24 - 1.5, z + 0.75), RIM))
    return e

def vane_prayer():
    """C: Roda de Orações: tambor de cobre com runas gira com o vento; bandeirinhas coloridas no mastro."""
    MC = B + 'mossy_cobblestone'
    e = [bx((3, 0, 3), (13, 2, 13), MC), bx((4, 2, 4), (12, 3, 12), RIM)]
    e += [bx((4.5, 3, 4.5), (11.5, 4, 11.5), RIM), bx((5, 4, 5), (11, 11, 11), CUT), bx((4.5, 11, 4.5), (11.5, 12, 11.5), RIM)]
    for f, a, b_ in (('north', (6, 6, 4.95), (10, 9, 5)), ('east', (11, 6, 6), (11.05, 9, 10)), ('west', (4.95, 6, 6), (5, 9, 10))):
        e.append(glow(a, b_, 'mistech:item/rune_glyph_fire' if f == 'north' else 'mistech:item/rune_glyph_air', f))
    e += [bx((7.5, 12, 7.5), (8.5, 30, 8.5), B + 'stripped_spruce_log'), bx((7, 12, 7), (9, 13, 9), RIM)]
    e.append(bx((0, 28.5, 7.75), (16, 28.8, 8.25), 'minecraft:item/string', uv={f: (0, 7, 16, 9) for f in SIDES + ['up', 'down']}))
    cols = [B + 'blue_wool', B + 'white_wool', B + 'red_wool', B + 'green_wool', B + 'yellow_wool']
    for i, cl in enumerate(cols):
        x = 0.5 + i * 3.1
        if 6.5 < x + 1.25 < 9.5:
            x += 0.4
        e.append(bx((x, 25, 7.9), (x + 2.5, 28.5, 8.1), cl, rot=('y', 0, (8, 8, 8))))
    e.append(bx((0, 22, 7.9), (0.3, 28.5, 8.1), 'minecraft:item/string'))
    e += plant(3.2, 2, 12.6, B + 'short_grass@g', 3, 3) + plant(12.8, 2, 3.4, 'mistech:block/chamomile_7', 4, 4)
    return e

# =================== BATERIA ===================
def crystal(y0=4, h=7, cx=8, cz=8, w=3):
    cr = 'mistech:block/vibe_crystal'
    rot = ('y', 45, (cx, 8, cz))
    return [bx((cx - w / 2, y0, cz - w / 2), (cx + w / 2, y0 + h, cz + w / 2), cr, rot=rot, emissive=True),
            bx((cx - w / 3.5, y0 + h, cz - w / 3.5), (cx + w / 3.5, y0 + h + 1.5, cz + w / 3.5), cr, rot=rot, emissive=True)]

def runes(y=1.1, r=(3, 13)):
    e = []
    for k, (f, a, b_) in enumerate((('north', (7, y, r[0] - 0.05), (9, y + 0.8, r[0])), ('east', (r[1], y, 7), (r[1] + 0.05, y + 0.8, 9)),
                                     ('south', (7, y, r[1]), (9, y + 0.8, r[1] + 0.05)), ('west', (r[0] - 0.05, y, 7), (r[0], y + 0.8, 9)))):
        e.append(bx(a, b_, C + ('charge_rune_lit' if k < 3 else 'charge_rune_dim'), faces=[f], uv={f: (2, 2, 14, 14)}, emissive=k < 3))
    return e

def battery_geode():
    """A: Geodo Aberto: casca de basalto, calcita e ametista por dentro; o cristal nasce do meio, presilha de cobre com runas de carga."""
    SB, CA, AM = B + 'smooth_basalt', B + 'calcite', B + 'amethyst_block'
    e = [bx((2, 0, 2), (14, 2, 14), SB), bx((1.5, 2, 1.5), (14.5, 5, 14.5), {f: SB for f in SIDES + ['down']} | {'up': AM}),
         bx((2, 5, 9), (14, 8, 14.5), SB), bx((1.5, 5, 2), (4, 7, 9), SB), bx((12, 5, 2), (14.5, 7, 9), SB),
         bx((3, 8, 10.5), (13, 10, 14), SB)]
    e += [bx((2, 5, 8.5), (14, 8, 9), CA, faces=['north']), bx((3, 8, 10), (13, 10, 10.5), CA, faces=['north', 'up']),
          bx((4, 5, 2), (4.3, 7, 9), CA, faces=['east']), bx((11.7, 5, 2), (12, 7, 9), CA, faces=['west'])]
    e.append(bx((1.25, 3, 1.25), (14.75, 4, 14.75), RIM))
    e += runes(3.1, (1.25, 14.75))
    e += crystal(5, 6, 8, 6.5, 3) + crystal(5, 3, 5, 5.5, 1.6) + crystal(5, 3.5, 11, 6, 1.6)
    e += plant(3.5, 5, 4, B + 'amethyst_cluster', 3, 3) + plant(12.5, 5, 5, B + 'amethyst_cluster', 3, 3)
    return e

def battery_roots():
    """B: Relicário de Raiz: raízes saem da pedra musgosa e seguram o cristal no alto, amarradas com fio de cobre."""
    R, MC = B + 'mangrove_log', B + 'mossy_stone_bricks'
    e = [bx((2, 0, 2), (14, 3, 14), {f: MC for f in SIDES + ['down']} | {'up': B + 'moss_block'})]
    e += runes(1.1, (2, 14))
    for k in range(4):
        segs = [bx((3, 3, 3), (5, 7, 5), R), bx((4, 7, 4), (6, 10, 6), R), bx((5, 10, 5), (6.5, 13, 6.5), R), bx((5.75, 13, 5.75), (6.75, 14.5, 6.75), R)]
        for s in segs:
            (x0, y0, z0), (x1, y1, z1) = s['from'], s['to']
            pts = [(x0, z0), (x1, z1)]
            for _ in range(k):
                pts = [(16 - z, x) for x, z in pts]
            s['from'] = [min(p[0] for p in pts), y0, min(p[1] for p in pts)]
            s['to'] = [max(p[0] for p in pts), y1, max(p[1] for p in pts)]
            e.append(s)
    for k in range(4):  # fio de cobre enrolado em cada raiz
        w = bx((3.8, 7.5, 3.8), (6.2, 8.2, 6.2), RIM)
        pts = [(3.8, 3.8), (6.2, 6.2)]
        for _ in range(k):
            pts = [(16 - z, x) for x, z in pts]
        w['from'] = [min(p[0] for p in pts), 7.5, min(p[1] for p in pts)]
        w['to'] = [max(p[0] for p in pts), 8.2, max(p[1] for p in pts)]
        e.append(w)
    e = [x for x in e]
    e += crystal(8.5, 5, 8, 8, 2.6)
    e += plant(12.8, 3, 3.2, B + 'fern@g', 3, 3) + plant(3.5, 3, 12.5, B + 'lily_of_the_valley', 3, 3)
    e.append(bx((4, 3, 9), (7, 3.2, 12), B + 'pink_petals', faces=['up']))
    return e

def battery_terrarium():
    """C: Lamparina-Terrário: redoma de vidro sobre base de cobre; dentro, musgo, broto e o cristal flutuando. Alça para pendurar."""
    e = [bx((3, 0, 3), (13, 1, 13), B + 'smooth_basalt'), bx((3.5, 1, 3.5), (12.5, 3, 12.5), CUT)]
    e += runes(1.6, (3.5, 12.5))
    e.append(bx((4.5, 3, 4.5), (11.5, 3.5, 11.5), B + 'moss_block'))
    e += plant(6, 3.5, 10, B + 'fern@g', 3, 3) + plant(10, 3.5, 6, 'mistech:block/sage_7', 3, 3)
    e += crystal(5.5, 4.5, 8, 8, 2.2)
    GL = C + 'copper_pipe_glass'
    e += [bx((4.5, 3, 4.5), (11.5, 12, 11.5), GL, uv={f: (0, 0, 16, 16) for f in SIDES + ['up']}, faces=SIDES + ['up'])]
    e += [bx((4, 12, 4), (12, 13, 12), RIM), bx((6, 13, 6), (10, 14, 10), CUT), bx((7.5, 14, 7.75), (8.5, 16, 8.25), RIM)]
    return e

def run(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    groups = {
        'fornalha': ([furnace_clay(), furnace_stump(), furnace_totem()], ['A: Forno de Barro', 'B: Fornalha-Tronco', 'C: Fornalha-Totem'], 150, -2),
        'catavento': ([vane_flower(), vane_chimes(), vane_prayer()], ['A: Flor de Vento', 'B: Turbina de Sinos', 'C: Roda de Oracoes'], 210, -9),
        'bateria': ([battery_geode(), battery_roots(), battery_terrarium()], ['A: Geodo Aberto', 'B: Relicario de Raiz', 'C: Lamparina-Terrario'], 150, -1),
    }
    for name, (models, labels, yaw, oy) in groups.items():
        imgs = [iso.render(m, size=380, yaw=yaw, offset=(0, oy, 0)) for m in models]
        iso.sheet(imgs, labels).save(outdir + '/proposta_' + name + '.png')

if __name__ == '__main__':
    run(sys.argv[1])
    print('ok')
