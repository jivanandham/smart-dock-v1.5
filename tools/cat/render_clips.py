"""
Renders the companion clips to PNG frames plus per-frame anchors.

  python render_clips.py OUT_DIR WORKER WORKERS [clip ...]

Restartable: frames that already exist are skipped. Needs: bpy numba scikit-image scipy pillow.
"""
import json
from scene import *
from poses import *

W, H, SPP, DENSITY = 800, 680, 20, 0.5
TARGET = (-5, 0, 24.5); AZ, EL, DIST, LENS = 24, 9, 420, 190


def screen(cam_pos, p):
    """World point -> pixels."""
    f = unit(np.array(TARGET, float) - cam_pos); r = unit(np.cross(f, V(0, 0, 1))); u = np.cross(r, f)
    d = np.asarray(p, float) - cam_pos; k = LENS / 36.0 * W / (d @ f)
    return [W / 2 + (d @ r) * k, H / 2 - (d @ u) * k]


def anchors(pose, cam):
    H_, c = pose["head_rot"], pose["head"]
    at = lambda *q: screen(cam, c + H_ @ (V(*q) * HEAD_S))
    return dict(head=at(0, 0, 0), top=at(-.6, 0, 4.0), neck=screen(cam, pose["neck"]), face=float(unit(cam - c) @ (H_ @ V(1, 0, 0))),
                eyes=[at(3.35, 2.15 * s, .42) for s in (1, -1)], muzzle=[at(5.0, 1.25 * s, -1.5) for s in (1, -1)], eye_r=1.4 * HEAD_S * LENS / 36.0 * W / DIST)


if __name__ == "__main__":
    out, me, n = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]); only = sys.argv[4:]
    C = clips(); jobs = [(k, i) for k in (only or C) for i in range(len(C[k]))]
    os.makedirs(out, exist_ok=True)
    if me == 0:
        cam = np.array(TARGET) + DIST * V(math.sin(math.radians(AZ)) * math.cos(math.radians(EL)), -math.cos(math.radians(AZ)) * math.cos(math.radians(EL)), math.sin(math.radians(EL)))
        meta = dict(w=W, h=H, px_per_cm=LENS / 36.0 * W / DIST, origin=screen(cam, (0, 0, 0)), stride_cm=STRIDE / 0.62 * 1.0, clips={k: [anchors(p, cam) for p in C[k]] for k in C})
        json.dump(meta, open(f"{out}/anchors.json", "w"))
    for j, (k, i) in enumerate(jobs):
        f = f"{out}/{k}_{i:03d}.png"
        if j % n != me or os.path.exists(f): continue
        reset(W, H, SPP); bpy.context.scene.render.threads_mode = "FIXED"; bpy.context.scene.render.threads = 2
        v = camera(TARGET, AZ, EL, DIST, LENS); lights((0, 0, 16)); t = time.time(); cat(C[k][i], DENSITY, v); t1 = time.time()
        render(f + ".tmp.png"); os.replace(f + ".tmp.png", f); print("DONE", k, i, round(t1 - t, 1), round(time.time() - t1, 1), flush=True)
