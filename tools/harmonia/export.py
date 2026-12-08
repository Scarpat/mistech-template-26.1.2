"""Exporta os modelos aprovados da Harmonia para o jogo (models/block, models/item, blockstates, items, texturas extras)."""
import json, math, os, copy
from PIL import Image
import iso, textures as T, tex2, tex3
from models import extra_textures
import models2, models5, models7
from models2 import C, RIM, FLOW, SIDES

A = os.path.join(os.path.dirname(__file__), '../../src/main/resources/assets/mistech/')
MB, MI, BS, IT, TB, TI = A + 'models/block/', A + 'models/item/', A + 'blockstates/', A + 'items/', A + 'textures/block/', A + 'textures/item/'

TINTED = {}

def real_tex(name):
    """Converte nomes da prévia em ids de textura do jogo (folhagem cinza vira textura pintada nossa)."""
    if name.endswith('@g'):
        base = name[:-2]
        short = 'tinted_' + base.split('/')[-1]
        if short not in TINTED:
            iso.tex(name).save(TB + short + '.png')
            TINTED[short] = True
        return 'mistech:block/' + short
    return name

def norm(a, b):
    lo, hi = min(a, b), max(a, b)
    span = hi - lo
    if span >= 16:
        return (0, 16) if a <= b else (16, 0)
    k = math.floor(lo / 16) * 16
    lo2, hi2 = lo - k, hi - k
    if hi2 > 16:
        lo2, hi2 = 16 - span, 16
    return (lo2, hi2) if a <= b else (hi2, lo2)

def face_uv(e, f):
    u0, v0, u1, v1 = e['uv'].get(f, iso.auto_uv(e, f))
    u0, u1 = norm(u0, u1)
    v0, v1 = norm(v0, v1)
    return [round(u0, 3), round(v0, 3), round(u1, 3), round(v1, 3)]

def to_model(elems, transform=None, render_type=None, particle=None, extra=None):
    texs = {}
    out = []
    for e in elems:
        e = copy.deepcopy(e)
        fr, to = list(e['from']), list(e['to'])
        rot = e['rot']
        if transform:
            fr, to = transform(fr), transform(to)
            if rot:
                rot = (rot[0], rot[1], transform(list(rot[2])))
        je = {'from': [round(v, 4) for v in fr], 'to': [round(v, 4) for v in to], 'faces': {}}
        if not e['shade']:
            je['shade'] = False
        if e.get('emissive'):
            je['light_emission'] = 15
        if rot:
            je['rotation'] = {'angle': rot[1], 'axis': rot[0], 'origin': [round(v, 4) for v in rot[2]]}
        for f in e['faces']:
            t = real_tex(e['tex'][f])
            key = texs.setdefault(t, 't%d' % len(texs))
            fd = {'texture': '#' + key, 'uv': face_uv(e, f)}
            if e['frot'].get(f):
                fd['rotation'] = e['frot'][f]
            if f in e.get('cull', []):
                fd['cullface'] = f
            je['faces'][f] = fd
        out.append(je)
    m = {'parent': 'minecraft:block/block', 'textures': {v: k for k, v in texs.items()}, 'elements': out}
    m['textures']['particle'] = particle or next(iter(texs), 'minecraft:block/cut_copper')
    if render_type:
        m['render_type'] = render_type
    if extra:
        m.update(extra)
    return m

def save(path, data):
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=2)

def item_def(model, gui=None):
    if gui is None:
        return {'model': {'type': 'minecraft:model', 'model': model}}
    return {'model': {'type': 'minecraft:select', 'property': 'minecraft:display_context',
                      'cases': [{'when': ['gui', 'ground', 'fixed'], 'model': {'type': 'minecraft:model', 'model': gui}}],
                      'fallback': {'type': 'minecraft:model', 'model': model}}}

def gen_item(name):
    save(MI + name + '.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mistech:item/' + name}})

# ------------------------------------------------------------------ Cobre Cantante
def singing_copper():
    for i, s in enumerate(T.STAGES):
        base = iso.box((0, 0, 0), (16, 16, 16), C + s + 'singing_copper', cull=list(SIDES) + ['up', 'down'])
        glow = iso.box((-0.01, -0.01, -0.01), (16.01, 16.01, 16.01), C + 'singing_copper_glow', emissive=True, shade=False)
        elems = [base] if i == 3 else [base, glow]  # oxidado: desafinou, a luz apaga
        save(MB + 'singing_copper_%d.json' % i, to_model(elems, render_type='minecraft:translucent', particle='minecraft:block/' + s + 'cut_copper'))
    variants = {}
    for i in range(4):
        for w in ('false', 'true'):
            variants['stage=%d,waxed=%s' % (i, w)] = {'model': 'mistech:block/singing_copper_%d' % i}
    save(BS + 'singing_copper.json', {'variants': variants})
    save(IT + 'singing_copper.json', item_def('mistech:block/singing_copper_0'))

