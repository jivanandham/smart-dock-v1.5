"""Blender (bpy) scene: turns a pose into a lit, furry cat."""
import sys, os, math, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import numpy as np, bpy
from mathutils import Matrix, Vector
from scipy.spatial import cKDTree
from skimage import measure
from catbody import *
from catcoat import *


def reset(w, h, samples):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = "CYCLES"; c = s.cycles
    c.device = "CPU"; c.samples = samples; c.use_adaptive_sampling = True; c.adaptive_threshold = 0.03
    c.use_denoising = True; c.denoiser = "OPENIMAGEDENOISE"
    c.max_bounces = 6; c.diffuse_bounces = 3; c.glossy_bounces = 2; c.transmission_bounces = 5; c.transparent_max_bounces = 8
    s.render.film_transparent = True
    s.render.resolution_x, s.render.resolution_y, s.render.resolution_percentage = w, h, 100
    s.render.image_settings.file_format = "PNG"; s.render.image_settings.color_mode = "RGBA"
    s.view_settings.view_transform = "AgX"; s.view_settings.look = "AgX - Medium High Contrast"; s.view_settings.exposure = 0.35
    s.render.use_persistent_data = False
    s.cycles_curves.shape = "RIBBONS"
    return s


def nodes(name):
    m = bpy.data.materials.new(name); m.use_nodes = True
    t = m.node_tree; t.nodes.clear()
    o = t.nodes.new("ShaderNodeOutputMaterial")
    return m, t, o


def principled(name, col, rough=0.5, sss=0.0, coat=0.0):
    m, t, o = nodes(name); b = t.nodes.new("ShaderNodeBsdfPrincipled")
    b.inputs["Base Color"].default_value = (*col, 1); b.inputs["Roughness"].default_value = rough
    b.inputs["Subsurface Weight"].default_value = sss; b.inputs["Subsurface Radius"].default_value = (0.4, 0.15, 0.08)
    b.inputs["Coat Weight"].default_value = coat; b.inputs["Coat Roughness"].default_value = 0.15
    t.links.new(b.outputs[0], o.inputs[0]); return m


def fur_material():
    m, t, o = nodes("fur"); h = t.nodes.new("ShaderNodeBsdfHairPrincipled")
    h.model = "CHIANG"; h.parametrization = "COLOR"
    a = t.nodes.new("ShaderNodeAttribute"); a.attribute_name = "col"
    # agouti banding: darker root, paler tip
    info = t.nodes.new("ShaderNodeHairInfo"); ramp = t.nodes.new("ShaderNodeMapRange")
    ramp.inputs[3].default_value = 0.62; ramp.inputs[4].default_value = 1.12
    mul = t.nodes.new("ShaderNodeVectorMath"); mul.operation = "SCALE"
    t.links.new(info.outputs["Intercept"], ramp.inputs[0]); t.links.new(a.outputs["Color"], mul.inputs[0])
    t.links.new(ramp.outputs[0], mul.inputs["Scale"]); t.links.new(mul.outputs[0], h.inputs["Color"])
    h.inputs["Roughness"].default_value = 0.42; h.inputs["Radial Roughness"].default_value = 0.6
    h.inputs["Coat"].default_value = 0.0
    t.links.new(h.outputs[0], o.inputs[0]); return m


