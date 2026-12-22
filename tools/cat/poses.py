"""Key poses and animation clips. A clip is a list of poses; every pose shares one skeleton."""
import copy
from catbody import *

TAU = 2 * math.pi


def smooth(t):
    t = min(max(t, 0.0), 1.0)
    return t * t * (3 - 2 * t)


def head_rot(yaw=0.0, pitch=0.0, roll=0.0):
    """yaw + = towards the cat's left, pitch + = nose up."""
    return rot((0, 0, 1), yaw) @ rot((0, 1, 0), -pitch) @ rot((1, 0, 0), roll)


def _slerp(A, B, t):
    D = A.T @ B
    a = math.degrees(math.acos(np.clip((np.trace(D) - 1) / 2, -1, 1)))
    if a < 1e-4:
        return A
    ax = V(D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1])
    return A @ rot(ax, a * t)


def lerp(a, b, t):
    o = {}
    for k in a:
        x, y = a[k], b[k]
        if k == "head_rot": o[k] = _slerp(x, y, t)
        elif isinstance(x, list): o[k] = [p + (q - p) * t for p, q in zip(x, y)]
        elif isinstance(x, tuple): o[k] = tuple(p + (q - p) * t for p, q in zip(x, y))
        else: o[k] = x + (y - x) * t
    return o


def move(p, d, keys):
    for k in keys:
        p[k] = [q + d for q in p[k]] if isinstance(p[k], list) else p[k] + d


def turn(p, yaw, pivot=(0, 0, 0)):
    """Turns the whole animal on the spot."""
    M = rot((0, 0, 1), yaw); c = V(*pivot); o = copy.deepcopy(p)
    for k in ("spine", "tail", "fl", "fr", "hl", "hr"): o[k] = [c + M @ (q - c) for q in p[k]]
    for k in ("neck", "head"): o[k] = c + M @ (p[k] - c)
    for k in ("fl_dir", "fr_dir", "hl_dir", "hr_dir"): o[k] = M @ p[k]
    o["head_rot"] = M @ p["head_rot"]
    return o


def STAND():
    p = stand_pose(); p["whisk"] = 0.0; p["head_rot"] = head_rot(-24, -4)
    return p


def _limbs(p, f, h, fdir=V(1, 0, 0), hdir=V(1, 0, 0)):
    for s, y in (("l", 1), ("r", -1)):
        p["f" + s] = [V(a, b * y, c) for a, b, c in f]; p["h" + s] = [V(a, b * y, c) for a, b, c in h]
        p["f" + s + "_dir"] = fdir * V(1, y, 1); p["h" + s + "_dir"] = hdir * V(1, y, 1)


def SIT(yaw=-26):
    p = STAND()
    p["spine"] = [V(-9.5, 0, 5.2), V(-8.6, 0, 7.6), V(-6.2, 0, 12.0), V(-3.0, 0, 16.4), V(0.4, 0, 20.0), V(2.8, 0, 23.0)]
    p["belly"] = 1.05; p["neck"] = V(4.4, 0, 25.8); p["head"] = V(6.6, 0, 29.8); p["head_rot"] = head_rot(-14, -5)
    _limbs(p, [(2.0, 3.0, 18.2), (-0.6, 3.6, 12.2), (3.6, 2.5, 5.0), (4.4, 2.4, 1.6)],
           [(-7.4, 3.6, 8.4), (0.0, 6.0, 7.8), (-8.4, 5.3, 2.1), (-1.6, 5.6, 1.6)], fdir=V(1, .05, 0), hdir=V(1, .16, 0))
    p["tail"] = [V(-11.5, 0, 3.6), V(-14, -3.5, 1.9), V(-12.6, -8.4, 1.7), V(-7.6, -11, 1.6), V(-1.6, -10.8, 1.6), V(3.6, -8.6, 1.6), V(7.4, -5.6, 1.7)]
    return turn(p, yaw)


