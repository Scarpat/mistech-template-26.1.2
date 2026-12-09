"""Ícone da Chave de Ametista (textures/item/amethyst_wrench.png) e prévia 8x em Claude outputs/harmonia.

Desenho geométrico em 16x16: cabeça de boca aberta em cristal de ametista (facetas), haste de cobre,
cabo com tiras de couro. Contorno automático, sem ruído.
Uso: python tools/harmonia/wrench_icon.py
"""
import math
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "..")
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "mistech", "textures", "item", "amethyst_wrench.png")
PREVIEW = os.path.join(ROOT, "Claude outputs", "harmonia", "chave_ametista.png")

AME = [(246, 222, 255), (207, 160, 243), (164, 112, 222), (115, 70, 178)]  # luz -> sombra
AME_OUT = (58, 30, 92)
COP = [(252, 172, 138), (226, 124, 82), (176, 84, 50)]
COP_OUT = (74, 34, 18)
LEA = [(122, 78, 44), (84, 52, 28)]
LEA_OUT = (48, 28, 14)

N = 16
mat = [[None] * N for _ in range(N)]


def seg_dist(px, py, ax, ay, bx, by):
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
    return math.hypot(px - ax - t * dx, py - ay - t * dy), t


HC = (10.6, 5.4)  # centro da cabeça
for y in range(N):
    for x in range(N):
        cx, cy = x + 0.5, y + 0.5
        # cabeça: anel com boca aberta para cima/direita
        r = math.hypot(cx - HC[0], cy - HC[1])
        ang = math.degrees(math.atan2(-(cy - HC[1]), cx - HC[0]))  # 0 = direita, 90 = cima
        if r <= 4.35 and not (r < 1.9) and not (15 <= ang <= 75 and r > 1.0):
            mat[y][x] = ("A", r, ang)
        # haste de cobre (cabeça -> cabo)
        d, t = seg_dist(cx, cy, 8.4, 7.6, 2.0, 14.0)
        if d <= 1.15 and mat[y][x] is None:
            mat[y][x] = ("L" if 0.62 < t < 0.75 or 0.86 < t < 0.97 else "C", d, t)

img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
px = img.load()
for y in range(N):
    for x in range(N):
        m = mat[y][x]
        if m is None:
            continue
        kind = m[0]
        up = y == 0 or mat[y - 1][x] is None
        left = x == 0 or mat[y][x - 1] is None
        down = y == N - 1 or mat[y + 1][x] is None
        right = x == N - 1 or mat[y][x + 1] is None
        if kind == "A":
            facet = int((m[2] + 360) // 60) % 3  # facetas em setores
            c = AME[1 + (facet == 2)]
            if up or left:
                c = AME[0] if facet != 2 else AME[1]
            if down or right:
                c = AME[3]
        elif kind == "C":
            c = COP[1]
            if up or left:
                c = COP[0]
            if down or right:
                c = COP[2]
        else:
            c = LEA[0] if (up or left) else LEA[1]
        px[x, y] = c + (255,)
# contorno: transparente encostado (4 vizinhos) vira borda escura do material vizinho
for y in range(N):
    for x in range(N):
        if mat[y][x] is not None:
            continue
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            nx, ny = x + dx, y + dy
            if 0 <= nx < N and 0 <= ny < N and mat[ny][nx] is not None:
                k = mat[ny][nx][0]
                px[x, y] = (AME_OUT if k == "A" else COP_OUT if k == "C" else LEA_OUT) + (255,)
                break
# brilho na faceta de cima
px[9, 3] = (255, 255, 255, 255)

os.makedirs(os.path.dirname(OUT), exist_ok=True)
img.save(OUT)
os.makedirs(os.path.dirname(PREVIEW), exist_ok=True)
bg = Image.new("RGBA", (N * 8, N * 8), (139, 139, 139, 255))
bg.alpha_composite(img.resize((N * 8, N * 8), Image.NEAREST))
bg.save(PREVIEW)
print("salvo", os.path.abspath(OUT))