def eye_material(pupil, iris=("b8874a", "8a5a2c", "4a2c14")):
    """Iris with radial fibres, slit pupil and a wet cornea. Object x axis = gaze direction."""
    m, t, o = nodes("eye"); N = t.nodes; L = t.links
    tc = N.new("ShaderNodeTexCoord"); sep = N.new("ShaderNodeSeparateXYZ"); L.new(tc.outputs["Object"], sep.inputs[0])
    def math_(op, a, b=None, c=None):
        n = N.new("ShaderNodeMath"); n.operation = op
        for i, v in enumerate((a, b, c)):
            if v is None: continue
            if isinstance(v, (int, float)): n.inputs[i].default_value = v
            else: L.new(v, n.inputs[i])
        return n.outputs[0]
    y, z = sep.outputs[1], sep.outputs[2]
    r = math_("SQRT", math_("ADD", math_("MULTIPLY", y, y), math_("MULTIPLY", z, z)))
    ang = math_("ARCTAN2", y, z)
    cmb = N.new("ShaderNodeCombineXYZ"); L.new(math_("MULTIPLY", math_("COSINE", ang), 9.0), cmb.inputs[0]); L.new(math_("MULTIPLY", math_("SINE", ang), 9.0), cmb.inputs[1]); L.new(math_("MULTIPLY", r, 1.5), cmb.inputs[2])
    noi = N.new("ShaderNodeTexNoise"); noi.inputs["Scale"].default_value = 1.6; noi.inputs["Detail"].default_value = 5; L.new(cmb.outputs[0], noi.inputs["Vector"])
    f = math_("ADD", math_("DIVIDE", r, EYE_R * 0.98), math_("MULTIPLY", math_("SUBTRACT", noi.outputs[0], 0.5), 0.42))
    ramp = N.new("ShaderNodeValToRGB"); L.new(f, ramp.inputs[0]); e = ramp.color_ramp.elements
    a, b, c = (tuple(lin(q)) + (1,) for q in iris)
    e[0].position = 0.12; e[0].color = a; e[1].position = 0.95; e[1].color = (0.006, 0.004, 0.003, 1)
    k = e.new(0.52); k.color = b; k = e.new(0.80); k.color = c
    # vertical slit that rounds out as it opens
    pw = EYE_R * (0.05 + 0.62 * pupil); ph = EYE_R * (0.74 + 0.02 * pupil)
    q = math_("ADD", math_("POWER", math_("DIVIDE", math_("ABSOLUTE", y), pw), 1.6), math_("POWER", math_("DIVIDE", math_("ABSOLUTE", z), ph), 2.0))
    pm = N.new("ShaderNodeMapRange"); pm.inputs[1].default_value = 0.86; pm.inputs[2].default_value = 1.08; L.new(q, pm.inputs[0])
    mix = N.new("ShaderNodeMix"); mix.data_type = "RGBA"; L.new(pm.outputs[0], mix.inputs[0]); mix.inputs[6].default_value = (0.002, 0.002, 0.002, 1); L.new(ramp.outputs[0], mix.inputs[7])
    p = N.new("ShaderNodeBsdfPrincipled"); L.new(mix.outputs[2], p.inputs["Base Color"])
    p.inputs["Roughness"].default_value = 0.35; p.inputs["Specular IOR Level"].default_value = 0.2
    p.inputs["Coat Weight"].default_value = 1.0; p.inputs["Coat Roughness"].default_value = 0.015; p.inputs["Coat IOR"].default_value = 1.38
    L.new(mix.outputs[2], p.inputs["Emission Color"]); p.inputs["Emission Strength"].default_value = 0.12
    L.new(p.outputs[0], o.inputs[0]); return m


def area(name, loc, target, size, power, col):
    l = bpy.data.lights.new(name, "AREA"); l.size = size; l.energy = power; l.color = col
    ob = bpy.data.objects.new(name, l); ob.location = loc
    ob.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()
    bpy.context.collection.objects.link(ob); return ob


def lights(focus, k=1.0):
    f = np.array(focus, float)
    area("key", f + V(55, -75, 75), f, 45, 80000 * k, (1.0, 0.93, 0.84))
    area("fill", f + V(-50, -90, 15), f, 90, 22000 * k, (0.80, 0.88, 1.0))
    area("rim", f + V(-45, 80, 65), f, 40, 42000 * k, (1.0, 0.92, 0.80))
    area("rim2", f + V(75, 60, 30), f, 40, 50000 * k, (0.86, 0.92, 1.0))
    w = bpy.data.worlds.new("w"); bpy.context.scene.world = w; w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.5, 0.55, 0.65, 1); w.node_tree.nodes["Background"].inputs[1].default_value = 0.28


def camera(target, az, el, dist, lens=85):
    """az: degrees from the cat's right side towards its front."""
    a, e = math.radians(az), math.radians(el)
    p = np.array(target) + dist * V(math.sin(a) * math.cos(e), -math.cos(a) * math.cos(e), math.sin(e))
    c = bpy.data.cameras.new("cam"); c.lens = lens; c.clip_end = 5000
    ob = bpy.data.objects.new("cam", c); ob.location = p
    ob.rotation_euler = (Vector(target) - Vector(p)).to_track_quat("-Z", "Y").to_euler()
    bpy.context.collection.objects.link(ob); bpy.context.scene.camera = ob
    return p


