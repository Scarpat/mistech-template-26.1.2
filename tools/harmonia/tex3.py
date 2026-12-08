"""Texturas das máquinas v2: brasa, placa da runa, mostrador de Vibe, tampo."""
import math
from PIL import Image
import iso, textures as T, tex2

OUT = T.OUT
V = T.V

def ember():
    """Fundo da fornalha: brasa laranja embaixo virando chama roxa em cima."""
    im = Image.new('RGBA', (16, 16))
    p = im.load()
    fire = [(255, 236, 160), (255, 190, 80), (240, 120, 40), (200, 70, 60), (150, 60, 150), (90, 40, 130), (40, 20, 60)]
    for y in range(16):
        for x in range(16):
            t = (15 - y) / 15.0 + 0.18 * math.sin(x * 1.3 + y * 0.7) + (0.12 if (x * 7 + y * 3) % 5 == 0 else 0)
            i = max(0, min(len(fire) - 1, int(t * (len(fire) - 1) + 0.5)))
            p[x, y] = fire[i] + (255,)
    for x in range(16):  # carvões
        if x % 3 != 1:
            p[x, 15] = (60, 30, 30, 255)
            p[x, 14] = (255, 170, 60, 255) if x % 2 else (120, 50, 40, 255)
    return im

def plate():
    """Placa de cobre com a runa do fogo gravada (o brilho vai num overlay emissivo)."""
    im = tex2.pipe_rim()
    p = im.load()
    pal = T.palette('cut_copper')
    glyph = iso.tex('mistech:item/rune_glyph_fire')
    for y in range(16):
        for x in range(16):
            if glyph.getpixel((x, y))[3] > 128:
                p[x, y] = pal[0]
    glow = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    g = glow.load()
    for y in range(16):
        for x in range(16):
            if glyph.getpixel((x, y))[3] > 128:
                g[x, y] = (255, 170, 80, 255) if (x + y) % 3 else (255, 220, 140, 255)
    return im, glow

def gauge():
    """Mostrador de Vibe: aro de cobre, fundo creme, arco roxo de 'cheio', ponteiro (o ponteiro de verdade gira no renderer)."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    p = im.load()
    pal = T.palette('cut_copper')
    cx = cy = 7.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= 7.6:
                if d > 6.2:
                    p[x, y] = pal[-1] if (x + y) < 15 else pal[1]
                else:
                    ang = math.degrees(math.atan2(y - cy, x - cx))
                    p[x, y] = (232, 222, 200, 255)
                    if 4.2 < d <= 5.6 and -180 < ang < 0:  # arco de cima: escala
                        p[x, y] = tex2.vibe(0.2 + (ang + 180) / 180 * 0.8)
    for i in range(5):  # ponteiro em 60%
        a = math.radians(-180 + 0.6 * 180)
        p[int(cx + math.cos(a) * i + 0.5), int(cy + math.sin(a) * i + 0.5)] = (40, 30, 40, 255)
    p[7, 7] = p[8, 8] = pal[0]
    return im

def furnace_top():
    """Tampo: chapa de cobre com respiro de grade no meio, a brasa aparece por baixo."""
    im = tex2.pipe_rim()
    p = im.load()
    import math as _m
    for y in range(3, 13):
        for x in range(3, 13):
            d = _m.hypot(x - 7.5, y - 7.5)
            if d < 4.6:
                p[x, y] = (26, 20, 30, 255) if d > 2.4 else (150, 70, 170, 255) if d > 1.2 else (255, 170, 80, 255)
            elif d < 5.4:
                p[x, y] = T.palette('cut_copper')[0]
    return im

def charge_rune(lit):
    """Runa pequena na base do Pedestal: acesa = carga."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    p = im.load()
    for y in range(16):
        for x in range(16):
            on = (x in (7, 8) and 2 <= y <= 13) or (y in (4, 5) and 5 <= x <= 10) or (abs(x - 7.5) == y - 7.5 and y > 8)
            p[x, y] = tex2.vibe(0.85 if lit else 0.15) if on else (40, 34, 46, 255)
    return im

