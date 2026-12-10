"""Prévias da Afinação/Dissonância: oxidação desafinando as máquinas, o Diapasão de Cobre e a cena de dissonância.
Uso: python tuning_preview.py <pasta_vanilla_extraida> <pasta_saida>
(a pasta vanilla é a que contém assets/minecraft/textures, extraída do jar merged do build)."""
import math, os, sys
from PIL import Image, ImageDraw, ImageFont
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

FONT = 'C:/Windows/Fonts/arialbd.ttf'
STAGE_NAMES = ['Afinada', 'Levemente desafinada', 'Desafinada', 'Muito desafinada']
GLOW = [1.0, 0.8, 0.6, 0.38]  # força do brilho roxo em cada estágio
GLOWING = ('rune_furnace_ember', 'rune_furnace_plate_glow', 'vibe_crystal')
BG = (34, 32, 40, 255)


def font(n):
    return ImageFont.truetype(FONT, n)


def name_of(t):
    return t.split('/')[-1] if isinstance(t, str) else None


def uniq_by_lum(img):
    import textures as T
    return sorted({c for c in img.get_flattened_data() if c[3] > 0}, key=T.lum)


def dim(img, f):
    """Apaga o brilho: escurece e tira um pouco de saturação (fica um roxo cansado)."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            m = (r + g + b) / 3
            s = 0.55 + 0.45 * f
            r, g, b = (m + (c - m) * s for c in (r, g, b))
            px[x, y] = (int(r * f), int(g * f), int(b * f), a)
    return out


def staged(elems, k):
    """Mesmo modelo, cobre no estágio k (0..3) e brilho enfraquecido. Nada além disso muda."""
    import textures as T
    if k == 0:
        return elems
    pre = T.STAGES[k]
    cut_pal = T.palette(pre + 'cut_copper')
    swap = {}

    def conv(t):
        if t in swap:
            return swap[t]
        n = name_of(t)
        r = t
        if n == 'copper_pipe_flange':
            r = 'mistech:block/' + pre + n
        elif n == 'cut_copper':
            r = 'minecraft:block/' + pre + n
        elif n == 'rune_furnace_plate':  # placa de cobre: cada cor vai para a de mesmo brilho no cobre do estágio
            im = iso.tex(t)
            r = T.recolor(im, uniq_by_lum(im), cut_pal)
        elif n in GLOWING:
            r = dim(iso.tex(t), GLOW[k])
        swap[t] = r
        return r

    out = []
    for e in elems:
        e = dict(e)
        e['tex'] = {f: conv(t) for f, t in e['tex'].items()}
        out.append(e)
    return out


def trim(img, bg=BG, pad=6):
    """Corta o fundo sobrando em volta do modelo."""
    diff = Image.new('RGBA', img.size, bg)
    from PIL import ImageChops
    box = ImageChops.difference(img.convert("RGB"), diff.convert("RGB")).getbbox()
    return img.crop((box[0] - pad, box[1] - pad, box[2] + pad, box[3] + pad))


def oxidation(outdir):
    import models5
    rows = [('Fornalha-Tronco', models5.furnace(), (0, -2, 0)), ('Lamparina-Terrário', models5.lantern(), (0, -1, 0))]
    cells = []
    for title, el, off in rows:
        imgs = [trim(iso.render(staged(el, k), size=440, yaw=150, offset=off, bg=BG)) for k in range(4)]
        cells.append((title, imgs))
    cw = max(i.width for _, r in cells for i in r) + 24
    head, rowlab = 56, 34
    H = head + sum(max(i.height for i in r) + rowlab + 16 for _, r in cells)
    W = cw * 4 + 24
    out = Image.new('RGBA', (W, H), BG)
    d = ImageDraw.Draw(out)
    for k, nm in enumerate(STAGE_NAMES):
        cx = 12 + cw * k + cw // 2
        d.text((cx, 14), nm, font=font(18), fill=(236, 226, 246, 255), anchor='mt')
        d.text((cx, 36), ['cobre novo', 'exposto', 'desgastado', 'oxidado'][k], font=font(13), fill=(170, 160, 185, 255), anchor='mt')
    y = head
    for title, imgs in cells:
        d.text((16, y), title, font=font(16), fill=(214, 170, 255, 255))
        y += rowlab - 8
        rh = max(i.height for i in imgs)
        for k, im in enumerate(imgs):
            out.alpha_composite(im, (12 + cw * k + (cw - im.width) // 2, y + rh - im.height))
        y += rh + 24
    for k in range(1, 4):
        d.line([(12 + cw * k, 12), (12 + cw * k, H - 12)], fill=(58, 54, 68, 255))
    out.save(os.path.join(outdir, 'afinacao_oxidacao.png'))


# ---------------- Diapasão de Cobre (item 16x16, desenhado à mão) ----------------
FORK_PAL = {'K': (66, 28, 17), 'A': (95, 44, 28), 'F': (128, 57, 33), 'G': (156, 78, 49), 'D': (227, 130, 108),
            'E': (252, 153, 130), 'B': (253, 212, 203),  # cobre (mesmas cores das ferramentas de cobre vanilla)
            'v': (84, 57, 138), 'u': (141, 106, 204), 'w': (207, 160, 243), 'x': (255, 236, 250),  # ametista
            'j': (198, 92, 53), 'l': (158, 73, 42), 'L': (84, 39, 22),  # couro
            'h': (137, 103, 39), 'm': (104, 78, 30), 'q': (40, 30, 11)}  # madeira
FORK_A = ["................",
          "..........A.....",
          ".........ABK....",
          "........ABK.....",
          ".......AEK..AA..",
          "......AEK..AEK..",
          ".....AEK..AEK...",
          "....AEKw.AEK....",
          "....AEwxuEK.....",
          "....AEGvGK......",
          "...AEGGFK.......",
          "..AEGK..........",
          ".AEGK...........",
          ".AFK............",
          "..K.............",
          "................"]
FORK_B = FORK_A[:11] + ["..hmmq..........",  # B: cabo de madeira com tiras de couro, ponteira de cobre
                        ".jlLK...........",
                        "hmmq............",
                        "jlL.............",
                        "qq.............."]


def pixel_art(rows, pal):
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y, r in enumerate(rows):
        assert len(r) == 16, (y, r)
        for x, c in enumerate(r):
            if c != '.':
                im.putpixel((x, y), pal[c] + (255,))
    return im


def slot(icon, k=2):
    """Ícone em k x dentro de um slot de inventário vanilla (18x18 com borda)."""
    s = Image.new('RGBA', (18, 18), (139, 139, 139, 255))
    d = ImageDraw.Draw(s)
    d.line([(0, 0), (16, 0)], fill=(55, 55, 55, 255)); d.line([(0, 0), (0, 16)], fill=(55, 55, 55, 255))
    d.line([(1, 17), (17, 17)], fill=(255, 255, 255, 255)); d.line([(17, 1), (17, 17)], fill=(255, 255, 255, 255))
    s.alpha_composite(icon, (1, 1))
    return s.resize((18 * k, 18 * k), Image.NEAREST)


def diapasao(outdir):
    W, H = 2 * 300 + 36, 250
    out = Image.new('RGBA', (W, H), BG)
    d = ImageDraw.Draw(out)
    for i, (rows, nm) in enumerate(((FORK_A, 'A: todo de cobre'), (FORK_B, 'B: cabo de madeira com couro'))):
        icon = pixel_art(rows, FORK_PAL)
        x0 = 12 + i * 312
        big = Image.new('RGBA', (128, 128), (139, 139, 139, 255))
        big.alpha_composite(icon.resize((128, 128), Image.NEAREST))
        out.alpha_composite(big, (x0, 40))
        d.text((x0, 12), nm, font=font(16), fill=(236, 226, 246, 255))
        d.text((x0, 176), '8x', font=font(12), fill=(170, 160, 185, 255))
        out.alpha_composite(icon, (x0 + 146, 40))
        d.text((x0 + 146, 60), '1x', font=font(12), fill=(170, 160, 185, 255))
        out.alpha_composite(slot(icon, 1), (x0 + 146, 84))
        out.alpha_composite(slot(icon, 3), (x0 + 196, 84))
        d.text((x0 + 146, 146), 'no slot (1x e 3x)', font=font(12), fill=(170, 160, 185, 255))
        icon.save(os.path.join(outdir, 'diapasao_%s_16x16.png' % 'ab'[i]))
    d.text((12, 206), 'Diapasão de Cobre: duas hastes, cabo, conta de ametista na base das hastes.', font=font(13), fill=(214, 170, 255, 255))
    out.save(os.path.join(outdir, 'diapasao.png'))


# ---------------- Cena: harmonia x dissonância ----------------
NOTE_PURPLE = (225, 180, 255)
NOTE_BAD = [(178, 40, 78), (126, 40, 148)]


def tint(img, col):
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (r * col[0] // 255, g * col[1] // 255, b * col[2] // 255, a)
    return out


def glitch(img, shift):
    """Nota 'distorcida': metade de cima desliza 1 px, como sinal quebrado."""
    out = Image.new('RGBA', img.size, (0, 0, 0, 0))
    h = img.height // 2
    out.alpha_composite(img.crop((0, 0, img.width, h)), (shift, 0))
    out.alpha_composite(img.crop((0, h, img.width, img.height)), (0, h))
    return out


BANDS = [0.72, 0.72, 0.42, 0.8, 0.58, 0.58, 0.36, 0.84, 0.62, 0.46, 0.46, 0.76, 0.5, 0.68, 0.4, 0.74]  # faixas desiguais


def cracked(img):
    """Brilho falhando: mais escuro, puxado para vermelho, com faixas desiguais (tremulando)."""
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        f = BANDS[y % len(BANDS)]
        for x in range(out.width):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (min(255, int((r * 0.72 + 40) * f)), int(g * 0.32 * f), int(b * 0.6 * f), a)
    return out


def fade(img, k):
    out = img.copy()
    out.putalpha(out.getchannel('A').point(lambda v: v * k // 255))
    return out


def proj_fn(size, s, yaw, pitch, offset):
    """Mesma projeção do iso.render, para pôr partículas e a onda no lugar certo."""
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def proj(p):
        x, y, z = p[0] - 8 + offset[0], p[1] - 8 + offset[1], p[2] - 8 + offset[2]
        rx = x * cy - z * sy
        rz = x * sy + z * cy
        ry = y * cp - rz * sp
        return (size / 2 + rx * s, size / 2 - ry * s)
    return proj


def scene(bad):
    import models5
    from models import shift
    a = models5.furnace()
    if bad:
        a = [dict(e, tex={f: (cracked(iso.tex(t)) if name_of(t) in GLOWING else t) for f, t in e['tex'].items()}) for e in a]
    gap = 48  # 2 blocos de espaço entre elas
    ground = [iso.box((-8, -2, -6), (gap + 24, 0, 22), {'up': 'minecraft:block/grass_block_top@g', 'north': 'minecraft:block/dirt',
                                                        'south': 'minecraft:block/dirt', 'east': 'minecraft:block/dirt',
                                                        'west': 'minecraft:block/dirt', 'down': 'minecraft:block/dirt'})]
    mach = a + shift(a, dx=gap)
    size, s, yaw, pitch, off = 900, 8, 160, 30, (-gap / 2, -6, 0)
    img = iso.render(ground + mach, size=size, yaw=yaw, pitch=pitch, scale=s, offset=off, bg=BG)
    if bad:
        # tremendo: só as máquinas, desenhadas de novo com um fantasma 1 px (de partícula) para cada lado
        m = iso.render(mach, size=size, yaw=yaw, pitch=pitch, scale=s, offset=off, bg=(0, 0, 0, 0))
        img = iso.render(ground, size=size, yaw=yaw, pitch=pitch, scale=s, offset=off, bg=BG)
        img.alpha_composite(fade(m, 95), (7, 0))
        img.alpha_composite(m)
    proj = proj_fn(size, s, yaw, pitch, off)
    P = 3  # tamanho do pixel das partículas (casa com o pixel das partículas vanilla)
    lay = Image.new('RGBA', (size // P, size // P), (0, 0, 0, 0))
    note = iso.tex('minecraft:particle/note')

    def put_note(p, col, flip=False, sh=0, rot=0):
        sx, sy = proj(p)
        n = tint(note, col)
        if flip:
            n = n.transpose(Image.FLIP_LEFT_RIGHT)
        if sh:
            n = glitch(n, sh)
        if rot:
            n = n.rotate(rot, Image.NEAREST, expand=True)
        lay.alpha_composite(n, (int(sx / P) - n.width // 2, int(sy / P) - n.height // 2))

    if not bad:
        for dx in (0, gap):
            for (x, y, z, c) in ((3, 25, 3, 0), (9, 31, 3, 1), (4.5, 37, 2, 0)):
                put_note((x + dx, y, z), [NOTE_PURPLE, (245, 220, 255)][c])
        put_note((gap / 2 + 8, 26, 3), (210, 165, 250))
    else:
        # linhas de tremor ao lado das faixas de cobre
        d = ImageDraw.Draw(lay)
        for dx in (0, gap):
            for (y, ln) in ((13, 4), (5, 3)):
                for side, sgn in ((-1.5, -1), (17.5, 1)):
                    sx, sy = proj((side + dx, y, 8))
                    x0, y0 = round(sx / P) + sgn, round(sy / P)
                    d.line([(x0, y0), (x0 + sgn * (ln - 1), y0)], fill=(232, 140, 110, 200))
        # notas tortas saindo do topo de cada máquina; nada no espaço entre elas
        for dx, flip in ((0, False), (gap, True)):
            for (x, y, z, c, sh, rot) in ((4, 25, 3, 0, 1, 24), (10, 31, 3, 1, -1, -18), (5, 37, 2, 0, 0, 33)):
                put_note((x + dx, y, z), NOTE_BAD[c], flip=flip, sh=sh, rot=-rot if flip else rot)
    big = lay.resize((lay.width * P, lay.height * P), Image.NEAREST)
    img.alpha_composite(big)
    return trim(img, pad=14)


def dissonancia(outdir):
    imgs = [scene(False), scene(True)]
    labels = [('Em harmonia', 'notas afinadas, brilho roxo firme'), ('Em dissonância', 'máquinas tremendo, brilho falhando, notas tortas')]
    w = max(i.width for i in imgs)
    h = max(i.height for i in imgs)
    out = Image.new('RGBA', (2 * w + 36, h + 70), BG)
    d = ImageDraw.Draw(out)
    for k, im in enumerate(imgs):
        x0 = 12 + k * (w + 12)
        out.alpha_composite(im, (x0 + (w - im.width) // 2, 12))
        d.text((x0 + w // 2, h + 22), labels[k][0], font=font(20), fill=[(214, 170, 255, 255), (240, 110, 120, 255)][k], anchor='mt')
        d.text((x0 + w // 2, h + 48), labels[k][1], font=font(13), fill=(170, 160, 185, 255), anchor='mt')
    d.line([(w + 18, 12), (w + 18, h + 60)], fill=(58, 54, 68, 255))
    out.save(os.path.join(outdir, 'dissonancia_v2.png'))
    z = out.crop((w + 24, 0, 2 * w + 36, h + 70))
    z.resize((z.width * 2, z.height * 2), Image.NEAREST).save(os.path.join(outdir, 'dissonancia_v2_zoom.png'))


if __name__ == '__main__':
    od = sys.argv[2]
    os.makedirs(od, exist_ok=True)
    only = sys.argv[3:] or ['oxidacao', 'diapasao', 'dissonancia']
    if 'oxidacao' in only:
        oxidation(od)
    if 'diapasao' in only:
        diapasao(od)
    if 'dissonancia' in only:
        dissonancia(od)
    print('ok')
