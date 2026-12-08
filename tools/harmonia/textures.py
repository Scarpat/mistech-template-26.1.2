"""Texturas da Harmonia, feitas a partir das vanilla (cobre, deepslate, ametista)."""
import os
from PIL import Image
import iso

OUT = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/mistech/textures/block/')
os.makedirs(OUT, exist_ok=True)
STAGES = ['', 'exposed_', 'weathered_', 'oxidized_']

def V(n):
    return iso.tex('minecraft:block/' + n).copy()

def lum(c):
    return c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11

def palette(n):
    cols = sorted({c for c in V(n).get_flattened_data() if c[3] > 0}, key=lum)
    return cols

def recolor(img, src, dst):
    """Troca cada cor da paleta src pela cor de mesma posição (por brilho) na paleta dst."""
    m = {}
    for i, c in enumerate(src):
        m[c] = dst[min(len(dst) - 1, round(i * (len(dst) - 1) / max(1, len(src) - 1)))]
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            c = px[x, y]
            if c in m:
                px[x, y] = m[c]
    return out

COPPER = palette('copper_block')
AM_DARK, AM_MID, AM_LIGHT, AM_GLOW = (74, 44, 122, 255), (122, 91, 181, 255), (166, 120, 241, 255), (232, 196, 255, 255)

def singing_copper():
    """Bloco de cobre com ondas de som gravadas que brilham roxo."""
    base = V('copper_block')
    px = base.load()
    import math
    for y0, ph in ((4, 0.0), (11, 2.2)):
        for x in range(16):
            y = y0 + round(1.6 * math.sin(x * 0.75 + ph))
            px[x, y] = AM_LIGHT if (x + int(ph)) % 5 else AM_GLOW
            if 0 <= y + 1 < 16:
                px[x, y + 1] = COPPER[0]  # sulco escuro embaixo da linha
    return base

def pipe_frames(stage_pal):
    """Cano: comprimento no eixo u, volta do tubo nas linhas 5..10, faixa de vidro roxo (7..8) com pulsos que andam."""
    frames = []
    for f in range(8):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        p = im.load()
        rows = {5: stage_pal[1], 6: stage_pal[-1], 9: stage_pal[3], 10: stage_pal[1]}
        for x in range(16):
            for y, c in rows.items():
                p[x, y] = c
            for y in (7, 8):
                d = (x - f * 2) % 8
                p[x, y] = AM_GLOW if d == 0 else AM_LIGHT if d in (1, 7) else AM_MID if d == 2 else AM_DARK
        for x in (0, 15):  # junta escura nas pontas
            for y in range(5, 11):
                if y not in (7, 8):
                    p[x, y] = stage_pal[0]
        # o resto da textura (fora 5..10) é usado nas pontas do cano (tampa redonda)
        for y in list(range(0, 5)) + list(range(11, 16)):
            for x in range(16):
                p[x, y] = stage_pal[2] if (x + y) % 3 else stage_pal[4]
        frames.append(im)
    return frames

def flange(stage_pal):
    """Chapa de cobre lisa com borda escura e rebites: flanges, juntas e acabamento das máquinas."""
    im = recolor(V('copper_block'), COPPER, stage_pal)
    p = im.load()
    for i in range(16):
        p[i, 0] = p[0, i] = stage_pal[-2]
        p[i, 15] = p[15, i] = stage_pal[0]
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (7, 2), (2, 7), (13, 8), (8, 13)):
        p[x, y] = stage_pal[-1]
        p[x + 1, y + 1] = stage_pal[0]
    return im

def furnace_front():
    """Frente da Fornalha Rúnica: corpo de deepslate, boca com brasa roxa-laranja, placa de cobre com a runa do fogo."""
    im = V('polished_deepslate')
    p = im.load()
    bricks = V('deepslate_bricks').load()
    for y in range(16):
        for x in range(16):
            if y >= 8:
                p[x, y] = bricks[x, y]
    # placa de cobre 10x6 em cima (x 3..12, y 1..6)
    cp = V('cut_copper').load()
    for y in range(1, 7):
        for x in range(3, 13):
            p[x, y] = cp[x, y]
    for x in range(3, 13):
        p[x, 1] = COPPER[-1]
        p[x, 6] = COPPER[0]
    for y in range(1, 7):
        p[3, y] = COPPER[-2]
        p[12, y] = COPPER[0]
    rune = iso.tex('mistech:item/rune_glyph_fire')
    # glifo reduzido: pega as linhas 2..13 e colunas 3..12 de 2 em 2
    for gy in range(5):
        for gx in range(6):
            sx, sy = 3 + gx * 2, 2 + gy * 2 + (1 if gy > 2 else 0)
            if rune.getpixel((min(15, sx), min(15, sy)))[3] > 128 or rune.getpixel((min(15, sx + 1), min(15, sy)))[3] > 128:
                p[5 + gx, 2 + gy] = (255, 170, 80, 255)
    # boca (x 4..11, y 9..14) escura com brasa
    for y in range(9, 15):
        for x in range(4, 12):
            p[x, y] = (24, 20, 28, 255)
    for x in range(4, 12):
        p[x, 8] = COPPER[2]
        p[x, 15] = (40, 38, 44, 255)
    for y in range(8, 15):
        p[3, y] = COPPER[2]
        p[12, y] = COPPER[0]
    ember = [(255, 170, 80, 255), (240, 120, 60, 255), (200, 110, 220, 255), (150, 80, 200, 255)]
    for x in range(5, 11):
        p[x, 14] = ember[(x * 3) % 4]
        if x % 2:
            p[x, 13] = ember[(x + 1) % 4]
    p[7, 12] = ember[2]
    p[8, 12] = ember[0]
    return im

def furnace_side():
    im = V('polished_deepslate')
    p = im.load()
    bricks = V('deepslate_bricks').load()
    cp = palette('cut_copper')
    for y in range(16):
        for x in range(16):
            if y >= 8:
                p[x, y] = bricks[x, y]
    for x in range(16):  # cinta de cobre com rebites
        p[x, 6] = cp[-1]
        p[x, 7] = cp[2] if x % 4 else cp[-1]
    return im

def furnace_top():
    im = V('polished_deepslate')
    p = im.load()
    cp = palette('cut_copper')
    for i in range(16):
        p[i, 0] = p[i, 15] = p[0, i] = p[15, i] = cp[2]
    return im

def crystal_socket():
    """Base de cobre do Pedestal de Cristal."""
    return V('cut_copper')

def save_all():
    singing_copper().save(OUT + 'singing_copper.png')
    stage_pals = {s: palette(s + 'copper' if s else 'copper_block') for s in STAGES}
    sc = Image.open(OUT + 'singing_copper.png').convert('RGBA')
    for s in STAGES[1:]:
        recolor(sc, COPPER, stage_pals[s]).save(OUT + s + 'singing_copper.png')
    for s in STAGES:
        fr = pipe_frames(stage_pals[s])
        strip = Image.new('RGBA', (16, 16 * len(fr)))
        for i, f in enumerate(fr):
            strip.paste(f, (0, 16 * i))
        strip.save(OUT + s + 'copper_pipe.png')
        open(OUT + s + 'copper_pipe.png.mcmeta', 'w').write('{"animation": {"frametime": 2}}\n')
        flange(stage_pals[s]).save(OUT + s + 'copper_pipe_flange.png')
    furnace_front().save(OUT + 'rune_furnace_front.png')
    furnace_side().save(OUT + 'rune_furnace_side.png')
    furnace_top().save(OUT + 'rune_furnace_top.png')

if __name__ == '__main__':
    save_all()
    print('ok')
