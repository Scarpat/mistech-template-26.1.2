"""Afinação: gera no mod as texturas, modelos e blockstates por estágio de oxidação (0..3) e dissonância.
Fornalha-Tronco, Lamparina-Terrário (+ cristal), Portal de Sinos (estrutura) e Cobre Cantante (brilho roxo -> vermelho).
Uso: python tuning_assets.py <pasta_vanilla_extraida>"""
import json, os, shutil, sys
from PIL import Image
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

import textures as T
import tex2
import copper_stages_preview as CSP
from tuning_preview import dim, cracked, uniq_by_lum, GLOW, GLOWING, name_of

RES = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/mistech/')
TEX, MOD, ITEMS, STATES = RES + 'textures/block/', RES + 'models/block/', RES + 'items/', RES + 'blockstates/'


FLICK = [1.0, 0.92, 0.7, 0.95, 1.0, 0.78, 0.6, 0.88, 1.0, 0.97, 0.66, 0.9]  # mesmo piscar do cobre_dissonante
SHIFT = [0, 0, 3, 3, 3, 7, 7, 1, 1, 1, 1, 5]  # as faixas pulam de lugar sem ritmo certo


def flicker(img):
    """Brilho dissonante animado: faixas desiguais que pulam e brilho que pisca irregular (12 quadros)."""
    import tuning_preview as TP
    frames = img.height // 16
    n = 12 if frames == 1 else frames
    out = Image.new('RGBA', (16, 16 * n))
    for f in range(n):
        src = img.crop((0, 16 * (f % frames), 16, 16 * (f % frames) + 16))
        old = TP.BANDS
        TP.BANDS = [old[(i + SHIFT[f % 12]) % len(old)] * FLICK[f % 12] for i in range(len(old))]
        out.paste(cracked(src), (0, 16 * f))
        TP.BANDS = old
    return out


def save_anim(img, name, frametime=2):
    img.save(TEX + name + '.png')
    open(TEX + name + '.png.mcmeta', 'w').write('{"animation": {"frametime": %d, "interpolate": false}}' % frametime + chr(10))
    return 'mistech:block/' + name


def suffix(k, d):
    return '_s%d%s' % (k, '_d' if d else '')


def save_tex(img, name, src_name=None):
    img.save(TEX + name + '.png')
    if src_name and os.path.exists(TEX + src_name + '.png.mcmeta'):
        shutil.copy(TEX + src_name + '.png.mcmeta', TEX + name + '.png.mcmeta')
    return 'mistech:block/' + name


def textures_for(k, d):
    """Troca de textura do estágio k (dissonante d): cobre do estágio, brilho apagando, e vermelho falhando se d."""
    pre = T.STAGES[k]
    cut_pal = T.palette(pre + 'cut_copper')
    swap = {}

    def conv(t):
        if t.startswith('#'):
            return t
        if t in swap:
            return swap[t]
        n = name_of(t)
        r = t
        if n == 'copper_pipe_flange' and k:
            r = 'mistech:block/' + pre + n
        elif n == 'cut_copper' and k:
            r = 'minecraft:block/' + pre + n
        elif n == 'rune_furnace_plate' and k:
            im = Image.open(TEX + n + '.png').convert('RGBA')
            r = save_tex(T.recolor(im, uniq_by_lum(im), cut_pal), pre + n)
        elif n in GLOWING and (k or d):
            im = dim(Image.open(TEX + n + '.png').convert('RGBA'), GLOW[k])
            r = save_anim(flicker(im), n + suffix(k, d)) if d else save_tex(im, n + suffix(k, d), n)
        elif n == 'copper_pipe_flow' and d:  # visor do portal
            r = save_anim(flicker(Image.open(TEX + n + '.png').convert('RGBA')), n + '_d', 1)
        swap[t] = r
        return r
    return conv


def variant_model(src, k, d):
    """Copia o modelo src trocando só as texturas. Estágio 0 afinado = o próprio modelo aprovado."""
    if k == 0 and not d:
        return 'mistech:block/' + src
    m = json.load(open(MOD + src + '.json'))
    conv = textures_for(k, d)
    m['textures'] = {key: conv(v) for key, v in m['textures'].items()}
    name = src + suffix(k, d)
    json.dump(m, open(MOD + name + '.json', 'w'), indent=2)
    return 'mistech:block/' + name


def item_def(model):
    name = model.split('/')[-1]
    json.dump({'model': {'type': 'minecraft:model', 'model': model}}, open(ITEMS + name + '.json', 'w'), indent=2)


def b(v):
    return str(v).lower()


def furnace():
    json.dump({'textures': {'particle': 'minecraft:block/oak_log'}}, open(MOD + 'stump_furnace_hidden.json', 'w'), indent=2)
    variants = {}
    for k in range(4):
        for d in (False, True):
            m = {base: variant_model(base, k, d) for base in ('stump_furnace', 'stump_furnace_rune', 'stump_furnace_rune_lit')}
            if d:
                for v in m.values():
                    item_def(v)
            for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
                for lit in (False, True):
                    for rune in (False, True):
                        model = m['stump_furnace_rune_lit' if rune and lit else 'stump_furnace_rune' if rune else 'stump_furnace']
                        if d:  # dissonante: o renderer desenha a fornalha tremendo; o bloco fica só com a partícula
                            model = 'mistech:block/stump_furnace_hidden'
                        for waxed in (False, True):
                            key = 'dissonant=%s,facing=%s,lit=%s,rune=%s,stage=%d,waxed=%s' % (b(d), facing, b(lit), b(rune), k, b(waxed))
                            variants[key] = {'model': model, 'y': y} if y else {'model': model}
    json.dump({'variants': variants}, open(STATES + 'stump_furnace.json', 'w'), indent=2)


def lantern():
    variants = {}
    for k in range(4):
        model = variant_model('vibe_lantern', k, False)  # a redoma só muda o cobre; a dissonância fica no cristal
        for d in (False, True):
            item_def(variant_model('vibe_lantern_crystal', k, d))
            for c in range(5):
                for waxed in (False, True):
                    variants['charge=%d,dissonant=%s,stage=%d,waxed=%s' % (c, b(d), k, b(waxed))] = {'model': model}
    json.dump({'variants': variants}, open(STATES + 'vibe_lantern.json', 'w'), indent=2)


def portal():
    for k in range(4):
        for d in (False, True):
            item_def(variant_model('bell_portal_frame', k, d))


def singing_copper():
    tmpl = json.load(open(MOD + 'singing_copper_0.json'))
    for k, s in enumerate(T.STAGES):
        frames = CSP.glow_frames(CSP.ramp(k / 3), bad=(k == 3))  # oxidado: vermelho, onda irregular
        tex2.strip(frames).save(TEX + 'singing_copper_glow_%d.png' % k)
        tex2.mcmeta(TEX + 'singing_copper_glow_%d.png' % k, 2, True)
        m = json.loads(json.dumps(tmpl))
        m['textures']['t0'] = 'mistech:block/' + s + 'singing_copper'
        m['textures']['t1'] = 'mistech:block/singing_copper_glow_%d' % k
        m['textures']['particle'] = 'minecraft:block/' + s + 'cut_copper'
        json.dump(m, open(MOD + 'singing_copper_%d.json' % k, 'w'), indent=2)


if __name__ == '__main__':
    furnace()
    lantern()
    portal()
    singing_copper()
    print('ok')