def LOAF(yaw=-20):
    p = STAND()
    p["spine"] = [V(-13, 0, 7.4), V(-10.4, 0, 9.0), V(-4.6, 0, 9.8), V(2, 0, 9.4), V(7.4, 0, 9.2), V(10.2, 0, 11.2)]
    p["neck"] = V(12.0, 0, 15.0); p["head"] = V(13.8, 0, 19.2); p["head_rot"] = head_rot(-14, -8)
    _limbs(p, [(8.0, 3.3, 8.6), (7.2, 4.3, 3.6), (15.4, 3.5, 2.3), (18.6, 3.2, 1.6)],
           [(-9, 4.3, 8.0), (-1.6, 5.9, 5.8), (-11.6, 5.4, 2.1), (-4.6, 5.8, 1.6)], fdir=V(1, .04, 0), hdir=V(1, .1, 0))
    p["tail"] = [V(-15, 0, 5.4), V(-17.6, -3.6, 2.4), V(-15.6, -8.4, 1.8), V(-10, -10.6, 1.7), V(-4, -11.4, 1.6), V(2, -11.2, 1.6), V(7.4, -10, 1.7)]
    p["belly"] = 1.05
    return turn(p, yaw)


def CURL():
    p = STAND()
    def P(deg, r, z, sx=1.12): a = math.radians(deg); return V(r * math.cos(a) * sx, r * math.sin(a), z)
    p["spine"] = [P(-28, 9.6, 5.2), P(0, 9.4, 6.0), P(48, 8.8, 6.6), P(96, 8.8, 6.6), P(142, 9.0, 6.2), P(172, 9.4, 6.0)]
    p["neck"] = P(196, 9.8, 5.6); p["head"] = P(228, 10.2, 5.2); p["head_rot"] = head_rot(-40, -16, 16)
    p["fl"] = [P(150, 6.5, 6), P(160, 3.5, 3.6), P(215, 6.0, 2.0), P(240, 7.0, 1.6)]
    p["fr"] = [P(160, 11, 5), P(185, 11, 3), P(222, 12.8, 1.7), P(243, 12.6, 1.5)]
    p["hl"] = [P(8, 7, 6), P(20, 2, 4.5), P(-60, 4.5, 2.0), P(-100, 6.0, 1.6)]
    p["hr"] = [P(-10, 9.5, 5.5), P(-52, 7.6, 5.4), P(-34, 11.2, 2.2), P(-72, 10.6, 1.6)]
    p["fl_dir"] = V(.9, -.4, 0); p["fr_dir"] = V(1, -.1, 0); p["hl_dir"] = V(-1, .1, 0); p["hr_dir"] = V(-1, -.1, 0)
    p["tail"] = [P(-34, 11.4, 4.2), P(-50, 13.4, 2.4), P(-66, 14.6, 1.8), P(-82, 15.2, 1.7), P(-97, 15.2, 1.6), P(-111, 14.8, 1.6), P(-124, 14.4, 1.6)]
    p["belly"] = 1.1; p["blink"] = 1.0
    return p


def EAT():
    p = STAND()
    p["spine"] = [V(-18, 0, 21.8), V(-13.8, 0, 22.2), V(-7, 0, 20.6), V(1, 0, 17.6), V(8, 0, 14.6), V(12.6, 0, 12.8)]
    p["neck"] = V(16.6, 0, 11.4); p["head"] = V(20.4, 0, 9.4); p["head_rot"] = head_rot(-20, -42); p["blink"] = .55
    _limbs(p, [(9.6, 3.4, 13.6), (4.4, 4.8, 8.6), (9.6, 3.7, 3.6), (10.8, 3.7, 1.6)],
           [(-14.2, 3.1, 19.6), (-10.2, 4.9, 12.8), (-17.8, 4.0, 6.8), (-16, 4.0, 1.6)], fdir=V(1, .06, 0), hdir=V(1, .08, 0))
    return p


