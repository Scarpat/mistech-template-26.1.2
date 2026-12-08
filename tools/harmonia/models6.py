"""Portal de Sinos: 2 blocos de largura x 3 de altura, sem roda; fios de cobre enrolados nos troncos."""
import sys
import iso, tex2, tex3
from models import extra_textures
from models2 import C, RIM, FLOW
from models4 import bx, plant, B
from models5 import chime_tube, lantern, furnace
L, SL, LT = B + 'oak_log', B + 'stripped_oak_log', B + 'oak_log_top'
MC = B + 'mossy_cobblestone'

def wire(x0, z0, x1, z1, y, h=0.5):
    """Volta de fio de cobre em volta de um tronco (4 lâminas finas encostadas, sem entrar na madeira)."""
    t = 0.3
    return [bx((x0 - t, y, z0 - t), (x1 + t, y + h, z0), RIM), bx((x0 - t, y, z1), (x1 + t, y + h, z1 + t), RIM),
            bx((x0 - t, y, z0), (x0, y + h, z1), RIM), bx((x1, y, z0), (x1 + t, y + h, z1), RIM)]

def portal():
    e = [bx((-8, 0, 3), (24, 2, 13), MC), bx((-6, 2, 5), (0, 3, 11), B + 'moss_block'), bx((16, 2, 5), (22, 3, 11), B + 'moss_block')]
    # dois troncos de 3 blocos (x -6..-1 e 17..22)
    e += [bx((-6, 2, 5.5), (-1, 44, 10.5), L), bx((17, 2, 5.5), (22, 44, 10.5), L)]
    # fios de cobre enrolados: voltas em alturas que sobem como espiral
    for y in (6, 7.25, 8.5, 20, 21.25, 22.5, 34, 35.25, 36.5):
        e += wire(-6, 5.5, -1, 10.5, y)
        e += wire(17, 5.5, 22, 10.5, y + 0.6)
    # viga com visor roxo e telhadinho
    e += [bx((-8, 44, 5), (24, 47, 11), {f: SL for f in ['north', 'south', 'down', 'up']} | {'east': LT, 'west': LT})]
    e.append(bx((-5, 45, 4.95), (21, 46, 5), FLOW, faces=['north'], uv={'north': (0, 7, 16, 9)}, emissive=True))
    e += [bx((-9, 47, 4), (25, 48, 12), B + 'spruce_planks'), bx((-6, 48, 5), (22, 49, 11), B + 'spruce_planks')]
    e.append(bx((-4, 49, 6), (6, 49.25, 10), B + 'moss_block', faces=['up', 'north', 'south', 'east', 'west']))
    # fios de cobre na viga até os troncos
    for x in (-3.5, 19.5):
        e += wire(x, 5, x + 0.5, 11, 44, 3)[:2]
    # fileira de sinos (tubos de ametista em fio)
    for i, (x, ln) in enumerate(((0, 9), (2.5, 13), (5, 11), (7.5, 15), (10, 12), (12.5, 10), (15, 8))):
        e += chime_tube(x, 7.5, 44, ln)
    e += plant(-4, 3, 4, B + 'fern@g', 4, 4) + plant(20, 3, 12, 'mistech:block/lavender_7', 5, 4) + plant(19, 3, 4, B + 'short_grass@g', 3, 3)
    e += plant(-3, 3, 12, 'mistech:block/chamomile_7', 4, 4)
    return e

def run(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    iso.render(portal(), size=640, yaw=150, offset=(0, -17, 0), scale=9).save(outdir + '/portal_sinos_v6.png')
    imgs = [iso.render(furnace(), size=380, yaw=150, offset=(0, -2, 0)), iso.render(lantern(), size=380, yaw=150, offset=(0, -1, 0))]
    iso.sheet(imgs, ['Fornalha-Tronco', 'Lamparina-Terrario']).save(outdir + '/fornalha_lamparina_v6.png')

if __name__ == '__main__':
    run(sys.argv[1])
    print('ok')