def mesh_obj(name, v, f, mat, smooth=True):
    me = bpy.data.meshes.new(name); f = np.asarray(f, np.int32); m, k = f.shape
    me.vertices.add(len(v)); me.vertices.foreach_set("co", np.asarray(v, np.float32).reshape(-1))
    me.loops.add(m * k); me.loops.foreach_set("vertex_index", f.reshape(-1))
    me.polygons.add(m); me.polygons.foreach_set("loop_start", np.arange(0, m * k, k, dtype=np.int32))
    me.update(calc_edges=True); me.materials.append(mat)
    if smooth: me.shade_smooth()
    ob = bpy.data.objects.new(name, me); bpy.context.collection.objects.link(ob); return ob


def iso(prims, lo, hi, res, off):
    ax = [np.arange(lo[i], hi[i] + res, res) for i in range(3)]
    G = np.stack(np.meshgrid(*ax, indexing="ij"), -1)
    d = sdf(G.reshape(-1, 3), prims, GROUP_K).reshape(G.shape[:3])
    v, f, _, _ = measure.marching_cubes(d, -off, spacing=(res,) * 3)
    return v + np.array(lo), f


def tint(ob, tree, cols):
    """Paints skin with the colour of the nearest fur so thin spots never show."""
    me = ob.data; co = np.empty(len(me.vertices) * 3); me.vertices.foreach_get("co", co)
    _, i = tree.query(co.reshape(-1, 3), k=3, workers=-1)
    a = me.attributes.new("col", "FLOAT_COLOR", "POINT")
    a.data.foreach_set("color", np.concatenate([cols[i].mean(1) * 0.6, np.ones((len(i), 1))], 1).reshape(-1).astype(np.float32))


def skin_material():
    m = principled("skin", (1, 1, 1), 0.8); t = m.node_tree
    a = t.nodes.new("ShaderNodeAttribute"); a.attribute_name = "col"
    t.links.new(a.outputs["Color"], next(n for n in t.nodes if n.type == "BSDF_PRINCIPLED").inputs["Base Color"]); return m


def curves(name, pts, rad, col, mat):
    n, k, _ = pts.shape
    c = bpy.data.hair_curves.new(name); c.add_curves([k] * n)
    c.attributes["position"].data.foreach_set("vector", pts.reshape(-1).astype(np.float32)) if "position" in c.attributes else c.points.foreach_set("position", pts.reshape(-1).astype(np.float32))
    a = c.attributes.get("radius") or c.attributes.new("radius", "FLOAT", "POINT")
    a.data.foreach_set("value", rad.reshape(-1).astype(np.float32))
    a = c.attributes.new("col", "FLOAT_COLOR", "CURVE")
    a.data.foreach_set("color", np.concatenate([col, np.ones((n, 1))], 1).reshape(-1).astype(np.float32))
    c.materials.append(mat)
    ob = bpy.data.objects.new(name, c); bpy.context.collection.objects.link(ob); return ob


# ------------------------------------------------------------------ ears, whiskers

def ear_surface(side, twist=0.0, back=0.0, nu=33, nv=21):
    """Cupped ear in head space: returns grid (nv, nu, 3) of the outer surface, opening forward/outward."""
    H = 5.0
    base = V(-0.7, 2.45 * side, 2.35)
    up = unit(V(-0.10 - 0.012 * back, (0.52 + 0.012 * back) * side, 1.0 - 0.006 * back))
    fwd = unit(rot((0, 0, 1), (30 + twist + 0.9 * back) * side) @ V(1, 0, 0)); fwd = unit(fwd - up * (fwd @ up))
    out = np.cross(up, fwd) * side          # towards the outer edge
    G = np.empty((nv, nu, 3))
    for i, v in enumerate(np.linspace(0, 1, nv)):
        w = 2.15 * (1 - v ** 2.4) ** 0.72 + 0.04
        depth = 1.5 * (1 - v ** 1.5) + 0.04
        for j, u in enumerate(np.linspace(-1, 1, nu)):
            a = u * math.radians(100)
            p = out * (math.sin(a) * w * 1.0) - fwd * (math.cos(a) * depth)
            G[i, j] = base + up * (v * H - 0.55 * (1 - v)) + p - fwd * (0.5 * v * v) - out * 0.35 * v
    return G