def CROUCH():
    p = STAND()
    p["spine"] = [V(-17, 0, 16.4), V(-13, 0, 16.6), V(-6, 0, 13.8), V(1.4, 0, 11.4), V(8, 0, 10.2), V(12.4, 0, 10.6)]
    p["neck"] = V(16.4, 0, 11.8); p["head"] = V(20.6, 0, 13.0); p["head_rot"] = head_rot(-20, 0); p["pupil"] = .9; p["whisk"] = .5
    _limbs(p, [(9.6, 3.4, 9.6), (3.2, 4.9, 6.4), (10.2, 3.8, 2.6), (12.4, 3.8, 1.6)],
           [(-13.2, 3.4, 14.2), (-7.2, 5.4, 9.2), (-16.2, 4.4, 4.6), (-12.4, 4.4, 1.6)], fdir=V(1, .06, 0), hdir=V(1, .08, 0))
    p["tail"] = [V(-19, 0, 17), V(-23.6, 0, 14.6), V(-28, 0, 11.6), V(-32.4, 0, 9.4), V(-36.8, 0, 8.6), V(-41, 0, 9.6), V(-44.4, 0, 12)]
    return p


def LEAP():
    p = STAND()
    p["spine"] = [V(-14, 0, 22), V(-10, 0, 23.4), V(-3, 0, 25.4), V(5, 0, 27), V(12, 0, 27.4), V(17, 0, 27.6)]
    p["neck"] = V(21.4, 0, 28.2); p["head"] = V(25.6, 0, 28.6); p["head_rot"] = head_rot(-18, -18); p["pupil"] = .9; p["whisk"] = .6
    _limbs(p, [(14, 3.2, 25), (15.6, 3.8, 18.6), (23.6, 3.6, 18.4), (26.4, 3.6, 17)],
           [(-11, 3.1, 20.6), (-14.4, 4.6, 13.6), (-22, 4.0, 11.4), (-25.4, 4.0, 6.6)], fdir=V(.85, .05, -.5), hdir=V(.4, .05, -.9))
    p["tail"] = [V(-16, 0, 23), V(-20.4, 0, 24.6), V(-25, 0, 25.4), V(-29.6, 0, 25.4), V(-34.2, 0, 26), V(-38.6, 0, 27.8), V(-42, 0, 30.6)]
    return p


def ARCH():
    p = STAND()
    p["spine"] = [V(-13, 0, 25.4), V(-10.4, 0, 28.6), V(-4.6, 0, 32.4), V(2, 0, 32), V(7.4, 0, 28), V(10.8, 0, 26)]
    p["neck"] = V(14.4, 0, 26.4); p["head"] = V(18.0, 0, 28.4); p["head_rot"] = head_rot(-46, -4)
    _limbs(p, [(8.6, 3.2, 24.6), (6.6, 3.8, 16.4), (8.4, 3.5, 5.4), (9.2, 3.5, 1.6)],
           [(-10.6, 3.0, 25.6), (-7.6, 4.4, 16.6), (-13, 3.8, 8.6), (-11.4, 3.8, 1.6)], fdir=V(1, .06, 0), hdir=V(1, .08, 0))
    p["tail"] = [V(-14.8, 0, 27.4), V(-18, 0, 31), V(-19.4, 0, 35.4), V(-19.4, 0, 40), V(-18.6, 0, 44.4), V(-17.2, 0, 48.4), V(-15.2, 0, 51.6)]
    p["puff"] = 1.0; p["ear_back"] = 26.0; p["pupil"] = .95; p["whisk"] = .7
    return p


