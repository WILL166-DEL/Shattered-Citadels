"""Generates the boss models (Java geometry + textures), the dragon skin, block/item textures and the icon.

Run from the repository root:  python3 tools/make_models.py
Needs: pip install pillow numpy
"""
import math, os, random, sys
from PIL import Image
import numpy as np

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src")
TEX = os.path.join(ROOT, "main/resources/assets/shatteredcitadels/textures")
JAVA = os.path.join(ROOT, "client/java/dev/shatteredcitadels/client/model/BossGeometry.java")
SIZE = 256
BONES = ["body", "head", "left_arm", "right_arm", "left_leg", "right_leg", "orbit1", "orbit2", "orbit3", "orbit4"]
PARENT = {"head": "body", "left_arm": "body", "right_arm": "body"}


def sym(boxes):
    """Adds the mirror image of every box across x = 0."""
    return boxes + [(-x - w, y, z, w, h, d, m) for x, y, z, w, h, d, m in boxes]


SHARD = [(-2, -6, -2, 4, 12, 4, "accent")]
# bone -> (pivot, [(x, y, z, w, h, d, material)]) in model pixels, y down, feet at y = 24
MODELS = {
    "bastion_colossus": dict(
        stone=(58, 78, 82), accent=(96, 138, 128), glow=(120, 255, 226), dark=(28, 38, 44), eyes=[(2, 4, 2, 2), (6, 4, 2, 2)], bones={
            "body": ((0, -12, 0), [(-14, -22, -8, 28, 18, 16, "stone"), (-8, -4, -5, 16, 8, 10, "dark"), (-4, -17, -10, 8, 8, 3, "glow"),
                                   (-7, -20, -9, 14, 14, 2, "accent")] + sym([(9, -28, -9, 13, 9, 18, "accent"), (12, -32, -4, 6, 5, 8, "stone")])),
            "head": ((0, -22, -6), [(-5, -8, -7, 10, 10, 10, "stone"), (-6, -10, -8, 12, 4, 4, "accent"), (-4, 1, -8, 8, 3, 4, "dark")]),
            "left_arm": ((19, -18, 0), [(-4, -2, -4, 8, 18, 8, "stone"), (-6, 15, -6, 12, 17, 12, "accent"), (-5, 20, -7, 10, 5, 14, "glow")]),
            "right_arm": ((-19, -18, 0), [(-4, -2, -4, 8, 18, 8, "stone"), (-6, 15, -6, 12, 17, 12, "accent"), (-5, 20, -7, 10, 5, 14, "glow")]),
            "left_leg": ((7, -8, 0), [(-5, 0, -5, 10, 18, 10, "stone"), (-6, 17, -8, 12, 15, 15, "accent")]),
            "right_leg": ((-7, -8, 0), [(-5, 0, -5, 10, 18, 10, "stone"), (-6, 17, -8, 12, 15, 15, "accent")])}),
    "caldera_forgemaster": dict(
        stone=(52, 42, 44), accent=(120, 74, 44), glow=(255, 150, 30), dark=(26, 20, 24), eyes=[(2, 4, 2, 1), (6, 4, 2, 1), (3, 7, 4, 1)], bones={
            "body": ((0, -10, 0), [(-12, -20, -8, 24, 20, 16, "stone"), (-7, -15, -9, 14, 11, 3, "glow"), (-9, -17, -10, 18, 2, 3, "accent"),
                                   (-9, -4, -10, 18, 2, 3, "accent")] + sym([(4, -36, 3, 6, 18, 6, "dark"), (5, -38, 4, 4, 3, 4, "glow"), (9, -24, -7, 10, 8, 14, "accent")])),
            "head": ((0, -20, -4), [(-5, -9, -6, 10, 10, 10, "stone"), (-1, -14, -7, 2, 7, 12, "accent"), (-6, -4, -7, 12, 2, 3, "accent")]),
            "left_arm": ((17, -17, 0), [(-4, -2, -4, 8, 16, 8, "stone"), (-5, 12, -5, 10, 18, 10, "dark"), (-3, 28, -3, 6, 3, 6, "glow")]),
            "right_arm": ((-17, -17, 0), [(-4, -2, -4, 8, 22, 8, "stone"), (-2, 18, -16, 4, 4, 22, "dark"), (-7, 13, -28, 14, 14, 13, "accent"), (-5, 15, -29, 10, 10, 2, "glow")]),
            "left_leg": ((6, -10, 0), [(-5, 0, -5, 10, 20, 10, "dark"), (-6, 19, -7, 12, 15, 14, "stone")]),
            "right_leg": ((-6, -10, 0), [(-5, 0, -5, 10, 20, 10, "dark"), (-6, 19, -7, 12, 15, 14, "stone")])}),
    "storm_herald": dict(
        stone=(62, 72, 104), accent=(214, 222, 236), glow=(150, 214, 255), dark=(30, 34, 58), eyes=[(1, 4, 3, 2), (6, 4, 3, 2)], bones={
            "body": ((0, -14, 0), [(-7, -14, -4, 14, 14, 8, "accent"), (-8, 0, -5, 16, 11, 10, "stone"), (-6, 11, -4, 12, 10, 8, "stone"), (-4, 21, -3, 8, 9, 6, "dark"),
                                   (-3, -11, -6, 6, 6, 3, "glow")] + sym([(5, -18, -5, 7, 6, 10, "stone")])),
            "head": ((0, -14, 0), [(-5, -10, -5, 10, 10, 10, "dark"), (-1, -22, -1, 2, 13, 2, "glow"), (-6, -11, -6, 12, 3, 12, "accent")] + sym([(5, -18, -1, 2, 10, 2, "glow")])),
            "left_arm": ((10, -13, 0), [(-3, 0, -3, 6, 18, 6, "stone"), (-4, 12, -4, 8, 4, 8, "accent"), (-2, 18, -2, 4, 5, 4, "glow")]),
            "right_arm": ((-10, -13, 0), [(-3, 0, -3, 6, 18, 6, "stone"), (-4, 12, -4, 8, 4, 8, "accent"), (-2, 18, -2, 4, 5, 4, "glow")]),
            **{f"orbit{i}": ((0, -16, 0), [(-2, -8, -2, 4, 16, 4, "accent"), (-1, -10, -1, 2, 20, 2, "glow")]) for i in range(1, 5)}}),
    "abyssal_monolith": dict(
        stone=(34, 28, 48), accent=(74, 48, 108), glow=(214, 92, 255), dark=(14, 11, 22), eyes=[], bones={
            "body": ((0, -8, 0), [(-9, -30, -6, 18, 42, 12, "stone"), (-6, -38, -4, 12, 9, 8, "accent"), (-6, 11, -4, 12, 9, 8, "accent"), (-6, -19, -7, 12, 12, 2, "dark"),
                                  (-10, -27, -7, 20, 3, 14, "accent"), (-10, 5, -7, 20, 3, 14, "accent"), (-1, -5, -7, 2, 14, 2, "glow"), (-1, -29, -7, 2, 9, 2, "glow")]),
            "head": ((0, -13, -8), [(-4, -4, -1, 8, 8, 2, "glow"), (-1, -3, -2, 2, 6, 1, "dark")]),
            "left_arm": ((17, -10, 0), [(-4, -14, -4, 8, 28, 8, "stone"), (-5, -2, -5, 10, 4, 10, "glow")]),
            "right_arm": ((-17, -10, 0), [(-4, -14, -4, 8, 28, 8, "stone"), (-5, -2, -5, 10, 4, 10, "glow")]),
            **{f"orbit{i}": ((0, -14, 0), [(-4, -4, -4, 8, 8, 8, "accent"), (-2, -2, -5, 4, 4, 10, "glow")]) for i in range(1, 5)}}),
    "world_shatterer": dict(
        stone=(70, 62, 78), accent=(206, 170, 84), glow=(255, 92, 120), dark=(30, 24, 36), eyes=[(2, 5, 3, 2), (7, 5, 3, 2)], bones={
            "body": ((0, -10, 0), [(-13, -24, -7, 26, 24, 14, "stone"), (-8, -19, -8, 16, 13, 3, "glow"), (-1, -21, -9, 2, 20, 3, "accent"), (-10, -2, -8, 20, 5, 16, "accent")]
                     + sym([(12, -30, -8, 11, 10, 16, "accent"), (15, -40, -3, 5, 11, 6, "dark")])),
            "head": ((0, -24, -3), [(-6, -10, -7, 12, 11, 12, "dark"), (-7, -12, -8, 14, 4, 14, "accent"), (-2, -20, -3, 4, 9, 4, "glow")]
                     + sym([(6, -14, -2, 6, 4, 4, "accent"), (10, -24, -2, 4, 11, 4, "accent")])),
            "left_arm": ((18, -20, 0), [(-5, -2, -5, 10, 20, 10, "stone"), (-4, 17, -10, 8, 20, 20, "dark"), (-1, 20, -14, 2, 20, 28, "glow")]),
            "right_arm": ((-18, -20, 0), [(-5, -2, -5, 10, 20, 10, "stone"), (-4, 17, -10, 8, 20, 20, "dark"), (-1, 20, -14, 2, 20, 28, "glow")]),
            "left_leg": ((7, -8, 0), [(-5, 0, -5, 10, 18, 10, "dark"), (-6, 17, -8, 12, 15, 15, "stone")]),
            "right_leg": ((-7, -8, 0), [(-5, 0, -5, 10, 18, 10, "dark"), (-6, 17, -8, 12, 15, 15, "stone")]),
            **{f"orbit{i}": ((0, -20, 0), [(-3, -8, -3, 6, 16, 6, "stone"), (-2, -9, -2, 4, 18, 4, "glow")]) for i in range(1, 5)}}),
}