def ear_parts(pose, rng):
    H, c = pose["head_rot"], pose["head"]
    skins, S, R, C = [], [], [], []
    for sd, tw in ((1, pose["ears"][0]), (-1, pose["ears"][1])):
        G = ear_surface(sd, tw, pose["ear_back"])
        W = c + (G * HEAD_S) @ H.T
        nv, nu = G.shape[:2]
        du = np.gradient(W, axis=1); dv = np.gradient(W, axis=0)
        N = np.cross(du, dv); N /= np.linalg.norm(N, axis=2)[..., None] + 1e-9
        centre = W.mean(1, keepdims=True)
        N *= np.sign(((W - centre) * N).sum(-1).mean()) or 1
        uu, vv = np.linspace(-1, 1, nu)[None, :, None], np.linspace(0, 1, nv)[:, None, None]
        inner = W - N * 0.12 * (1 - np.abs(uu) ** 8) * (1 - vv ** 8)
        idx = np.arange(nv * nu).reshape(nv, nu)
        q = np.stack([idx[:-1, :-1], idx[:-1, 1:], idx[1:, 1:], idx[1:, :-1]], -1).reshape(-1, 4)
        skins.append((W.reshape(-1, 3), inner.reshape(-1, 3), q))
        def at(A, v, u):
            y = v * (nv - 1); x = (u + 1) / 2 * (nu - 1); i = np.clip(y.astype(int), 0, nv - 2); j = np.clip(x.astype(int), 0, nu - 2); a = (y - i)[:, None]; b = (x - j)[:, None]
            return (A[i, j] * (1 - b) + A[i, j + 1] * b) * (1 - a) + (A[i + 1, j] * (1 - b) + A[i + 1, j + 1] * b) * a
        # outer fur
        n = 9000; v = 1 - np.sqrt(1 - rng.random(n) * 0.985); u = rng.uniform(-1, 1, n)
        P, Nn, T = at(W, v, u), unit_rows(at(N, v, u)), unit_rows(at(dv, v, u))
        l = (0.62 - 0.30 * v) * (0.7 + 0.5 * rng.random(n)); a = np.radians(14)
        p = np.stack([P + T * (np.cos(a) * l * q)[:, None] + Nn * (np.sin(a) * l * q)[:, None] for q in np.linspace(0, 1, SEG)], 1)
        cc = BASE * 0.92 + 0 * P; edge = sstep(0.72, 0.97, np.abs(u))[:, None]; cc = cc * (1 - edge * .6) + LIGHT * edge * .6; tip = sstep(0.75, 0.95, v)[:, None]; cc = cc * (1 - .4 * tip) + LIGHT * .4 * tip
        S.append(p); C.append(cc * (0.8 + 0.4 * rng.random((n, 1)))); R.append(np.tile(0.017 * np.array([1, 1, .85, .55, .12]), (n, 1)))
        # rim fur, both sides of the edge
        n = 2600; v = rng.random(n) * 0.97; u = np.sign(rng.random(n) - .5) * rng.uniform(0.93, 1.0, n)
        P, Nn, T = at(W, v, u), unit_rows(at(N, v, u)), unit_rows(at(dv, v, u)); O = unit_rows(at(du, v, u)) * np.sign(u)[:, None]
        l = 0.30 * (0.6 + 0.7 * rng.random(n))
        d = unit_rows(T * 0.8 + O * 0.35 + Nn * 0.1)
        S.append(np.stack([P + d * (l * q)[:, None] for q in np.linspace(0, 1, SEG)], 1)); C.append(LIGHT * (0.85 + 0.3 * rng.random((n, 1)))); R.append(np.tile(0.015 * np.array([1, 1, .85, .55, .12]), (n, 1)))
        # long pale furnishings growing from the inner (front) edge across the opening
        n = 1100; v = rng.random(n) ** 1.3 * 0.66; u = -rng.uniform(0.55, 0.98, n)
        P = at(inner, v, u); T = unit_rows(at(dv, v, u)); O = unit_rows(at(du, v, u)); Nn = unit_rows(at(N, v, u))
        l = (2.2 - 1.6 * v) * (0.6 + 0.6 * rng.random(n)); d = unit_rows(T * 0.75 + O * (0.45 + 0.5 * rng.random((n, 1))) - Nn * 0.55)
        S.append(np.stack([P + d * (l * q)[:, None] + O * (0.35 * l * q * q)[:, None] for q in np.linspace(0, 1, SEG)], 1)); C.append(np.tile(WHITE, (n, 1)) * (0.85 + .15 * rng.random((n, 1)))); R.append(np.tile(0.019 * np.array([1, 1, .8, .5, .1]), (n, 1)))
        # fine short down inside
        n = 1800; v = rng.random(n) * 0.9; u = rng.uniform(-0.95, 0.95, n); P = at(inner, v, u); T = unit_rows(at(dv, v, u)); Nn = unit_rows(at(N, v, u)); l = 0.28 * (0.6 + .6 * rng.random(n))
        S.append(np.stack([P + unit_rows(T - Nn * 0.4) * (l * q)[:, None] for q in np.linspace(0, 1, SEG)], 1)); C.append(np.tile(CREAM, (n, 1))); R.append(np.tile(0.009 * np.array([1, 1, .8, .5, .1]), (n, 1)))
    return skins, np.concatenate(S), np.concatenate(R), np.concatenate(C)


