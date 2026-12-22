"""
Procedural cat: skeleton -> implicit body surface -> combed fur strands.

Units are centimetres; x forward, y left, z up. Nothing here depends on Blender.

The body is a set of primitives (tapered elliptical segments and ellipsoids) hung on a skeleton
and smooth-blended. Fur roots live in each primitive's local coordinates and are projected onto
the blended surface every frame, so strands stay attached whatever the pose.
"""
import math
import numpy as np
from numba import njit, prange

TORSO, HEAD, TAIL, FL, FR, HL, HR = range(7)


def V(*a):
    return np.array(a, dtype=np.float64)


def unit(v):
    return v / (np.linalg.norm(v) + 1e-12)


def rot(axis, deg):
    a = unit(np.asarray(axis, float)); t = math.radians(deg)
    K = np.array([[0, -a[2], a[1]], [a[2], 0, -a[0]], [-a[1], a[0], 0]])
    return np.eye(3) + math.sin(t) * K + (1 - math.cos(t)) * K @ K


# ------------------------------------------------------------------ implicit surface

@njit(fastmath=True, cache=True)
def _prim(px, py, pz, P):
    # P: type, group, k, c(3), R(9: rows = local axes), L, w0, h0, w1, h1
    dx, dy, dz = px - P[3], py - P[4], pz - P[5]
    x = P[6] * dx + P[7] * dy + P[8] * dz
    y = P[9] * dx + P[10] * dy + P[11] * dz
    z = P[12] * dx + P[13] * dy + P[14] * dz
    L = P[15]
    if P[0] == 0.0:  # segment along local x, elliptical cross-section
        t = x / L
        t = 0.0 if t < 0 else (1.0 if t > 1 else t)
        w = P[16] + (P[18] - P[16]) * t
        h = P[17] + (P[19] - P[17]) * t
        ax = x - t * L
        m = 0.5 * (w + h)
    else:            # ellipsoid
        ax = x; m = L; w = P[16]; h = P[17]
    a, b, c = ax / m, y / w, z / h
    k0 = math.sqrt(a * a + b * b + c * c) + 1e-9
    a, b, c = a / m, b / w, c / h
    k1 = math.sqrt(a * a + b * b + c * c) + 1e-9
    if k0 < 0.3:
        return -min(w, h) * (1 - k0)
    return k0 * (k0 - 1.0) / k1


@njit(fastmath=True, cache=True)
def _smin(a, b, k):
    h = max(k - abs(a - b), 0.0) / k
    return min(a, b) - h * h * h * k / 6.0


@njit(fastmath=True, cache=True)
def _sdf1(px, py, pz, prims, gk):
    g = np.full(7, 1e3)
    for i in range(prims.shape[0]):
        P = prims[i]
        j = int(P[1])
        g[j] = _smin(g[j], _prim(px, py, pz, P), P[2])
    out = g[0]
    for j in range(1, 7):
        d = _smin(g[0], g[j], gk[j])
        if d < out:
            out = d
    return out


@njit(parallel=True, fastmath=True, cache=True)
def sdf(pts, prims, gk):
    out = np.empty(pts.shape[0])
    for i in prange(pts.shape[0]):
        out[i] = _sdf1(pts[i, 0], pts[i, 1], pts[i, 2], prims, gk)
    return out


@njit(parallel=True, fastmath=True, cache=True)
def project(pts, prims, gk, steps):
    """Moves points onto the surface; returns initial depth and final normals too."""
    n = pts.shape[0]
    P = pts.copy(); N = np.empty((n, 3)); D = np.empty(n); e = 0.05
    for i in prange(n):
        x, y, z = P[i, 0], P[i, 1], P[i, 2]
        gx = gy = gz = 0.0
        for s in range(steps + 1):
            d = _sdf1(x, y, z, prims, gk)
            if s == 0:
                D[i] = d
            a = _sdf1(x + e, y - e, z - e, prims, gk); b = _sdf1(x - e, y - e, z + e, prims, gk)
            c = _sdf1(x - e, y + e, z - e, prims, gk); f = _sdf1(x + e, y + e, z + e, prims, gk)
            gx, gy, gz = a - b - c + f, -a - b + c + f, -a + b - c + f
            l = math.sqrt(gx * gx + gy * gy + gz * gz) + 1e-9
            gx /= l; gy /= l; gz /= l
            if s < steps:
                x -= gx * d; y -= gy * d; z -= gz * d
        P[i, 0], P[i, 1], P[i, 2] = x, y, z
        N[i, 0], N[i, 1], N[i, 2] = gx, gy, gz
    return P, N, D


# ------------------------------------------------------------------ primitives

