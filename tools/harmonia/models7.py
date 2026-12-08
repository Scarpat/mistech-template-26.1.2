"""Portal de Sinos v7: fio de cobre em espiral subindo os troncos, conectores de cobre maciços nas laterais,
viga limpa com visor embutido, cristais pendurados em fios, musgo e arbustos no lugar das plantas soltas."""
import sys
import iso, tex2, tex3
from models import extra_textures
from models2 import C, RIM, FLOW
from models4 import bx, B
L, SL, LT = B + 'oak_log', B + 'stripped_oak_log', B + 'oak_log_top'
MC, MOSS, AZ = B + 'mossy_cobblestone', B + 'moss_block', B + 'azalea_leaves@g'
CR = 'mistech:block/vibe_crystal'
CUT = B + 'cut_copper'

def spiral(x0, z0, x1, z1, y0, y1, phase=0, pitch=9.0, t=0.35, h=0.6):
    """Fio que sobe em espiral: degraus de 1 px que contornam o tronco face a face, sem parar."""
    w, d = x1 - x0, z1 - z0
    per = 2 * (w + d)
    out = []
    s = phase
    y = y0
    while y < y1:
        p = s % per
        if p < w:          # face norte, andando para +x
            a = (x0 + p, z0 - t); out.append(bx((a[0], y, a[1]), (a[0] + 1, y + h, z0), RIM))
        elif p < w + d:    # face leste, +z
            q = p - w; out.append(bx((x1, y, z0 + q), (x1 + t, y + h, z0 + q + 1), RIM))
        elif p < 2 * w + d:  # face sul, -x
            q = p - w - d; out.append(bx((x1 - q - 1, y, z1), (x1 - q, y + h, z1 + t), RIM))
        else:              # face oeste, -z
            q = p - 2 * w - d; out.append(bx((x0 - t, y, z1 - q - 1), (x0, y + h, z1 - q), RIM))
        s += 1
        y += pitch / per
    return out

import math
def helix(x0, z0, x1, z1, y0, y1, phase=0, step=2.5):
    """Fio retangular: um trecho reto e plano em cada face, e nas quinas um pedaço vertical que sobe até a próxima face.
    Tudo encostado, sem degrauzinho de pixel."""
    out = []
    y = y0
    # (trecho da face, quina seguinte), andando N -> L -> S -> O
    faces = [((x0 - 1, z0 - 1), (x1 + 1, z0)), ((x1, z0 - 1), (x1 + 1, z1 + 1)), ((x0 - 1, z1), (x1 + 1, z1 + 1)), ((x0 - 1, z0 - 1), (x0, z1 + 1))]
    corners = [(x1, z0 - 1), (x1, z1), (x0 - 1, z1), (x0 - 1, z0 - 1)]
    k = phase % 4
    while y + 1 <= y1:
        (a, b) = faces[k]
        out.append(bx((a[0], y, a[1]), (b[0], y + 1, b[1]), RIM))
        cx, cz = corners[k]
        top = min(y + step + 1, y1)
        if top > y + 1:
            out.append(bx((cx, y, cz), (cx + 1, top, cz + 1), RIM))
        y += step
        k = (k + 1) % 4
    return out

def helix_old(x0, z0, x1, z1, y0, y1, phase=0, rise=0.5):
    """Fio de cobre 3D (1x1 px) em degraus contínuos por fora do tronco, com cubo de canto em cada quina.
    Cada degrau encosta no anterior, então o fio nunca se separa; começa na gola de baixo e termina na de cima."""
    cells = []
    for x in range(int(x0), int(x1)):
        cells.append((x, z0 - 1))
    cells.append((x1, z0 - 1))
    for z in range(int(z0), int(z1)):
        cells.append((x1, z))
    cells.append((x1, z1))
    for x in range(int(x1) - 1, int(x0) - 1, -1):
        cells.append((x, z1))
    cells.append((x0 - 1, z1))
    for z in range(int(z1) - 1, int(z0) - 1, -1):
        cells.append((x0 - 1, z))
    cells.append((x0 - 1, z0 - 1))
    out = []
    y = y0
    i = phase
    while y + 1 <= y1:
        cx, cz = cells[i % len(cells)]
        out.append(bx((cx, y, cz), (cx + 1, y + 1, cz + 1), RIM))
        y += rise
        i += 1
    return out

def wire2(x0, z0, x1, z1, y0, turns, t=0.8, h=0.8, phase=0):
    """Fio grosso e reto: em cada face um segmento inclinado 22.5° (rotação de elemento do próprio Minecraft),
    as quatro faces seguidas formam a espiral. Devolve (elementos, altura final)."""
    tn = math.tan(math.radians(22.5))
    w, d = x1 - x0, z1 - z0
    out = []
    y = y0
    faces = ['n', 'e', 's', 'w']
    for k in range(turns * 4):
        f = faces[(k + phase) % 4]
        span = w if f in 'ns' else d
        r = span * tn
        L = span / math.cos(math.radians(22.5)) + 0.5
        cy = y + r / 2
        if f == 'n':
            cx, cz = (x0 + x1) / 2, z0 - t / 2
            out.append(bx((cx - L / 2, cy - h / 2, cz - t / 2), (cx + L / 2, cy + h / 2, cz + t / 2), RIM, rot=('z', 22.5, (cx, cy, cz))))
        elif f == 'e':
            cx, cz = x1 + t / 2, (z0 + z1) / 2
            out.append(bx((cx - t / 2, cy - h / 2, cz - L / 2), (cx + t / 2, cy + h / 2, cz + L / 2), RIM, rot=('x', -22.5, (cx, cy, cz))))
        elif f == 's':
            cx, cz = (x0 + x1) / 2, z1 + t / 2
            out.append(bx((cx - L / 2, cy - h / 2, cz - t / 2), (cx + L / 2, cy + h / 2, cz + t / 2), RIM, rot=('z', -22.5, (cx, cy, cz))))
        else:
            cx, cz = x0 - t / 2, (z0 + z1) / 2
            out.append(bx((cx - t / 2, cy - h / 2, cz - L / 2), (cx + t / 2, cy + h / 2, cz + L / 2), RIM, rot=('x', 22.5, (cx, cy, cz))))
        y += r
    return out, y

