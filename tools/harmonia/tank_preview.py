"""Prévia visual do Tanque Harmônico (substitui a Lamparina-Terrário como bateria de Vibe).
Só prévia: não grava nada no mod.
Uso: python tank_preview.py <pasta_vanilla_extraida> [niveis unido gif icone]"""
import math, os, sys
from PIL import Image, ImageDraw
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

from models4 import bx, B, CUT
from models2 import RIM
import machines2_preview as M

OUT = M.OUT
BG = M.BG
VIBE = [(38, 16, 70), (64, 28, 118), (98, 46, 170), (136, 72, 214), (176, 112, 240), (214, 164, 255), (246, 222, 255)]
LOG = {f: B + 'stripped_oak_log' for f in ('north', 'south', 'east', 'west')} | {'up': B + 'stripped_oak_log_top', 'down': B + 'stripped_oak_log_top'}


def vibe(t):
    t = max(0.0, min(1.0, t))
    f = t * (len(VIBE) - 1)
    i = int(f)
    j = min(len(VIBE) - 1, i + 1)
    k = f - i
    return tuple(int(VIBE[i][n] + (VIBE[j][n] - VIBE[i][n]) * k) for n in range(3)) + (255,)


def solid(col):
    return Image.new('RGBA', (16, 16), col)


RIVET = solid((120, 58, 36, 255))


def glass_tex():
    """Vidro liso: uma cor só (cada face vira um polígono só, sem grade de pixels)."""
    return Image.new('RGBA', (16, 16), (205, 228, 238, 40))


SHINE = Image.new('RGBA', (16, 16), (245, 252, 255, 95))
ONE = (0, 0, 1, 1)


GLASS = glass_tex()


def h(x, y, s=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (s * 83492791)) & 1023


def liquid_side(w, hgt, phase=0.0):
    """Lado do líquido: linha de cima clara (superfície), degradê para o fundo, redemoinhos claros subindo."""
    hgt = max(1, int(math.ceil(hgt)))
    im = Image.new('RGBA', (16, hgt))  # 16 de largura: o render usa largura/16 como escala de UV
    px = im.load()
    for y in range(hgt):
        depth = y / max(1, hgt - 1)
        for x in range(16):
            if y == 0:
                px[x, y] = vibe(0.9)
                continue
            if y == 1:
                px[x, y] = vibe(0.74)
                continue
            t = 0.56 - 0.34 * depth
            sw = math.sin(x * 0.55 + math.sin((y + phase) * 0.32) * 2.6 + (y + phase) * 0.18)
            if sw > 0.86:
                t += 0.14
            elif sw > 0.6:
                t += 0.07
            if h(x, int(y + phase)) < 18:
                t += 0.2
            px[x, y] = vibe(t)
    return im


def liquid_top(w, d, phase=0.0):
    im = Image.new('RGBA', (16, max(1, d)))
    px = im.load()
    for z in range(max(1, d)):
        for x in range(16):
            r = math.sin(x * 0.7 + phase * 0.8) + math.sin(z * 0.6 - phase * 0.6 + x * 0.2)
            t = 0.64 + (0.14 if r > 1.1 else 0.0) - (0.07 if r < -1.2 else 0.0)
            if h(x, z, int(phase * 2)) < 12:
                t = 0.92
            px[x, z] = vibe(t)
    return im


