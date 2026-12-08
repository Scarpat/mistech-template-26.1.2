"""Gera os modelos e o blockstate da Espiral de Ervas (bloco mistech:herb_spiral).

9 partes (0..7 = canteiros do anel, 8 = centro com a Pedra-Mae) x 5 pedras (a textura vanilla da pedra que o
jogador colocou). Rodar da raiz do repo:  python tools/herb_spiral_models.py

A geometria espelha HerbSpiralBlock.java (RING, HEIGHTS, place()): mude os dois juntos.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "mistech")
STONES = ["cobblestone", "mossy_cobblestone", "stone_bricks", "mossy_stone_bricks", "cracked_stone_bricks"]
RING = [(1, 1), (0, 1), (-1, 1), (-1, 0), (-1, -1), (0, -1), (1, -1), (1, 0)]
HEIGHTS = [2, 4, 6, 8, 10, 12, 14, 16]  # altura da terra de cada canteiro (px)
PILLAR = 18  # altura do pilar do centro; a Pedra-Mae fica em cima
WALL = 2  # o murinho sobe 2 px acima da terra
DIRT = 2  # espessura da camada de terra


def place(part, x, z):
    """Leva um ponto do canteiro "canonico" (lado de fora em +x/+z) para a orientacao do canteiro."""
    dx, dz = RING[part]
    if dx and dz:
        return (x if dx > 0 else 16 - x, z if dz > 0 else 16 - z)
    if dz:
        return (x, z if dz > 0 else 16 - z)
    return (z if dx > 0 else 16 - z, x)


def box(part, x1, z1, x2, z2):
    ax, az = place(part, x1, z1)
    bx, bz = place(part, x2, z2)
    return min(ax, bx), min(az, bz), max(ax, bx), max(az, bz)


def cuboid(fx, fy, fz, tx, ty, tz, side, top, skip=()):
    """Um elemento com uv recortado da propria posicao (como o vanilla faz sozinho), sem passar de 16."""
    sh = max(0, ty - 16)  # pecas acima de 16 usam a faixa de cima da textura
    v1, v2 = 16 - (ty - sh), 16 - (fy - sh)
    faces = {
        "north": {"uv": [16 - tx, v1, 16 - fx, v2], "texture": side},
        "south": {"uv": [fx, v1, tx, v2], "texture": side},
        "west": {"uv": [fz, v1, tz, v2], "texture": side},
        "east": {"uv": [16 - tz, v1, 16 - fz, v2], "texture": side},
        "up": {"uv": [fx, fz, tx, tz], "texture": top},
        "down": {"uv": [fx, 16 - tz, tx, 16 - fz], "texture": side},
    }
    if fy == 0:
        faces["down"]["cullface"] = "down"
    for f in skip:
        faces.pop(f)
    return {"from": [fx, fy, fz], "to": [tx, ty, tz], "faces": faces}


def ring_model(part, stone):
    h = HEIGHTS[part]
    corner = RING[part][0] != 0 and RING[part][1] != 0
    # chao do canteiro canonico: retangulos (x1, z1, x2, z2); o canto de fora sai em 2 degraus nos cantos
    if corner:
        floor = [(0, 0, 12, 16), (12, 0, 14, 14), (14, 0, 16, 12)]
        walls = [(0, 14, 12, 16), (12, 12, 14, 14), (14, 0, 16, 12)]
        soil = [(0, 0, 12, 14), (12, 0, 14, 12)]
    else:
        floor = [(0, 0, 16, 16)]
        walls = [(0, 14, 16, 16)]
        soil = [(0, 0, 16, 14)]
    els = []
    base = h - DIRT
    for r in floor:
        x1, z1, x2, z2 = box(part, *r)
        if base > 0:
            els.append(cuboid(x1, 0, z1, x2, base, z2, "#stone", "#stone", skip=("up",)))
    for r in soil:
        x1, z1, x2, z2 = box(part, *r)
        els.append(cuboid(x1, base, z1, x2, h, z2, "#dirt", "#farmland", skip=("down",) if base > 0 else ()))
    for r in walls:
        x1, z1, x2, z2 = box(part, *r)
        els.append(cuboid(x1, base, z1, x2, h + WALL, z2, "#stone", "#stone", skip=("down",) if base > 0 else ()))
    return {
        "parent": "minecraft:block/block",
        "textures": {"particle": "#stone", "stone": "minecraft:block/" + stone,
                     "dirt": "minecraft:block/dirt", "farmland": "minecraft:block/farmland_moist"},
        "elements": els,
    }


def center_model(stone):
    with open(os.path.join(ROOT, "models", "block", "mother_stone.json"), encoding="utf-8") as f:
        mother = json.load(f)
    els = [cuboid(0, 0, 0, 16, 16, 16, "#stone", "#stone", skip=("up",)),
           cuboid(0, 16, 0, 16, PILLAR, 16, "#stone", "#stone", skip=("down",))]
    for e in mother["elements"]:  # a Pedra-Mae acesa em cima do pilar
        e = json.loads(json.dumps(e))
        e["from"][1] += PILLAR
        e["to"][1] += PILLAR
        if "rotation" in e:
            e["rotation"]["origin"][1] += PILLAR
        for face in e["faces"].values():
            face.pop("cullface", None)
        els.append(e)
    tex = dict(mother["textures"])
    tex.update({"top": "mistech:block/mother_stone_top_active", "stone": "minecraft:block/" + stone, "particle": "minecraft:block/" + stone})
    return {"parent": "minecraft:block/block", "ambientocclusion": False, "textures": tex, "elements": els}


def main():
    variants = {}
    for stone in STONES:
        for part in range(9):
            name = "herb_spiral_%d_%s" % (part, stone)
            model = center_model(stone) if part == 8 else ring_model(part, stone)
            with open(os.path.join(ROOT, "models", "block", name + ".json"), "w", encoding="utf-8") as f:
                json.dump(model, f, indent=2)
            variants["part=%d,stone=%s" % (part, stone)] = {"model": "mistech:block/" + name}
    with open(os.path.join(ROOT, "blockstates", "herb_spiral.json"), "w", encoding="utf-8") as f:
        json.dump({"variants": variants}, f, indent=2)
    print("ok:", len(variants), "modelos")


if __name__ == "__main__":
    main()