def stump_vent():
    """Respiro no topo do toco: buraco redondo com brasa suave no fundo, sem pontos soltos."""
    import math as _m
    top = iso.tex('minecraft:block/oak_log_top').copy()
    p = top.load()
    fire = [(255, 214, 140), (250, 160, 70), (222, 104, 60), (170, 70, 140), (110, 48, 130), (56, 30, 52)]
    for y in range(16):
        for x in range(16):
            d = _m.hypot(x - 7.5, y - 7.5)
            if d < 6.2:
                i = min(len(fire) - 1, int(d / 6.2 * len(fire)))
                p[x, y] = fire[i] + (255,)
            elif d < 7.4:
                c = p[x, y]
                p[x, y] = (c[0] * 6 // 10, c[1] * 6 // 10, c[2] * 6 // 10, 255)
    return top

def meter_cell(lit):
    im = Image.new('RGBA', (16, 16))
    p = im.load()
    for y in range(16):
        for x in range(16):
            edge = x in (0, 15) or y in (0, 15)
            p[x, y] = (30, 22, 40, 255) if edge else (tex2.vibe(0.55 + 0.45 * (1 - y / 15)) if lit else (52, 40, 66, 255))
    return im

def wired_log():
    """Casca de carvalho com dois fios de cobre grossos e retos subindo em espiral.
    A textura dá a volta completa no tronco de 8 px (N 0-8, O 8-16, S 0-8, L 8-16) e emenda em cima/embaixo."""
    im = iso.tex('minecraft:block/oak_log').copy()
    p = im.load()
    pal = T.palette('cut_copper')
    hi, mid, lo = pal[-1], pal[3], pal[1]
    for x in range(16):
        for k in (0,):
            v = (k + 15 - x) % 16
            p[x, v] = hi
            p[x, (v + 1) % 16] = lo
            c = p[x, (v + 2) % 16]
            p[x, (v + 2) % 16] = (c[0] * 7 // 10, c[1] * 7 // 10, c[2] * 7 // 10, 255)  # sombra do fio na casca
    return im

def wired_log_pair():
    """Fio de cobre de 3 px em espiral para tronco de 5 px de largura. A volta tem 20 px (4 faces x 5);
    sobe 0,8 px por px, então fecha 16 px por volta e emenda em cima e embaixo.
    Textura A serve norte (u 5..0), oeste (10..5) e sul (15..10); textura B serve leste (5..0 = volta 20..15)."""
    pal = T.palette('cut_copper')
    rows = [pal[-1], pal[4], pal[2]]
    def paint(total):
        im = iso.tex('minecraft:block/oak_log').copy()
        p = im.load()
        for x in range(16):
            sv = total - (x + 0.5)  # posição na volta (s cresce na direção contrária do u)
            v0 = int(round(12 - 0.8 * sv)) % 16
            for i, c in enumerate(rows):
                p[x, (v0 + i) % 16] = c
            c = p[x, (v0 + 3) % 16]
            p[x, (v0 + 3) % 16] = (c[0] * 6 // 10, c[1] * 6 // 10, c[2] * 6 // 10, 255)
        return im
    return paint(16), paint(20)

def save_all():
    ember().save(OUT + 'rune_furnace_ember.png')
    pl, glow = plate()
    pl.save(OUT + 'rune_furnace_plate.png')
    glow.save(OUT + 'rune_furnace_plate_glow.png')
    gauge().save(OUT + 'vibe_gauge.png')
    furnace_top().save(OUT + 'rune_furnace_top.png')
    charge_rune(True).save(OUT + 'charge_rune_lit.png')
    charge_rune(False).save(OUT + 'charge_rune_dim.png')
    stump_vent().save(OUT + 'stump_vent.png')
    wired_log().save(OUT + 'wired_oak_log.png')
    a, b = wired_log_pair()
    a.save(OUT + 'wired_oak_log_a.png')
    b.save(OUT + 'wired_oak_log_b.png')
    meter_cell(True).save(OUT + 'vibe_meter_lit.png')
    meter_cell(False).save(OUT + 'vibe_meter_dim.png')

if __name__ == '__main__':
    save_all()
    print('ok')