def tank(nx=1, ny=1, nz=1, fill=0.5, phase=0.0, wave=0.0):
    """Tanque de nx*ny*nz blocos fundidos: moldura de cobre só nas bordas de fora, vidro e líquido contínuos."""
    W, H, D = 16 * nx, 16 * ny, 16 * nz
    e = []
    # base: faixa de tronco descascado + aro de cobre
    e.append(bx((0, 0, 0), (W, 1.5, D), LOG))
    e.append(bx((0, 1.5, 0), (W, 3, D), CUT))
    # topo: aro em volta, vidro no meio, alças em cruz e o cubo com a ametista
    T = H - 2
    for a, b in (((0, T, 0), (W, H, 2)), ((0, T, D - 2), (W, H, D)), ((0, T, 2), (2, H, D - 2)), ((W - 2, T, 2), (W, H, D - 2))):
        e.append(bx(a, b, CUT))
    cx, cz = W / 2, D / 2
    e.append(bx((2, H - 1.2, cz - 1), (W - 2, H - 0.4, cz + 1), CUT))
    e.append(bx((cx - 1, H - 1.2, 2), (cx + 1, H - 0.4, D - 2), CUT))
    k = min(nx, nz)  # cubo e ametista crescem com o tanque
    e.append(bx((cx - 2.5 * k, H - 1.4, cz - 2.5 * k), (cx + 2.5 * k, H, cz + 2.5 * k), CUT))
    e.append(bx((cx - 1.2 * k, H, cz - 1.2 * k), (cx + 1.2 * k, H + 1.6 * k, cz + 1.2 * k), B + 'amethyst_block', emissive=True))
    e.append(bx((2, T + 0.2, 2), (W - 2, T + 1, D - 2), GLASS, faces=['up'], uv={'up': ONE}))
    # musgo discreto em dois cantos do aro de cima
    for (x0, z0, x1, z1) in ((0, 0, 2.5, 1), (0, 1, 1, 2), (W - 1, D - 2.5, W, D)):
        e.append(bx((x0, H, z0), (x1, H + 0.25, z1), B + 'moss_block'))
    # pilares de canto
    for x0, z0 in ((0, 0), (W - 2, 0), (0, D - 2), (W - 2, D - 2)):
        e.append(bx((x0, 3, z0), (x0 + 2, T, z0 + 2), CUT))
    # rebites: um por bloco em cada aro, em cada lado de fora
    for k in range(nx):
        c = 16 * k + 8
        for y in (2.25, H - 1):
            e.append(bx((c - 0.5, y - 0.5, -0.4), (c + 0.5, y + 0.5, 0), RIVET))
            e.append(bx((c - 0.5, y - 0.5, D), (c + 0.5, y + 0.5, D + 0.4), RIVET))
    for k in range(nz):
        c = 16 * k + 8
        for y in (2.25, H - 1):
            e.append(bx((-0.4, y - 0.5, c - 0.5), (0, y + 0.5, c + 0.5), RIVET))
            e.append(bx((W, y - 0.5, c - 0.5), (W + 0.4, y + 0.5, c + 0.5), RIVET))
    # discos de cano nos lados leste/oeste (no bloco de baixo, no meio)
    for k in range(nz):
        c = 16 * k + 8
        e.append(bx((-1, 5, c - 2), (0.5, 9, c + 2), RIM))
        e.append(bx((W - 0.5, 5, c - 2), (W + 1, 9, c + 2), RIM))
        e.append(bx((-1.2, 6, c - 1), (-1, 8, c + 1), RIVET))
        e.append(bx((W + 1, 6, c - 1), (W + 1.2, 8, c + 1), RIVET))
    # líquido: um volume só
    lo, hi = 3, T
    lvl = lo + (hi - lo) * fill
    inset = 0.9
    if fill > 0:
        if wave and fill < 1:
            n = int(max(4, (W - 2 * inset) // 2))
            step = (W - 2 * inset) / n
            for i in range(n):
                x0 = inset + i * step
                y = lvl + wave * math.sin(i * 0.9 + phase * 1.6)
                fw = int(round(step))
                ld = int(D - 2 * inset)
                e.append(bx((x0, lo, inset), (x0 + step, y, D - inset),
                            {'north': liquid_side(fw, y - lo, phase), 'south': liquid_side(fw, y - lo, phase),
                             'east': liquid_side(ld, y - lo, phase), 'west': liquid_side(ld, y - lo, phase),
                             'up': liquid_top(fw, ld, phase), 'down': solid(VIBE[1] + (255,))},
                            uv={'north': (0, 0, step, y - lo), 'south': (0, 0, step, y - lo), 'east': (0, 0, ld, y - lo),
                                'west': (0, 0, ld, y - lo), 'up': (0, 0, step, ld)}, emissive=True))
        else:
            lw, ld, lh = int(W - 2 * inset), int(D - 2 * inset), lvl - lo
            side_x, side_z = liquid_side(lw, lh, phase), liquid_side(ld, lh, phase)
            e.append(bx((inset, lo, inset), (W - inset, lvl, D - inset),
                        {'north': side_x, 'south': side_x, 'east': side_z, 'west': side_z, 'up': liquid_top(lw, ld, phase),
                         'down': solid(VIBE[1] + (255,))},
                        uv={'north': (0, 0, lw, lh), 'south': (0, 0, lw, lh), 'east': (0, 0, ld, lh), 'west': (0, 0, ld, lh), 'up': (0, 0, lw, ld)},
                        emissive=True))
    # vidro das paredes (das duas faces, para ver o vidro de trás); cada face é um polígono só
    g = bx((0.5, 3, 0.5), (W - 0.5, T, D - 0.5), GLASS, faces=['north', 'south', 'east', 'west'],
           uv={f: ONE for f in ('north', 'south', 'east', 'west')})
    g['both'] = ('north', 'south', 'east', 'west')
    e.append(g)
    # dois reflexos finos perto da moldura, em cada lado de fora
    for x0 in (2.6, 4.0):
        w = 0.8 if x0 > 3 else 0.5
        e.append(bx((x0, 4.5, 0.4), (x0 + w, T - 1.5, 0.4), SHINE, faces=['north'], uv={'north': ONE}))
        e.append(bx((W - x0 - w, 4.5, D - 0.4), (W - x0, T - 1.5, D - 0.4), SHINE, faces=['south'], uv={'south': ONE}))
        e.append(bx((0.4, 4.5, D - x0 - w), (0.4, T - 1.5, D - x0), SHINE, faces=['west'], uv={'west': ONE}))
        e.append(bx((W - 0.4, 4.5, x0), (W - 0.4, T - 1.5, x0 + w), SHINE, faces=['east'], uv={'east': ONE}))
    return e


def view(elems, size=420, scale=None, yaw=35, pitch=26, offset=(0, 0, 0)):
    return M.trim(iso.render(elems, size=size, yaw=yaw, pitch=pitch, bg=BG, scale=scale, offset=offset))


def niveis():
    vs = [(view(tank(fill=f), scale=13), lab) for f, lab in ((0, 'Vazio'), (1 / 3, '1/3'), (2 / 3, '2/3'), (1, 'Cheio'))]
    M.sheet('Tanque Harmônico', vs, 'Vidro com moldura de cobre, base de tronco descascado, tampa com ametista. A Vibe é um líquido roxo que brilha.').save(OUT + 'tanque_niveis_v2.png')


def unido():
    kw = dict(size=700, scale=6.2)
    one = view(tank(fill=1), **kw)
    a = view(tank(2, 3, 2, fill=1), offset=(-8, -16, -8), **kw)
    c = view(tank(2, 3, 2, fill=0.5), offset=(-8, -16, -8), **kw)
    b = view(tank(3, 2, 3, fill=1), offset=(-16, -8, -16), **kw)
    d = view(tank(3, 2, 3, fill=0.5), offset=(-16, -8, -16), **kw)
    M.sheet('Tanques unidos', [(one, '1 bloco'), (a, '2x2x3 cheio'), (c, '2x2x3 pela metade'), (b, '3x3x2 cheio'), (d, '3x3x2 pela metade')],
            'Tanques encostados viram um tanque só: a moldura fica só nas bordas de fora, o vidro e a Vibe ficam contínuos.').save(OUT + 'tanque_unido_v2.png')


def gif():
    frames = []
    N = 36
    for i in range(N):
        f = min(1.0, 0.04 + i / (N - 8))
        im = iso.render(tank(fill=f, phase=i * 0.6, wave=0.45), size=360, yaw=35, pitch=26, bg=BG, scale=11)
        frames.append(im.convert('RGB'))
    frames[0].save(OUT + 'tanque_vibe_v2.gif', save_all=True, append_images=frames[1:], duration=110, loop=0)
    frames[N // 2].save(OUT + 'tanque_vibe_quadro_v2.png')


ICON = ["................",
        "......aa........",
        "...ccccccccccc..",
        "..cCCCCCCCCCCCo.",
        "..co.gggggg.oCo.",
        "..cowvvvvvvgoCo.",
        "..cogVVVVVVgoCo.",
        "..cogvpppppgoCo.",
        "..cogppppPpgoCo.",
        "..cogppPpppgoCo.",
        "..cogpppppdgoCo.",
        "..cogddddddgoCo.",
        "..cCCCCCCCCCCCo.",
        "..ttttttttttttt.",
        "..TTTTTTTTTTTTT.",
        "................"]
ICON_PAL = {
    'a': (176, 112, 240), 'c': (252, 153, 130), 'C': (213, 110, 70), 'o': (148, 64, 38),
    'g': (168, 196, 210), 'w': (240, 250, 255),
    'V': (246, 222, 255), 'v': (214, 164, 255), 'p': (150, 84, 222), 'P': (214, 164, 255), 'd': (90, 42, 160),
    't': (196, 160, 110), 'T': (150, 116, 74),
}


def icone():
    """Ícone do item = o próprio modelo 3D, no ângulo de inventário do Minecraft (30°, 225°)."""
    def gui(px, fill):
        im = iso.render(tank(fill=fill), size=px * 3, yaw=225, pitch=30, bg=(0, 0, 0, 0), scale=px * 3 / 34 * 1.55)
        return im.crop(im.getbbox()).resize((px, px), Image.LANCZOS if px > 32 else Image.NEAREST)
    big = gui(256, 0.6)
    slot = Image.new('RGBA', (36, 36), (139, 139, 139, 255))
    ImageDraw.Draw(slot).rectangle((0, 0, 35, 35), outline=(55, 55, 55, 255))
    slot.alpha_composite(gui(32, 0.6), (2, 2))
    small = Image.new('RGBA', (48, 48), (0, 0, 0, 0))
    small.alpha_composite(gui(16, 0.6), (16, 16))
    M.sheet('Tanque Harmônico como item (modelo 3D)', [(big, 'grande'), (slot.resize((108, 108), Image.NEAREST), 'no slot (3x)'),
            (small, '1x')]).save(OUT + 'tanque_item_v2.png')


if __name__ == '__main__':
    only = sys.argv[2:] or ['niveis', 'unido', 'gif', 'icone']
    for n in only:
        globals()[n]()
        print('ok', n)
