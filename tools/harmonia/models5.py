"""Rodada 5: Fornalha-Tronco com base de pedra musgosa, Sinos de Vento geradores, Lamparina-Terrário."""
import sys
from PIL import Image
import iso, tex2, tex3
from models import extra_textures
from models2 import C, RIM, FLOW, rot90z
from models4 import bx, plant, glow, crystal, runes, battery_terrarium, B, SIDES, CUT
import flowfix

L, LT, SL = B + 'oak_log', B + 'oak_log_top', B + 'stripped_oak_log'
MC = B + 'mossy_cobblestone'

def ring(y0, y1, a=1.5, b=14.5, inner=(2, 14)):
    """Cinta de cobre em volta de um bloco a..b, feita de 4 lâminas que não entram no tronco."""
    i0, i1 = inner
    return [bx((a, y0, a), (b, y1, i0), RIM, faces=['north', 'up', 'down', 'east', 'west']),
            bx((a, y0, i1), (b, y1, b), RIM, faces=['south', 'up', 'down', 'east', 'west']),
            bx((a, y0, i0), (i0, y1, i1), RIM, faces=['west', 'up', 'down']),
            bx((i1, y0, i0), (b, y1, i1), RIM, faces=['east', 'up', 'down'])]

def furnace():
    log = {'north': L, 'south': L, 'east': L, 'west': L, 'up': LT, 'down': LT}
    e = [bx((1, 0, 1), (15, 3, 15), MC), bx((4.5, 2.5, 0.25), (11.5, 3, 1), B + 'mud_bricks')]
    # toco com a boca (x 5..11, y 3..10)
    e += [bx((2, 3, 5), (14, 15, 14), log | {'north': C + 'rune_furnace_ember'}, uv={'north': (4, 1, 12, 15)}),
          bx((2, 3, 2), (5, 15, 5), log), bx((11, 3, 2), (14, 15, 5), log), bx((5, 10, 2), (11, 15, 5), log)]
    e.append(glow((5, 3, 4.95), (11, 10, 5), C + 'rune_furnace_ember', 'north'))
    for x in (6.75, 8.75):  # grade
        e.append(bx((x, 3, 3), (x + 0.5, 10, 3.5), B + 'blackstone'))
    # moldura de cobre da boca: 1 px de largura, saliente 1 px
    e += [bx((4, 3, 1), (5, 11, 2), RIM), bx((11, 3, 1), (12, 11, 2), RIM), bx((5, 10, 1), (11, 11, 2), RIM)]
    # cinta de cobre no alto do toco e placa da runa em cima da boca
    e += ring(12, 13)
    for x in (3, 13):
        e.append(bx((x - 0.25, 12.25, 1.25), (x + 0.25, 12.75, 1.5), CUT))  # rebites
    e.append(bx((6, 11.25, 1), (10, 13.75, 1.5), C + 'rune_furnace_plate', uv={'north': (2, 9, 14, 14)}))
    e.append(glow((6, 11.25, 0.95), (10, 13.75, 1), C + 'rune_furnace_plate_glow', 'north', (2, 9, 14, 14)))
    # topo: musgo, respiro aceso no meio do toco (sem chaminé)
    e.append(bx((2, 15, 9), (8, 15.25, 14), B + 'moss_block', faces=['up', 'north', 'east', 'west', 'south']))
    # raízes saindo por cima da base
    e += [bx((0.5, 3, 6), (2, 4.5, 9), L), bx((14, 3, 7), (15.5, 4, 10), L), bx((6, 3, 14), (9, 4.5, 15.5), L), bx((12, 3, 14), (14, 4, 15), L)]
    e += plant(4, 15.25, 12, B + 'short_grass@g', 4, 4) + plant(2.5, 3, 13.5, B + 'fern@g', 4, 4)
    return e

AM = B + 'amethyst_block'

def chime_tube(x, z, top, length):
    return [bx((x + 0.3, top - 1.5, z + 0.3), (x + 0.45, top, z + 0.45), B + 'white_wool'),
            bx((x, top - 1.5 - length, z), (x + 1, top - 1.5, z + 1), AM)]

def chimes_a():
    """A: Carrilhão de Vento: poste de madeira; no alto um disco que gira com o vento e carrega 6 tubos de ametista.
    Os tubos batem no anel de cobre do poste e a Vibe desce pelo visor roxo até a base."""
    e = [bx((2, 0, 2), (14, 2, 14), MC), bx((5, 2, 5), (11, 3, 11), RIM)]
    e.append(bx((7, 3, 7), (9, 22, 9), SL))
    e.append(bx((7.45, 3.5, 6.95), (8.55, 20, 7), FLOW, faces=['north'], uv={'north': (0, 7, 16, 9)}, frot={'north': 90}, emissive=True))
    e[-1]['frot'] = {'north': 90}
    e += [bx((6.5, 12, 6.5), (9.5, 13.5, 9.5), RIM)]  # anel onde os tubos batem
    e += [bx((2, 22, 2), (14, 23, 14), {f: SL for f in SIDES + ['down']} | {'up': LT})]
    e += [bx((3.5, 23, 3.5), (12.5, 24, 12.5), SL), bx((5.5, 24, 5.5), (10.5, 25, 10.5), SL), bx((7, 25, 7), (9, 26, 9), RIM)]
    e.append(bx((4, 24, 7), (8, 24.2, 11), B + 'moss_block', faces=['up']))
    pos = [(2.5, 7.5, 6), (12.5, 7.5, 7.5), (5, 3.2, 5), (10, 3.2, 8), (5, 12, 7), (10, 12, 5.5)]
    for x, z, ln in pos:
        e += chime_tube(x, z, 22, ln)
    # pináculo de cobre com ponta de ametista
    e += [bx((7.5, 26, 7.5), (8.5, 28, 8.5), RIM), bx((7.6, 28, 7.6), (8.4, 29.5, 8.4), 'mistech:block/vibe_crystal', emissive=True)]
    e += plant(3.2, 2, 12.6, B + 'short_grass@g', 3, 3) + plant(12.8, 2, 3.4, 'mistech:block/lavender_7', 4, 4)
    return e