class Body:
    def __init__(self):
        self.rows, self.meta = [], []

    def seg(self, name, group, a, b, r0, r1, up=(0, 0, 1), k=1.0, **m):
        """Tapered segment; r = (half width, half height)."""
        a, b = np.asarray(a, float), np.asarray(b, float)
        L = np.linalg.norm(b - a) + 1e-6
        X = (b - a) / L
        up = np.asarray(up, float)
        Y = np.cross(up, X)
        if np.linalg.norm(Y) < 1e-4:
            Y = np.cross(V(1, 0, 0), X)
        Y = unit(Y); Z = np.cross(X, Y)
        r0 = (r0, r0) if np.isscalar(r0) else r0
        r1 = (r1, r1) if np.isscalar(r1) else r1
        self.rows.append([0, group, k, *a, *X, *Y, *Z, L, r0[0], r0[1], r1[0], r1[1]])
        self.meta.append(dict(name=name, group=group, **m))

    def ell(self, name, group, c, R, r, k=1.0, **m):
        """Ellipsoid; rows of R are its local axes."""
        self.rows.append([1, group, k, *c, *R[0], *R[1], *R[2], r[0], r[1], r[2], r[1], r[2]])
        self.meta.append(dict(name=name, group=group, **m))

    def arrays(self):
        return np.array(self.rows, dtype=np.float64)


#                 torso head tail  front legs  hind legs
GROUP_K = np.array([1.0, 3.2, 1.6, 2.6, 2.6, 3.4, 3.4])


# ------------------------------------------------------------------ pose

def stand_pose():
    """Neutral standing skeleton. Every pose is a dict with these keys."""
    p = dict(
        spine=[V(-18.5, 0, 24.4), V(-14, 0, 24.6), V(-7, 0, 24.3), V(1, 0, 23.6), V(8, 0, 23.4), V(13, 0, 24.6)],
        neck=V(17.4, 0, 27.4),
        head=V(21.0, 0, 30.6), head_rot=np.eye(3),
        tail=[V(-20.5, 0, 25.6), V(-25, 0, 24.6), V(-29.5, 0, 22), V(-33.5, 0, 19.6), V(-37.5, 0, 18.8),
              V(-41.5, 0, 19.8), V(-44.8, 0, 22.4)],
        belly=1.0, breath=0.0, puff=0.0, blink=0.0, gaze=(0.0, 0.0), pupil=0.40, ears=(0.0, 0.0), ear_back=0.0,
    )
    for s, y in (("l", 1), ("r", -1)):
        p["f" + s] = [V(10.5, 3.2 * y, 22.0), V(7.8, 3.9 * y, 15.2), V(9.6, 3.5 * y, 5.2), V(10.6, 3.5 * y, 1.6)]
        p["h" + s] = [V(-14.5, 3.1 * y, 21.8), V(-11.6, 4.8 * y, 14.6), V(-18.0, 4.0 * y, 7.4), V(-16.4, 4.0 * y, 1.6)]
        p["f" + s + "_dir"] = V(1, 0.06 * y, 0)
        p["h" + s + "_dir"] = V(1, 0.08 * y, 0)
    return p


HEAD_S = 1.12  # overall head scale

EYE_C = V(2.30, 2.06, 0.42)   # left eye centre in head space
EYE_R = 1.27
EYE_YAW = 16.0
EYE_PITCH = 4.0


def eye_frame(side):
    """Rows: forward, left, up of the eye socket in head space."""
    return (rot((0, 0, 1), EYE_YAW * side) @ rot((0, 1, 0), -EYE_PITCH)).T


def curve(pts, n):
    """Catmull-Rom resample so the back and tail bend without kinks."""
    P = [2 * pts[0] - pts[1], *pts, 2 * pts[-1] - pts[-2]]; m = len(pts) - 1; out = []
    for i in range(n):
        x = i / (n - 1) * m; k = min(int(x), m - 1); t = x - k; a, b, c, d = P[k:k + 4]
        out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return out


