"""Modelos das marcas da Chave de Ametista nos braços do cano (desenhadas pelo client/CopperPipeRenderer).

Anel em volta do braço norte (z 1.5..4, entre a flange e o miolo) e uma setinha de 3 fileiras em cima do anel.
pull = anel de ametista, seta de cobre para dentro (+Z); push = anel de cobre, seta de ametista para fora (-Z).
Uso: python tools/harmonia/wrench_parts.py
"""
import json
import os

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "src", "main", "resources", "assets", "mistech")
AME, COP = "minecraft:block/amethyst_block", "minecraft:block/copper_block"


def faces(uv=(4, 4, 8, 8)):
    return {f: {"texture": "#t", "uv": list(uv)} for f in ("north", "south", "east", "west", "up", "down")}


def write(name, tex, elements):
    model = {"parent": "minecraft:block/block", "textures": {"t": tex, "particle": tex}, "elements": elements}
    with open(os.path.join(ROOT, "models", "block", name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(model, f, indent=2)
    item = {"model": {"type": "minecraft:model", "model": "mistech:block/" + name}}
    with open(os.path.join(ROOT, "items", name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(item, f, indent=2)


collar = [{"from": [4.75, 4.75, 1.5], "to": [11.25, 11.25, 4.0], "faces": faces((4, 4, 10.5, 6.5))}]
rows = [1.625, 2.375, 3.125, 3.875]
xs = {0: [(7.625, 8.375)], 1: [(6.875, 7.625), (8.375, 9.125)], 2: [(6.125, 6.875), (9.125, 9.875)]}


def arrow(into):
    els = []
    for r in range(3):
        width = (2 - r) if into else r  # para dentro: ponta na fileira de trás (z maior)
        for x0, x1 in xs[width]:
            els.append({"from": [x0, 11.25, rows[r]], "to": [x1, 11.75, rows[r + 1]], "faces": faces((6, 6, 7, 7))})
    return els


write("pipe_collar_pull", AME, collar)
write("pipe_collar_push", COP, collar)
write("pipe_arrow_pull", COP, arrow(True))
write("pipe_arrow_push", AME, arrow(False))
print("ok")