def chimes_b():
    """B: Portal de Sinos: arco de dois troncos com uma viga; uma roda de vento gira na viga e balança a fileira de sinos.
    Cada batida acende o visor roxo da viga."""
    e = [bx((0, 0, 4), (16, 2, 12), MC)]
    e += [bx((1, 2, 6.5), (4, 20, 9.5), L), bx((12, 2, 6.5), (15, 20, 9.5), L), bx((0, 20, 6), (16, 22.5, 10), SL)]
    e.append(bx((2, 20.75, 5.95), (14, 21.75, 6), FLOW, faces=['north'], uv={'north': (0, 7, 16, 9)}, emissive=True))
    for x, ln in ((4.5, 6), (6.5, 8), (8.5, 7), (10.5, 5)):
        e += chime_tube(x, 7.5, 20, ln)
    e += [bx((7, 6, 7), (9, 7, 9), RIM)]
    e += [bx((7.5, 22.5, 7.5), (8.5, 24, 8.5), RIM)]
    rotor = []
    cl = [C + 'vane_cloth_lavender', C + 'vane_cloth_chamomile']
    for k in range(4):
        rotor.append(rot90z(bx((7.6, 26, 5.4), (8.4, 31, 5.8), SL), k, c=(8, 25)))
        rotor.append(rot90z(bx((8.4, 27, 5.5), (10.5, 31, 5.7), cl[k % 2]), k, c=(8, 25)))
    for r in rotor:
        r['rot'] = ('z', 22.5, (8, 25, 5.6))
    e += [bx((7, 24, 5.8), (9, 26, 9), RIM)]
    e += plant(2.5, 2, 4.8, B + 'fern@g', 3, 3) + plant(13.5, 2, 11, 'mistech:block/chamomile_7', 4, 4)
    return e + rotor

def lantern():
    """Lamparina-Terrário refinada: base de cobre cortado em degraus, redoma, tampa com alça."""
    GL = C + 'copper_pipe_glass'
    e = [bx((3, 0, 3), (13, 1, 13), B + 'polished_deepslate'), bx((3.5, 1, 3.5), (12.5, 3, 12.5), CUT)]
    e.append(bx((4.5, 3, 4.5), (11.5, 3.6, 11.5), B + 'moss_block'))
    e += plant(6, 3.6, 10, B + 'fern@g', 3, 3) + plant(10.2, 3.6, 6, 'mistech:block/sage_7', 3, 3) + plant(5.5, 3.6, 5.5, B + 'pink_petals', 2, 2)
    e += crystal(5.5, 4.5, 8, 8, 2.2)
    e.append(bx((4.5, 3, 4.5), (11.5, 12, 11.5), GL, uv={f: (0, 0, 16, 16) for f in SIDES + ['up']}, faces=SIDES + ['up']))
    for x, z in ((4.25, 4.25), (11, 4.25), (4.25, 11), (11, 11)):  # quinas de cobre da redoma
        e.append(bx((x, 3, z), (x + 0.75, 12, z + 0.75), RIM))
    e += [bx((4, 12, 4), (12, 13, 12), RIM), bx((5.5, 13, 5.5), (10.5, 14, 10.5), CUT)]
    e += [bx((7.5, 14, 7.75), (8.5, 15.5, 8.25), RIM), bx((6.5, 15.5, 7.75), (9.5, 16, 8.25), RIM)]
    return e

def run(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    imgs = [iso.render(furnace(), size=380, yaw=150, offset=(0, -2, 0)), iso.render(furnace(), size=380, yaw=60, offset=(0, -2, 0))]
    iso.sheet(imgs, ['Fornalha-Tronco (frente)', 'Fornalha-Tronco (fundo)']).save(outdir + '/fornalha_v5.png')
    imgs = [iso.render(chimes_a(), size=420, yaw=150, offset=(0, -6, 0)), iso.render(chimes_b(), size=420, yaw=150, offset=(0, -8, 0))]
    iso.sheet(imgs, ['A: Carrilhao de Vento', 'B: Portal de Sinos']).save(outdir + '/sinos_v5.png')
    iso.render(lantern(), size=340, yaw=150, offset=(0, -1, 0)).save(outdir + '/lamparina_v5.png')

if __name__ == '__main__':
    run(sys.argv[1])
    print('ok')