def build(pose):
    b = Body()
    sp = pose["spine"]; br = 1 + 0.035 * pose["breath"]; pf = 1 + 0.14 * pose["puff"]; bl = pose["belly"]
    # half width, half height at each spine knot: rump, pelvis, waist, ribs, chest, neck base
    rad = [(3.0, 3.6), (4.6, 5.3), (5.0 * bl * br, 5.7 * bl * br), (5.4 * bl * br, 6.2 * bl * br), (5.0 * br, 6.2 * br), (4.5, 5.2)]
    rad = [q * pf for q in curve([V(w, h, 0) for w, h in rad], 11)]; sp = curve(sp, 11)
    up = pose.get("spine_up", V(0, 0, 1))
    n = len(sp)
    for i in range(n - 1):
        s0, s1 = i / (n - 1), (i + 1) / (n - 1)
        # segments run front -> back so fur flows towards the tail
        b.seg(f"torso{i}", TORSO, sp[i + 1], sp[i], rad[i + 1], rad[i], up=up, k=2.4, part="torso", s=(s1, s0))
    b.seg("neck", TORSO, pose["neck"], sp[-1], (4.3, 4.6), (4.6, 5.2), up=up, k=3.0, part="neck", s=(1.25, 1.0))

    # head
    H, c = pose["head_rot"] * 1.0, pose["head"]
    def hp(x, y, z): return c + H @ (V(x, y, z) * HEAD_S)
    R = H.T
    def he(name, p, r, k=1.0, tilt=None, **m):
        RR = R if tilt is None else (H @ tilt).T
        b.ell(name, HEAD, hp(*p), RR, [q * HEAD_S for q in r], k=k, part="head", **m)
    he("cranium", (-0.9, 0, 0.75), (4.0, 3.75, 3.35), 1.2)
    he("occiput", (-3.0, 0, -0.6), (2.6, 3.0, 2.8), 1.6)
    he("forehead", (1.1, 0, 1.6), (2.3, 2.5, 1.7), 1.4)
    for y in (1, -1):
        he("cheek", (0.35, 2.25 * y, -1.3), (2.4, 1.85, 2.1), 1.5)
        he("cheekbone", (1.9, 2.35 * y, -0.95), (1.6, 1.25, 1.05), 1.4)
        he("brow", (1.75, 1.8 * y, 2.0), (1.4, 1.5, 0.75), 1.4)
        E = eye_frame(y)
        he("lid", EYE_C * V(1, y, 1), (EYE_R + .13,) * 3, 0.9)
        he("pad", (4.4, 0.98 * y, -1.82), (1.2, 1.12, 0.92), 0.55, tilt=rot((0, 0, 1), 18 * y))
    b.seg("bridge", HEAD, hp(1.7, 0, 1.2), hp(4.95, 0, -0.82), (1.25, 1.35), (0.92, 0.66), up=H @ V(0, 0, 1), k=1.1, part="head")
    he("snout", (3.6, 0, -1.45), (1.75, 1.75, 1.1), 0.9)
    he("chin", (3.95, 0, -2.66), (0.95, 0.8, 0.6), 0.7)
    he("throat", (0.6, 0, -3.3), (2.8, 2.4, 1.5), 1.6)
    he("jaw", (2.0, 0, -2.45), (2.2, 1.5, 0.95), 1.2)
    he("nose", (5.45, 0, -1.0), (0.44, 0.72, 0.42), 0.35)

    # tail
    t = curve(pose["tail"], 13); m = len(t) - 1
    for i in range(m):
        r = lambda q: (1.6 - 0.62 * q) * (1 + 0.9 * pose["puff"])
        b.seg(f"tail{i}", TAIL, t[i], t[i + 1], r(i / m), r((i + 1) / m), k=0.8, part="tail", s=(i / m, (i + 1) / m))

    # legs
    for key, g, y in (("fl", FL, 1), ("fr", FR, -1)):
        sh, el, wr, pw = pose[key]
        out = V(0, y, 0)
        d = unit(pose[key + "_dir"])
        blade = sh + (sh - el) * 0.12
        b.seg(key + "_shoulder", g, blade, el, (2.2, 3.5), (1.65, 2.1), up=_fw(sh, el), k=1.4, part="upper", s=(0, .4), side=y)
        b.seg(key + "_fore", g, el, wr, (1.55, 1.8), (1.08, 1.14), up=_fw(el, wr), k=1.2, part="lower", s=(.4, .85), side=y)
        _paw(b, key, g, wr, pw, d, y, 1.14)
    for key, g, y in (("hl", HL, 1), ("hr", HR, -1)):
        hi, kn, ho, pw = pose[key]
        d = unit(pose[key + "_dir"])
        b.seg(key + "_thigh", g, hi, kn, (2.7, 4.7), (1.95, 2.6), up=_fw(hi, kn), k=1.8, part="thigh", s=(0, .35), side=y)
        b.seg(key + "_shank", g, kn, ho, (1.75, 2.3), (0.95, 1.15), up=_fw(kn, ho), k=1.3, part="lower", s=(.35, .7), side=y)
        _paw(b, key, g, ho, pw, d, y, 1.10)
    return b


def _fw(a, b):
    v = unit(b - a)
    f = V(1, 0, 0) - v * v[0]
    return f if np.linalg.norm(f) > 1e-3 else V(0, 0, 1)


