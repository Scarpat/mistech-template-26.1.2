"""Garante que o u da textura de fluxo cresça no mesmo sentido do eixo em todas as faces."""
import iso

def _tex_u(e, f, fu, fv):
    u0, v0, u1, v1 = e['uv'].get(f, iso.auto_uv(e, f))
    for _ in range(e['frot'].get(f, 0) // 90):
        fu, fv = fv, 1 - fu
    return u0 + (u1 - u0) * fu

def _world(e, f, fu, fv):
    c = iso.corners(e, f)
    top = [c[0][i] + (c[1][i] - c[0][i]) * fu for i in range(3)]
    bot = [c[3][i] + (c[2][i] - c[3][i]) * fu for i in range(3)]
    return [top[i] + (bot[i] - top[i]) * fv for i in range(3)]

def align(e, axis):
    k = 'xyz'.index(axis)
    for f in e['faces']:
        best = None
        for a, b in (((0.2, 0.5), (0.8, 0.5)), ((0.5, 0.2), (0.5, 0.8))):
            dw = _world(e, f, *b)[k] - _world(e, f, *a)[k]
            if abs(dw) > 1e-6:
                du = _tex_u(e, f, *b) - _tex_u(e, f, *a)
                if abs(du) > 1e-6:
                    best = du * dw
        if best is not None and best < 0:
            u0, v0, u1, v1 = e['uv'].get(f, iso.auto_uv(e, f))
            e['uv'][f] = (u1, v0, u0, v1)
    return e