def whiskers(pose, rng):
    H, c = pose["head_rot"], pose["head"]; S = []; R = []; tw = pose.get("whisk", 0.0)
    prof = np.array([1, .92, .8, .6, .15])
    for sd in (1, -1):
        for row in range(4):
            for k in range(4 if row < 3 else 3):
                p = V(4.55 - 0.42 * k, (1.30 + 0.17 * k) * sd, -1.28 - 0.27 * row)
                d = unit(V(0.18 - 0.30 * k + 0.5 * tw, 1.0 * sd, 0.30 - 0.24 * row + 0.05 * rng.normal()))
                l = (3.8 + 1.15 * k) * rng.uniform(.88, 1.1)
                S.append([p + d * l * q + V(-0.9, 0, -0.75) * (q * q) * (l / 6) for q in np.linspace(0, 1, SEG)]); R.append(0.026 * prof)
        for k in range(4):
            p = V(2.9 - 0.25 * k, (1.55 + 0.3 * k) * sd, 2.0); d = unit(V(0.45, 0.45 * sd, 1 - .1 * k)); l = 2.6
            S.append([p + d * l * q + V(-0.8, 0.2 * sd, 0) * q * q for q in np.linspace(0, 1, SEG)]); R.append(0.016 * prof)
    S = np.array(S); S = c + (S * HEAD_S) @ H.T
    return S, np.array(R), np.tile(V(.95, .93, .9), (len(S), 1))


def rim_curve(side, opening):
    """Points along the eyelid margin in head space."""
    F = eye_frame(side); c = EYE_C * V(1, side, 1); A = 50.0; pts = []
    s = np.radians(12)
    for top in (1, 0):
        rng_ = np.linspace(-A, A, 40) if top else np.linspace(A, -A, 40)
        for a in rng_:
            q = max(1 - (a / A) ** 2, 0)
            b = opening[0] * q ** 0.62 if top else -opening[1] * q ** 0.75
            aa, bb = a * math.cos(s) - b * math.sin(s), a * math.sin(s) + b * math.cos(s)
            aa, bb = math.radians(aa), math.radians(bb)
            d = V(math.cos(aa) * math.cos(bb), math.sin(aa) * math.cos(bb) * side, math.sin(bb))
            pts.append(c + F.T @ d * (EYE_R + 0.07))
    return np.array(pts)


_STATE = {}


