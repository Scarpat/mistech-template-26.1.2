"""Gera os arquivos do Tanque Harmônico (modelos por estágio do cobre, estado que se liga com os vizinhos,
texturas do vidro e do líquido, item, receita, loot). Rodar de novo sobrescreve. Uso: python tank_assets.py"""
import json, math, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, '../../src/main/resources/')
A = RES + 'assets/mistech/'
D = RES + 'data/mistech/'
STAGES = ['', 'exposed_', 'weathered_', 'oxidized_']


def suf(k):
    return '' if k == 0 else '_s%d' % k


def save(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    json.dump(obj, open(path, 'w', encoding='utf-8'), indent=2, ensure_ascii=False)


def el(fr, to, tex, faces=('north', 'south', 'east', 'west', 'up', 'down'), **k):
    e = {'from': list(fr), 'to': list(to), 'faces': {f: {'texture': '#' + tex} for f in faces}}
    e.update(k)
    return e


def model(elements, textures, rt=None):
    m = {'parent': 'minecraft:block/block', 'textures': textures, 'elements': elements}
    if rt:
        m['render_type'] = rt
    return m


def textures():
    g = Image.new('RGBA', (16, 16), (215, 232, 240, 26))
    px = g.load()
    for y in range(16):  # um reflexo fino perto do canto, bem fraco
        px[3, y] = (240, 250, 255, 48)
    g.save(A + 'textures/block/harmonic_tank_glass.png')
    v = Image.new('RGBA', (16, 16))
    px = v.load()
    for y in range(16):
        for x in range(16):
            sw = math.sin(2 * math.pi * (x / 16 + 0.18 * math.sin(2 * math.pi * y / 16)) * 1) + 0.6 * math.sin(2 * math.pi * (y / 16 * 2 + x / 16))
            k = 0.86 + (0.14 if sw > 1.05 else 0.06 if sw > 0.6 else 0) - (0.06 if sw < -1.0 else 0)
            if ((x * 7 + y * 13) % 29) == 0:
                k = 1.0
            c = int(255 * min(1, k))
            px[x, y] = (c, c, c, 255)
    v.save(A + 'textures/block/harmonic_tank_vibe.png')
    r = Image.new('RGBA', (16, 16), (120, 58, 36, 255))
    for x in range(16):
        for y in range(16):
            if (x + y) % 5 == 0:
                r.putpixel((x, y), (150, 76, 46, 255))
    r.save(A + 'textures/block/harmonic_tank_rivet.png')


def parts(k):
    cut = 'minecraft:block/%scut_copper' % STAGES[k]
    T = {'copper': cut, 'particle': cut}
    log = {'log': 'minecraft:block/stripped_oak_log', 'log_top': 'minecraft:block/stripped_oak_log_top'}
    base = [el((0, 0, 0), (16, 1.5, 16), 'log', ('north', 'south', 'east', 'west')),
            el((0, 0, 0), (16, 1.5, 16), 'log_top', ('down',)),
            el((0, 1.5, 0), (16, 3, 16), 'copper')]
    post = [el((0, 0, 0), (2, 16, 2), 'copper')]
    R = {'rivet': 'mistech:block/harmonic_tank_rivet'}
    rim = [el((0, 14, 0), (16, 16, 2), 'copper'), el((7.5, 14.5, -0.4), (8.5, 15.5, 0), 'rivet')]
    low = [el((7.5, 1.75, -0.4), (8.5, 2.75, 0), 'rivet')]  # rebite do aro de baixo, lado norte
    disc = [el((-1, 5, 6), (0.5, 9, 10), 'flange'), el((-1.2, 6, 7), (-1, 8, 9), 'rivet', ('west',))]  # encaixe de cano, lado oeste
    lid = [el((0, 15.4, 0), (16, 15.5, 16), 'glass', ('up', 'down'))]
    strap = [el((0, 7.6, 7), (16, 8.4, 9), 'copper')]
    hub = [el((5.5, 7.3, 5.5), (10.5, 8.7, 10.5), 'copper')]
    out = {'base': model(base, T | log), 'post': model(post, T), 'rim': model(rim, T | R), 'rivet_low': model(low, T | R),
           'disc': model(disc, {'flange': 'mistech:block/%scopper_pipe_flange' % STAGES[k], 'particle': cut} | R),
           'lid': model(lid, {'glass': 'mistech:block/harmonic_tank_glass', 'particle': cut}, 'minecraft:translucent'),
           'cap_strap': model(strap, T), 'cap_hub': model(hub, T)}
    return out


def build():
    textures()
    moss = model([el((0, 16, 0), (2.5, 16.25, 1), 'moss'), el((0, 16, 1), (1, 16.25, 2), 'moss')],
                 {'moss': 'minecraft:block/moss_block', 'particle': 'minecraft:block/moss_block'})
    save(A + 'models/block/harmonic_tank_moss.json', moss)
    nub = model([el((6.8, 7.2, 6.8), (9.2, 8.8, 9.2), 'amethyst')],
                {'amethyst': 'minecraft:block/amethyst_block', 'particle': 'minecraft:block/amethyst_block'})
    save(A + 'models/block/harmonic_tank_cap_nub.json', nub)
    save(A + 'items/harmonic_tank_cap_nub.json', {'model': {'type': 'minecraft:model', 'model': 'mistech:block/harmonic_tank_cap_nub'}})
    glass = model([el((0, 0, 0.5), (16, 16, 0.6), 'glass', ('north', 'south'))],
                  {'glass': 'mistech:block/harmonic_tank_glass', 'particle': 'mistech:block/harmonic_tank_glass'}, 'minecraft:translucent')
    save(A + 'models/block/harmonic_tank_glass.json', glass)
    for k in range(4):
        for name, m in parts(k).items():
            save(A + 'models/block/harmonic_tank_%s%s.json' % (name, suf(k)), m)
            if name.startswith('cap_'):
                save(A + 'items/harmonic_tank_%s%s.json' % (name, suf(k)),
                     {'model': {'type': 'minecraft:model', 'model': 'mistech:block/harmonic_tank_%s%s' % (name, suf(k))}})
    # item: o tanque inteiro sozinho (sem vizinhos), estágio 0
    p = parts(0)
    rot = lambda e, r: rot_el(e, r)
    up = lambda es, dy: [dict(e, **{'from': [e['from'][0], e['from'][1] + dy, e['from'][2]], 'to': [e['to'][0], e['to'][1] + dy, e['to'][2]]}) for e in es]
    els = p['base']['elements'] + p['lid']['elements'] + moss['elements'] + [rot_el(e, 2) for e in moss['elements']]
    els += up(p['cap_strap']['elements'], 7.2) + up([rot_el(e, 1) for e in p['cap_strap']['elements']], 7.2) + up(p['cap_hub']['elements'], 7.3)
    els += up(nub['elements'], 8.8)
    for r in range(4):
        els += [rot_el(e, r) for e in p['post']['elements'] + p['rim']['elements'] + p['rivet_low']['elements'] + glass['elements']]
    els += p['disc']['elements'] + [rot_el(e, 2) for e in p['disc']['elements']]
    item = model(els, p['lid']['textures'] | p['base']['textures'] | p['disc']['textures'] | moss['textures'] | nub['textures']
                 | {'copper': 'minecraft:block/cut_copper', 'rivet': 'mistech:block/harmonic_tank_rivet'}, 'minecraft:translucent')
    item['display'] = {'gui': {'rotation': [30, 225, 0], 'scale': [0.58, 0.58, 0.58]}}
    save(A + 'models/block/harmonic_tank_item.json', item)
    save(A + 'items/harmonic_tank.json', {'model': {'type': 'minecraft:model', 'model': 'mistech:block/harmonic_tank_item'}})
    # estado: peças ligadas pelos vizinhos (moldura só onde o lado está exposto)
    mp = []
    side = [('north', 0), ('east', 90), ('south', 180), ('west', 270)]
    for d, y in side:
        mp.append({'when': {d: 'false'}, 'apply': {'model': 'mistech:block/harmonic_tank_glass', 'y': y}})
    corners = [(('north', 'west'), 0), (('north', 'east'), 90), (('south', 'east'), 180), (('south', 'west'), 270)]
    for k in range(4):
        s = str(k)
        mp.append({'when': {'down': 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_base' + suf(k)}})
        mp.append({'when': {'up': 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_lid' + suf(k)}})
        for (a, b), y in corners:
            mp.append({'when': {a: 'false', b: 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_post' + suf(k), 'y': y}})
        for d, y in side:
            mp.append({'when': {'up': 'false', d: 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_rim' + suf(k), 'y': y}})
            mp.append({'when': {'down': 'false', d: 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_rivet_low' + suf(k), 'y': y}})
        for d, y in (('west', 0), ('east', 180)):  # encaixes de cano só nos lados leste/oeste de fora, embaixo (como na prévia)
            mp.append({'when': {'down': 'false', d: 'false', 'stage': s}, 'apply': {'model': 'mistech:block/harmonic_tank_disc' + suf(k), 'y': y}})
    mp.append({'when': {'up': 'false', 'north': 'false', 'west': 'false'}, 'apply': {'model': 'mistech:block/harmonic_tank_moss'}})
    mp.append({'when': {'up': 'false', 'south': 'false', 'east': 'false'}, 'apply': {'model': 'mistech:block/harmonic_tank_moss', 'y': 180}})
    save(A + 'blockstates/harmonic_tank.json', {'multipart': mp})
    save(D + 'recipe/harmonic_tank.json', {
        'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': ['CGC', 'GTG', 'CLC'],
        'key': {'C': 'minecraft:cut_copper', 'G': 'minecraft:glass', 'T': 'mistech:tuned_crystal', 'L': 'minecraft:stripped_oak_log'},
        'result': {'id': 'mistech:harmonic_tank', 'count': 1}})
    save(D + 'loot_table/blocks/harmonic_tank.json', {
        'type': 'minecraft:block', 'random_sequence': 'mistech:blocks/harmonic_tank',
        'pools': [{'rolls': 1, 'bonus_rolls': 0, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
                   'entries': [{'type': 'minecraft:item', 'name': 'mistech:harmonic_tank',
                                'functions': [{'function': 'minecraft:copy_components', 'source': 'block_entity', 'include': ['mistech:tank_vibe']}]}]}]})


def rot_el(e, r):
    """Gira um elemento r*90° em volta do eixo y, no sentido do 'y' do blockstate (norte vira leste)."""
    e = json.loads(json.dumps(e))
    for _ in range(r):
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        e['from'], e['to'] = [16 - z1, y0, x0], [16 - z0, y1, x1]
        f = e['faces']
        m = {'north': 'east', 'east': 'south', 'south': 'west', 'west': 'north', 'up': 'up', 'down': 'down'}
        e['faces'] = {m[k]: v for k, v in f.items()}
    return e


if __name__ == '__main__':
    build()
    print('ok')
