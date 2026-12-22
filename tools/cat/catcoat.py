"""Coat styling, worked out once in the neutral standing pose and stored per strand."""
import numpy as np
from catbody import *


def lin(h):
    c = np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)]) / 255.0
    return np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)


BASE, LIGHT, STRIPE, CREAM, WHITE, RUST = map(lin, ("b87434", "cf9a5c", "8a4212", "ddbb8e", "f3e8d8", "9c5320"))


def head_local(p, pose):
    return ((p - pose["head"]) @ pose["head_rot"]) / HEAD_S


OPEN_U, OPEN_L = 28.0, 31.0   # lid opening in degrees, relaxed and awake


def almond(e, open_u, open_l, grow=0.0):
    """>0 inside the eye opening. e = eye-local direction (forward, left(outer), up), left eye."""
    d = e / (np.linalg.norm(e, axis=1)[:, None] + 1e-9)
    a = np.degrees(np.arctan2(d[:, 1], d[:, 0])); b = np.degrees(np.arcsin(np.clip(d[:, 2], -1, 1)))
    # Cat eyes slant: the outer corner sits higher than the inner one.
    s = np.radians(12); a, b = a * np.cos(s) + b * np.sin(s), -a * np.sin(s) + b * np.cos(s)
    A = 50.0 + grow
    q = np.clip(1 - (a / A) ** 2, 0, 1)
    up = (open_u + grow) * q ** 0.62; lo = -(open_l + grow) * q ** 0.75
    inside = np.minimum(up - b, b - lo)
    return np.where((np.abs(a) < A) & (d[:, 0] > 0), inside, -20.0)


def eye_local(h, side):
    c = EYE_C * V(1, side, 1)
    e = (h - c) @ eye_frame(side).T
    e[:, 1] *= side
    return e


