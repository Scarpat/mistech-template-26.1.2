"""Prévia: Cobre Cantante oxidando (brilho vai de roxo a vermelho) e o bloco em dissonância.
Só gera GIFs; não grava texturas do mod.
Uso: python copper_stages_preview.py <pasta_vanilla_extraida> <pasta_saida>"""
import math, os, sys
from PIL import Image, ImageDraw, ImageFont
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

import tex2
from models2 import sub, gif, C

# vermelho da dissonância, mesma escada de brilho do roxo da Vibe
RED = [(66, 8, 16), (112, 16, 26), (164, 26, 34), (210, 44, 44), (240, 78, 66), (255, 136, 116), (255, 212, 200)]
NAMES = ['Afinado', 'Levemente desafinado', 'Desafinado', 'Muito desafinado']
# piscar da dissonância: brilho por quadro (fixo, sem aleatório, para o loop fechar igual)
FLICK = [1.0, 0.92, 0.7, 0.95, 1.0, 0.78, 0.6, 0.88, 1.0, 0.97, 0.66, 0.9]


def ramp(k):
    """k=0 roxo aprovado, k=1 vermelho; no meio passa por magenta."""
    pal = [tuple(int(a + (b - a) * k) for a, b in zip(p, r)) for p, r in zip(tex2.VIBE, RED)]

    def col(t, a=255):
        t = max(0.0, min(1.0, t))
        f = t * (len(pal) - 1)
        i = int(f)
        j = min(len(pal) - 1, i + 1)
        return tuple(int(pal[i][n] + (pal[j][n] - pal[i][n]) * (f - i)) for n in range(3)) + (a,)
    return col


def glow_frames(col, bad=False):
    """Mesma animação de tex2.singing_glow_frames (centro -> bordas, apagar suave), com cor trocável.
    bad: a onda anda com velocidade desigual e o brilho pisca, mas continua saindo do centro."""
    F = tex2.FRAMES
    frames = []
    maxd = 17.0
    for f in range(F):
        u = f / F
        if bad:  # tranco: acelera e freia (continua sempre andando para fora)
            u = u + 0.045 * math.sin(u * 2 * math.pi * 3)
        front = u * F / (F * 0.6) * maxd
        fade = (u * F - F * 0.42) / (F * 0.58) * (maxd + 8)
        amp = FLICK[f % len(FLICK)] if bad else 1.0
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        p = im.load()
        for y in range(16):
            for x in range(16):
                d = tex2.seam_dist(x, y)
                if d is None or d > front:
                    continue
                t = max(0.45, 1.0 - (front - d) / 9.0)
                k = (fade - d) / 8.0
                if k > 0:
                    t *= 0.5 + 0.5 * math.cos(min(1.0, k) * math.pi)
                t *= amp
                if t > 0.02:
                    p[x, y] = col(0.25 + 0.75 * t, int(255 * t ** 0.7))
        src = im.copy().load()
        for y in range(16):
            for x in range(16):
                if src[x, y][3]:
                    continue
                best = max(src[(x + dx) % 16, (y + dy) % 16][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if best > 20:
                    p[x, y] = col(0.5, int(best * 0.42))
        frames.append(im)
    return frames


def interp(frames, steps=2):
    out = []
    for i, a in enumerate(frames):
        b = frames[(i + 1) % len(frames)]
        out += [Image.blend(a, b, s / steps) for s in range(steps)]
    return out


def block_frames(stage, col, bad=False, size=260):
    base = tex2.singing_base(stage)
    cube = [iso.box((0, 0, 0), (16, 16, 16), C + 'SC')]
    return [iso.render(sub(cube, {C + 'SC': Image.alpha_composite(base, g)}), size=size, bg=(34, 32, 40, 255))
            for g in interp(glow_frames(col, bad))]


def labeled(rows, names):
    fnt = ImageFont.truetype('C:/Windows/Fonts/arialbd.ttf', 15)
    w, h = rows[0][0].size
    out = []
    for i in range(len(rows[0])):
        im = Image.new('RGBA', (w * len(rows), h + 34), (34, 32, 40, 255))
        d = ImageDraw.Draw(im)
        for k, fr in enumerate(rows):
            im.paste(fr[i], (k * w, 0))
            d.text((k * w + w // 2, h + 6), names[k], font=fnt, fill=(220, 210, 230, 255), anchor='mt')
        out.append(im)
    return out


def run(od):
    rows = [block_frames(s, ramp(k / 3)) for k, s in enumerate(tex2.STAGES)]
    gif(labeled(rows, NAMES), os.path.join(od, 'cobre_estagios.gif'), 50)
    bad = block_frames('oxidized_', ramp(1.0), bad=True, size=300)
    gif(labeled([bad], ['Em dissonância']), os.path.join(od, 'cobre_dissonante.gif'), 50)


if __name__ == '__main__':
    run(sys.argv[2])
    print('ok')