def cat(pose, density=1.0, view=None):
    """Adds the whole cat to the current scene."""
    rng = np.random.default_rng(5)
    if "roots" not in _STATE or _STATE["density"] != density:
        rest = stand_pose(); b0 = build(rest); roots = fur_roots(b0, density)
        _STATE.update(roots=roots, style=style(roots, b0, rest), density=density)
    body = build(pose); prims = body.arrays()
    H, c = pose["head_rot"], pose["head"]
    def W(p): return c + (np.asarray(p) * HEAD_S) @ H.T
    up_open = OPEN_U * (1 - pose["blink"]) - 20 * pose["blink"]; lo_open = OPEN_L * (1 - 0.35 * pose["blink"])
    opening = (up_open, lo_open)
    skin = skin_material(); ear_m = principled("earback", BASE * 0.7, 0.8); dark = principled("rim", lin("4a2c22"), 0.38, coat=0.4)
    nose_m = principled("nose", lin("d98a84"), 0.42, 0.35, coat=0.35); pink = principled("ear", lin("dba59b"), 0.6, 0.5)
    fur = fur_material()
    # under-skin (hidden by fur almost everywhere)
    pts = prims[:, 3:6]; ends = pts + prims[:, 6:9] * prims[:, 15:16]; allp = np.concatenate([pts, ends])
    v, f = iso(prims, allp.min(0) - 7, allp.max(0) + 7, 0.42, 0.10)
    h = head_local(v, pose); far = ((h / V(6.2, 4.6, 4.8)) ** 2).sum(1) > 1; f = f[far[f].any(1)]
    body_ob = mesh_obj("skin", v, f, skin)
    lo = pose["head"] - 7.5; hi = pose["head"] + 7.5
    v, f = iso(prims, lo, hi, 0.11, 0.03); h = head_local(v, pose)
    cut = np.zeros(len(v), bool)
    for sd in (1, -1):
        e = eye_local(h, sd); cut |= (almond(e, *opening) > 0) & (np.linalg.norm(e, axis=1) < 2.0)
    zone = (((h / V(6.6, 5.4, 5.2)) ** 2).sum(1) < 1) & ~cut
    f = f[zone[f].all(1)]; fc = h[f].mean(1)
    ob = mesh_obj("face", v, f, skin); me = ob.data
    me.materials.append(nose_m); me.materials.append(dark)
    leather = np.linalg.norm((fc - V(5.55, 0, -0.95)) / V(0.62, 0.70, 0.49), axis=1) < 1.0
    seam = (fc[:, 0] > 3.6) & ((np.abs(fc[:, 2] - mouth_z(np.abs(fc[:, 1]))) < 0.12) & (np.abs(fc[:, 1]) < 1.2) | (np.abs(fc[:, 1]) < 0.09) & (fc[:, 2] < -1.2) & (fc[:, 2] > -2.1))
    nos = np.zeros(len(fc), bool)
    for sd in (1, -1): nos |= np.linalg.norm((fc - V(5.77, 0.36 * sd, -1.02)) / V(0.4, 0.15, 0.09), axis=1) < 1
    me.polygons.foreach_set("material_index", np.where(nos | seam, 2, np.where(leather, 1, 0)).astype(np.int32))
    # eyes
    for sd in (1, -1):
        em = eye_material(pose["pupil"]) if sd == 1 else em
        F = eye_frame(sd); gz = rot((0, 0, 1), pose["gaze"][0] - 11 * sd) @ rot((0, 1, 0), -pose["gaze"][1])
        bpy.ops.mesh.primitive_uv_sphere_add(segments=64, ring_count=48, radius=EYE_R)
        eo = bpy.context.object; eo.data.materials.append(em); eo.data.shade_smooth()
        M = H @ F.T @ gz
        eo.matrix_world = Matrix.Translation(Vector(W(EYE_C * V(1, sd, 1)))) @ Matrix(M.tolist()).to_4x4()
        cu = bpy.data.curves.new("lidrim", "CURVE"); cu.dimensions = "3D"; cu.bevel_depth = 0.10; cu.bevel_resolution = 3
        rp = W(rim_curve(sd, opening)); sp = cu.splines.new("POLY"); sp.points.add(len(rp) - 1); sp.use_cyclic_u = True
        sp.points.foreach_set("co", np.concatenate([rp, np.ones((len(rp), 1))], 1).reshape(-1)); cu.materials.append(dark)
        bpy.context.collection.objects.link(bpy.data.objects.new("lidrim", cu))
    # ears
    skins, es, er, ec = ear_parts(pose, rng)
    for o_, i_, q in skins:
        mesh_obj("ear_out", o_, q, ear_m); mesh_obj("ear_in", i_, q, pink)
    curves("earfur", es, er, ec, fur)
    ws, wr, wc = whiskers(pose, rng); curves("whiskers", ws, wr, wc, principled("whisker", V(.9, .88, .85), .3))
    p, r, col = strands(_STATE["roots"], _STATE["style"], body, pose, view, opening)
    curves("fur", p, r, col, fur)
    tree = cKDTree(p[:, 0]); tint(body_ob, tree, col); tint(ob, tree, col)
    return len(p)


def render(path):
    s = bpy.context.scene; s.render.filepath = path; t = time.time(); bpy.ops.render.render(write_still=True); return time.time() - t