# ------------------------------------------------------------------ Cano
def pipes():
    from models3 import pipe_straight
    import flowfix
    idle = Image.open(TB + 'copper_pipe_flow.png').convert('RGBA').crop((0, 0, 16, 16))
    px = idle.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            if a:
                px[x, y] = (r // 3, g // 3, b // 3, a)
    idle.save(TB + 'copper_pipe_flow_idle.png')
    for axis in 'xyz':
        for flowing in (True, False):
            el = pipe_straight(axis)
            for e in el:
                if FLOW in e['tex'].values():
                    flowfix.align(e, axis)
                    if not flowing:
                        e['tex'] = {f: C + 'copper_pipe_flow_idle' for f in e['tex']}
                        e['emissive'] = False
            save(MB + 'copper_pipe_straight_%s%s.json' % (axis, '' if flowing else '_idle'), to_model(el, render_type='minecraft:translucent', particle='minecraft:block/cut_copper'))
    save(MB + 'copper_pipe_core.json', to_model(models2.pipe_core(), particle='minecraft:block/cut_copper'))
    for d in ['north', 'south', 'east', 'west', 'up', 'down']:
        save(MB + 'copper_pipe_arm_%s.json' % d, to_model(models2.pipe_arm(d), particle='minecraft:block/cut_copper'))
    parts = []
    dirs = ['north', 'south', 'east', 'west', 'up', 'down']
    straight = {'x': ('east', 'west'), 'y': ('up', 'down'), 'z': ('north', 'south')}
    for axis, (a, b) in straight.items():
        for flowing in ('true', 'false'):
            cond = {d: ('true' if d in (a, b) else 'false') for d in dirs}
            cond['flowing'] = flowing
            parts.append({'when': cond, 'apply': {'model': 'mistech:block/copper_pipe_straight_%s%s' % (axis, '' if flowing == 'true' else '_idle')}})
    # não-reto: núcleo + braços
    notstraight = {'OR': [{d: ('true' if d in (a, b) else 'false') for d in dirs} for (a, b) in straight.values()]}
    core_when = {'OR': []}
    # o núcleo aparece quando NÃO é reto; multipart não tem NOT, então usamos a propriedade 'straight' calculada no Java
    parts = [p for p in parts]
    for axis in 'xyz':
        for flowing in ('true', 'false'):
            parts_ = None
    parts = []
    for axis in 'xyz':
        for flowing in ('true', 'false'):
            parts.append({'when': {'straight': axis, 'flowing': flowing},
                          'apply': {'model': 'mistech:block/copper_pipe_straight_%s%s' % (axis, '' if flowing == 'true' else '_idle')}})
    parts.append({'when': {'straight': 'none'}, 'apply': {'model': 'mistech:block/copper_pipe_core'}})
    for d in dirs:
        parts.append({'when': {'straight': 'none', d: 'true'}, 'apply': {'model': 'mistech:block/copper_pipe_arm_%s' % d}})
    save(BS + 'copper_pipe.json', {'multipart': parts})
    save(IT + 'copper_pipe.json', item_def('mistech:block/copper_pipe_straight_x'))

# ------------------------------------------------------------------ Fornalha-Tronco
def furnace():
    full = models5.furnace()
    def variant(lit, rune):
        out = []
        for e in full:
            e = copy.deepcopy(e)
            ts = set(e['tex'].values())
            if C + 'rune_furnace_plate_glow' in ts and not rune:
                continue
            if C + 'rune_furnace_ember' in ts and e.get('emissive') and not lit:
                e['tex'] = {f: 'minecraft:block/blackstone' if t == C + 'rune_furnace_ember' else t for f, t in e['tex'].items()}
                e['emissive'] = False
            if C + 'rune_furnace_plate_glow' in ts and not lit:
                e['emissive'] = False
            out.append(e)
        return out
    for lit in (False, True):
        for rune in (False, True):
            if lit and not rune:
                continue
            name = 'stump_furnace' + ('_rune' if rune else '') + ('_lit' if lit else '')
            save(MB + name + '.json', to_model(variant(lit, rune), render_type='minecraft:cutout', particle='minecraft:block/oak_log'))
    variants = {}
    for facing, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for lit in ('false', 'true'):
            for rune in ('false', 'true'):
                name = 'stump_furnace' + ('_rune' if rune == 'true' else '') + ('_lit' if lit == 'true' and rune == 'true' else '')
                v = {'model': 'mistech:block/' + name}
                if y:
                    v['y'] = y
                variants['facing=%s,lit=%s,rune=%s' % (facing, lit, rune)] = v
    save(BS + 'stump_furnace.json', {'variants': variants})
    save(IT + 'stump_furnace.json', item_def('mistech:block/stump_furnace_rune'))

# ------------------------------------------------------------------ Lamparina-Terrário
def lantern():
    full = models5.lantern()
    body = [e for e in full if 'mistech:block/vibe_crystal' not in e['tex'].values()]
    crystal = [e for e in full if 'mistech:block/vibe_crystal' in e['tex'].values()]
    save(MB + 'vibe_lantern.json', to_model(body, render_type='minecraft:translucent', particle='minecraft:block/cut_copper'))
    save(MB + 'vibe_lantern_crystal.json', to_model(crystal, particle='mistech:block/vibe_crystal'))
    save(BS + 'vibe_lantern.json', {'variants': {'charge=%d' % i: {'model': 'mistech:block/vibe_lantern'} for i in range(5)}})
    save(IT + 'vibe_lantern.json', item_def('mistech:block/vibe_lantern'))
    save(IT + 'vibe_lantern_crystal.json', item_def('mistech:block/vibe_lantern_crystal'))

# ------------------------------------------------------------------ Portal de Sinos
def portal():
    full = models7.portal()
    hang = [e for e in full if e['tex'].get('north') in (models7.CR, 'minecraft:block/white_wool') or
            (e['tex'].get('north') == RIM and e['from'][1] > 30 and e['to'][0] - e['from'][0] < 1 and e['to'][2] - e['from'][2] < 1)]
    frame = [e for e in full if e not in hang]
    # metade do tamanho, deslocado +8 em x (o portal ocupa os blocos x 0 e 1 a partir do controlador)
    half = lambda p: [(p[0] + 8) / 2, p[1] / 2, p[2] / 2]
    save(MB + 'bell_portal_frame.json', to_model(frame, transform=half, render_type='minecraft:cutout', particle='minecraft:block/oak_log'))
    save(IT + 'bell_portal_frame.json', item_def('mistech:block/bell_portal_frame'))
    # cada cristal pendurado: modelo com o ponto de pendurar em (8, 16, 8)
    chimes = []
    for i, (x, s, ln) in enumerate(((0.5, 3, 5), (2.5, 6, 6), (4.5, 4, 7), (7.5, 8, 6), (10.5, 5, 7), (12.5, 7, 5), (14.5, 3.5, 6))):
        els = models7.hanging(7.5, 7.5, 16, s, ln)
        save(MB + 'bell_portal_chime_%d.json' % i, to_model(els, particle='mistech:block/vibe_crystal'))
        save(IT + 'bell_portal_chime_%d.json' % i, item_def('mistech:block/bell_portal_chime_%d' % i))
        chimes.append((x + 8, 44, 7.5 + 0.5))
    save(BS + 'bell_portal.json', {'variants': {'': {'model': 'minecraft:block/air'}}})
    save(IT + 'bell_portal.json', item_def('mistech:block/bell_portal_frame', 'mistech:item/bell_portal'))
    return chimes

def icons():
    """Ícone 2D do Portal de Sinos (16x16), desenhado pixel a pixel no estilo dos outros itens."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    p = im.load()
    log = T.palette('oak_log')
    cu = T.palette('cut_copper')
    beam = T.palette('stripped_oak_log')
    for y in range(3, 15):
        for x in (2, 3, 12, 13):
            p[x, y] = log[2 + (x + y) % 3]
        p[1 if y % 4 else 1, y] = (0, 0, 0, 0)
    for y in (5, 8, 11):
        for x in (1, 2, 3, 4):
            p[x, y] = cu[-2]
        for x in (11, 12, 13, 14):
            p[x, y + 1] = cu[-2]
    for x in range(0, 16):
        p[x, 1] = beam[-2]
        p[x, 2] = beam[2]
    for x in range(3, 13):
        p[x, 3] = tex2.vibe(0.8)
    for x, ln in ((5, 4), (7, 6), (9, 5), (10, 3)):
        p[x, 4] = (220, 220, 230, 255)
        for y in range(5, 5 + ln):
            p[x, y] = tex2.vibe(0.55 + 0.1 * (y % 2))
        p[x, 5 + ln] = tex2.vibe(0.9)
    for x in range(1, 15):
        p[x, 15] = T.palette('mossy_cobblestone')[3 + x % 3]
    im.save(TI + 'bell_portal.png')
    save(MI + 'bell_portal.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'mistech:item/bell_portal'}})

if __name__ == '__main__':
    extra_textures()
    tex2.save_all()
    tex3.save_all()
    iso._cache.clear()
    singing_copper()
    pipes()
    furnace()
    lantern()
    print('chimes', portal())
    icons()
    print('ok')
