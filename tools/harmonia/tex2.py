"""Texturas da Harmonia, versão 2 (depois do feedback de 08/12)."""
import math, os
from PIL import Image
import iso, textures as T

OUT = T.OUT
V = T.V
STAGES = T.STAGES
FRAMES = 40

def stage_pal(s):
    return T.palette(s + 'copper' if s else 'copper_block')

# roxo da Vibe: do escuro ao branco-rosado
VIBE = [(38, 16, 70), (64, 28, 118), (98, 46, 170), (136, 72, 214), (176, 112, 240), (214, 164, 255), (246, 222, 255)]

def vibe(t, a=255):
    t = max(0.0, min(1.0, t))
    f = t * (len(VIBE) - 1)
    i = int(f)
    j = min(len(VIBE) - 1, i + 1)
    k = f - i
    c = tuple(int(VIBE[i][n] + (VIBE[j][n] - VIBE[i][n]) * k) for n in range(3))
    return c + (a,)

# ---------- Cobre Cantante: cobre cortado + luz roxa nas frestas, saindo do centro ----------
def singing_base(stage=''):
    """Cobre cortado do estágio, com as frestas um pouco mais fundas (a luz sai delas)."""
    name = (stage + 'cut_copper')
    im = V(name)
    p = im.load()
    pal = T.palette(name)
    for i in range(16):
        for (x, y) in ((i, 7), (i, 15), (7, i), (15, i)):
            p[x, y] = pal[0]
    return im

def seam_dist(x, y):
    """Distância do cruzamento central (7,7) pela cruz do meio. As frestas da borda (x/y = 15)
    acendem juntas quando a luz chega nelas (distância 8). None = não é fresta."""
    if x == 7 or y == 7:
        return abs(x - 7) + abs(y - 7)
    if y == 15:  # borda de baixo: sai de (7,15) para os dois lados
        return 8 + min(abs(x - 7), 16 - abs(x - 7))
    if x == 15:
        return 8 + min(abs(y - 7), 16 - abs(y - 7))
    return None