def clamp(c):
    return tuple(int(max(0, min(255, v))) for v in c)


def paint_face(px, glow_px, u, v, w, h, m, face, material, rnd):
    base = m[material]
    shade = {"up": 1.18, "down": 0.6, "front": 1.0, "back": 0.85, "left": 0.92, "right": 0.92}[face]
    crack = [(rnd.randrange(w), rnd.randrange(h)) for _ in range(max(1, w * h // 90))]
    lines = set()
    for cx, cy in crack:
        for _ in range(rnd.randint(3, 9)):
            lines.add((cx, cy))
            cx += rnd.choice((-1, 0, 1))
            cy += rnd.choice((0, 1))
    for y in range(h):
        for x in range(w):
            k = shade * (1 + rnd.uniform(-0.09, 0.09))
            edge = x in (0, w - 1) or y in (0, h - 1)
            if material == "glow":
                centre = 1 - 0.55 * max(abs(x + 0.5 - w / 2) / (w / 2), abs(y + 0.5 - h / 2) / (h / 2))
                k = 0.62 + 0.75 * centre + rnd.uniform(-0.06, 0.06)
                colour = clamp(c * k for c in base)
                glow_px[u + x, v + y] = colour + (255,)
            else:
                if w > 5 and h > 5 and y % 7 == 6:
                    k *= 0.8
                if w > 5 and h > 5 and (x + (y // 7) * 4) % 9 == 8:
                    k *= 0.84
                if edge:
                    k *= 1.16 if y == 0 or x == 0 else 0.74
                k *= 1 - 0.16 * y / max(1, h)
                colour = clamp(c * k for c in base)
                if (x, y) in lines and not edge:
                    colour = clamp(c * 0.5 for c in base)
                    if rnd.random() < 0.3:
                        colour = clamp(c * 0.8 for c in m["glow"])
                        glow_px[u + x, v + y] = clamp(c * 0.55 for c in m["glow"]) + (255,)
            px[u + x, v + y] = colour + (255,)


def faces(u, v, w, h, d):
    """Minecraft's box layout: name -> (u, v, width, height)."""
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def build(name, model):
    rnd = random.Random(name)
    boxes = [(bone, i, b) for bone in BONES if bone in model["bones"] for i, b in enumerate(model["bones"][bone][1])]
    place, x, y, row = {}, 0, 0, 0
    seen = {}
    for bone, i, b in sorted(boxes, key=lambda t: -(t[2][5] + t[2][4])):
        w, h, d, mat = b[3:]
        key = (w, h, d, mat, bone.rstrip("1234") if bone.startswith("orbit") else bone.replace("left_", "").replace("right_", ""))
        if key in seen:
            place[bone, i] = seen[key]
            continue
        if x + 2 * (w + d) > SIZE:
            x, y, row = 0, y + row, 0
        place[bone, i] = seen[key] = (x, y)
        x += 2 * (w + d)
        row = max(row, h + d)
    assert y + row <= SIZE, (name, y + row)
    image, glow = Image.new("RGBA", (SIZE, SIZE)), Image.new("RGBA", (SIZE, SIZE))
    px, gpx = image.load(), glow.load()
    for (bone, i), (u, v) in place.items():
        w, h, d, mat = model["bones"][bone][1][i][3:]
        for face, (fu, fv, fw, fh) in faces(u, v, w, h, d).items():
            paint_face(px, gpx, fu, fv, fw, fh, model, face, mat, rnd)
    if model["eyes"]:
        u, v = place["head", 0]
        fu, fv, _, _ = faces(u, v, *model["bones"]["head"][1][0][3:6])["front"]
        for ex, ey, ew, eh in model["eyes"]:
            for yy in range(eh):
                for xx in range(ew):
                    colour = clamp(c * 1.1 + 25 for c in model["glow"]) + (255,)
                    px[fu + ex + xx, fv + ey + yy] = gpx[fu + ex + xx, fv + ey + yy] = colour
    os.makedirs(TEX + "/entity", exist_ok=True)
    image.save(f"{TEX}/entity/{name}.png")
    glow.save(f"{TEX}/entity/{name}_glow.png")
    return place, image


def java(places):
    out = ["package dev.shatteredcitadels.client.model;", "", "import net.minecraft.client.model.geom.PartPose;",
           "import net.minecraft.client.model.geom.builders.CubeListBuilder;", "import net.minecraft.client.model.geom.builders.LayerDefinition;",
           "import net.minecraft.client.model.geom.builders.MeshDefinition;", "import net.minecraft.client.model.geom.builders.PartDefinition;", "",
           "import dev.shatteredcitadels.boss.BossKind;", "", "/** Generated by tools/make_models.py. Change the shapes there, not here. */",
           "public final class BossGeometry {", "\tprivate BossGeometry() {", "\t}", "", "\tpublic static LayerDefinition create(BossKind kind) {",
           "\t\treturn switch (kind) {"]
    for name in MODELS:
        out.append(f"\t\t\tcase {name.upper()} -> {camel(name)}();")
    out += ["\t\t};", "\t}"]
    for name, model in MODELS.items():
        out += ["", f"\tprivate static LayerDefinition {camel(name)}() {{", "\t\tMeshDefinition mesh = new MeshDefinition();", "\t\tPartDefinition root = mesh.getRoot();"]
        for bone in BONES:
            pivot, boxes = model["bones"].get(bone, ((0, 0, 0), []))
            parent = PARENT.get(bone, "root")
            head = f"\t\tPartDefinition {camel(bone)} = " if bone == "body" else "\t\t"
            out.append(f'{head}{parent}.addOrReplaceChild("{bone}", CubeListBuilder.create()')
            for i, (x, y, z, w, h, d, _) in enumerate(boxes):
                u, v = places[name][bone, i]
                out.append(f"\t\t\t\t.texOffs({u}, {v}).addBox({x}, {y}, {z}, {w}, {h}, {d})")
            out[-1] += f", PartPose.offset({pivot[0]}, {pivot[1]}, {pivot[2]}));"
        out += [f"\t\treturn LayerDefinition.create(mesh, {SIZE}, {SIZE});", "\t}"]
    out += ["}", ""]
    os.makedirs(os.path.dirname(JAVA), exist_ok=True)
    open(JAVA, "w", newline="\n").write("\n".join(out))


def camel(s):
    a = s.split("_")
    return a[0] + "".join(p.capitalize() for p in a[1:])


def noise_tile(size, seed, scale):
    rnd = np.random.default_rng(seed)
    out = np.zeros((size, size))
    for octave in (scale, scale * 2, scale * 4):
        g = rnd.random((octave + 1, octave + 1))
        g[-1], g[:, -1] = g[0], g[:, 0]
        t = np.arange(size) * octave / size
        i, f = t.astype(int), t - t.astype(int)
        f = f * f * (3 - 2 * f)
        a = g[i][:, i] * (1 - f) + g[i][:, i + 1] * f
        b = g[i + 1][:, i] * (1 - f) + g[i + 1][:, i + 1] * f
        out += (a * (1 - f[:, None]) + b * f[:, None]) * scale / octave
    return (out - out.min()) / (out.max() - out.min())


def dragon():
    """Original skin on the vanilla dragon's texture layout: void-black scales split by burning violet cracks."""
    s = 256
    n, veins = noise_tile(s, 5, 12), noise_tile(s, 9, 8)
    ridge = np.clip(1 - np.abs(veins - 0.5) * 15, 0, 1)
    yy, xx = np.mgrid[0:s, 0:s]
    scales = 0.78 + 0.22 * (((xx + (yy // 4 % 2) * 3) % 6 > 0) & (yy % 4 > 0))
    base = np.stack([58 + 46 * n, 38 + 32 * n, 92 + 66 * n], -1) * scales[..., None]
    crack = np.array([226, 70, 255.0])
    rgb = base * (1 - ridge[..., None] * 0.85) + crack * ridge[..., None] * 0.85
    glow = crack * (ridge[..., None] ** 1.5)
    alpha = np.full((s, s), 255.0)
    galpha = np.where(ridge > 0.25, 255.0, 0)
    # Wing skins: two 56x56 sheets. The leading edge is the bottom row, the trailing edge is scalloped.
    alpha[88:200, 56:112] = 0
    for top, ribs in ((88, (2, 28, 53)), (144, (1, 22, 44))):
        for v in range(56):
            for u in range(56):
                near = min(abs(u - r - (55 - v) * 0.18) for r in ribs)
                reach = 50 - 13 * min(1, near / 13) - (12 if top == 144 else 0) * (1 - u / 55)
                inside = 55 - v <= reach
                alpha[top + v, u] = 255 if inside else 0
                rib = near < 1.6 or v > 52
                k = 0.75 + 0.5 * n[top + v, u]
                rgb[top + v, u] = np.array([150, 108, 190]) * k if rib else np.array([104, 34, 146]) * k + crack * 0.25 * (1 - v / 55)
                hot = inside and not rib and (55 - v > reach - 3 or ridge[top + v, u] > 0.6)
                glow[top + v, u] = crack * 0.7 if hot else 0
                galpha[top + v, u] = 255 if hot else 0
    for u0, v0, w, h in ((130, 50, 5, 3), (137, 50, 5, 3), (132, 57, 8, 3)):
        rgb[v0:v0 + h, u0:u0 + w] = (255, 220, 255)
        glow[v0:v0 + h, u0:u0 + w] = (255, 200, 255)
        galpha[v0:v0 + h, u0:u0 + w] = 255
    for u0, v0, w, h in ((112, 88, 128, 16), (112, 136, 120, 8), (48, 0, 16, 10), (0, 0, 16, 10), (220, 53, 28, 18)):
        rgb[v0:v0 + h, u0:u0 + w] = rgb[v0:v0 + h, u0:u0 + w] * 0.6 + np.array([120, 84, 150]) * 0.55
    Image.fromarray(np.dstack([rgb.clip(0, 255), alpha]).astype("uint8")).save(TEX + "/entity/awakened_dragon.png")
    Image.fromarray(np.dstack([glow.clip(0, 255), galpha]).astype("uint8")).save(TEX + "/entity/awakened_dragon_glow.png")


def tile(name, fn, folder="block"):
    os.makedirs(f"{TEX}/{folder}", exist_ok=True)
    rnd = random.Random(name)
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = fn(x, y, rnd)
            im.putpixel((x, y), (0, 0, 0, 0) if c is None else clamp(c[:3]) + (255,))
    im.save(f"{TEX}/{folder}/{name}.png")
    return im


def blocks():
    stone, line, rune = (62, 58, 78), (34, 30, 46), (150, 110, 230)

    def mix(c, r, k=0.1):
        f = 1 + r.uniform(-k, k)
        return tuple(v * f for v in c)

    def bricks(x, y, r):
        row = y // 8
        if y % 8 == 7 or (x + row * 8) % 16 == 15:
            return mix(line, r)
        if y % 8 == 0 or (x + row * 8) % 16 == 0:
            return mix((88, 82, 108), r)
        return mix(stone, r)

    def pillar(x, y, r):
        if x in (0, 15):
            return mix(line, r)
        if x in (7, 8) and y % 8 in (2, 3, 4, 5):
            return mix(rune, r)
        return mix((84, 78, 104) if x % 4 == 1 else stone, r)

    def ringed(inner, outer=stone):
        def f(x, y, r):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 7:
                return mix(line, r)
            if 4.4 < d < 5.6:
                return mix(inner, r)
            if d < 2.6:
                return mix(tuple(v * (1.25 - d * 0.12) for v in inner), r)
            return mix(outer, r)
        return f

    def side(inner):
        return lambda x, y, r: mix(line, r) if x in (0, 15) or y in (0, 15) else mix(inner, r) if y in (4, 5) or (x in (7, 8) and 6 <= y <= 12) else mix(stone, r)

    tile("warded_bricks", bricks)
    tile("warded_pillar", pillar)
    tile("warded_pillar_top", ringed(rune))
    tile("warded_lamp", ringed((235, 215, 255), (120, 90, 190)))
    for state, colour in (("dormant", (120, 90, 200)), ("active", (255, 70, 60)), ("cleared", (90, 210, 150))):
        tile(f"citadel_seal_top_{state}", ringed(colour))
        tile(f"citadel_seal_side_{state}", side(colour))

    def compass(x, y, r):
        d = math.hypot(x - 7.5, y - 7.5)
        if d > 7.4:
            return None
        if d > 5.8:
            return mix((206, 170, 84) if x + y < 15 else (140, 104, 44), r, 0.05)
        if abs((x - 7.5) + (y - 7.5)) < 1.1 and d < 5:
            return (214, 92, 255) if x > 7 else (225, 225, 240)
        return mix((34, 28, 48), r)
    tile("citadel_compass", compass, "item")
    for name, c in (("boulder", (92, 112, 110)), ("magma_shell", (255, 130, 30)), ("void_orb", (190, 70, 255)), ("meteor", (255, 80, 100))):
        im = Image.new("RGBA", (64, 32))
        rnd = random.Random(name)
        for y in range(32):
            for x in range(64):
                k = rnd.uniform(0.7, 1.1) if name == "boulder" else rnd.choice((0.35, 0.5, 1.0, 1.15))
                im.putpixel((x, y), clamp(v * k for v in c) + (255,))
        im.save(f"{TEX}/entity/{name}.png")


# ---------------------------------------------------------------- preview

def rot(ax, ay):
    ca, sa, cb, sb = math.cos(ay), math.sin(ay), math.cos(ax), math.sin(ax)
    return np.array([[1, 0, 0], [0, cb, -sb], [0, sb, cb]]) @ np.array([[ca, 0, sa], [0, 1, 0], [-sa, 0, ca]])


def preview(name, model, place, image, size=300):
    tex = np.asarray(image)
    out, depth = np.full((size, size, 3), 150, float), np.full((size, size), 1e9)
    m = rot(0.3, 0.55)
    for bone, (pivot, boxes) in model["bones"].items():
        origin = np.array(pivot, float)
        if PARENT.get(bone):
            origin += np.array(model["bones"]["body"][0])
        if bone.startswith("orbit"):
            a = (int(bone[-1]) - 1) * math.pi / 2 + 0.4
            origin += np.array([math.cos(a) * 26, 0, math.sin(a) * 26])
        for i, (x, y, z, w, h, d, _) in enumerate(boxes):
            f = faces(*place[bone, i], w, h, d)
            quads = {"front": ((x, y, z), (w, 0, 0), (0, h, 0)), "back": ((x + w, y, z + d), (-w, 0, 0), (0, h, 0)), "right": ((x, y, z + d), (0, 0, -d), (0, h, 0)),
                     "left": ((x + w, y, z), (0, 0, d), (0, h, 0)), "up": ((x, y, z + d), (w, 0, 0), (0, 0, -d))}
            for face, (o, a, b) in quads.items():
                u, v, fw, fh = f[face]
                n = max(fw, fh) * 8
                s, t = np.meshgrid((np.arange(fw * 7) + .5) / (fw * 7), (np.arange(fh * 7) + .5) / (fh * 7))
                p = (np.array(o, float) + origin)[None, None] + s[..., None] * np.array(a) + t[..., None] * np.array(b)
                q = p @ m.T
                sx = (q[..., 0] * size / 90 + size / 2).astype(int).ravel()
                sy = (q[..., 1] * size / 90 + size * 0.62).astype(int).ravel()
                dz = q[..., 2].ravel()
                col = tex[(v + t * fh).astype(int), (u + s * fw).astype(int), :3].reshape(-1, 3) * {"up": 1, "front": .95, "back": .7, "left": .8, "right": .75}[face]
                ok = (sx >= 0) & (sx < size) & (sy >= 0) & (sy < size)
                for X, Y, D, C in zip(sx[ok], sy[ok], dz[ok], col[ok]):
                    if D < depth[Y, X]:
                        depth[Y, X] = D
                        out[Y, X] = C
    return Image.fromarray(out.astype("uint8"))


if __name__ == "__main__":
    places, shots = {}, []
    for name, model in MODELS.items():
        places[name], image = build(name, model)
        if "--preview" in sys.argv:
            shots.append(preview(name, model, places[name], image))
    java(places)
    dragon()
    blocks()
    icon = Image.new("RGBA", (128, 128), (20, 16, 30, 255))
    skin = Image.open(TEX + "/block/citadel_seal_top_dormant.png").resize((112, 112), 0)
    icon.paste(skin, (8, 8), skin)
    icon.save(TEX + "/../icon.png")
    if shots:
        sheet = Image.new("RGB", (300 * len(shots), 300))
        for i, s in enumerate(shots):
            sheet.paste(s, (300 * i, 0))
        sheet.save("/tmp/models.png")
        d = Image.open(TEX + "/entity/awakened_dragon.png")
        bg = Image.new("RGBA", d.size, (90, 90, 90, 255)); bg.paste(d, (0, 0), d); bg.resize((768, 768), 0).save("/tmp/dragon.png")
