"""Gera assets/mistech/textures/gui/stump_furnace.png (tela da Fornalha-Tronco).

Layout (256x256): painel 176x166 em (0,0); seta cheia 24x16 em (176,0); barra de Vibe cheia 10x52 em (176,16).
Posições batem com client/StumpFurnaceScreen e harmony/StumpFurnaceMenu.
Uso: python tools/harmonia/furnace_gui.py
"""
import os
import random

from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "mistech", "textures", "gui", "stump_furnace.png")
W, H = 176, 166
rng = random.Random(7)
img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
px = img.load()

OUTLINE = (33, 22, 14, 255)
COPPER = [(252, 153, 130, 255), (231, 124, 86, 255), (193, 90, 54, 255), (148, 64, 38, 255)]  # luz -> sombra
WOOD = [(176, 128, 82), (166, 119, 75), (158, 112, 70), (170, 123, 78)]
GRAIN = (138, 96, 58)


def put(x, y, c):
    px[x, y] = c if len(c) == 4 else c + (255,)


# madeira: tábuas horizontais de 8px com veio e emendas
for y in range(H):
    plank = y // 8
    base = WOOD[plank % len(WOOD)]
    for x in range(W):
        n = rng.randint(-5, 5)
        c = tuple(max(0, min(255, v + n)) for v in base)
        put(x, y, c)
    if y % 8 == 7:
        for x in range(W):
            put(x, y, GRAIN)
for _ in range(60):  # veios curtos
    x, y = rng.randrange(6, W - 14), rng.randrange(6, H - 6)
    if y % 8 in (0, 7):
        continue
    for i in range(rng.randint(4, 10)):
        put(x + i, y, GRAIN)

# moldura: contorno escuro, 3px de cobre com luz em cima/esquerda e sombra embaixo/direita
for x in range(W):
    for y in range(H):
        d = min(x, y, W - 1 - x, H - 1 - y)
        if d == 0:
            put(x, y, OUTLINE)
        elif d <= 3:
            lit = (x <= 3 or y <= 3) and not (x >= W - 4 or y >= H - 4)
            c = COPPER[d - 1] if lit else COPPER[min(3, d)]
            if (x + y) % 11 == 0 and d == 2:
                c = (96, 166, 140, 255)  # pontinhos de pátina
            put(x, y, c)
        elif d == 4:
            put(x, y, (90, 60, 36, 255))
# rebites nos cantos
for cx, cy in ((7, 7), (W - 8, 7), (7, H - 8), (W - 8, H - 8)):
    for dx, dy, c in ((0, 0, COPPER[0]), (1, 0, COPPER[1]), (0, 1, COPPER[1]), (1, 1, COPPER[3])):
        put(cx + dx, cy + dy, c)
# musgo no canto de cima à esquerda e de baixo à direita (lembra o toco sobre pedra musgosa)
MOSS = [(89, 125, 48), (108, 148, 57), (70, 102, 40)]
for x0, y0, sx, sy in ((4, 4, 1, 1), (W - 5, H - 5, -1, -1)):
    for i in range(14):
        for j in range(14 - i):
            if rng.random() < 0.55 - (i + j) * 0.03:
                put(x0 + sx * i, y0 + sy * j, rng.choice(MOSS))


def inset(x, y, w, h, inner=(72, 50, 33)):
    """Moldura afundada no estilo do vanilla (sombra em cima/esquerda, luz embaixo/direita)."""
    for i in range(w):
        for j in range(h):
            if i == 0 or j == 0:
                c = (45, 30, 19)
            elif i == w - 1 or j == h - 1:
                c = (214, 178, 128)
            else:
                c = inner
            put(x + i, y + j, c)


for sx, sy in ((62, 35), (116, 35)):
    inset(sx - 1, sy - 1, 18, 18)
for row in range(3):
    for col in range(9):
        inset(8 + col * 18 - 1, 84 + row * 18 - 1, 18, 18)
for col in range(9):
    inset(8 + col * 18 - 1, 142 - 1, 18, 18)
# saída (degrau): borda de cobre em volta do slot da direita
for i in range(-2, 20):
    for j in (-2, 19):
        put(116 - 1 + i, 35 - 1 + j, COPPER[2])
        put(116 - 1 + j, 35 - 1 + i, COPPER[2])

# barra de Vibe: moldura funda com fundo roxo-escuro
BX, BY, BW, BH = 26, 17, 10, 52
inset(BX - 1, BY - 1, BW + 2, BH + 2, inner=(29, 20, 38))
for k in range(1, 4):  # marquinhas de nível
    y = BY + BH * k // 4
    put(BX + BW + 1, y, (150, 110, 70))

# seta vazia (entalhada na madeira)
AX, AY = 84, 35


def arrow_mask(x, y):
    if 6 <= y <= 9 and x <= 15:
        return True
    if x >= 15:
        half = 8 - (x - 15)
        return 7.5 - half <= y <= 7.5 + half
    return False


for x in range(24):
    for y in range(16):
        if arrow_mask(x, y):
            put(AX + x, AY + y, (98, 66, 40))
# seta cheia (cobre aquecendo para o roxo)
for x in range(24):
    for y in range(16):
        if arrow_mask(x, y):
            t = x / 23
            c = tuple(int(a + (b - a) * t) for a, b in zip((231, 124, 86), (190, 90, 235)))
            if y in (6, 7) or (x >= 15 and y < 8):
                c = tuple(min(255, v + 30) for v in c)
            put(176 + x, y, c)
# barra cheia: roxo com miolo claro e brilhos
for y in range(BH):
    for x in range(BW):
        t = y / (BH - 1)
        base = (int(200 - 60 * t), int(110 - 50 * t), 255 - int(40 * t))
        if x in (0, BW - 1):
            base = tuple(int(v * 0.7) for v in base)
        elif x in (4, 5):
            base = tuple(min(255, v + 35) for v in base)
        put(176 + x, 16 + y, base)
for _ in range(10):
    put(176 + rng.randint(1, BW - 2), 16 + rng.randrange(BH), (240, 220, 255))

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
print("salvo", os.path.abspath(OUT))