def style(roots, body, pose):
    """Returns per-root colour, length, lay angle and local flow direction."""
    A = body.arrays()
    raw, X = root_positions(body, roots)
    P, N, D = project(raw, A, GROUP_K, 5)
    part = np.array([m["part"] for m in body.meta])[roots["prim"]]
    name = np.array([m["name"] for m in body.meta])[roots["prim"]]
    n = len(P); r = roots["rnd"]
    col = np.tile(BASE, (n, 1)); ln = np.full(n, 1.5); lay = np.full(n, 20.0); flow = X.copy(); keep = np.ones(n, bool)
    def mix(m, c, w):
        w = np.broadcast_to(np.clip(w, 0, 1), (int(m.sum()),))[:, None]
        col[m] = col[m] * (1 - w) + c * w
    wob = vnoise(P * 0.35, 3) * 2 - 1; wob2 = vnoise(P * 0.9, 4) * 2 - 1

    # ---- trunk: rusty back fading to honey flanks, soft broken stripes and spots
    m = np.isin(part, ["torso", "neck"])
    x, y, z = P[m].T; nz = N[m][:, 2]
    band = np.sin(x * 1.62 + (z - 20) * 0.16 + wob[m] * 1.9 + wob2[m] * 0.6)
    brk = sstep(0.30, 0.62, vnoise(P[m] * V(0.55, 0.55, 0.42), 9))      # breaks bands into dashes
    side = sstep(-0.75, 0.0, nz)
    mix(m, LIGHT, (0.30 + 0.45 * sstep(0.1, -0.9, band)) * side * sstep(0.95, 0.35, nz))
    mix(m, RUST, 0.75 * sstep(0.45, 0.98, nz))
    mix(m, STRIPE, 0.72 * sstep(0.15, 0.75, band) * brk * side)
    mix(m, CREAM, 0.90 * sstep(-0.15, -0.8, nz + wob2[m] * 0.15))
    chest = sstep(11.0, 17.0, x) * sstep(0.45, -0.25, nz)
    mix(m, CREAM, 0.62 * chest)
    neck = np.sin((x + z * 0.75) * 1.25 + wob2[m] * 0.7)                # necklace bands
    mix(m, STRIPE, 0.55 * chest * sstep(0.35, 0.85, neck) * sstep(19, 23, z))
    ln[m] = 1.55 + 0.6 * sstep(0, -1, nz) + 0.35 * chest
    lay[m] = 14
    f = np.tile(V(-1, 0, 0), (m.sum(), 1)); f[:, 2] -= 0.55 * (1 - np.abs(nz)); f[:, 2] -= 0.8 * chest
    flow[m] = f
    nk = part == "neck"; ln[nk] = 1.5

    # ---- legs: cream, with ginger bars high up that fade out before the paws
    m = np.isin(part, ["upper", "thigh", "lower"])
    x, y, z = P[m].T; side = np.sign(np.array([b.get("side", 0) for b in body.meta])[roots["prim"]][m])
    outer = sstep(-0.5, 0.3, N[m][:, 1] * side); th = part[m] == "thigh"
    mix(m, LIGHT, 0.55); mix(m, CREAM, np.where(th, 0.25, 0.85) * sstep(20, 9, z))
    band = np.sin(z * 1.45 + x * (0.9 * th + 0.35) + wob[m] * 1.5 + wob2[m] * 0.5)
    mix(m, STRIPE, 0.95 * sstep(0.25, 0.7, band) * (0.45 + 0.55 * outer) * sstep(5.0, 8.5, z) * sstep(0.12, 0.36, vnoise(P[m] * 0.7, 21)))
    mix(m, CREAM, 0.70 * (1 - outer))
    ln[m] = np.where(part[m] == "lower", 0.7, np.where(th, 1.5, 1.1)); lay[m] = 15
    f = np.tile(V(0, 0, -1), (m.sum(), 1)); f[th] = V(-0.75, 0, -0.75)
    f[~th] = V(-0.18, 0, -1); flow[m] = f
    m = np.isin(part, ["paw", "toe"])
    mix(m, CREAM, 1.0); mix(m, WHITE, 0.35)
    ln[m] = np.where(part[m] == "toe", 0.34, 0.5); lay[m] = 18
    flow[m] = np.where((P[m][:, 2] > 3.2)[:, None], V(0.1, 0, -1), V(1, 0, -0.35))

    # ---- tail: ginger at the base, clear white rings further out, white tip
    m = part == "tail"
    s = np.array([b.get("s", (0, 0)) for b in body.meta])[roots["prim"]][m]
    s = s[:, 0] + (s[:, 1] - s[:, 0]) * roots["q"][m, 0]
    band = np.sin(s * 46 + wob2[m] * 0.5)
    mix(m, RUST, 0.6 * sstep(0.35, 0.0, s))
    mix(m, WHITE, sstep(0.0, -0.5, band) * (0.12 + 0.88 * sstep(0.2, 0.6, s)))
    mix(m, STRIPE, 0.8 * sstep(0.0, 0.6, band) * sstep(0.08, 0.3, s))
    mix(m, WHITE, sstep(0.87, 0.90, s))
    ln[m] = 1.5; lay[m] = 22

    # ---- face
    m = part == "head"
    h = head_local(P[m], pose); nm = name[m]; hx, hy, hz = h.T; ay = np.abs(hy)
    w1 = vnoise(h * 0.9, 5) * 2 - 1
    mix(m, LIGHT, 0.45 * sstep(0.2, 1.4, ay))
    # fine broken lines running up the forehead
    top = sstep(1.2, 1.9, hz) * sstep(-3.5, -0.5, hx)
    lines = np.maximum.reduce([np.exp(-((ay - c - 0.07 * (hz - 1.5) + 0.08 * w1) / 0.17) ** 2) for c in (0.05, 0.52, 1.02, 1.62)])
    mix(m, STRIPE, 0.85 * lines * top * sstep(0.12, 0.45, vnoise(h * 1.7, 15)))
    # white blaze rising from each inner eye corner
    blaze = np.exp(-(((ay - 0.98) / 0.42) ** 2 + ((hz - 1.05) / 1.05) ** 2)) * sstep(1.6, 2.6, hx)
    mix(m, WHITE, 1.15 * blaze)
    # cheeks: pale, crossed by a line from the outer eye corner and one below the eye
    cheek = sstep(1.7, 2.7, ay) * sstep(0.6, -0.4, hz)
    mix(m, CREAM, 0.38 * cheek)
    ck = sstep(1.7, 2.4, ay) * sstep(3.9, 2.8, hx)
    for z0, sl, wd in ((0.10, 0.10, 0.34), (-1.05, 0.22, 0.42), (-2.15, 0.25, 0.34)):
        mix(m, STRIPE, 1.0 * ck * np.exp(-((hz - z0 - sl * (hx - 1.5) + 0.12 * w1) / wd) ** 2))
    # muzzle, chin and throat are white; the bridge of the nose stays ginger
    muz = np.exp(-(((hx - 4.8) / 2.3) ** 2 + (hy / 2.1) ** 2 + ((hz + 2.05) / 1.15) ** 2) ** 1.6)
    mix(m, WHITE, 1.2 * muz)
    mix(m, CREAM, 0.80 * sstep(-2.0, -3.4, hz + 0.4 * w1)); mix(m, WHITE, 0.7 * sstep(-2.3, -2.9, hz) * sstep(1.5, 3.2, hx))
    mix(m, BASE, 0.75 * np.exp(-((ay - 0.42) / 0.34) ** 2) * sstep(2.6, 3.4, hx) * sstep(-1.0, -0.55, hz) * sstep(0.8, 0.2, hz))
    fr = np.exp(-((hz + 1.62 + 0.22 * np.round((hx - 4.1) / 0.32) * 0) / 0.06) ** 2) * (np.sin(hx * 16) > 0.35) * (ay > 0.95) * (hx > 3.4)
    mix(m, STRIPE, 0.7 * fr)                                             # whisker freckles
    for sd in (1, -1):
        e = eye_local(h, sd); g = almond(e, OPEN_U, OPEN_L); near = np.linalg.norm(e, axis=1) < 2.5
        ring = near * sstep(-24, -7, g) * sstep(4, -3, g)
        mix(m, WHITE, 0.70 * ring * (0.15 + 0.85 * sstep(0.5, -0.3, e[:, 2] + 0.7 * e[:, 1])))
        mix(m, LIGHT, 0.6 * near * sstep(-3, 4, g))
    # flow: away from the nose, sweeping back over the skull and cheeks
    nose = V(5.65, 0, -0.9); f = h - nose; f[:, 0] -= 1.2; f[:, 1] *= 1.0
    f = unit_rows(f); below = sstep(-1.2, -2.6, hz); f[:, 2] -= 0.5 * below
    d_nose = np.linalg.norm(h - nose, axis=1)
    ln_h = 0.30 + 0.90 * sstep(1.0, 6.5, d_nose) + 0.55 * sstep(1.8, 3.4, ay) * sstep(2.5, 0, hx) * sstep(1.0, -1.5, hz)
    ln[m] = ln_h + 0.25 * below * sstep(4.5, 2, hx); lay[m] = 15
    flow[m] = f @ pose["head_rot"].T
    leather = np.linalg.norm((h - V(5.55, 0, -0.95)) / V(0.55, 0.66, 0.46), axis=1) < 1.0
    philtrum = (hx > 4.9) & (ay < 0.05) & (hz < -1.1) & (hz > -2.0)
    mouth = (hx > 3.6) & (np.abs(hz - mouth_z(ay)) < 0.055) & (ay < 1.2)
    km = ~(leather | philtrum | mouth)
    keep[m] &= km

    # ticking: each hair varies, clumps vary a little more
    var = (0.80 + 0.40 * r[:, 0]) * (0.86 + 0.28 * vnoise(P * 1.6, 7))
    col = np.clip(col * var[:, None], 0, 1)
    ln = ln * (0.72 + 0.5 * r[:, 1])

    axes = A[roots["prim"]][:, 6:15].reshape(-1, 3, 3)
    local = np.einsum("nij,nj->ni", axes, flow)
    head_h = np.zeros((n, 3)); head_h[m] = h
    return dict(col=col, len=ln, lay=lay, flow=local, keep=keep, part=part, h=head_h)


