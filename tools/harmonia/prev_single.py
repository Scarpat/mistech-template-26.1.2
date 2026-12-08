import sys
from PIL import Image
import iso, tex2, models3, flowfix
from models2 import frames_of, sub, gif, C, FLOW

def interp(frames, steps):
    out = []
    for i, a in enumerate(frames):
        b = frames[(i + 1) % len(frames)]
        for s in range(steps):
            out.append(Image.blend(a, b, s / steps))
    return out

def run(outdir):
    tex2.save_all()
    iso._cache.clear()
    base = Image.open(tex2.OUT + 'singing_copper.png').convert('RGBA')
    glow = interp(frames_of("singing_copper_glow"), 2)  # frametime 2 = 2 ticks por quadro
    cube = [iso.box((0, 0, 0), (16, 16, 16), C + 'SC')]
    cf = [iso.render(sub(cube, {C + 'SC': Image.alpha_composite(base, g)}), size=300) for g in glow]
    gif(cf, outdir + '/cobre_cantante_1bloco.gif', 50)
    pipe = models3.pipe_straight('x')
    for e in pipe:
        if FLOW in e['tex'].values():
            flowfix.align(e, 'x')
    pf = [iso.render(sub(pipe, {FLOW: f}), size=520).crop((110, 110, 410, 410)) for f in frames_of('copper_pipe_flow')]
    gif(pf, outdir + '/cano_1bloco.gif', 50)
    pf[0].save(outdir + '/cano_1bloco.png')
    cf[30].save(outdir + '/cobre_1bloco.png')

if __name__ == '__main__':
    run(sys.argv[1])
    print('ok')
