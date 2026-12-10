"""Protótipos visuais das máquinas harmônicas (fase 2): Roda d'Água Cantante, Alambique de Ervas + Barril de
Fermentação, Caixa de Música e Mesa do Gnomo Chefe. Só prévia: não grava nada no mod.
Uso: python machines2_preview.py <pasta_vanilla_extraida> [roda alambique caixa gnomo]"""
import json, math, os, sys
from PIL import Image, ImageDraw, ImageFont
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

from models4 import bx, B, CUT
from models2 import C, RIM, FLOW

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '../../Claude outputs/harmonia/')
MODELS = os.path.join(HERE, '../../src/main/resources/assets/mistech/models/block/')
BG = (34, 32, 40, 255)
GLASS = C + 'copper_pipe_glass'
SIDES4 = ['north', 'south', 'east', 'west']


def font(n):
    return ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf', n)


def tinted(name, col, frame=True, opaque=False):
    im = iso.tex(name).copy()
    if frame:
        im = im.crop((0, 0, 16, 16))
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            px[x, y] = (r * col[0] // 255, g * col[1] // 255, b * col[2] // 255, 255 if opaque else a)
    return im


def water():
    return tinted('minecraft:block/water_still', (63, 118, 228), opaque=True)


def with_rot(elems, axis, ang, origin):
    """Gira elementos sem rotação própria (ou já girados no mesmo eixo, em volta do mesmo centro)."""
    out = []
    for e in elems:
        e = dict(e)
        if e['rot'] and e['rot'][0] == axis:
            e['rot'] = (axis, e['rot'][1] + ang, e['rot'][2])
        elif not e['rot']:
            e['rot'] = (axis, ang, origin)
        out.append(e)
    return out


def shift(elems, dx=0, dy=0, dz=0):
    out = []
    for e in elems:
        e = dict(e)
        e['from'] = [e['from'][0] + dx, e['from'][1] + dy, e['from'][2] + dz]
        e['to'] = [e['to'][0] + dx, e['to'][1] + dy, e['to'][2] + dz]
        if e['rot']:
            o = e['rot'][2]
            e['rot'] = (e['rot'][0], e['rot'][1], (o[0] + dx, o[1] + dy, o[2] + dz))
        out.append(e)
    return out


def from_model(name, k=1.0, at=(8, 0, 8), pivot=(8, 0, 8), skip=(), named_only=False):
    """Elementos de um modelo do mod (models/block/name.json), escalados por k em volta de pivot e postos em at."""
    m = json.load(open(MODELS + name + '.json'))
    tx = m['textures']
    tr = lambda p: [at[i] + (p[i] - pivot[i]) * k for i in range(3)]
    out = []
    for e in m['elements']:
        if any(s in (e.get('name') or '') for s in skip) or (named_only and not e.get('name')):
            continue
        faces = list(e['faces'])
        tex = {f: tx[d['texture'][1:]] for f, d in e['faces'].items()}
        uv = {f: tuple(d['uv']) for f, d in e['faces'].items() if 'uv' in d}
        rot = None
        if 'rotation' in e and e['rotation'].get('angle'):
            r = e['rotation']
            rot = (r['axis'], r['angle'], tuple(tr(r['origin'])))
        el = iso.box(tr(e['from']), tr(e['to']), tex, faces=faces, uv=uv, rot=rot)
        el['emissive'] = 'light_emission' in e
        el['name'] = e.get('name') or ''
        out.append(el)
    return out


def capsule_x(x0, x1, y, z):
    """Cápsula de vidro com o fio roxo de Vibe correndo dentro (estilo do cano aprovado), ao longo de x."""
    e = [bx((x0, y - 2, z - 2), (x0 + 1, y + 2, z + 2), RIM), bx((x1 - 1, y - 2, z - 2), (x1, y + 2, z + 2), RIM)]
    e.append(bx((x0 + 1, y - 0.6, z - 0.6), (x1 - 1, y + 0.6, z + 0.6), FLOW, uv={f: (0, 7, 16, 9) for f in ('north', 'south', 'up', 'down')},
                emissive=True))
    e.append(bx((x0 + 1, y - 1.5, z - 1.5), (x1 - 1, y + 1.5, z + 1.5), GLASS, faces=['north', 'south', 'up', 'down']))
    return e


def capsule_z(z0, z1, x, y):
    """A mesma cápsula, ao longo de z."""
    e = [bx((x - 2, y - 2, z0), (x + 2, y + 2, z0 + 1), RIM), bx((x - 2, y - 2, z1 - 1), (x + 2, y + 2, z1), RIM)]
    e.append(bx((x - 0.6, y - 0.6, z0 + 1), (x + 0.6, y + 0.6, z1 - 1), FLOW, uv={f: (0, 7, 16, 9) for f in ('east', 'west', 'up', 'down')},
                frot={'up': 90, 'down': 90}, emissive=True))
    e.append(bx((x - 1.5, y - 1.5, z0 + 1), (x + 1.5, y + 1.5, z1 - 1), GLASS, faces=['east', 'west', 'up', 'down']))
    return e


def trim(img, pad=10):
    from PIL import ImageChops
    box = ImageChops.difference(img.convert('RGB'), Image.new('RGB', img.size, BG[:3])).getbbox()
    return img.crop((box[0] - pad, box[1] - pad, box[2] + pad, box[3] + pad))


def sheet(title, views, sub=None):
    """Várias vistas lado a lado com legenda embaixo de cada uma e título em cima."""
    pad, head = 16, 46 if not sub else 66
    w = sum(im.width for im, _ in views) + pad * (len(views) + 1)
    h = max(im.height for im, _ in views) + head + 40
    out = Image.new('RGBA', (w, h), BG)
    d = ImageDraw.Draw(out)
    d.text((pad, 12), title, font=font(22), fill=(214, 170, 255, 255))
    if sub:
        d.text((pad, 40), sub, font=font(13), fill=(170, 160, 185, 255))
    x = pad
    for im, label in views:
        out.alpha_composite(im, (x, head + (h - head - 40 - im.height)))
        d.text((x + im.width // 2, h - 28), label, font=font(14), fill=(220, 210, 230, 255), anchor='mt')
        x += im.width + pad
    return out


# ======================= 1. Roda d'Água Cantante =======================
CX, CY = 24, 27          # centro da roda (eixo ao longo de z)
WZ0, WZ1 = 2, 14         # largura da roda
WATER_Y = 9


def wheel(ang=0.0, axle_end=23):
    """Só a parte que gira: eixo, cubo de cobre, raios, aro, pás com cinta de cobre e os sininhos de ametista."""
    o = (CX, CY, 8)
    e = [bx((CX - 2, CY - 2, -7), (CX + 2, CY + 2, axle_end), B + 'stripped_spruce_log')]
    e.append(bx((CX - 4, CY - 4, 0.5), (CX + 4, CY + 4, 15.5), CUT))
    for zf in (0.25, 14.75):  # aros de cobre nas faces do cubo
        e.append(bx((CX - 4.5, CY - 4.5, zf), (CX + 4.5, CY + 4.5, zf + 1), RIM))
    for zf in (WZ0, WZ1 - 1.5):  # duas faces da roda
        for k in range(8):
            e.append(dict(bx((CX - 1, CY + 3, zf), (CX + 1, CY + 19, zf + 1.5), B + 'stripped_oak_log'), rot=('z', k * 45, o)))
        for k in range(16):
            e.append(dict(bx((CX - 4.3, CY + 18.5, zf - 0.25), (CX + 4.3, CY + 20.5, zf + 1.75), B + 'spruce_planks'), rot=('z', k * 22.5, o)))
    for k in range(8):  # pás: do aro para fora, cinta de cobre na ponta
        a = k * 45 + 22.5
        e.append(dict(bx((CX - 0.75, CY + 14, WZ0 + 0.5), (CX + 0.75, CY + 24, WZ1 - 0.5), B + 'spruce_planks'), rot=('z', a, o)))
        e.append(dict(bx((CX - 1, CY + 21.5, WZ0 + 0.25), (CX + 1, CY + 23, WZ1 - 0.25), B + 'copper_block'), rot=('z', a, o)))
    e = with_rot(e, 'z', ang, o)
    # sininhos: pino de cobre num raio da frente, barbante e tubo de ametista sempre pendurados para baixo
    for k in range(4):
        a = math.radians(k * 90 + ang)
        px, py = CX - 9 * math.sin(a), CY + 9 * math.cos(a)
        e.append(bx((px - 0.35, py - 0.35, -1.6), (px + 0.35, py + 0.35, WZ0), CUT))
        e.append(bx((px - 0.15, py - 1.6, -1.15), (px + 0.15, py - 0.35, -0.85), B + 'white_wool'))
        e.append(bx((px - 0.6, py - 5.6, -1.6), (px + 0.6, py - 1.6, -0.4), B + 'amethyst_block'))
    return e


def wheel_frame(n=1, gap=40):
    """O que fica parado: água, margem, pilares de pedra musgosa com mancais de cobre e a saída de Vibe.
    n > 1: várias rodas em fila no mesmo eixo, um pilar entre cada par, a saída de Vibe só no fim."""
    W = water()
    zend = (n - 1) * gap
    e = [bx((-10, -2, -14), (58, WATER_Y, 26 + zend), {'up': W, 'north': W, 'east': W, 'west': W}, faces=['up', 'north', 'east', 'west'])]
    e.append(bx((-10, -6, -14), (58, -2, 26 + zend), B + 'gravel', faces=['north', 'east', 'west']))
    e += shift(bank(), dz=zend)
    for z0, z1 in [(-8, -3)] + [(19 + gap * i, 24 + gap * i) for i in range(n)]:  # pilares
        e += pillar(z0, z1)
    # Vibe sai pelo mancal do fim: cápsula roxa e cano de cobre até a margem
    e += capsule_z(24 + zend, 30 + zend, CX, CY)
    e += from_model('copper_pipe_straight_z', at=(CX, CY - 8, 38 + zend))
    e.append(bx((CX - 3, 12, 46 + zend), (CX + 3, CY + 3, 49 + zend), B + 'mossy_stone_bricks'))  # pilarzinho onde o cano entra
    return e


def bank():
    grass = {'up': B + 'grass_block_top@g', 'north': B + 'grass_block_side', 'south': B + 'dirt', 'east': B + 'grass_block_side',
             'west': B + 'grass_block_side', 'down': B + 'dirt'}
    e = [bx((-10, -6, 26), (58, 12, 50), grass)]
    # musgo e azaleia em voxel na margem
    e += [bx((2, 12, 28), (8, 13, 33), B + 'moss_block'), bx((40, 12, 30), (46, 15, 36), B + 'azalea_leaves@g'),
          bx((41, 15, 31), (45, 17, 35), B + 'azalea_leaves@g')]
    return e


def pillar(z0, z1):
    log = {**{f: B + 'oak_log' for f in SIDES4}, 'up': B + 'oak_log_top', 'down': B + 'oak_log_top'}
    return [bx((CX - 4, -4, z0 - 0.5), (CX + 4, 8, z1 + 0.5), B + 'mossy_cobblestone'),
            bx((CX - 2, 8, z0 + 0.5), (CX + 2, CY - 2.5, z1 - 0.5), log),
            bx((CX - 2.75, CY - 2.75, z0), (CX + 2.75, CY + 2.75, z1), RIM),  # mancal
            bx((CX - 4.5, 8, z0 - 1), (CX + 4.5, 9, z1 + 1), B + 'moss_block')]


def wheels(n, ang, gap=40):
    e = []
    for i in range(n):
        e += shift(wheel(ang, axle_end=23 if i == n - 1 else gap - 7), dz=gap * i)
    return e


def roda_fila(n=3):
    """Várias rodas no mesmo eixo, em fila na correnteza (como no Create): cada uma soma Vibe na mesma saída."""
    zend = (n - 1) * 40
    off = (-CX + 8, -20, -8 - zend / 2)
    sc = wheel_frame(n) + wheels(n, 10)
    v1 = iso.render(sc, size=1500, yaw=135, pitch=26, scale=8, offset=off, bg=BG)
    v2 = iso.render(sc, size=1500, yaw=320, pitch=24, scale=8, offset=off, bg=BG)
    sheet("Roda d'Água Cantante em fila", [(trim(v1), '3 rodas no mesmo eixo, pilar com mancal entre elas'),
                                           (trim(v2), 'da margem: uma saída de Vibe só, no fim do eixo')],
          'cada roda a mais soma Vibe; todas giram juntas porque dividem o eixo').save(OUT + 'roda_dagua_fila_v2.png')
    frames = [iso.render(wheel_frame(n) + wheels(n, f * 90 / 16), size=1100, yaw=135, pitch=26, scale=6, offset=off, bg=BG)
              for f in range(16)]
    from PIL import ImageChops
    box = ImageChops.difference(frames[0].convert('RGB'), Image.new('RGB', frames[0].size, BG[:3])).getbbox()
    box = (box[0] - 10, box[1] - 30, box[2] + 10, box[3] + 10)
    frames = [f.crop(box) for f in frames]
    frames[0].save(OUT + 'roda_dagua_fila_v2.gif', save_all=True, append_images=frames[1:], duration=110, loop=0, disposal=2)


def roda():
    views = []
    scene = wheel_frame() + wheel(10)
    for yaw, label in ((140, 'de frente, pela correnteza'), (330, 'da margem: a Vibe sai pelo mancal de trás')):
        img = iso.render(scene, size=1000, yaw=yaw, pitch=24, scale=10, offset=(-CX + 8, -20, -8), bg=BG)
        views.append((trim(img), label))
    close = iso.render(scene, size=640, yaw=150, pitch=14, scale=26, offset=(8 - CX, 6 - CY, 8 + 2), bg=BG)
    views.append((close, 'detalhe: cubo de cobre e sininhos de ametista'))
    close2 = iso.render(scene, size=640, yaw=330, pitch=20, scale=22, offset=(8 - CX, 8 - CY, 8 - 27), bg=BG)
    views.append((close2, 'detalhe: cápsula de Vibe no mancal'))
    sheet("Roda d'Água Cantante", views[:2], 'gerador: gira na correnteza e rende sempre; na chuva rende mais').save(OUT + 'roda_dagua.png')
    sheet("Roda d'Água Cantante: detalhes", views[2:]).save(OUT + 'roda_dagua_detalhe.png')
    frames = [iso.render(wheel_frame() + wheel(f * 90 / 16), size=760, yaw=140, pitch=24, scale=8, offset=(-CX + 8, -20, -8), bg=BG)
              for f in range(16)]
    from PIL import ImageChops
    box = ImageChops.difference(frames[0].convert('RGB'), Image.new('RGB', frames[0].size, BG[:3])).getbbox()
    box = (box[0] - 10, box[1] - 30, box[2] + 10, box[3] + 10)
    frames = [f.crop(box) for f in frames]
    frames[0].save(OUT + 'roda_dagua.gif', save_all=True, append_images=frames[1:], duration=110, loop=0, disposal=2)


# ======================= 2. Alambique de Ervas + Barril de Fermentação =======================
def cyl_y(cx, cz, y0, y1, r, t, ch=0.42):
    """'Cilindro' do jeito do Minecraft: duas caixas em cruz e uma do meio, cantos chanfrados (ch = quanto chanfra)."""
    c = max(0.5, r * ch)
    return [bx((cx - r, y0, cz - r + c), (cx + r, y1, cz + r - c), t), bx((cx - r + c, y0, cz - r), (cx + r - c, y1, cz + r), t),
            bx((cx - r + c / 2, y0, cz - r + c / 2), (cx + r - c / 2, y1, cz + r - c / 2), t)]


ROUND = ((1.0, 0.4), (0.92, 0.66), (0.8, 0.8), (0.66, 0.92), (0.4, 1.0))


def cyl_x(cy, cz, x0, x1, r, t, round_=False):
    if round_:  # mais caixas para ficar redondo de verdade
        return [bx((x0, cy - r * b, cz - r * a), (x1, cy + r * b, cz + r * a), t) for a, b in ROUND]
    c = max(1.0, r * 0.42)
    return [bx((x0, cy - r, cz - r + c), (x1, cy + r, cz + r - c), t), bx((x0, cy - r + c, cz - r), (x1, cy + r - c, cz + r), t),
            bx((x0, cy - r + c / 2, cz - r + c / 2), (x1, cy + r - c / 2, cz + r - c / 2), t)]


def bundle(x, z, top, col, n=0):
    """Maço de erva pendurado: barbante, talos amarrados e folhas em voxel (sem planta em X)."""
    leaf = tinted('minecraft:block/oak_leaves', col)
    e = [bx((x - 0.2, top - 3, z - 0.2), (x + 0.2, top, z + 0.2), B + 'white_wool'),
         bx((x - 0.6, top - 4.5, z - 0.6), (x + 0.6, top - 3, z + 0.6), B + 'stripped_oak_log'),
         bx((x - 0.8, top - 4, z - 0.8), (x + 0.8, top - 3.6, z + 0.8), B + 'white_wool')]  # amarração
    e += [bx((x - 1.6, top - 8, z - 1.3), (x + 1.6, top - 4.5, z + 1.3), leaf), bx((x - 1.1, top - 9.5, z - 0.9), (x + 1.1, top - 8, z + 0.9), leaf)]
    return e


def still():
    MB = B + 'mud_bricks'
    e = []
    # fogão de tijolo de barro com a boca na frente; dentro, a chama roxa de Vibe (não é fogo de verdade)
    e += [bx((1, 0, 1), (5, 7, 15), MB), bx((11, 0, 1), (15, 7, 15), MB), bx((5, 5, 1), (11, 7, 15), MB), bx((5, 0, 9), (11, 5, 15), MB),
          bx((5, 0, 1), (11, 0.5, 9), B + 'blackstone')]
    e += [bx((4.5, 0.5, 0.5), (11.5, 1, 1.5), B + 'mossy_cobblestone')]  # soleira
    for (x0, y0, z0, x1, y1, z1) in ((6, 0.5, 4.5, 10, 2, 7), (6.6, 2, 5, 9.4, 3.2, 6.5), (7.1, 3.2, 5.3, 8.7, 4.1, 6.2), (7.7, 4.1, 5.5, 8.3, 4.8, 6)):
        e.append(bx((x0, y0, z0), (x1, y1, z1), C + 'vibe_crystal', emissive=True))
    e += [bx((5.5, 0.5, 3), (6, 4.8, 3.5), B + 'blackstone'), bx((10, 0.5, 3), (10.5, 4.8, 3.5), B + 'blackstone')]
    # caldeira de cobre redonda, cinta com rebites, capitel e pescoço de cisne
    # caldeira quadrada: corpo com chanfro leve, cinta reta com rebites, cúpula em 2 degraus e o capitel
    e += cyl_y(8, 8, 7, 15.5, 6, CUT, ch=0.12) + cyl_y(8, 8, 10.5, 11.5, 6.3, RIM, ch=0.12)
    for k in (-3.5, 0, 3.5):  # rebites iguais nos 4 lados
        e += [bx((8 + k - 0.4, 10.7, 1.45), (8 + k + 0.4, 11.3, 1.7), B + 'copper_block'),
              bx((14.3, 10.7, 8 + k - 0.4), (14.55, 11.3, 8 + k + 0.4), B + 'copper_block')]
    e += cyl_y(8, 8, 15.5, 16.5, 4.8, CUT, ch=0.12) + cyl_y(8, 8, 16.5, 17.5, 3.4, RIM, ch=0.12)
    e += cyl_y(8, 8, 17.5, 21.5, 3.4, CUT, ch=0.12) + cyl_y(8, 8, 21.5, 22.5, 2, CUT, ch=0.12)
    e.append(bx((7.5, 22.5, 7.5), (8.5, 23.5, 8.5), RIM))
    ang = -math.degrees(math.atan2(8.5, 17))
    e.append(dict(bx((9, 20.4, 7.4), (28, 21.6, 8.6), CUT), rot=('z', ang, (9, 21, 8))))
    # tina de água com a serpentina de cobre
    tub = B + 'stripped_spruce_log'
    e += [bx((18, 0, 2), (32, 13, 3.5), tub), bx((18, 0, 12.5), (32, 13, 14), tub), bx((18, 0, 3.5), (19.5, 13, 12.5), tub),
          bx((30.5, 0, 3.5), (32, 13, 12.5), tub)]
    for y in (2, 10):
        e += [bx((17.75, y, 1.75), (32.25, y + 1, 2.1), RIM), bx((17.75, y, 13.9), (32.25, y + 1, 14.25), RIM),
              bx((17.75, y, 2), (18.1, y + 1, 14), RIM), bx((31.9, y, 2), (32.25, y + 1, 14), RIM)]
    e.append(bx((19.5, 8, 3.5), (30.5, 9, 12.5), {'up': water()}, faces=['up']))
    for y in (9.6, 11.4):  # duas voltas da serpentina acima da água
        e += [bx((21, y, 5), (29, y + 0.9, 5.9), CUT), bx((21, y, 10.1), (29, y + 0.9, 11), CUT), bx((21, y, 5.9), (21.9, y + 0.9, 10.1), CUT),
              bx((28.1, y, 5.9), (29, y + 0.9, 10.1), CUT)]
    e.append(bx((24.4, 11.4, 7.4), (25.6, 13.6, 8.6), CUT))  # liga o pescoço na serpentina
    # bica, gota e garrafão de barro
    drop = tinted('minecraft:block/white_concrete', (210, 175, 95))
    e += [bx((32, 9, 7.4), (37, 10, 8.6), CUT), bx((36.2, 8.6, 7.4), (37, 9, 8.6), CUT), bx((36.35, 7.9, 7.75), (36.85, 8.4, 8.25), drop)]
    TC = B + 'terracotta'
    e += cyl_y(36.6, 8, 0, 5.5, 3.2, TC) + cyl_y(36.6, 8, 5.5, 6.5, 2.2, TC) + cyl_y(36.6, 8, 6.5, 7.5, 1.3, TC)
    e += [bx((39.6, 2, 7.5), (40.6, 5.5, 8.5), TC), bx((39, 5, 7.5), (40.6, 6, 8.5), TC)]  # alça
    # varal de ervas atrás, com maços pendurados
    post = {**{f: B + 'oak_log' for f in SIDES4}, 'up': B + 'oak_log_top', 'down': B + 'oak_log_top'}
    e += [bx((-1.5, 0, 16), (0.5, 28, 18), post), bx((32.5, 0, 16), (34.5, 28, 18), post), bx((-2, 26, 16.25), (35, 27.5, 17.75), B + 'stripped_oak_log')]
    for k, (x, col) in enumerate(((5, (150, 190, 140)), (11, (180, 140, 230)), (21, (235, 230, 160)), (27, (120, 170, 90)))):
        e += bundle(x, 17, 26, col, k)
    # a Vibe chega por trás do fogão: cano de cobre e cápsula roxa até a chama
    e += capsule_z(15, 21, 8, 3)
    e += from_model('copper_pipe_straight_z', at=(8, -5, 29))
    return e


def barrel():
    """Barril de Fermentação deitado num berço de madeira: cintas de cobre, torneira e um borbulhador em cima."""
    X0, X1, CY_, CZ = 0, 14, 9, 8
    side = B + 'spruce_planks'
    e = cyl_x(CY_, CZ, X0, X1, 6, {'north': side, 'south': side, 'up': side, 'down': side, 'east': B + 'barrel_top', 'west': B + 'barrel_top'},
              round_=True)
    for x in (2, 11):
        e += cyl_x(CY_, CZ, x, x + 1, 6.35, RIM, round_=True)
    for x in (1.5, 10.5):  # berço
        e += [bx((x, 0, 1.5), (x + 2, 3.2, 14.5), B + 'stripped_spruce_log'), bx((x, 3.2, 1.5), (x + 2, 5, 3.5), B + 'stripped_spruce_log'),
              bx((x, 3.2, 12.5), (x + 2, 5, 14.5), B + 'stripped_spruce_log')]
    e += [bx((-2.2, 5.5, 7.3), (0, 6.9, 8.7), B + 'stripped_spruce_log'), bx((-1.6, 6.9, 7.6), (-0.8, 8.4, 8.4), B + 'oak_planks')]  # torneira
    e += [bx((6.25, 15, 7.25), (7.75, 15.8, 8.75), RIM), bx((6.4, 15.8, 7.4), (7.6, 19.5, 8.6), B + 'glass'),
          bx((6.75, 16.6, 7.75), (7.25, 17.1, 8.25), C + 'vibe_crystal', emissive=True),
          bx((6.8, 18.1, 7.8), (7.2, 18.5, 8.2), C + 'vibe_crystal', emissive=True)]  # bolhas
    e.append(bx((-4, 0, 4), (-1, 0.01, 12), B + 'spruce_planks', faces=['up']))
    e += cyl_y(-2.6, 8, 0, 3, 1.1, B + 'glass')  # copo esperando embaixo da torneira
    return e


def alambique():
    s_ = still()
    views = []
    for yaw, label in ((150, 'Alambique de Ervas'), (330, 'por trás: a Vibe chega pelo cano até a chama roxa')):
        img = iso.render(s_, size=900, yaw=yaw, pitch=26, scale=11, offset=(-10, -6, 0), bg=BG)
        views.append((trim(img), label))
    b = barrel()
    views.append((trim(iso.render(b, size=560, yaw=205, pitch=24, scale=16, offset=(1, -2, 0), bg=BG)), 'Barril de Fermentação'))
    sheet('Alambique de Ervas e Barril de Fermentação', views,
          'ervas + água viram óleos essenciais; o barril fermenta e o alambique destila as bebidas').save(OUT + 'alambique_v2.png')
    close = iso.render(s_, size=700, yaw=150, pitch=18, scale=24, offset=(-20, -4, 0), bg=BG)
    close2 = iso.render(s_, size=700, yaw=150, pitch=10, scale=28, offset=(0, 2, 6), bg=BG)
    sheet('Alambique: detalhes', [(close, 'serpentina na tina e a bica pingando no garrafão'),
                                   (close2, 'chama roxa de Vibe no fogão')]).save(OUT + 'alambique_detalhe_v2.png')



# ======================= ícones 16x16 do alambique =======================
VIAL = ["................",
        "......oooo......",
        ".....occCCo.....",
        ".....oCCCCo.....",
        "......oooo......",
        "......ogwo......",
        ".....oggwgo.....",
        "....ogwgggLo....",
        "...owllllllLo...",
        "...olkkkkkkLo...",
        "...olkhhKkkLo...",
        "...olkkhhkkLo...",
        "...olkkkkkkLo...",
        "...olllllllLo...",
        "....oLLLLLLo....",
        ".....oooooo....."]
BOTTLES = {
    'cachaça': ["......oooo......",
                "......occo......",
                "......oCCo......",
                "......oggo......",
                "......ogwo......",
                "......ogwo......",
                ".....oggwgo.....",
                "....oggwgggo....",
                "....olwllllo....",
                "....olkkkkLo....",
                "....olkKKkLo....",
                "....olkkkkLo....",
                "....olwllllo....",
                "....olllllLo....",
                "....oLLLLLLo....",
                ".....oooooo....."],
    'hidromel': ["................",
                 "......oooo......",
                 ".....occcco.....",
                 "......oCCo......",
                 "......oTTo......",
                 ".....oTTTTo.oo..",
                 "....oTTTTTTooTo.",
                 "...oTTkkkkTToTo.",
                 "...oTkKhhKkToTo.",
                 "...oTkhhhhkTTo..",
                 "...oTTkkkkTTo...",
                 "...oTTTTTTTTo...",
                 "...oTTTTTTTDo...",
                 "....oDDDDDDo....",
                 ".....oooooo.....",
                 "................"],
    'licor de frutas': ["................",
                        ".......oo.......",
                        "......occo......",
                        "......oCCo......",
                        "......ogwo......",
                        "......ogwo......",
                        ".....okkKKo.....",
                        "....ogwllllo....",
                        "...ogwllllllo...",
                        "...owllhhlllLo..",
                        "...olllhhhllLo..",
                        "...olllllhllLo..",
                        "...olllllllLo...",
                        "....oLlllLLo....",
                        ".....oooooo.....",
                        "................"],
    'cerveja de trigo': ["................",
                         "......oSSo......",
                         "......oSso......",
                         "......oooo......",
                         "......oglo......",
                         "......oglo......",
                         ".....ogllLo.....",
                         "....oglllLLo....",
                         "....oglllLLo....",
                         "....okkkkkko....",
                         "....okhKhKko....",
                         "....okkhKkko....",
                         "....oglllLLo....",
                         "....olllLLLo....",
                         ".....oooooo.....",
                         "................"],
    'absinto': [".......oo.......",
                "......occo......",
                "......oCCo......",
                "......oglo......",
                "......oglo......",
                "....oooglooo....",
                "....ogwllllo....",
                "....ogllllLo....",
                "....owkkkkLo....",
                "....olkhhkLo....",
                "....olkkhkLo....",
                "....olllllLo....",
                "....olllllLo....",
                "....olllllLo....",
                "....oLLLLLLo....",
                "....oooooooo...."],
}
CORK = {'c': (176, 132, 84), 'C': (128, 90, 54)}
GLASS_C = {'g': (196, 222, 230), 'w': (250, 252, 255)}
OILS = {  # líquido, sombra, folhinha do rótulo, folhinha escura
    'sálvia': ((152, 178, 140), (104, 128, 96), (120, 150, 110), (80, 104, 74)),
    'lavanda': ((186, 150, 230), (128, 96, 178), (150, 110, 210), (100, 70, 160)),
    'camomila': ((246, 220, 110), (200, 160, 50), (250, 250, 240), (230, 190, 60)),
    'alecrim': ((96, 150, 104), (58, 100, 70), (60, 110, 70), (40, 80, 52)),
    'cannabis': ((140, 196, 76), (90, 140, 44), (80, 150, 50), (50, 104, 30)),
    'tabaco': ((190, 130, 60), (130, 80, 34), (150, 110, 50), (100, 70, 30)),
    'beladona': ((96, 40, 110), (52, 18, 64), (40, 20, 50), (130, 60, 150)),
}
DRINKS = {
    'cachaça': {'l': (240, 226, 170), 'L': (210, 186, 120), 'k': (236, 226, 196), 'K': (60, 120, 60)},
    'hidromel': {'T': (176, 98, 62), 'D': (124, 64, 40), 'k': (250, 200, 70), 'K': (200, 140, 30), 'h': (120, 76, 20)},
    'licor de frutas': {'l': (196, 40, 70), 'L': (130, 20, 48), 'k': (230, 180, 70), 'K': (180, 130, 40), 'h': (255, 120, 140)},
    'cerveja de trigo': {'l': (150, 86, 36), 'L': (100, 56, 24), 'g': (214, 170, 110), 'S': (190, 196, 200), 's': (130, 136, 140),
                         'k': (240, 210, 120), 'K': (190, 150, 60), 'h': (220, 170, 60)},
    'absinto': {'l': (120, 196, 90), 'L': (70, 140, 60), 'k': (236, 226, 196), 'K': (60, 60, 60), 'h': (60, 130, 60)},
}
OUTLINE_C = (33, 22, 14)


def icon(mask, pal):
    im = Image.new('RGBA', (16, 16))
    for y, row in enumerate(mask):
        for x, ch in enumerate(row):
            if ch == '.':
                continue
            c = pal.get(ch) or CORK.get(ch) or GLASS_C.get(ch) or {'o': OUTLINE_C, 'k': (236, 226, 196)}.get(ch) or (255, 0, 255)
            im.putpixel((x, y), c + (255,))
    return im


def icones():
    items = []
    for name, (l, L, h, K) in OILS.items():
        items.append(('óleo de ' + name, icon(VIAL, {'l': l, 'L': L, 'h': h, 'K': K})))
    for name, mask in BOTTLES.items():
        items.append((name, icon(mask, DRINKS[name])))
    cols, cw, ch_ = 6, 170, 190
    rows = (len(items) + cols - 1) // cols
    out = Image.new('RGBA', (cols * cw + 32, rows * ch_ + 90), BG)
    d = ImageDraw.Draw(out)
    d.text((16, 12), 'Alambique: óleos essenciais e bebidas (16x16)', font=font(22), fill=(214, 170, 255, 255))
    d.text((16, 40), 'cada um em 8x e no tamanho real (1x e 2x) embaixo', font=font(13), fill=(170, 160, 185, 255))
    for i, (name, im) in enumerate(items):
        x, y = 16 + (i % cols) * cw, 70 + (i // cols) * ch_
        d.rectangle((x + 13, y, x + 13 + 128, y + 128), fill=(48, 45, 56, 255))
        out.alpha_composite(im.resize((128, 128), Image.NEAREST), (x + 13, y))
        out.alpha_composite(im, (x + 45, y + 136))
        out.alpha_composite(im.resize((32, 32), Image.NEAREST), (x + 75, y + 130))
        d.text((x + 77, y + 172), name, font=font(13), fill=(220, 210, 230, 255), anchor='mt')
    out.save(OUT + 'alambique_icones.png')



# ======================= 3. Caixa de Música =======================
def music_box(lid=62, pipe=True):
    DO = B + 'dark_oak_planks'
    e = [bx((1, 0, 1), (15, 1.5, 15), DO), bx((1, 1.5, 1), (15, 8, 2.5), DO), bx((1, 1.5, 13.5), (15, 8, 15), DO),
         bx((1, 1.5, 2.5), (2.5, 8, 13.5), DO), bx((13.5, 1.5, 2.5), (15, 8, 13.5), DO)]
    e.append(bx((2.5, 1.5, 2.5), (13.5, 2, 13.5), B + 'red_wool'))
    for x in (0.5, 13.5):  # cantoneiras de cobre
        for z in (0.5, 13.5):
            e.append(bx((x, 0, z), (x + 2, 8.5, z + 2), CUT))
    # tampa aberta para trás, com forro vermelho
    hinge = (8, 8.5, 14.5)
    lid_e = [bx((1, 8.5, 1), (15, 10, 15), DO), bx((2.5, 8, 2.5), (13.5, 8.5, 13.5), B + 'red_wool'),
             bx((0.5, 8.4, 0.5), (2.5, 10.3, 2.5), CUT), bx((13.5, 8.4, 0.5), (15.5, 10.3, 2.5), CUT)]
    e += [dict(x, rot=('x', lid, hinge)) for x in lid_e]
    # cilindro de cobre com pinos e o pente de afinação na frente dele
    e += cyl_x(5.5, 9.5, 3.5, 12.5, 1.9, CUT)
    e += [bx((2.5, 5, 8.5), (3.5, 6, 9.5), B + 'iron_block'), bx((12.5, 5, 8.5), (13.5, 6, 9.5), B + 'iron_block')]
    import random
    rng = random.Random(3)
    for k in range(14):
        x = 4 + (k * 0.62) % 8
        a = rng.choice((0, 1, 2))
        if a == 0:
            e.append(bx((x, 7.3, 9.1 + rng.random() * 0.5), (x + 0.4, 7.8, 9.5 + rng.random() * 0.5), B + 'gold_block'))
        elif a == 1:
            y = 5 + rng.random()
            e.append(bx((x, y, 7.2), (x + 0.4, y + 0.4, 7.7), B + 'gold_block'))
    e.append(bx((3.5, 2, 4), (12.5, 4, 5.5), B + 'iron_block'))  # base do pente
    for k in range(16):
        x = 3.7 + k * 0.55
        e.append(bx((x, 3.6, 5.5), (x + 0.35, 4, 7.6 - (k % 4) * 0.25), B + 'iron_block'))
    # manivela do lado
    e += [bx((15, 5, 8.5), (17, 6, 9.5), CUT), bx((16.5, 3, 8.5), (17.5, 6, 9.5), CUT), bx((17.5, 2.5, 8.3), (19, 4, 9.7), B + 'stripped_dark_oak_log')]
    # cristal de afinação em cima da cantoneira da frente
    e += [bx((13.6, 8.5, 0.6), (14.9, 10.5, 1.9), B + 'amethyst_block'), bx((13.9, 10.5, 0.9), (14.6, 11.6, 1.6), B + 'amethyst_block')]
    # Vibe entra por trás
    if pipe:
        e += [bx((5.5, 1.5, 15), (10.5, 6.5, 16), RIM)] + capsule_z(16, 22, 8, 4)
    return e


def caixa():
    m = music_box()
    v1 = iso.render(m, size=760, yaw=150, pitch=40, scale=20, offset=(0, -4, -4), bg=BG)
    v2 = iso.render(m, size=760, yaw=290, pitch=30, scale=20, offset=(0, -4, -4), bg=BG)
    v3 = iso.render(music_box(pipe=False), size=1000, yaw=160, pitch=55, scale=44, offset=(0, -5, 0), bg=BG)
    sheet('Caixa de Música', [(trim(v1), 'de frente, tampa aberta'), (trim(v2), 'por trás: a Vibe entra pela cápsula'),
                              (trim(v3), 'detalhe: cilindro com pinos e o pente')],
          'toca uma sequência de 8 notas; a música afina as máquinas em volta').save(OUT + 'caixa_musica.png')
    caixa_gui()


# ======================= telas (estilo da Fornalha-Tronco) =======================
COP = [(252, 153, 130), (231, 124, 86), (193, 90, 54), (148, 64, 38)]
WOODG = [(176, 128, 82), (166, 119, 75), (158, 112, 70), (170, 123, 78)]
NOTE_COLS = [(240, 80, 80), (245, 150, 60), (240, 210, 70), (120, 200, 90), (80, 170, 220), (120, 110, 230), (200, 110, 220)]


def panel(W, H, wood=WOODG, frame=COP, seed=1):
    import random
    rng = random.Random(seed)
    im = Image.new('RGBA', (W, H))
    px = im.load()
    for y in range(H):
        base = wood[(y // 8) % len(wood)]
        for x in range(W):
            n = rng.randint(-5, 5)
            px[x, y] = tuple(max(0, min(255, v + n)) for v in base) + (255,) if y % 8 != 7 else (138, 96, 58, 255)
    for x in range(W):
        for y in range(H):
            d = min(x, y, W - 1 - x, H - 1 - y)
            if d == 0:
                px[x, y] = OUTLINE_C + (255,)
            elif d <= 3:
                lit = (x <= 3 or y <= 3) and not (x >= W - 4 or y >= H - 4)
                c = frame[d - 1] if lit else frame[min(3, d)]
                if (x + y) % 11 == 0 and d == 2:
                    c = (96, 166, 140)
                px[x, y] = c + (255,)
            elif d == 4:
                px[x, y] = (90, 60, 36, 255)
    for cx, cy in ((7, 7), (W - 8, 7), (7, H - 8), (W - 8, H - 8)):
        for dx, dy, c in ((0, 0, frame[0]), (1, 0, frame[1]), (0, 1, frame[1]), (1, 1, frame[3])):
            px[cx + dx, cy + dy] = c + (255,)
    return im


def inset(im, x, y, w, h, inner=(72, 50, 33)):
    d = ImageDraw.Draw(im)
    d.rectangle((x, y, x + w - 1, y + h - 1), fill=inner + (255,))
    d.line((x, y, x + w - 1, y), fill=(45, 30, 19, 255))
    d.line((x, y, x, y + h - 1), fill=(45, 30, 19, 255))
    d.line((x + 1, y + h - 1, x + w - 1, y + h - 1), fill=(214, 178, 128, 255))
    d.line((x + w - 1, y + 1, x + w - 1, y + h - 1), fill=(214, 178, 128, 255))


def button(im, x, y, w, h, on=False):
    d = ImageDraw.Draw(im)
    d.rectangle((x, y, x + w - 1, y + h - 1), fill=OUTLINE_C + (255,))
    d.rectangle((x + 1, y + 1, x + w - 2, y + h - 2), fill=(COP[1] if not on else COP[0]) + (255,))
    d.line((x + 1, y + h - 2, x + w - 2, y + h - 2), fill=COP[3] + (255,))
    d.line((x + w - 2, y + 1, x + w - 2, y + h - 2), fill=COP[3] + (255,))
    d.line((x + 1, y + 1, x + w - 3, y + 1), fill=(255, 200, 180, 255))


def vibe_bar(im, x, y, w, h, frac):
    inset(im, x - 1, y - 1, w + 2, h + 2, inner=(29, 20, 38))
    px = im.load()
    top = y + h - int(h * frac)
    for yy in range(top, y + h):
        t = (yy - y) / h
        c = (int(150 + 80 * (1 - t)), int(80 + 60 * (1 - t)), 230)
        for xx in range(x, x + w):
            px[xx, yy] = (c[0] - (12 if xx == x + w - 1 else 0), c[1], c[2], 255)


def up(im, k=4):
    return im.resize((im.width * k, im.height * k), Image.NEAREST)


def caixa_gui():
    W, H = 176, 118
    im = panel(W, H)
    d = ImageDraw.Draw(im)
    # sequenciador: 8 passos x 7 notas
    gx, gy = 14, 20
    inset(im, gx - 2, gy - 2, 8 * 13 + 3, 7 * 10 + 3, inner=(58, 40, 26))
    song = [0, 2, 4, 2, 5, 4, 2, None]
    for step in range(8):
        for n in range(7):
            x, y = gx + step * 13, gy + (6 - n) * 10
            if song[step] == n:
                c = NOTE_COLS[n]
                d.rectangle((x + 2, y + 1, x + 9, y + 8), fill=OUTLINE_C + (255,))
                d.rectangle((x + 3, y + 2, x + 8, y + 7), fill=c + (255,))
                d.rectangle((x + 3, y + 2, x + 4, y + 3), fill=(255, 255, 255, 255))
                d.line((x + 4, y + 7, x + 8, y + 7), fill=tuple(v * 2 // 3 for v in c) + (255,))
            else:
                d.rectangle((x + 5, y + 4, x + 6, y + 5), fill=(98, 70, 46, 255))
    d.rectangle((gx + 3 * 13, gy - 1, gx + 3 * 13 + 11, gy + 70), outline=(214, 170, 255, 255))  # passo tocando agora
    # botões tocar / repetir
    bx_ = gx + 8 * 13 + 8
    button(im, bx_, 22, 20, 16, on=True)
    d.polygon([(bx_ + 7, 26), (bx_ + 7, 33), (bx_ + 13, 29)], fill=OUTLINE_C + (255,))
    button(im, bx_, 42, 20, 16)
    d.arc((bx_ + 5, 45, bx_ + 14, 54), 200, 520, fill=OUTLINE_C + (255,))
    d.polygon([(bx_ + 12, 44), (bx_ + 16, 47), (bx_ + 12, 49)], fill=OUTLINE_C + (255,))
    inset(im, bx_ - 1, 63, 22, 18)  # slot do cristal (afina a caixa)
    cr = iso.tex('minecraft:item/amethyst_shard').crop((0, 0, 16, 16))
    im.alpha_composite(cr, (bx_ + 2, 64))
    vibe_bar(im, 155, 20, 8, 70, 0.6)
    k = 4
    big = up(im, k)
    d = ImageDraw.Draw(big)
    for n, name in enumerate(['Dó', 'Ré', 'Mi', 'Fá', 'Sol', 'Lá', 'Si']):
        d.text(((gx - 3) * k, (gy + (6 - n) * 10 + 5) * k), name, font=font(13), fill=(255, 240, 220, 255), anchor='rm')
    d.text((W * k // 2, 8 * k), 'Caixa de Música', font=font(20), fill=(60, 40, 24, 255), anchor='mm')
    for i in range(8):
        d.text(((gx + i * 13 + 6) * k, (gy + 74) * k), str(i + 1), font=font(13), fill=(60, 40, 24, 255), anchor='mm')
    d.text(((bx_ + 10) * k, 86 * k), 'cristal', font=font(12), fill=(60, 40, 24, 255), anchor='mm')
    d.text((159 * k, 97 * k), 'Vibe', font=font(12), fill=(60, 40, 24, 255), anchor='mm')
    d.text((W * k // 2, 106 * k), 'clique num passo para escolher a nota; o roxo marca o passo tocando', font=font(13),
           fill=(60, 40, 24, 255), anchor='mm')
    out = Image.new('RGBA', (big.width + 40, big.height + 40), BG)
    out.alpha_composite(big, (20, 20))
    out.save(OUT + 'caixa_musica_gui.png')



# ======================= 4. Gnomo Chefe =======================
def chief(at=(8, 6.5, 15), k=2.4):
    """O gnomo do pote, maior: rosto mais alto (aparece embaixo da aba), óculos redondos finos, fita de couro e pena."""
    e = from_model('bottled_gnome', k=k, at=at, skip=('staff', 'orb'), named_only=True)  # sem o pote
    lift = 1.4
    out = []
    for x in e:
        if any(n in x['name'] for n in ('hat', 'brim', 'tip')):
            x = shift([x], dy=lift)[0]
        elif x['name'] == 'gnome_head':
            x = dict(x, to=[x['to'][0], x['to'][1] + lift, x['to'][2]])
        out.append(x)
    e = out
    ax, ay, az = at
    fz = az + (6.56 - 8) * k  # frente da cabeça
    nose_top = ay + 2.92 * k
    gy = nose_top + 0.95  # centro das lentes, acima do nariz
    for cx in (ax - 1.45, ax + 1.45):
        e += [bx((cx - 0.55, gy - 0.45, fz - 0.12), (cx + 0.55, gy + 0.45, fz - 0.02), B + 'black_concrete'),  # olho
              bx((cx - 0.9, gy - 0.75, fz - 0.3), (cx + 0.9, gy + 0.75, fz - 0.15), B + 'glass')]
        for (x0, y0, x1, y1) in ((-0.9, 0.75, 0.9, 1.05), (-0.9, -1.05, 0.9, -0.75), (-1.2, -0.75, -0.9, 0.75), (0.9, -0.75, 1.2, 0.75)):
            e.append(bx((cx + x0, gy + y0, fz - 0.35), (cx + x1, gy + y1, fz - 0.05), CUT))  # aro fino
    e.append(bx((ax - 0.25, gy + 0.1, fz - 0.35), (ax + 0.25, gy + 0.4, fz - 0.05), CUT))  # ponte
    hy = ay + 4.28 * k + lift
    hx0, hx1 = ax + (6.64 - 8) * k - 0.15, ax + (9.36 - 8) * k + 0.15
    hz0, hz1 = az + (6.56 - 8) * k - 0.15, az + (9.28 - 8) * k + 0.15
    leather = tinted('minecraft:block/white_concrete', (92, 56, 34), opaque=True)
    e.append(bx((hx0, hy + 0.1, hz0), (hx1, hy + 0.8, hz1), leather))  # fita de couro, rente ao chapéu
    e.append(bx((ax - 0.45, hy + 0.05, hz0 - 0.1), (ax + 0.45, hy + 0.85, hz0 + 0.02), B + 'gold_block'))  # fivela
    e.append(dict(bx((hx1 - 0.3, hy + 0.5, az), (hx1 + 0.4, hy + 5, az + 0.7), B + 'white_wool'), rot=('z', -20, (hx1, hy + 0.5, az))))  # pena
    return e


def desk():
    OAK, LOG = B + 'oak_planks', B + 'stripped_oak_log'
    e = [bx((-2, 8, 0), (18, 9.5, 9), OAK)]  # tampo
    for x in (-1.5, 15.5):
        for z in (0.5, 6.5):
            e.append(bx((x, 0, z), (x + 2, 8, z + 2), LOG))
    e += [bx((-1.5, 4, 1.5), (17.5, 8, 2), OAK), bx((-1.5, 1, 6.5), (17.5, 2, 8.5), LOG)]  # painel da frente, travessa
    e += [bx((-2.2, 8, -0.2), (3, 9.7, 1.5), B + 'moss_block'), bx((14, 8, 7.5), (18.2, 9.7, 9.2), B + 'moss_block'),
          bx((-1.7, 0, 0.2), (0.7, 2.5, 2.8), B + 'moss_block')]
    # livro-razão aberto
    PAPER = B + 'white_concrete'
    lv = tinted('minecraft:block/white_concrete', (236, 222, 190), opaque=True)
    e += [bx((4, 9.5, 2), (12, 9.9, 7), B + 'brown_wool'), dict(bx((4.3, 9.9, 2.3), (8, 10.4, 6.7), lv), rot=('z', 6, (8, 9.9, 4))),
          dict(bx((8, 9.9, 2.3), (11.7, 10.4, 6.7), lv), rot=('z', -6, (8, 9.9, 4)))]
    ink = tinted('minecraft:block/white_concrete', (60, 50, 50), opaque=True)
    for zz in (3, 4, 5, 6):  # linhas escritas
        e += [bx((4.8, 10.45, zz), (7.4, 10.5, zz + 0.3), ink), bx((8.6, 10.45, zz), (11.2, 10.5, zz + 0.3), ink)]
    # tinteiro e pena
    e += cyl_y(13.5, 3, 9.5, 11, 1.1, B + 'black_concrete') + [bx((13.1, 11, 2.6), (13.9, 11.4, 3.4), B + 'black_concrete')]
    e.append(dict(bx((13.4, 10.5, 2.9), (13.6, 15, 3.1), B + 'white_wool'), rot=('z', -22, (13.5, 10.5, 3))))
    e.append(dict(bx((13.5, 12.5, 2.8), (14.4, 15.5, 3.2), B + 'white_wool'), rot=('z', -22, (13.5, 10.5, 3))))
    # espeto de pedidos (cobre) com papeizinhos
    e += [bx((0, 9.5, 2), (2, 10, 4), CUT), bx((0.8, 10, 2.8), (1.2, 14.5, 3.2), CUT)]
    for k, y in enumerate((10.6, 11.4, 12.2)):
        e.append(dict(bx((-0.3, y, 1.7), (2.3, y + 0.25, 4.3), lv), rot=('y', (k * 17) - 15, (1, y, 3))))
    # sineta de mão
    e += cyl_y(3, 7.2, 9.5, 10.2, 1.3, B + 'gold_block') + cyl_y(3, 7.2, 10.2, 11.5, 0.9, B + 'gold_block') + \
         [bx((2.7, 11.5, 6.9), (3.3, 12.6, 7.5), B + 'dark_oak_planks')]
    # lamparina de Vibe na quina
    e += [bx((15, 9.5, 1), (18, 10, 4), CUT), bx((15.3, 10, 1.3), (17.7, 13, 3.7), B + 'glass'),
          bx((15.9, 10.4, 1.9), (17.1, 12.2, 3.1), C + 'vibe_crystal', emissive=True), bx((15, 13, 1), (18, 13.6, 4), CUT),
          bx((16.2, 13.6, 2.2), (16.8, 14.8, 2.8), CUT)]
    # banquinho do chefe
    e += [bx((4.5, 0, 12), (11.5, 6.5, 18), B + 'stripped_spruce_log')]
    return e


def shelf():
    SP = B + 'spruce_planks'
    e = [bx((-4, 0, 21), (-2, 28, 25), SP), bx((18, 0, 21), (20, 28, 25), SP), bx((-2, 0, 24), (18, 28, 25), B + 'stripped_spruce_log')]
    for y in (0, 13, 26):
        e.append(bx((-2, y, 21), (18, y + 1.2, 24), SP))
    e += [bx((-4.2, 26, 20.8), (1, 28.5, 25.2), B + 'moss_block'), bx((-4.2, 0, 20.8), (-1, 3, 25.2), B + 'moss_block')]
    k = 0.55
    for row, y in enumerate((1.2, 14.2)):
        for i, x in enumerate((1.5, 8, 14.5)):
            if row == 1 and i == 1:
                e += from_model('glass_jar', k=k, at=(x, y, 22.6))  # pote vazio: esse gnomo saiu para trabalhar
            else:
                e += from_model('bottled_gnome', k=k, at=(x, y, 22.6), skip=('staff', 'orb'))
    return e


def gnomo_scene():
    e = desk() + chief() + shelf()
    # Vibe chega por baixo da mesa até a lamparina
    e += [bx((16.2, 0, 2.2), (16.8, 8, 2.8), C + 'vibe_crystal', emissive=True)]
    e += capsule_x(18, 24, 2.5, 2.5) + [bx((24, 0, 0), (25, 5, 5), RIM)]
    return e


def gnomo():
    sc = gnomo_scene()
    v1 = iso.render(sc, size=900, yaw=150, pitch=24, scale=17, offset=(-2, -10, -8), bg=BG)
    v2 = iso.render(sc, size=900, yaw=205, pitch=20, scale=17, offset=(-2, -10, -8), bg=BG)
    v3 = iso.render(desk() + chief(), size=1100, yaw=165, pitch=10, scale=40, offset=(0, -13, -6), bg=BG)
    sheet('Gnomo Chefe', [(trim(v1), 'na mesinha, com a estante dos funcionários'), (trim(v2), 'de lado: o pote vazio = gnomo em serviço'),
                          (trim(v3), 'detalhe: óculos, livro-razão, espeto de pedidos')],
          'você ensina receitas e processos; ele manda um gnomo engarrafado fazer o serviço').save(OUT + 'gnomo_chefe_v2.png')
    gnomo_gui()


def gnome_fig(size=96):
    """Gnominho de frente para a tela dos funcionários: rosto à mostra, chapéu mais baixo."""
    e = from_model('bottled_gnome', skip=('staff', 'orb', 'hat3', 'hat4', 'tip'), named_only=True)
    im = iso.render(e, size=300, yaw=165, pitch=12, scale=16, offset=(0, 4, 0), bg=(0, 0, 0, 0))
    im = im.crop(im.getbbox())
    return im.resize((int(im.width * size / im.height), size), Image.NEAREST)


def gnomo_gui():
    W, H = 176, 150
    LEATHER = [(110, 62, 40), (104, 58, 37), (98, 54, 35), (106, 60, 38)]
    im = panel(W, H, wood=LEATHER, seed=4)
    d = ImageDraw.Draw(im)
    PAGE, INK = (236, 222, 190, 255), (70, 52, 40, 255)
    SLOT = (205, 186, 150)
    d.rectangle((8, 8, 86, 92), fill=PAGE)
    d.rectangle((90, 8, 167, 92), fill=PAGE)
    d.line((88, 8, 88, 92), fill=(80, 50, 30, 255))
    # receitas: só os ícones, numa grade de slots
    recipes = ['minecraft:item/bread', 'minecraft:item/iron_ingot', 'minecraft:item/glass_bottle', 'minecraft:block/torch',
               'minecraft:item/honey_bottle', 'minecraft:item/paper', 'minecraft:item/bucket', 'minecraft:item/book', None, None, None, None]
    for n, t in enumerate(recipes):
        x, y = 12 + (n % 4) * 18, 20 + (n // 4) * 18
        inset(im, x, y, 18, 18, inner=SLOT)
        if n == 1:
            d.rectangle((x, y, x + 17, y + 17), outline=(150, 90, 200, 255))
        if t:
            im.alpha_composite(iso.tex(t).crop((0, 0, 16, 16)).convert('RGBA'), (x + 1, y + 1))
    # encomenda: item, seta, ingredientes, quantidade e botão
    inset(im, 94, 20, 18, 18, inner=SLOT)
    im.alpha_composite(iso.tex('minecraft:item/iron_ingot').crop((0, 0, 16, 16)).convert('RGBA'), (95, 21))
    d.polygon([(116, 26), (122, 26), (122, 23), (127, 29), (122, 35), (122, 32), (116, 32)], fill=(150, 120, 90, 255))
    for n, t in enumerate(('minecraft:item/raw_iron', 'minecraft:item/coal')):
        inset(im, 130 + n * 18, 20, 18, 18, inner=SLOT)
        im.alpha_composite(iso.tex(t).crop((0, 0, 16, 16)).convert('RGBA'), (131 + n * 18, 21))
    button(im, 100, 48, 11, 11)
    inset(im, 113, 48, 28, 11, inner=SLOT)
    button(im, 143, 48, 11, 11)
    d.line((103, 53, 107, 53), fill=OUTLINE_C + (255,))
    d.line((146, 53, 150, 53), fill=OUTLINE_C + (255,))
    d.line((148, 51, 148, 55), fill=OUTLINE_C + (255,))
    button(im, 100, 66, 54, 16, on=True)
    # funcionários
    for n in range(6):
        inset(im, 12 + n * 26, 104, 24, 32, inner=(72, 50, 33))
    k = 4
    big = up(im, k)
    d = ImageDraw.Draw(big)
    d.text((127 * k, 53.5 * k), '16', font=font(16), fill=INK, anchor='mm')
    d.text((127 * k, 74 * k), 'Encomendar', font=font(14), fill=OUTLINE_C + (255,), anchor='mm')
    g = gnome_fig(88)
    state = ['ocupado', 'ocupado', 'livre', 'livre', 'fora', 'vazio']
    for n, st in enumerate(state):
        x0, y0 = (12 + n * 26) * k, 104 * k
        cx = x0 + 12 * k
        if st in ('ocupado', 'livre'):
            big.alpha_composite(g, (cx - g.width // 2, y0 + 6))
        if st == 'ocupado':  # barra de progresso embaixo
            d.rectangle((x0 + 8, y0 + 26 * k, x0 + 22 * k - 8, y0 + 26 * k + 12), fill=(45, 30, 19, 255))
            d.rectangle((x0 + 10, y0 + 26 * k + 2, x0 + 10 + (54 if n == 0 else 26), y0 + 26 * k + 10), fill=(214, 170, 255, 255))
        elif st == 'livre':  # bolinha verde
            d.ellipse((x0 + 20 * k - 18, y0 + 8, x0 + 20 * k, y0 + 26), fill=(130, 210, 100, 255), outline=(40, 70, 30, 255), width=3)
        elif st == 'fora':  # contorno tracejado: o gnomo saiu
            gx0, gy0 = cx - g.width // 2, y0 + 6
            mask = g.split()[3].point(lambda a: 255 if a > 0 else 0)
            edge = mask.filter(__import__('PIL.ImageFilter', fromlist=['x']).FIND_EDGES)
            ep = edge.load()
            for yy in range(edge.height):
                for xx in range(edge.width):
                    if ep[xx, yy] and ((xx + yy) // 8) % 2 == 0:
                        d.rectangle((gx0 + xx - 1, gy0 + yy - 1, gx0 + xx + 1, gy0 + yy + 1), fill=(214, 170, 255, 255))
        else:
            d.text((cx, y0 + 16 * k), '+', font=font(40), fill=(150, 110, 70, 255), anchor='mm')
    out = Image.new('RGBA', (big.width + 40, big.height + 120), BG)
    out.alpha_composite(big, (20, 20))
    d = ImageDraw.Draw(out)
    d.text((20, big.height + 40), 'funcionários: barra roxa = ocupado · bolinha verde = livre · tracejado = saiu para o serviço',
           font=font(13), fill=(200, 190, 215, 255))
    d.text((20, big.height + 64), 'esquerda: receitas conhecidas · direita: item, ingredientes, quantidade',
           font=font(13), fill=(200, 190, 215, 255))
    out.save(OUT + 'gnomo_chefe_gui_v2.png')


if __name__ == '__main__':
    only = sys.argv[2:] or ['roda', 'roda_fila', 'alambique', 'icones', 'caixa', 'gnomo']
    for n in only:
        globals()[n]()
        print(n, 'ok')