def _paw(b, key, g, wr, pw, d, y, s):
    b.seg(key + "_pastern", g, wr, pw + V(0, 0, 0.35), (1.08, 1.14), (1.15, 1.2), up=d, k=0.9, part="paw", s=(.85, .95), side=y)
    left = unit(np.cross(V(0, 0, 1), d)); up = np.cross(d, left)
    R = np.array([d, left, up])
    b.ell(key + "_pad", g, pw + d * 0.75 - up * 0.25, R, (1.7 * s, 1.35 * s, 1.0 * s), k=0.7, part="paw", side=y)
    for j, (f, l) in enumerate(((1.75, -1.0), (2.2, -0.36), (2.2, 0.36), (1.75, 1.0))):
        b.ell(f"{key}_toe{j}", g, pw + d * f * s + left * l * s - up * 0.5, R, (0.85 * s, 0.5 * s, 0.72 * s), k=0.28, part="toe", side=y)


# ------------------------------------------------------------------ fur

def vnoise(p, seed=0):
    """Smooth value noise in 0..1 for (n,3) points."""
    p = np.asarray(p) + seed * 17.31
    i = np.floor(p).astype(np.int64); f = p - i; f = f * f * (3 - 2 * f)
    def h(a, b, c):
        n = (a * 374761393 + b * 668265263 + c * 2147483647 + seed * 1274126177) & 0xffffffff
        n = ((n ^ (n >> 13)) * 1274126177) & 0xffffffff
        return ((n ^ (n >> 16)) & 0xffff) / 65535.0
    out = 0
    for dx in (0, 1):
        for dy in (0, 1):
            for dz in (0, 1):
                w = (f[:, 0] if dx else 1 - f[:, 0]) * (f[:, 1] if dy else 1 - f[:, 1]) * (f[:, 2] if dz else 1 - f[:, 2])
                out = out + w * h(i[:, 0] + dx, i[:, 1] + dy, i[:, 2] + dz)
    return out


def sstep(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


DENS = dict(torso=130, neck=130, head=680, tail=170, upper=160, thigh=130, lower=230, paw=330, toe=420)


def fur_roots(body, density=1.0, seed=1):
    """Samples roots in primitive-local coordinates once; reused for every frame."""
    rng = np.random.default_rng(seed)
    out = []
    for i, (row, m) in enumerate(zip(body.rows, body.meta)):
        L, w0, h0, w1, h1 = row[15:20]
        if row[0] == 0:
            area = math.pi * 0.5 * (w0 + h0 + w1 + h1) * L
        else:
            area = 4 * math.pi * ((L * w0) ** 1.6 / 3 + (L * h0) ** 1.6 / 3 + (w0 * h0) ** 1.6 / 3) ** (1 / 1.6)
        n = int(area * DENS[m["part"]] * density)
        if row[0] == 0:
            q = np.stack([rng.random(n), rng.random(n) * 2 * math.pi, np.zeros(n)], 1)
            if m["part"] in ("thigh", "lower", "upper", "tail") or m["name"] in ("torso0", "neck"):
                for end, w, h in ((0, w0, h0), (1, w1, h1)):
                    if m["part"] == "tail" and not (end == 1 and m["s"][1] > .99): continue
                    if (m["name"], end) in (("torso0", 0), ("neck", 1)): continue
                    c = int(2 * math.pi * w * h * DENS[m["part"]] * density)
                    lat = np.arcsin(rng.random(c)) * (1 if end else -1)
                    q = np.concatenate([q, np.stack([np.full(c, float(end)), rng.random(c) * 2 * math.pi, lat], 1)])
                n = len(q)
        else:
            q = rng.normal(size=(n, 3)); q /= np.linalg.norm(q, axis=1)[:, None]
        out.append((np.full(n, i), q))
    idx = np.concatenate([o[0] for o in out]); q = np.concatenate([o[1] for o in out])
    return dict(prim=idx, q=q, rnd=rng.random((len(idx), 6)))


def root_positions(body, roots):
    A = body.arrays()[roots["prim"]]; q = roots["q"]
    c = A[:, 3:6]; X, Y, Z = A[:, 6:9], A[:, 9:12], A[:, 12:15]
    seg = A[:, 0] == 0
    t = q[:, 0]
    w = A[:, 16] + (A[:, 18] - A[:, 16]) * t; h = A[:, 17] + (A[:, 19] - A[:, 17]) * t
    cl = np.cos(q[:, 2]) ; ax = t * A[:, 15] + 0.5 * (w + h) * np.sin(q[:, 2])
    ps = c + X * ax[:, None] + Y * (w * cl * np.sin(q[:, 1]))[:, None] + Z * (h * cl * np.cos(q[:, 1]))[:, None]
    pe = c + X * (q[:, 0] * A[:, 15])[:, None] + Y * (q[:, 1] * A[:, 16])[:, None] + Z * (q[:, 2] * A[:, 17])[:, None]
    return np.where(seg[:, None], ps, pe), X