def mouth_z(ay):
    """Mouth line in head space: a soft 'w' under the muzzle pads."""
    return -2.12 - 0.22 * np.sin(np.clip(ay / 0.9, 0, 1) * np.pi) + 0.5 * np.clip(ay - 0.9, 0, 1)


def unit_rows(v):
    return v / (np.linalg.norm(v, axis=1)[:, None] + 1e-9)


SEG = 5  # points per strand


def strands(roots, sty, body, pose, view=None, opening=(OPEN_U, OPEN_L)):
    """World-space strands for one frame: (n, SEG, 3), radii, colours."""
    A = body.arrays()
    raw, X = root_positions(body, roots)
    P, N, D = project(raw, A, GROUP_K, 4)
    ok = sty["keep"] & (D > -3.4) & np.isfinite(P).all(1)
    ln = sty["len"] * np.clip(3.6 + D, 0.0, 1) * (1 + 0.5 * pose["puff"] * (sty["part"] != "head"))
    ok &= P[:, 2] > 0.05
    if view is not None:   # drop fur that faces well away from the camera
        ok &= np.einsum("ij,ij->i", N, unit_rows(view - P)) > -0.45
    hm = sty["part"] == "head"
    h = head_local(P[hm], pose); bad = np.zeros(len(h), bool)
    for sd in (1, -1):
        e = eye_local(h, sd); near = np.linalg.norm(e, axis=1) < 2.05
        g = almond(e, OPEN_U, OPEN_L); shut = almond(e, opening[0], opening[1], 5.0)
        bad |= near & (shut > 0)
        # short fur by the lids so it never covers the eye
        lh = ln[hm]; lh = np.where(near, np.minimum(lh, 0.24 + 0.26 * sstep(4, -26, shut)), lh); ln[hm] = lh
    k = ok[hm]; ok[hm] = k & ~bad
    I = np.nonzero(ok)[0]
    P, N, ln, r = P[I], N[I], ln[I], roots["rnd"][I]
    axes = A[roots["prim"][I]][:, 6:15].reshape(-1, 3, 3)
    f = np.einsum("nji,nj->ni", axes, sty["flow"][I])
    f = f - N * np.einsum("ij,ij->i", f, N)[:, None]; f = unit_rows(f)
    side = np.cross(N, f)
    # clumps share a lean, single hairs stray a little
    anchor = root_anchor(roots, body)[I]
    cl = vnoise(anchor * 1.3, 11) - 0.5; cl2 = vnoise(anchor * 0.45, 12) - 0.5
    ang = cl * 0.8 + cl2 * 0.7 + (r[:, 2] - 0.5) * 0.45
    f = f * np.cos(ang)[:, None] + side * np.sin(ang)[:, None]
    lay = np.radians(sty["lay"][I] * (0.6 + 0.9 * r[:, 3]) + 55 * pose["puff"] * (sty["part"][I] != "head"))
    sink = np.where(sty["part"][I] == "head", -0.02, 0.05)
    out = np.empty((len(I), SEG, 3))
    for j in range(SEG):
        q = j / (SEG - 1)
        a = lay * (1.25 - 0.75 * q)
        out[:, j] = P + (f * (np.cos(a) * ln * q)[:, None]) + N * (np.sin(a) * ln * q - sink)[:, None]
        if j: out[:, j, 2] = np.maximum(out[:, j, 2], 0.03)
    base_r = np.where(np.isin(sty["part"][I], ["head", "paw", "toe"]), 0.019, 0.030)
    rad = base_r[:, None] * np.array([1.0, 1.0, 0.85, 0.55, 0.12])[None]
    return out, rad, sty["col"][I]


def root_anchor(roots, body):
    """Pose-independent coordinates used for clump noise."""
    q = roots["q"]; i = roots["prim"][:, None]
    A = body.arrays()[roots["prim"]]
    seg = A[:, 0] == 0
    s = np.stack([q[:, 0] * A[:, 15], np.sin(q[:, 1]) * A[:, 16], np.cos(q[:, 1]) * A[:, 17]], 1)
    e = q * np.stack([A[:, 15], A[:, 16], A[:, 17]], 1)
    return np.where(seg[:, None], s, e) + i * 7.3