def BOW():
    p = STAND()
    p["spine"] = [V(-17.6, 0, 26.4), V(-13.8, 0, 26.2), V(-7.4, 0, 21), V(-0.8, 0, 14.4), V(5.4, 0, 9.8), V(9.6, 0, 9.6)]
    p["neck"] = V(13.2, 0, 11.6); p["head"] = V(16.8, 0, 14.4); p["head_rot"] = head_rot(-18, 12); p["blink"] = .85
    _limbs(p, [(7.4, 3.3, 8.6), (12.2, 4.2, 4.2), (20.4, 3.8, 2.6), (23.2, 3.8, 1.6)],
           [(-14, 3.1, 23.4), (-11.4, 4.8, 15.4), (-17.4, 4.0, 7.8), (-15.8, 4.0, 1.6)], fdir=V(1, .06, 0), hdir=V(1, .08, 0))
    p["tail"] = [V(-19.4, 0, 28.4), V(-22.6, 0, 32), V(-24.6, 0, 36), V(-26.6, 0, 40), V(-29.4, 0, 43.4), V(-33, 0, 45.4), V(-36.8, 0, 45.4)]
    return p


# ------------------------------------------------------------------ secondary motion

def tail_sway(p, phase, amp, axis=V(0, 1, 0)):
    n = len(p["tail"])
    for i in range(1, n):
        w = (i / (n - 1)) ** 1.6
        p["tail"][i] = p["tail"][i] + axis * (amp * w * math.sin(phase - i * 0.75))


def breathe(p, ph, amt=1.0):
    p["breath"] = amt * math.sin(ph)
    for i in (2, 3, 4): p["spine"][i] = p["spine"][i] + V(0, 0, 0.10 * amt * math.sin(ph))
    p["head"] = p["head"] + V(0, 0, 0.09 * amt * math.sin(ph - .5)); p["neck"] = p["neck"] + V(0, 0, 0.09 * amt * math.sin(ph - .3))


def look(p, yaw, pitch=0.0, roll=0.0):
    p["head_rot"] = rot((0, 0, 1), yaw) @ p["head_rot"] @ head_rot(0, pitch, roll)


def blink_at(i, frames, at):
    """Quick shut, slower open."""
    d = (i - at) % frames
    return {0: .55, 1: 1.0, 2: .6}.get(d, 0.0)


STRIDE = 13.0  # cm each paw travels on the ground per step; a full cycle covers 2x / duty


def WALK(ph):
    """Lateral-sequence walk: each paw is planted 62% of the cycle."""
    p = STAND(); duty = 0.62
    def foot(q):
        q %= 1.0
        if q < duty: return STRIDE * (0.5 - q / duty), 0.0, 0.0
        s = (q - duty) / (1 - duty); e = smooth(s)
        return STRIDE * (e - 0.5), math.sin(math.pi * s) ** 1.2, s
    for key, off in (("hr", 0.0), ("fr", 0.25), ("hl", 0.5), ("fl", 0.75)):
        dx, up, s = foot(ph + off); hip, mid, low, paw = p[key]; front = key[0] == "f"
        paw = paw + V(dx + (0.5 if front else 1.0), 0, 2.6 * up)
        low = paw + (V(-1.0 - 2.4 * up, 0, 3.6) if front else V(-1.7 - 1.6 * up + .10 * dx, 0, 5.9))
        sw = dx * (0.30 if front else 0.20)
        hip = hip + V(sw * .35, 0, .5 * up)
        # two-bone reach from hip to wrist/hock
        L1, L2 = (7.6, 10.2) if front else (8.2, 9.4)
        d = low - hip; D = min(np.linalg.norm(d), (L1 + L2) * .995); u = unit(d)
        a = (L1 ** 2 - L2 ** 2 + D * D) / (2 * D); h = math.sqrt(max(L1 ** 2 - a * a, 0))
        bend = unit(np.cross(V(0, 1, 0), u)) * (-1 if front else 1)
        if (bend[0] > 0) == front: bend = -bend
        k = hip + u * a + bend * h; k[1] = mid[1]
        p[key] = [hip, k, low, paw]
        p[key + "_dir"] = unit(p[key + "_dir"] + V(0, 0, -1.1 * up * (1 - s)))
    w = TAU * ph
    bob = 0.35 * math.sin(2 * w)
    for i, q in enumerate(p["spine"]):
        p["spine"][i] = q + V(0, 0.55 * math.sin(w + i * 0.9), bob * (1 if i > 2 else -1) * .8)
    p["neck"] = p["neck"] + V(0, 0, .25 * math.sin(2 * w + .6)); p["head"] = p["head"] + V(.35 * math.sin(2 * w), 0, -.6 + .15 * math.sin(2 * w + .8))
    p["tail"] = [V(-20.5, 0, 25.6), V(-24.6, 0, 27), V(-28.8, 0, 28.4), V(-33, 0, 30.4), V(-36.6, 0, 33.4), V(-38.8, 0, 37.2), V(-39, 0, 41.2)]
    tail_sway(p, w, 2.4)
    return p


