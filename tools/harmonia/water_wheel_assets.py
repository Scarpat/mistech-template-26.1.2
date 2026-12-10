"""Roda d'Água Cantante e Mancal de Cobre: gera no mod os modelos a partir da prévia aprovada (machines2_preview).
Roda: parte de madeira e parte de cobre (por estágio de oxidação, via tuning_assets), sininho separado (o renderer
pendura na vertical) e o modelo do inventário. Mancal: pilar de pedra musgosa com o anel de cobre e o eixo.
Uso: python water_wheel_assets.py <pasta_vanilla_extraida>"""
import json, os, sys
import iso

if __name__ == '__main__':
    iso.VAN = os.path.join(sys.argv[1], 'assets/minecraft/textures/')

import machines2_preview as M
import tuning_assets as TA
from models4 import bx, B, CUT
from models2 import RIM

RES = TA.RES
COPPER = {CUT, RIM}


def fix_uv(e):
    """UV explícito e dentro de 0..16 (a roda passa dos limites do bloco; UV automático cairia fora da textura)."""
    for f in e['faces']:
        if f in e['uv']:
            continue
        u0, v0, u1, v1 = iso.auto_uv(e, f)
        u0, u1 = sorted((u0, u1))
        v0, v1 = sorted((v0, v1))
        du, dv = (u0 // 16) * 16, (v0 // 16) * 16
        u0, u1, v0, v1 = u0 - du, min(16, u1 - du), v0 - dv, min(16, v1 - dv)
        e['uv'][f] = tuple(round(x, 3) for x in (u0, v0, u1, v1))
    return e


def wheel_parts():
    """Roda centrada no bloco (eixo em z, de 0 a 16). Os sininhos (barbante e tubo) saem: o renderer pendura."""
    els = []
    for e in M.wheel(0):
        t = set(e['tex'].values())
        if t & {B + 'white_wool', B + 'amethyst_block'}:
            continue
        if e['from'][2] == -7:  # eixo da prévia, mais comprido: aqui é só o bloco
            e = bx((M.CX - 2, M.CY - 2, 0), (M.CX + 2, M.CY + 2, 16), B + 'stripped_spruce_log')
        e = dict(e, tex={f: (CUT if v == B + 'copper_block' else v) for f, v in e['tex'].items()}, uv=dict(e['uv']))
        els.append(e)
    els = M.shift(els, dx=8 - M.CX, dy=8 - M.CY)
    wood = [fix_uv(e) for e in els if not set(e['tex'].values()) <= COPPER]
    copper = [fix_uv(e) for e in els if set(e['tex'].values()) <= COPPER]
    return wood, copper


def tex_map(elems, part):
    names = sorted({t for e in elems for t in e['tex'].values()})
    m = {'t%d' % i: n for i, n in enumerate(names)}
    m['particle'] = part
    return m


def save(name, elems, part, extra=None):
    m = iso.to_json(elems, tex_map(elems, part), parent='minecraft:block/block', extra=extra)
    json.dump(m, open(TA.MOD + name + '.json', 'w'), indent=1)
    return 'mistech:block/' + name


GUI = {'display': {'gui': {'rotation': [30, 225, 0], 'scale': [0.21, 0.21, 0.21]},
                   'ground': {'scale': [0.12, 0.12, 0.12]},
                   'fixed': {'scale': [0.3, 0.3, 0.3]},
                   'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [0.15, 0.15, 0.15]},
                   'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [0.12, 0.12, 0.12]}}}


def wheel():
    wood, copper = wheel_parts()
    TA.item_def(save('water_wheel_wood', wood, B + 'spruce_planks'))
    save('water_wheel_copper', copper, CUT)
    for k in range(4):
        TA.item_def(TA.variant_model('water_wheel_copper', k, False))
    # sininho: barbante e tubo de ametista pendurados do ponto (8,16,8)
    chime = [bx((7.85, 14.4, 7.85), (8.15, 16, 8.15), B + 'white_wool'), bx((7.4, 10.4, 7.4), (8.6, 14.4, 8.6), B + 'amethyst_block')]
    TA.item_def(save('water_wheel_chime', [fix_uv(e) for e in chime], B + 'amethyst_block'))
    save('water_wheel_item', wood + copper, B + 'spruce_planks', GUI)
    json.dump({'model': {'type': 'minecraft:model', 'model': 'mistech:block/water_wheel_item'}},
              open(TA.ITEMS + 'water_wheel.json', 'w'), indent=2)
    json.dump({'variants': {'': {'model': 'mistech:block/water_wheel_hidden'}}}, open(TA.STATES + 'water_wheel.json', 'w'), indent=2)
    json.dump({'textures': {'particle': 'minecraft:block/spruce_planks'}, 'elements': []},
              open(TA.MOD + 'water_wheel_hidden.json', 'w'), indent=2)


def bearing():
    """Mancal (eixo em z): base de pedra musgosa, musgo, toco de tronco, anel de cobre e o eixo passando."""
    log = {**{f: B + 'oak_log' for f in ('north', 'south', 'east', 'west')}, 'up': B + 'oak_log_top', 'down': B + 'oak_log_top'}
    els = [bx((3.5, 0, 4.5), (12.5, 3, 11.5), B + 'mossy_cobblestone'), bx((3, 3, 4), (13, 4, 12), B + 'moss_block'),
           bx((6, 4, 6), (10, 5.5, 10), log), bx((5, 5, 5), (11, 11, 11), RIM),
           bx((6, 6, 0), (10, 10, 16), B + 'stripped_spruce_log')]
    for e in els:
        e['cull'] = ['down'] if e['from'][1] == 0 else []
    name = save('wheel_bearing', [fix_uv(e) for e in els], B + 'mossy_cobblestone')
    json.dump({'variants': {'axis=z': {'model': name}, 'axis=x': {'model': name, 'y': 90}}}, open(TA.STATES + 'wheel_bearing.json', 'w'), indent=2)
    TA.item_def(name)


if __name__ == '__main__':
    wheel()
    bearing()
    print('ok')