def connector(x0, x1, outward):
    """Caixa de cobre maciça na lateral do tronco, onde o cano liga; aro de flange e janela roxa."""
    e = [bx((x0, 4, 5), (x1, 11, 11), CUT)]
    fx = (x1, x1 + 0.75) if outward > 0 else (x0 - 0.75, x0)
    e.append(bx((fx[0], 4.5, 5.5), (fx[1], 10.5, 10.5), C + 'copper_pipe_flange'))
    face = 'north'
    e.append(bx((x0 + 0.5, 6, 4.95), (x1 - 0.5, 9, 5), FLOW, faces=[face], uv={face: (0, 6, 16, 10)}, emissive=True))
    e.append(bx((x0 - 0.25, 11, 4.75), (x1 + 0.25, 11.75, 11.25), C + 'copper_pipe_flange'))
    return e

def hanging(x, z, top, string, length):
    e = [bx((x + 0.4, top - string, z + 0.4), (x + 0.6, top, z + 0.6), B + 'white_wool')]
    y = top - string
    e.append(bx((x + 0.15, y - 0.5, z + 0.15), (x + 0.85, y, z + 0.85), RIM))  # presilha
    e.append(bx((x, y - 0.5 - length, z), (x + 1, y - 0.5, z + 1), CR, emissive=True))
    e.append(bx((x + 0.25, y - 1.5 - length, z + 0.25), (x + 0.75, y - 0.5 - length, z + 0.75), CR, emissive=True))
    return e

def portal():
    e = [bx((-10, 0, 3), (26, 2, 13), MC)]
    e += [bx((-7, 2, 4.5), (0, 2.4, 11.5), MOSS), bx((16, 2, 4.5), (23, 2.4, 11.5), MOSS), bx((0, 2, 7), (5, 2.2, 12), MOSS)]
    for x0, ph in ((-6, 0), (17, 10)):  # troncos de 5 px, casca vanilla
        e.append(bx((x0, 2, 5.5), (x0 + 5, 44, 10.5), {f: L for f in ['north', 'south', 'east', 'west']} | {'up': LT, 'down': LT}))
        e.append(bx((x0 - 1, 42, 4.5), (x0 + 6, 44, 11.5), C + 'copper_pipe_flange'))  # gola de cima: o fio entra na viga
        e.append(bx((x0 - 1, 2, 4.5), (x0 + 6, 4, 11.5), C + 'copper_pipe_flange'))   # gola de baixo, liga ao conector
        e += helix(x0, 5.5, x0 + 5, 10.5, 4, 42, phase=ph // 5)
    e += connector(-9, -6.5, -1) + connector(22.5, 25, 1)
    # arbustos de azaleia no pé dos troncos (voxels, combinando com o modelo)
    e += [bx((1, 2.4, 9), (3.5, 4.5, 11.5), AZ), bx((1, 2.4, 6.5), (2.5, 3.6, 8.5), AZ),
          bx((12.5, 2.4, 4.5), (15, 4, 7), AZ), bx((13.5, 2.4, 8.5), (15, 3.4, 10.5), AZ)]
    # viga: tronco descascado com visor embutido entre dois frisos de cobre
    e.append(bx((-8, 44, 5), (24, 47, 11), {f: SL for f in ['south', 'down', 'up', 'north']} | {'east': LT, 'west': LT}))
    e += [bx((-6, 44.3, 4.6), (22, 44.8, 5), RIM, faces=['north', 'up', 'down', 'east', 'west']),
          bx((-6, 46.2, 4.6), (22, 46.7, 5), RIM, faces=['north', 'up', 'down', 'east', 'west'])]
    e.append(bx((-6, 44.8, 4.9), (22, 46.2, 4.95), FLOW, faces=['north'], uv={'north': (0, 6, 16, 10)}, emissive=True))
    # telhado de tábuas com musgo por cima (sem sobrepor bordas)
    e.append(bx((-9, 47, 4), (25, 48, 12), B + 'spruce_planks'))
    e.append(bx((-3, 48, 6), (8, 48.2, 11), MOSS, faces=['up', 'north', 'south', 'east', 'west']))
    # cristais pendurados em fios de alturas diferentes
    for x, s, ln in ((0.5, 3, 5), (2.5, 6, 6), (4.5, 4, 7), (7.5, 8, 6), (10.5, 5, 7), (12.5, 7, 5), (14.5, 3.5, 6)):
        e += hanging(x - 0.5, 7.5, 44, s, ln)
    return e

def run(outdir):
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    a = iso.render(portal(), size=640, yaw=150, offset=(0, -17, 0), scale=9)
    b = iso.render(portal(), size=640, yaw=150, offset=(0, -36, 0), scale=20).crop((40, 80, 600, 600))
    iso.sheet([a, b], ['Portal de Sinos', 'detalhe do topo']).save(outdir + '/portal_sinos_v7.png')

if __name__ == '__main__':
    run(sys.argv[1])
    print('ok')