def UPTAIL(p):
    q = WALK(0); p["tail"] = q["tail"]; return p


def seq(n, f):
    return [f(i / n, i) for i in range(n)]


def path(keys, n):
    """Eases through key poses; includes the first, excludes the last."""
    out = []; m = len(keys) - 1
    for i in range(n):
        x = i / n * m; k = int(x); out.append(lerp(keys[k], keys[k + 1], smooth(x - k)))
    return out


def clips():
    C = {}
    C["walk"] = seq(20, lambda t, i: WALK(t))

    def stand(t, i, n=36):
        p = UPTAIL(STAND()); breathe(p, TAU * 2 * t, .8); tail_sway(p, TAU * t, 2.6)
        look(p, 14 * math.sin(TAU * t) - 6, 3 * math.sin(TAU * 2 * t)); p["blink"] = blink_at(i, n, 20); p["ears"] = (0, 22 if i in (8, 9) else 0)
        return p
    C["stand"] = seq(36, stand)

    def sit(t, i, n=48, blink=30):
        p = SIT(); breathe(p, TAU * 2 * t, .9); tail_sway(p, TAU * 2 * t, .5, V(0.4, -1, 0))
        p["tail"][6] = p["tail"][6] + V(0, 0, 1.6 * max(0, math.sin(TAU * 2 * t)) ** 2)
        g = math.sin(TAU * t); look(p, 20 * g * abs(g) ** .4 * .9, 4 * math.sin(TAU * 2 * t + 1), 4 * math.sin(TAU * t + .7))
        p["blink"] = blink_at(i, n, blink); p["ears"] = (22 if i in (14, 15) else 0, 24 if i in (38, 39) else 0)
        return p
    C["sit"] = seq(48, sit)

    def focus(t, i, n=36):
        p = SIT(); breathe(p, TAU * 2 * t, 1.0); look(p, 2 * math.sin(TAU * t), 2 + math.sin(TAU * t), 3)
        p["blink"] = .34 + .66 * smooth(1.6 * math.sin(TAU * t) - .3) if math.sin(TAU * t) > .19 else .34
        return p
    C["focus"] = seq(36, focus)

    def work(t, i, n=24):
        p = SIT(-8); breathe(p, TAU * t, .8); look(p, 4 * math.sin(TAU * t), -14 + 2 * math.sin(TAU * 2 * t)); p["head"] = p["head"] + V(1.0, 0, -1.2)
        for k, o in (("fr", 0.0), ("fl", .5)):
            u = max(0, math.sin(TAU * (3 * t + o)))
            sh = p[k][0]; pw = V(12.4, p[k][3][1] * .9 - 1, 4.4 + 2.2 * u); wr = pw + V(-3.0, 0, 2.6); p[k] = [sh, sh + V(-.2, 0, -7.2), wr, pw]
        p["blink"] = blink_at(i, n, 15); p["gaze"] = (0, -10)
        return p
    C["work"] = seq(24, work)

    def groom_pose(l):
        p = SIT(); s = p["fr"][0]
        p["head"] = p["head"] + V(-.2, -.8, -2.4 + .9 * l); look(p, -8, -26 + 9 * l, 14); p["blink"] = .92
        h = p["head"] + p["head_rot"] @ V(6.0, -.2, -3.0)
        p["fr"] = [s + V(.6, 0, .6), s + V(3.2, -2.6, -5.6), h + V(-1.2, -1.0, -4.2), h + V(0, -.4, -.6)]; p["fr_dir"] = unit(V(.1, .45, .9))
        return p
    loop = [groom_pose(.5 - .5 * math.cos(TAU * i / 6)) for i in range(6)]
    into = path([SIT(), groom_pose(0)], 7)
    C["groom"] = into + loop * 3 + [groom_pose(0)] + into[:0:-1]

    def bat(t, i, n=26):
        p = SIT(); breathe(p, TAU * t, .7); look(p, 12, -14 + 3 * math.sin(TAU * t)); p["pupil"] = .7; p["whisk"] = .4
        a = smooth(t / .22) if t < .22 else (1 - smooth((t - .22) / .3) if t < .52 else 0); a2 = math.sin(TAU * 2 * t) * a
        s, e, w_, q = p["fr"]; q = lerp(dict(a=[q]), dict(a=[V(14, -3.6, 15 + 2.5 * a2)]), a)["a"][0]
        p["fr"] = [s + V(.8 * a, 0, .5 * a), e + V(5.2 * a, -.6 * a, 1.6 * a), w_ + (V(10.4, -3.6, 13.6) - w_) * a, q]
        tail_sway(p, TAU * t, .8); p["blink"] = blink_at(i, n, 20)
        return p
    C["bat"] = seq(26, bat)

    def loaf(t, i, n=30):
        p = LOAF(); breathe(p, TAU * t, 1.3); p["blink"] = .78 + .22 * smooth(.5 + .8 * math.sin(TAU * t)); d = max(0, math.sin(TAU * t)) ** 2
        p["head"] = p["head"] + V(.3, 0, -1.0 * d); look(p, 0, -5 * d); p["ears"] = (0, 20 if i == 22 else 0)
        return p
    C["loaf"] = seq(30, loaf)

    def curl(t, i, n=30):
        p = CURL(); breathe(p, TAU * t, 1.7); p["ears"] = (0, 24 if i in (12, 13) else 0)
        return p
    C["curl"] = seq(30, curl)

    def eat(t, i):
        p = EAT(); c = abs(math.sin(TAU * t)); p["head"] = p["head"] + V(.25 * c, 0, .55 * c); look(p, 0, 5 * c); tail_sway(p, TAU * t, 1.0); breathe(p, TAU * t, .5)
        return p
    C["eat"] = seq(16, eat)

    def wig(k):
        p = CROUCH(); s = 1.1 * math.sin(k * 2.1)
        for i in (0, 1): p["spine"][i] = p["spine"][i] + V(0, s, 0)
        tail_sway(p, k * 1.3, 4.0); return p
    st = UPTAIL(STAND()); cr = CROUCH(); lp = LEAP(); land = lerp(CROUCH(), STAND(), .25)
    C["pounce"] = path([st, wig(0)], 7) + [wig(k) for k in range(12)] + [lerp(wig(12), lp, x) for x in (0, .3, .7)] + \
        [lerp(lp, land, x) for x in (0, .12, .45, .8)] + path([land, lerp(land, CROUCH(), .5), st], 9)

    def arch(t, i):
        p = ARCH(); s = math.sin(TAU * 2 * t); move(p, V(.18 * s, 0, .12 * s), ("spine", "neck", "head")); tail_sway(p, TAU * 2 * t, .8); p["breath"] = s
        return p
    C["arch"] = seq(12, arch)
    C["stretch"] = path([st, BOW()], 12) + [lerp(BOW(), BOW(), 0)] * 1 + path([BOW(), st], 14)

    C["stand_to_sit"] = path([st, SIT()], 14) + [SIT()]
    C["sit_to_loaf"] = path([SIT(), LOAF()], 14) + [LOAF()]
    C["loaf_to_curl"] = path([LOAF(), CURL()], 16) + [CURL()]
    C["stand_to_eat"] = path([st, EAT()], 9) + [EAT()]
    C["stand_to_arch"] = path([st, ARCH()], 5) + [ARCH()]
    return C