def singing_glow_frames():
    """Overlay animado: a luz nasce no centro e corre pelas frestas até as bordas; depois uma segunda onda,
    também do centro para fora, vai apagando tudo com suavidade (sem corte seco)."""
    frames = []
    maxd = 17.0
    for f in range(FRAMES):
        front = f / (FRAMES * 0.6) * maxd            # onda que acende
        fade = (f - FRAMES * 0.42) / (FRAMES * 0.58) * (maxd + 8)  # onda que apaga, vem atrás
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        p = im.load()
        for y in range(16):
            for x in range(16):
                d = seam_dist(x, y)
                if d is None or d > front:
                    continue
                behind = front - d
                t = max(0.45, 1.0 - behind / 9.0)
                # apagar: rampa suave de 8 px atrás da onda de apagar
                k = (fade - d) / 8.0
                if k > 0:
                    k = min(1.0, k)
                    t *= 0.5 + 0.5 * math.cos(k * math.pi)  # cosseno: começa e termina devagar
                if t > 0.02:
                    p[x, y] = vibe(0.25 + 0.75 * t, int(255 * t ** 0.7))
        src = im.copy().load()
        for y in range(16):
            for x in range(16):
                if src[x, y][3]:
                    continue
                best = max(src[(x + dx) % 16, (y + dy) % 16][3] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if best > 20:
                    p[x, y] = vibe(0.5, int(best * 0.42))
        frames.append(im)
    return frames

# ---------- Cano ----------
def tube_shading():
    """Fator de luz por linha (6 linhas do tubo) para parecer redondo: brilho em cima, sombra embaixo."""
    return [0.70, 1.18, 1.10, 0.98, 0.86, 0.66]

def shade(c, k):
    return tuple(max(0, min(255, int(c[n] * k))) for n in range(3)) + (255,)

def pipe_body(stage=''):
    """Tubo de cobre (linhas 5..10), com textura de cobre de verdade e luz de cilindro; anéis nas pontas."""
    src = V(stage + 'copper' if stage else 'copper_block').load()
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    p = im.load()
    sh = tube_shading()
    pal = stage_pal(stage)
    for x in range(16):
        for r in range(6):
            c = src[x, (r * 3 + x // 4) % 16]
            p[x, 5 + r] = shade(c, sh[r])
    for x in (0, 15):  # anel escuro nas juntas
        for r in range(6):
            p[x, 5 + r] = shade(pal[1], sh[r] * 0.9)
    # tampa (linhas 0..4 e 11..15): chapa com rebite, usada em pontas soltas
    for y in list(range(0, 5)) + list(range(11, 16)):
        for x in range(16):
            p[x, y] = src[x, y]
    return im

def pipe_window_frames(stage=''):
    """Fluxo da Vibe dentro do vidro, disforme como fogo: duas camadas de ondas que andam em velocidades
    diferentes e se somam em línguas de luz. As linhas de borda (6 e 9) são iguais entre si, assim as
    arestas entre faces vizinhas casam."""
    frames = []
    n = 48
    for f in range(n):
        im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        p = im.load()
        a = 2 * math.pi * f / n
        for x in range(16):
            for r in range(4):
                core = 1.0 if r in (1, 2) else 0.72  # meio mais quente, bordas iguais entre si
                k = 2 * math.pi * x / 16
                w1 = math.sin(k * 2 - a * 2 + (0.6 if r in (1, 2) else 0.0))          # 2 línguas por bloco
                w2 = math.sin(k * 3 - a * 3 + 1.7 + (0.9 if r in (1, 2) else 0.0))    # tremor mais rápido
                w3 = math.sin(k * 1 - a * 1 + 0.4)
                v = 0.5 + 0.28 * w1 + 0.16 * w2 + 0.12 * w3
                v = max(0.0, min(1.0, (v - 0.18) / 0.82)) ** 1.6 * core
                p[x, 6 + r] = vibe(0.12 + 0.88 * v)
        frames.append(im)
    return frames

def strip(frames):
    out = Image.new('RGBA', (16, 16 * len(frames)))
    for i, f in enumerate(frames):
        out.paste(f, (0, 16 * i))
    return out

def mcmeta(path, frametime=2, interpolate=True):
    open(path + '.mcmeta', 'w').write('{"animation": {"frametime": %d, "interpolate": %s}}\n' % (frametime, 'true' if interpolate else 'false'))

def pipe_rim(stage=''):
    """Flange/aro: cobre cortado com bisel claro em cima/esquerda, sombra embaixo/direita e parafusos."""
    name = stage + 'cut_copper'
    im = V(name)
    p = im.load()
    pal = T.palette(name)
    for i in range(16):
        p[i, 0] = pal[-1]
        p[0, i] = pal[-2]
        p[i, 15] = pal[0]
        p[15, i] = pal[0]
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        p[x, y] = pal[-1]
        p[x + 1, y] = pal[-2]
        p[x, y + 1] = pal[-2]
        p[x + 1, y + 1] = pal[0]
    return im

def pipe_glass():
    """Vidro em volta do fluxo: borda clara, miolo quase transparente, um reflexo na diagonal."""
    im = Image.new('RGBA', (16, 16), (210, 225, 240, 40))
    p = im.load()
    for i in range(16):
        p[i, 0] = p[i, 15] = (235, 245, 255, 150)
        p[0, i] = p[15, i] = (235, 245, 255, 150)
    for k in range(5):
        p[3 + k, 2 + k] = (255, 255, 255, 120)
        p[4 + k, 2 + k] = (255, 255, 255, 70)
    p[11, 10] = p[12, 11] = (255, 255, 255, 100)
    return im

def save_all():
    for s in STAGES:
        singing_base(s).save(OUT + s + 'singing_copper.png')
        pipe_body(s).save(OUT + s + 'copper_pipe_body.png')
        pipe_rim(s).save(OUT + s + 'copper_pipe_flange.png')
    strip(singing_glow_frames()).save(OUT + 'singing_copper_glow.png')
    mcmeta(OUT + 'singing_copper_glow.png', 2, True)
    strip(pipe_window_frames()).save(OUT + 'copper_pipe_flow.png')
    mcmeta(OUT + 'copper_pipe_flow.png', 1, True)
    pipe_glass().save(OUT + 'copper_pipe_glass.png')

if __name__ == '__main__':
    save_all()
    print('ok')
