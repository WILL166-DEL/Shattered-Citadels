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
BONES = ["hips", "chest", "head", "jaw", "l_arm", "l_fore", "r_arm", "r_fore", "l_leg", "l_shin", "r_leg", "r_shin", "drape", "cape", "cape2",
         "orbit1", "orbit2", "orbit3", "orbit4"]
PARENT = {"chest": "hips", "head": "chest", "jaw": "head", "l_arm": "chest", "r_arm": "chest", "l_fore": "l_arm", "r_fore": "r_arm",
          "l_shin": "l_leg", "r_shin": "r_leg", "drape": "hips", "cape": "chest", "cape2": "cape"}
WIDTH = 256   # model pixels
DENSITY = 4   # texture pixels per model pixel


class Rig:
    """Collects the boxes of one boss. Every box belongs to a bone and may be turned around its own middle."""

    def __init__(self, name, palette, pivots):
        self.name, self.palette, self.rnd = name, palette, random.Random(name)
        self.pivots = {b: (0, 0, 0) for b in BONES}
        for bone, (x, y, z) in pivots.items():
            self.pivots[bone] = (x, y, z)
            if bone.startswith("l_"):
                self.pivots["r_" + bone[2:]] = (-x, y, z)
        self.boxes = []

    def box(self, bone, x, y, z, w, h, d, mat, rx=0, ry=0, rz=0):
        self.boxes.append((bone, x, y, z, w, h, d, mat, rx, ry, rz))

    def sym(self, bone, x, y, z, w, h, d, mat, rx=0, ry=0, rz=0):
        self.box(bone, x, y, z, w, h, d, mat, rx, ry, rz)
        self.box("r_" + bone[2:] if bone.startswith("l_") else bone, -x - w, y, z, w, h, d, mat, rx, -ry, -rz)

    def rubble(self, bone, x0, y0, z0, x1, y1, z1, count, mat, big=5, mirror=False):
        """Broken, tilted chunks: what makes a surface look grown or shattered instead of boxy."""
        r = self.rnd
        for _ in range(count):
            w, h, d = r.randint(2, big), r.randint(2, big), r.randint(2, big)
            args = (r.uniform(x0, x1) - w / 2, r.uniform(y0, y1) - h / 2, r.uniform(z0, z1) - d / 2, w, h, d, mat,
                    r.uniform(-35, 35), r.uniform(-40, 40), r.uniform(-35, 35))
            (self.sym if mirror else self.box)(bone, *args)


def colossus():
    r = Rig("bastion_colossus", dict(rock=(92, 104, 104), metal=(74, 112, 104), trim=(150, 122, 74), dark=(38, 48, 52), cloth=(40, 74, 78), glow=(96, 255, 226), moss=(74, 100, 54)),
            dict(hips=(0, -7, 0), chest=(0, -11, 0), head=(0, -30, -7), jaw=(0, -28, -9), l_arm=(17, -25, 0), l_fore=(18, -10, 0), l_leg=(7, -5, 0), l_shin=(7, 8, 0), drape=(0, -6, -7), cape=(0, -28, 8), cape2=(0, -14, 9)))
    b, s = r.box, r.sym
    b("hips", -9, -3, -6, 18, 7, 12, "rock"); b("hips", -10, -4, -7, 20, 3, 14, "metal"); b("hips", -3, -5, -8, 6, 5, 2, "trim")
    s("hips", 4, -1, -8, 7, 10, 2, "metal", -10, -12, -6); s("hips", 9, -1, -4, 2, 10, 9, "metal", 0, 0, -10)
    b("drape", -3, 0, -1, 6, 15, 1, "cloth")
    b("chest", -12, -17, -7, 24, 17, 14, "rock"); b("chest", -9, -3, -6, 18, 5, 11, "dark"); b("chest", -11, -22, -3, 22, 8, 12, "rock", -8)
    s("chest", 1, -17, -10, 12, 9, 4, "metal", 8, -12, 4); s("chest", 4, -8, -9, 9, 3, 4, "metal", 0, -14, 14); s("chest", 3, -5, -8, 8, 2, 4, "metal", 0, -14, 16)
    b("chest", -4, -14, -12, 8, 8, 3, "glow"); s("chest", 4, -15, -12, 2, 10, 4, "trim"); b("chest", -4, -16, -12, 8, 2, 4, "trim"); b("chest", -4, -6, -12, 8, 2, 4, "trim")
    s("chest", 3, -32, 3, 6, 12, 6, "brick", -14, 8, 10); s("chest", 4, -36, 1, 2, 4, 2, "brick", -14, 8, 10); s("chest", 7, -35, 1, 2, 4, 2, "brick", -14, 8, 14)
    b("chest", -3, -30, 6, 6, 10, 5, "brick", -20)
    r.rubble("chest", 4, -22, -1, 12, -14, 9, 7, "rock", 6, True); r.rubble("chest", 0, -23, 0, 11, -19, 8, 5, "moss", 5, True)
    b("head", -5, -9, -6, 10, 10, 10, "rock"); b("head", -6, -11, -7, 12, 5, 12, "metal"); b("head", -6, -7, -8, 12, 2, 3, "metal", 10); b("head", -1, -12, -8, 2, 12, 2, "trim")
    s("head", 1, -5, -7, 3, 2, 2, "glow"); s("head", 4, -5, -7, 3, 6, 6, "metal", 0, -8, 0); b("head", -1, -16, -6, 2, 6, 11, "metal", -8); s("head", 5, -13, -2, 3, 7, 4, "metal", -16, 0, 24)
    b("jaw", -4, 0, -5, 8, 4, 7, "rock"); s("jaw", 2, -2, -6, 2, 4, 2, "bone", 8, 0, 6); b("jaw", -2, 3, -6, 4, 5, 3, "moss", 8)
    s("l_arm", -4, -3, -4, 8, 17, 8, "rock"); s("l_arm", -7, -8, -9, 15, 7, 18, "metal", 0, 0, 12); s("l_arm", -6, -12, -7, 12, 6, 14, "metal", 0, 0, 16); s("l_arm", -5, -3, -9, 14, 5, 18, "metal", 0, 0, 20)
    s("l_arm", 0, -17, -3, 3, 8, 3, "trim", 10, 0, 24); s("l_arm", 4, -14, 2, 3, 7, 3, "trim", -16, 0, 34); s("l_arm", -5, 6, -5, 10, 3, 10, "trim")
    r.rubble("l_arm", -3, 2, -4, 4, 12, 4, 4, "rock", 5, True); r.rubble("l_arm", -2, -12, -5, 7, -8, 6, 3, "moss", 4, True)
    s("l_fore", -5, -2, -5, 10, 14, 10, "rock"); s("l_fore", -6, 3, -7, 13, 9, 14, "metal", 0, 0, 3); s("l_fore", -7, 5, -8, 15, 2, 16, "trim", 0, 0, 3); s("l_fore", -7, 9, -8, 15, 2, 16, "glow", 0, 0, 3)
    s("l_fore", -6, 12, -6, 12, 7, 12, "rock")
    for i in range(4):
        s("l_fore", -6 + i * 3, 17, -7, 3, 7, 5, "metal", 12, 0, (i - 1.5) * -5)
    s("l_fore", -8, 14, -5, 3, 7, 4, "metal", 14, 0, -16); s("l_fore", 5, 0, -3, 4, 8, 6, "metal", 0, 0, -18)
    s("l_leg", -5, -1, -5, 10, 15, 10, "rock"); s("l_leg", -6, 1, -7, 12, 9, 4, "metal", -5); s("l_leg", -4, 11, -8, 8, 6, 4, "trim", 8)
    s("l_shin", -5, 0, -5, 10, 12, 10, "rock"); s("l_shin", -6, 2, -7, 12, 9, 5, "metal", 6); s("l_shin", -1, 1, -9, 2, 10, 3, "trim", 6)
    s("l_shin", -7, 11, -9, 14, 5, 17, "rock")
    for i in range(3):
        s("l_shin", -7 + i * 5, 12, -12, 4, 4, 5, "metal", 0, (1 - i) * 6)
    r.rubble("l_shin", -5, 4, -3, 6, 13, 6, 4, "rock", 5, True)
    b("cape", -11, 0, 0, 22, 15, 1, "cloth"); b("cape2", -12, 0, 0, 24, 15, 1, "rag")
    return r


def forgemaster():
    r = Rig("caldera_forgemaster", dict(rock=(64, 52, 52), metal=(86, 80, 82), trim=(172, 104, 48), dark=(30, 25, 27), cloth=(92, 40, 24), glow=(255, 148, 34), moss=(60, 40, 36)),
            dict(hips=(0, -8, 0), chest=(0, -12, 0), head=(0, -30, -6), jaw=(0, -28, -8), l_arm=(16, -26, 0), l_fore=(17, -12, 0), l_leg=(6, -7, 0), l_shin=(6.5, 8, 0), drape=(0, -8, -7), cape=(0, -10, 8), cape2=(0, 2, 8)))
    b, s = r.box, r.sym
    b("hips", -8, -3, -6, 16, 7, 12, "molten"); b("hips", -9, -5, -7, 18, 4, 14, "metal"); b("hips", -3, -6, -9, 6, 6, 3, "trim"); s("hips", 5, -4, -9, 4, 5, 3, "metal", 0, -10)
    b("drape", -7, 0, -1, 14, 17, 1, "cloth"); s("hips", 8, -2, -5, 2, 11, 10, "metal", 0, 0, -12)
    b("chest", -12, -18, -8, 24, 18, 15, "metal"); b("chest", -7, -14, -10, 14, 11, 4, "glow")
    for i in range(5):
        b("chest", -7 + i * 3, -15, -11, 2, 13, 2, "dark")
    b("chest", -9, -17, -11, 18, 3, 5, "trim"); b("chest", -9, -3, -11, 18, 3, 5, "trim"); s("chest", 7, -16, -11, 3, 14, 5, "trim"); s("chest", 9, -15, -9, 4, 12, 13, "metal", 0, -14, 0)
    b("chest", -10, -22, -5, 20, 6, 12, "rock", -10); s("chest", 3, -40, 4, 7, 20, 7, "dark", -10, 0, 7); s("chest", 2, -40, 3, 9, 3, 9, "trim", -10, 0, 7); s("chest", 4, -42, 4, 5, 2, 5, "glow", -10, 0, 7); s("chest", 2, -30, 4, 9, 2, 9, "metal", -10, 0, 7)
    b("chest", -8, -16, 6, 16, 13, 6, "metal"); b("chest", -5, -14, 11, 10, 9, 2, "molten"); s("chest", 9, -18, 5, 3, 16, 3, "trim", 0, 0, -8)
    b("head", -5, -9, -6, 10, 10, 10, "metal"); b("head", -6, -4, -8, 12, 2, 4, "trim"); s("head", 1, -7, -7, 3, 2, 2, "glow"); b("head", -1, -15, -7, 2, 8, 13, "trim", -6)
    s("head", 5, -10, -4, 5, 4, 5, "bone", 0, 0, -20); s("head", 8, -16, -4, 3, 8, 3, "bone", 10, 0, 10); s("head", 9, -21, -5, 2, 6, 2, "bone", 24, 0, -8)
    b("jaw", -5, 0, -6, 10, 4, 8, "metal")
    for i in range(4):
        b("jaw", -4 + i * 2, -2, -7, 1, 5, 2, "trim")
    b("jaw", -4, 2, -7, 8, 9, 4, "molten", 12); s("jaw", 1, 6, -7, 3, 8, 3, "molten", 14, 0, 8)
    s("l_arm", -4, -2, -4, 8, 15, 8, "molten"); s("l_arm", -6, -7, -7, 13, 7, 14, "metal", 0, 0, 10); s("l_arm", -5, -10, -6, 11, 5, 12, "metal", 0, 0, 14); s("l_arm", -6, -1, -8, 14, 2, 16, "trim", 0, 0, 12)
    for i in range(3):
        s("l_arm", -3 + i * 3, -13, -5 + i * 3, 2, 5, 2, "trim", 0, 0, 14)
    s("l_arm", -5, 6, -5, 10, 2, 10, "metal"); s("l_fore", -4, -1, -4, 8, 11, 8, "molten"); s("l_fore", -5, 1, -6, 11, 9, 12, "metal")
    b("l_fore", -5, 9, -5, 10, 14, 10, "dark"); b("l_fore", -6, 12, -6, 12, 2, 12, "trim"); b("l_fore", -6, 20, -6, 12, 3, 12, "trim"); b("l_fore", -3, 21, -3, 6, 3, 6, "glow"); b("l_fore", 4, 8, -2, 3, 13, 4, "metal", 0, 0, -6)
    b("r_fore", -5, 9, -5, 10, 7, 10, "metal")
    for i in range(4):
        b("r_fore", -5 + i * 3, 13, -6, 2, 6, 5, "rock", 30)
    b("r_fore", -2, 12, -20, 4, 4, 34, "dark"); b("r_fore", -3, 11, -12, 6, 6, 3, "trim"); b("r_fore", -3, 11, 10, 6, 6, 4, "trim")
    b("r_fore", -7, 4, -33, 14, 20, 14, "metal"); b("r_fore", -8, 3, -34, 16, 4, 16, "trim"); b("r_fore", -8, 21, -34, 16, 4, 16, "trim"); b("r_fore", -8, 10, -32, 16, 8, 12, "glow"); b("r_fore", -2, 9, -39, 4, 9, 7, "metal", 0, 0, 0)
    s("l_leg", -5, -1, -5, 10, 17, 10, "molten"); s("l_leg", -6, 1, -7, 12, 11, 5, "metal", -4); s("l_leg", -4, 13, -8, 8, 6, 4, "trim", 8)
    s("l_shin", -5, 0, -5, 10, 11, 10, "metal"); s("l_shin", -6, 2, -7, 12, 8, 5, "metal", 5); s("l_shin", -6, 10, -8, 12, 6, 15, "dark"); s("l_shin", -7, 14, -10, 14, 2, 18, "trim"); s("l_shin", -5, 11, -11, 10, 4, 4, "metal", 14)
    r.rubble("chest", 5, -22, -3, 11, -17, 6, 5, "rock", 5, True)
    b("cape", -8, 0, 0, 16, 12, 1, "cloth"); b("cape2", -8, 0, 0, 16, 13, 1, "rag")
    return r


def herald():
    r = Rig("storm_herald", dict(rock=(110, 116, 132), metal=(158, 170, 196), trim=(206, 184, 118), dark=(34, 38, 60), cloth=(52, 62, 108), glow=(140, 212, 255), moss=(120, 130, 160)),
            dict(hips=(0, -10, 0), chest=(0, -14, 0), head=(0, -30, -1), jaw=(0, -29, -3), l_arm=(9, -27, 0), l_fore=(10, -16, 0), l_leg=(3, -4, 0), l_shin=(3, 6, 0), drape=(0, -8, -4), cape=(0, -27, 5), cape2=(0, -11, 7),
                 **{f"orbit{i}": (0, -16, 0) for i in range(1, 5)}))
    b, s = r.box, r.sym
    b("hips", -5, -5, -3, 10, 6, 7, "dark"); b("hips", -6, -3, -4, 12, 3, 9, "trim"); s("hips", 2, -1, -5, 6, 14, 2, "cloth", -8, -14, -8); s("hips", 5, -1, -3, 2, 16, 8, "cloth", 0, 0, -10); b("hips", -5, -1, 4, 10, 18, 1, "cloth", 10)
    b("drape", -3, 0, -1, 6, 19, 1, "cloth"); b("drape", -1, 2, -2, 2, 12, 1, "trim")
    b("chest", -6, -14, -4, 12, 11, 8, "dark"); b("chest", -4, -4, -3, 8, 5, 6, "dark"); s("chest", 0, -14, -6, 7, 7, 4, "metal", 8, -16, 6); s("chest", 1, -7, -5, 5, 2, 3, "metal", 0, -14, 14); s("chest", 1, -4, -4, 4, 2, 3, "metal", 0, -14, 14)
    b("chest", -2, -12, -7, 4, 5, 2, "glow", 0, 0, 45); s("chest", 5, -17, -6, 3, 6, 12, "cloth", 0, 0, 24); s("chest", 3, -20, 3, 2, 14, 2, "metal", -34, 0, 24); s("chest", 7, -24, 8, 2, 12, 2, "glow", -40, 0, 34); s("chest", 3, -12, 4, 2, 12, 2, "metal", -60, 0, 50)
    b("head", -4, -8, -4, 8, 8, 8, "dark"); b("head", -5, -9, -5, 10, 9, 5, "cloth", 4); b("head", -5, -10, -3, 10, 10, 9, "cloth", -6); s("head", 1, -5, -5, 2, 2, 2, "glow"); b("head", -3, -7, -5, 6, 7, 1, "metal"); b("head", -1, -8, -6, 2, 8, 1, "trim")
    for i, (h, a) in enumerate(((13, 0), (11, 18), (9, 38), (7, 60))):
        (b if i == 0 else s)("head", -1 if i == 0 else i * 2 - 1, -9 - h, 1, 2, h, 1, "trim" if i % 2 else "metal", -10, 0, a)
    b("head", -1, -26, -2, 2, 4, 2, "glow", 0, 45, 0); b("jaw", -2, 0, -3, 4, 3, 3, "metal")
    s("l_arm", -2, -2, -2, 5, 13, 5, "cloth"); s("l_arm", -4, -5, -4, 9, 5, 9, "metal", 0, 0, 18); s("l_arm", -3, -8, -3, 7, 4, 7, "metal", 0, 0, 24); s("l_arm", 2, -13, -1, 2, 8, 2, "glow", 0, 0, 34); s("l_arm", -3, 4, 1, 6, 12, 1, "rag", 14)
    s("l_fore", -2, -1, -2, 4, 11, 4, "dark"); s("l_fore", -3, 1, -3, 7, 7, 6, "metal"); s("l_fore", -3, 7, -4, 7, 2, 8, "trim"); s("l_fore", 3, 0, -1, 2, 10, 3, "metal", 0, 0, -16)
    for i in range(3):
        s("l_fore", -2 + i * 2, 9, -3, 1, 8, 1, "metal", 14, 0, (i - 1) * -8)
    s("l_fore", -3, 9, 0, 1, 6, 1, "metal", -12, 0, -16); s("l_fore", -1, 12, -1, 3, 3, 3, "glow", 45, 0, 45)
    s("l_leg", -2, 0, -2, 4, 11, 4, "dark"); s("l_leg", -3, 1, -3, 6, 7, 2, "metal"); s("l_shin", -2, 0, -2, 3, 11, 3, "metal"); s("l_shin", -2, 9, -3, 3, 6, 3, "metal", 40)
    b("cape", -8, 0, 0, 16, 17, 1, "cloth"); s("cape", 6, 0, -1, 1, 17, 2, "trim"); b("cape2", -9, 0, 0, 18, 18, 1, "rag")
    for i in range(1, 5):
        b(f"orbit{i}", -2, -8, -1, 4, 16, 2, "metal"); b(f"orbit{i}", -1, -11, -1, 2, 22, 1, "glow"); b(f"orbit{i}", -3, -2, -2, 6, 2, 4, "trim")
    return r


def monolith():
    r = Rig("abyssal_monolith", dict(rock=(58, 50, 76), metal=(70, 60, 92), trim=(122, 88, 168), dark=(18, 14, 28), cloth=(44, 28, 64), glow=(220, 96, 255), moss=(40, 30, 60)),
            dict(hips=(0, -4, 0), chest=(0, -10, 0), head=(0, -20, -6), jaw=(0, -34, 0), l_arm=(17, -24, 0), l_fore=(19, -8, 0), l_leg=(5, 0, 0), l_shin=(5, 8, 0), drape=(0, 2, 0), cape=(0, -20, 7), cape2=(0, -6, 8),
                 **{f"orbit{i}": (0, -16, 0) for i in range(1, 5)}))
    b, s = r.box, r.sym
    b("hips", -7, -4, -5, 14, 9, 10, "obsidian"); b("hips", -5, 4, -4, 10, 7, 8, "obsidian", 0, 12); b("hips", -3, 10, -3, 6, 7, 6, "obsidian", 0, 28); b("hips", -1, 15, -1, 3, 7, 3, "glow", 0, 45); r.rubble("hips", 3, -2, -4, 7, 10, 5, 7, "obsidian", 5, True)
    b("chest", -9, -22, -6, 18, 21, 12, "obsidian"); b("chest", -7, -1, -5, 14, 4, 10, "dark"); s("chest", 7, -23, -7, 4, 22, 14, "obsidian", 0, 0, -4); s("chest", 1, -8, -8, 7, 6, 3, "obsidian", 6, -14, 10); s("chest", 1, -22, -8, 7, 5, 3, "obsidian", -8, -14, -12)
    b("chest", -7, -17, -7, 14, 14, 1, "dark")
    for i in range(8):
        a = math.radians(i * 45)
        b("chest", 8 * math.cos(a) - 2, -10 + 8 * math.sin(a) - 2, -9, 4, 4, 3, "trim", 0, 0, i * 45 + 45)
    b("chest", 0, -34, -6, 1, 11, 1, "glow"); s("chest", 4, -27, -7, 1, 26, 1, "glow", 0, 0, -4)
    b("jaw", -7, -6, -5, 14, 9, 10, "obsidian", 0, 0, 4); b("jaw", -5, -13, -4, 7, 9, 7, "obsidian", 0, 10, -6); s("jaw", 3, -14, -3, 4, 12, 4, "obsidian", 0, 12, 14); s("jaw", 7, -9, -2, 3, 9, 3, "obsidian", 0, 0, 30); b("jaw", -1, -18, -1, 3, 8, 3, "glow", 0, 45, 6)
    b("head", -4, -4, -2, 8, 8, 4, "eye", 0, 0, 45); b("head", -1, -5, -3, 2, 10, 2, "dark"); b("head", -6, -1, -2, 12, 1, 3, "trim", 0, 0, 0)
    s("l_arm", -4, -8, -5, 8, 20, 10, "obsidian", 0, 0, 5); s("l_arm", -5, -13, -4, 7, 7, 8, "obsidian", 0, 0, 14); s("l_arm", -5, -1, -6, 10, 3, 12, "glow", 0, 0, 5); s("l_arm", 1, -18, -2, 3, 9, 4, "obsidian", 0, 0, 24); r.rubble("l_arm", 0, -8, -5, 5, 8, 5, 4, "obsidian", 5, True)
    s("l_fore", -4, 0, -4, 8, 11, 8, "obsidian", 0, 0, -4); s("l_fore", -5, 5, -5, 10, 2, 10, "trim")
    for i in range(4):
        s("l_fore", -5 + i * 3, 11, -4 + (i % 2) * 2, 2, 13, 3, "obsidian", 14, 0, (i - 1.5) * -7)
    s("l_fore", -2, 11, -1, 4, 4, 4, "glow", 45, 0, 45)
    for x, z, a in ((-7, -4, 12), (4, -5, -10), (-3, 4, 6), (6, 3, -14)):
        b("drape", x, 0, z, 2, 16, 1, "rag", a / 2, 0, a)
    b("cape", -8, 0, 0, 16, 14, 1, "rag"); b("cape2", -7, 0, 0, 14, 17, 1, "rag")
    for i in range(1, 5):
        b(f"orbit{i}", -4, -5, -3, 7, 10, 6, "obsidian", 0, 20, 8); b(f"orbit{i}", -2, -9, -2, 4, 6, 4, "obsidian", 0, 40, -10); b(f"orbit{i}", -2, -2, -4, 3, 4, 8, "glow", 0, 20, 8); r.rubble(f"orbit{i}", -4, -5, -3, 4, 6, 3, 3, "obsidian", 4)
    return r


def shatterer():
    r = Rig("world_shatterer", dict(rock=(92, 82, 100), metal=(70, 62, 80), trim=(224, 176, 78), dark=(34, 27, 40), cloth=(110, 26, 44), glow=(255, 84, 112), moss=(80, 60, 90)),
            dict(hips=(0, -9, 0), chest=(0, -13, 0), head=(0, -34, -4), jaw=(0, -31, -6), l_arm=(16, -30, 0), l_fore=(17, -15, 0), l_leg=(6, -8, 0), l_shin=(6.5, 7, 0), drape=(0, -9, -6), cape=(0, -32, 7), cape2=(0, -14, 9),
                 **{f"orbit{i}": (0, -24, 0) for i in range(1, 5)}))
    b, s = r.box, r.sym
    b("hips", -8, -4, -5, 16, 7, 10, "dark"); b("hips", -9, -6, -6, 18, 4, 12, "trim"); b("hips", -3, -7, -8, 6, 6, 3, "glow", 0, 0, 45); s("hips", 4, -3, -8, 7, 12, 2, "metal", -10, -14, -8); s("hips", 9, -3, -4, 2, 13, 9, "metal", 0, 0, -12); s("hips", 5, 7, -9, 5, 2, 2, "trim", -10, -14, -8)
    b("drape", -4, 0, -1, 8, 20, 1, "cloth")
    b("chest", -11, -20, -6, 22, 14, 12, "metal"); b("chest", -8, -8, -5, 16, 9, 10, "dark"); s("chest", 0, -20, -9, 12, 9, 5, "metal", 8, -16, 5); s("chest", 0, -12, -9, 11, 2, 5, "trim", 0, -16, 10)
    s("chest", 1, -9, -7, 7, 3, 3, "metal", 0, -10, 8); s("chest", 1, -5, -6, 6, 3, 3, "metal", 0, -10, 8); b("chest", -3, -19, -12, 6, 7, 3, "glow", 0, 0, 45); b("chest", -1, -10, -8, 2, 10, 3, "glow")
    b("chest", -10, -24, -4, 20, 6, 11, "metal", -10); s("chest", 5, -36, 4, 3, 20, 3, "dark", -28, 0, 26); s("chest", 13, -44, 12, 3, 18, 2, "trim", -36, 0, 40); s("chest", 7, -20, 6, 3, 22, 3, "dark", -60, 0, 60); s("chest", 4, -28, 6, 2, 12, 2, "glow", -30, 0, 22)
    b("head", -5, -9, -6, 10, 10, 10, "metal"); b("head", -5, -6, -7, 10, 2, 2, "dark"); s("head", 1, -6, -8, 3, 2, 2, "glow"); b("head", -1, -12, -8, 2, 13, 3, "trim"); s("head", 4, -8, -7, 3, 9, 8, "metal", 0, -10, 6)
    for i, (h, a) in enumerate(((12, 0), (10, 16), (12, 34), (8, 54))):
        (b if i == 0 else s)("head", -1 if i == 0 else 1 + i * 2, -9 - h, -4 + i, 2, h, 2, "trim", 10 - i * 8, 0, a)
    s("head", 6, -13, -1, 8, 4, 4, "bone", 0, 10, -24); s("head", 12, -21, -2, 3, 9, 3, "bone", 12, 0, 12); s("head", 11, -28, -4, 2, 8, 2, "bone", 28, 0, -14)
    b("jaw", -4, 0, -5, 8, 3, 7, "metal"); s("jaw", 1, -2, -6, 2, 4, 2, "bone", 6); b("jaw", -1, 2, -6, 2, 5, 3, "trim", 14)
    s("l_arm", -4, -2, -4, 8, 16, 8, "dark"); s("l_arm", -6, -7, -8, 14, 7, 16, "metal", 0, 0, 12); s("l_arm", -5, -11, -7, 12, 6, 14, "metal", 0, 0, 18); s("l_arm", -6, -1, -9, 15, 2, 18, "trim", 0, 0, 14)
    s("l_arm", 2, -20, -5, 3, 12, 3, "trim", 14, 0, 30); s("l_arm", 4, -19, 1, 3, 11, 3, "trim", -10, 0, 38); s("l_arm", 0, -5, -10, 5, 5, 2, "glow", 0, 0, 57); s("l_arm", -5, 6, -5, 10, 5, 10, "metal")
    s("l_fore", -4, -1, -4, 8, 12, 8, "dark"); s("l_fore", -5, 0, -6, 10, 10, 11, "metal"); s("l_fore", -6, 8, -7, 12, 2, 13, "trim"); s("l_fore", -4, 11, -4, 8, 6, 8, "metal")
    for i in range(3):
        s("l_fore", -4 + i * 3, 14, -6, 2, 5, 5, "dark", 24)
    s("l_fore", -2, 13, -9, 4, 4, 18, "dark"); s("l_fore", -3, 12, -12, 6, 6, 4, "trim"); s("l_fore", -1, 10, -40, 2, 10, 29, "blade"); s("l_fore", -1, 12, -46, 2, 6, 7, "blade", 14); s("l_fore", -2, 15, -38, 4, 1, 27, "glow"); s("l_fore", -1, 7, -22, 2, 4, 8, "blade", 20)
    s("l_leg", -5, -1, -5, 10, 17, 10, "dark"); s("l_leg", -6, 1, -7, 12, 10, 5, "metal", -4); s("l_leg", -4, 12, -8, 8, 7, 4, "trim", 8); s("l_leg", 4, 2, -5, 3, 11, 9, "metal", 0, 0, -5)
    s("l_shin", -5, 0, -4, 9, 12, 9, "dark"); s("l_shin", -6, 1, -7, 11, 11, 5, "metal", 5); s("l_shin", -1, 0, -9, 2, 11, 3, "trim", 5); s("l_shin", -6, 12, -8, 12, 5, 14, "metal"); s("l_shin", -4, 13, -12, 8, 4, 5, "trim", 12); s("l_shin", -2, 2, 5, 3, 8, 3, "trim", -24)
    b("cape", -11, 0, 0, 22, 19, 1, "cloth"); s("cape", 9, 0, -1, 2, 19, 2, "trim"); b("cape2", -12, 0, 0, 24, 21, 1, "rag")
    for i in range(1, 5):
        b(f"orbit{i}", -1, -14, -3, 2, 24, 6, "blade"); b(f"orbit{i}", -2, 8, -5, 4, 3, 10, "trim"); b(f"orbit{i}", -2, -11, -1, 4, 18, 1, "glow")
    return r


MODELS = [f() for f in (colossus, forgemaster, herald, monolith, shatterer)]


# ---------------------------------------------------------------- painting

def clamp(c):
    return tuple(int(max(0, min(255, v))) for v in c)


def cells(size, points, seed):
    """Tileable stone pattern: distance to the border between cells, and a random value per cell."""
    from scipy.spatial import cKDTree
    rnd = np.random.default_rng(seed)
    p = rnd.random((points, 2)) * size
    q = np.concatenate([p + (dx * size, dy * size) for dx in (-1, 0, 1) for dy in (-1, 0, 1)])
    yy, xx = np.mgrid[0:size, 0:size]
    d, i = cKDTree(q).query(np.stack([xx, yy], -1).reshape(-1, 2), k=2)
    return (d[:, 1] - d[:, 0]).reshape(size, size), rnd.random(points)[i[:, 0] % points].reshape(size, size)


class Materials:
    S = 512

    def __init__(self):
        n = self.S
        self.fine, self.mid, self.big = noise_tile(n, 1, 64), noise_tile(n, 2, 20), noise_tile(n, 3, 6)
        self.crack, self.cell = cells(n, 90, 4)
        self.crack2, self.cell2 = cells(n, 420, 5)
        self.facet, self.fcell = cells(n, 150, 6)
        self.streak = noise_tile(n, 7, 32)
        self.scratch = np.repeat(noise_tile(n, 8, 128)[:, :1], n, 1) * 0.6 + noise_tile(n, 8, 128) * 0.4

    def paint(self, mat, w, h, face, palette, rnd):
        """Returns colour (h, w, 3) and glow (h, w, 3). Shapes are drawn as a height field and lit from the upper left."""
        u, v = rnd.randrange(self.S), rnd.randrange(self.S)
        pick = lambda a: a[np.ix_((np.arange(h) + v) % self.S, (np.arange(w) + u) % self.S)]
        fine, mid, big, crack, cell = map(pick, (self.fine, self.mid, self.big, self.crack, self.cell))
        yy, xx = np.mgrid[0:h, 0:w]
        ex, ey = np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)
        edge = np.minimum(ex, ey)
        hot = np.array(palette["glow"], float)
        glow = np.zeros((h, w, 3))
        base = np.array(palette.get({"brick": "rock", "bone": "rock", "molten": "rock", "obsidian": "rock", "eye": "glow", "rag": "cloth", "blade": "metal"}.get(mat, mat)), float)
        colour = np.broadcast_to(base, (h, w, 3)).copy()
        shine = 1.0

        if mat in ("rock", "moss", "molten"):
            height = np.clip(crack / 5, 0, 1) * 2.4 + cell * 1.6 + mid * 2.2 + fine * 0.9
            colour *= (0.78 + 0.3 * cell + 0.24 * (mid - 0.5))[..., None]
            colour += (big - 0.5)[..., None] * np.array([16, 6, -10])
            colour *= (0.5 + 0.5 * np.clip(crack / 3.5, 0, 1))[..., None]
            green = np.clip((big + 0.35 * mid - (0.78 if face != "up" else 0.58)) * 5, 0, 1) if mat == "rock" else np.ones((h, w)) if mat == "moss" else np.zeros((h, w))
            colour = colour * (1 - green[..., None] * 0.8) + np.array(palette["moss"], float) * (0.6 + 0.75 * fine)[..., None] * green[..., None] * 0.8
            if mat == "molten":
                lava = np.clip(1 - crack / 3.2, 0, 1) * np.clip(big * 2.4 - 0.4, 0, 1)
                colour = colour * (1 - lava[..., None]) + (hot * 0.9 + 25) * lava[..., None]
                glow = hot * (lava ** 1.4)[..., None]
        elif mat == "brick":
            row = yy // 16
            mortar = (yy % 16 < 2) | ((xx + row * 14) % 28 < 2)
            height = np.where(mortar, 0, 2.6) + mid * 2 + fine
            colour *= (0.8 + 0.3 * pick(self.cell2) + 0.2 * (mid - 0.5))[..., None] * np.where(mortar, 0.45, 1)[..., None]
        elif mat in ("metal", "dark", "trim", "blade"):
            height = pick(self.scratch) * 0.9 + mid * 1.3 + big * 2
            dent = np.clip(0.34 - mid, 0, 1) * 5
            height -= dent
            colour *= (0.82 + 0.22 * big + 0.2 * (pick(self.scratch) - 0.5))[..., None]
            shine = 1.35
            if mat != "blade" and w > 26 and h > 20:   # raised rim and rivets
                rim = (edge > 3) & (edge < 7)
                height += np.where(edge <= 6, 2.4, 0) - np.where(rim & (edge > 5), 2, 0)
                rivet = np.hypot((xx - 9) % 18 - 9 + 0.5, np.where(yy < h / 2, yy - 10, yy - (h - 11))) if mat != "trim" else np.full((h, w), 99.0)
                height += np.clip(3.2 - rivet, 0, 3) * 1.4
            if mat == "trim":   # engraved key pattern
                p, q = xx % 20, yy % 20
                line = ((p > 4) & (p < 7) & (q > 4) & (q < 16)) | ((q > 13) & (q < 16) & (p > 4) & (p < 15)) | ((p > 12) & (p < 15) & (q > 7) & (q < 16)) | ((q > 7) & (q < 10) & (p > 9) & (p < 15))
                height -= np.where(line & (edge > 3), 2.2, 0)
                colour *= np.where(line & (edge > 3), 0.62, 1)[..., None]
            if mat in ("metal", "trim"):
                rust = np.clip((pick(self.streak) + 0.4 * big - 0.86) * 4, 0, 1) * (0.55 if mat == "metal" else 0.3)
                colour = colour * (1 - rust[..., None]) + np.array([104, 62, 38]) * (0.7 + 0.6 * fine)[..., None] * rust[..., None]
            if mat == "blade":
                colour = colour * 0.9 + 55 * np.clip(1 - ey / 7, 0, 1)[..., None]
        elif mat == "obsidian":
            f, c = pick(self.facet), pick(self.fcell)
            height = np.clip(f / 14, 0, 1) * 3 + c * 7 + ((xx * (c - 0.5) + yy * (0.5 - c)) * 0.12) + fine * 0.3
            colour *= (0.55 + 0.85 * c)[..., None]
            colour += (np.clip(1 - f / 2.2, 0, 1) * 34)[..., None]
            vein = np.clip(1 - crack / 1.7, 0, 1) * np.clip(big * 2.8 - 1.25, 0, 1)
            colour = colour * (1 - vein[..., None]) + hot * vein[..., None]
            glow = hot * (vein ** 1.3)[..., None] * 0.9
            shine = 1.5
        elif mat in ("cloth", "rag"):
            fold = np.sin(xx * 0.32 + big * 7) * 2.4 + np.sin(xx * 0.13 + 1.7) * 2
            weave = ((xx % 3 == 0) ^ (yy % 3 == 0)) * 0.5
            height = fold + weave + mid
            colour *= (0.8 + 0.1 * fold / 2.4 + 0.25 * (mid - 0.5))[..., None]
            hem = (h - yy < 10) & (h - yy > 5) & (mat == "cloth")
            colour = np.where(hem[..., None], np.array(palette["trim"], float) * (0.7 + 0.4 * fine)[..., None], colour)
            colour *= (1.1 - 0.4 * yy / max(1, h))[..., None]
        elif mat == "bone":
            colour = np.array([206, 190, 158]) * (0.72 + 0.3 * pick(self.streak) + 0.2 * (mid - 0.5))[..., None] * (1.1 - 0.45 * yy / max(1, h))[..., None]
            height = pick(self.streak) * 3 + fine
        else:   # glow, eye
            d = np.hypot((xx + 0.5 - w / 2) / (w / 2), (yy + 0.5 - h / 2) / (h / 2))
            energy = np.clip(1.18 - 0.62 * d + 0.5 * (mid - 0.5) + 0.35 * np.clip(1 - crack / 4, 0, 1), 0.25, 1.5)
            colour = hot * energy[..., None] + 90 * np.clip(energy - 1, 0, 1)[..., None]
            if mat == "eye":
                ring = np.abs(np.sin(d * 9)) ** 6
                colour = colour * (1 - 0.6 * ring[..., None]) + 60 * np.clip(0.4 - d, 0, 1)[..., None]
            return colour.clip(0, 255), colour.clip(0, 255)

        gy, gx = np.gradient(height)
        light = (-gx * 0.55 - gy * 0.85 + 1.25) / np.sqrt(gx ** 2 + gy ** 2 + 1.6)
        light = np.clip(0.34 + 0.68 * light * shine ** 0.5, 0.25, 1.9)
        wear = np.clip(1 - edge / 2.5, 0, 1) * (0.25 + 0.5 * mid) * (0.55 if mat in ("cloth", "rag") else 1.0)
        shadow = 0.7 + 0.3 * np.clip(edge / 9, 0, 1)
        side = {"up": 1.16, "down": 0.62, "front": 1.0, "back": 0.9, "left": 0.95, "right": 0.95}[face]
        grime = 1 if face in ("up", "down") else (1.07 - 0.25 * yy / max(1, h))
        lit = colour * (light * shadow * side * grime)[..., None] + (wear * 62 * shine)[..., None] * (base / max(1, base.max()))
        k = np.clip(glow.max(-1) / 255, 0, 1)[..., None]
        return (lit * (1 - k) + colour * k).clip(0, 255), glow.clip(0, 255)


def faces(u, v, w, h, d):
    """Minecraft's box layout: name -> (u, v, width, height)."""
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


def build(rig, materials):
    rnd = random.Random(rig.name)
    place, seen, x, y, row = {}, {}, 0, 0, 0
    for i, b in sorted(enumerate(rig.boxes), key=lambda t: -(t[1][5] + t[1][6])):
        w, h, d, mat = b[4:8]
        shared = seen.setdefault((w, h, d, mat), [])
        # Left and right share paint, and so do small chunks. Big parts get their own.
        if len(shared) >= (1 if w * h * d < 200 or b[0][:2] in ("l_", "r_") or b[0].startswith("orbit") else 2):
            place[i] = shared[0]
            continue
        if x + 2 * (w + d) > WIDTH:
            x, y, row = 0, y + row, 0
        place[i] = (x, y)
        shared.append((x, y))
        x += 2 * (w + d)
        row = max(row, h + d)
    height = 1 << math.ceil(math.log2(y + row))
    D = DENSITY
    colour, glow = np.zeros((height * D, WIDTH * D, 4)), np.zeros((height * D, WIDTH * D, 4))
    done = set()
    for i, (u, v) in place.items():
        if (u, v) in done:
            continue
        done.add((u, v))
        w, h, d, mat = rig.boxes[i][4:8]
        for face, (fu, fv, fw, fh) in faces(u, v, w, h, d).items():
            c, g = materials.paint(mat, fw * D, fh * D, face, rig.palette, rnd)
            alpha = np.full(c.shape[:2], 255.0)
            if mat == "rag" and face in ("front", "back"):   # torn lower edge
                hem = materials.mid[v, (np.arange(fw * D) + u * 3) % 512] * 0.5 + materials.fine[v, (np.arange(fw * D) + u * 3) % 512] * 0.3
                alpha[(fh * D - np.arange(fh * D))[:, None] < hem[None] * fh * D * 0.75] = 0
            elif mat == "rag":
                alpha[:] = 0 if face == "down" else 255
            at = np.s_[fv * D:(fv + fh) * D, fu * D:(fu + fw) * D]
            colour[at] = np.dstack([c, alpha])
            glow[at] = np.dstack([g, np.where(g.max(-1) > 12, 255, 0) * (alpha > 0)])
    os.makedirs(TEX + "/entity", exist_ok=True)
    colour[..., :3] = 255 * (colour[..., :3].clip(0, 255) / 255) ** 0.76   # dark armour must stay readable at dusk
    image = Image.fromarray(colour.astype("uint8"))
    image.quantize(200, method=Image.Quantize.FASTOCTREE).save(f"{TEX}/entity/{rig.name}.png", optimize=True)
    Image.fromarray(glow.astype("uint8")).quantize(64, method=Image.Quantize.FASTOCTREE).save(f"{TEX}/entity/{rig.name}_glow.png", optimize=True)
    return place, image, height


def camel(s):
    a = s.split("_")
    return a[0] + "".join(p.capitalize() for p in a[1:])


def num(v):
    return f"{round(v, 3):g}F"


def java(places, heights):
    out = ["package dev.shatteredcitadels.client.model;", "", "import net.minecraft.client.model.geom.PartPose;",
           "import net.minecraft.client.model.geom.builders.CubeListBuilder;", "import net.minecraft.client.model.geom.builders.LayerDefinition;",
           "import net.minecraft.client.model.geom.builders.MeshDefinition;", "import net.minecraft.client.model.geom.builders.PartDefinition;", "",
           "import dev.shatteredcitadels.boss.BossKind;", "", "/** Generated by tools/make_models.py. Change the shapes there, not here. */",
           "public final class BossGeometry {", "\tprivate BossGeometry() {", "\t}", "",
           "\tprivate static PartDefinition bone(PartDefinition parent, String name, float x, float y, float z) {",
           "\t\treturn parent.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.offset(x, y, z));", "\t}", "",
           "\t/** A box around its own middle, so that it can be tilted. */",
           "\tprivate static void box(PartDefinition bone, int id, int u, int v, float x, float y, float z, int w, int h, int d, float xRot, float yRot, float zRot) {",
           "\t\tbone.addOrReplaceChild(\"b\" + id, CubeListBuilder.create().texOffs(u, v).addBox(-w / 2F, -h / 2F, -d / 2F, w, h, d),",
           "\t\t\t\tPartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot));", "\t}", "",
           "\tpublic static LayerDefinition create(BossKind kind) {", "\t\treturn switch (kind) {"]
    for rig in MODELS:
        out.append(f"\t\t\tcase {rig.name.upper()} -> {camel(rig.name)}();")
    out += ["\t\t};", "\t}"]
    for rig in MODELS:
        out += ["", f"\tprivate static LayerDefinition {camel(rig.name)}() {{", "\t\tMeshDefinition mesh = new MeshDefinition();", "\t\tPartDefinition root = mesh.getRoot();"]
        for bone in BONES:
            p, q = rig.pivots[bone], rig.pivots.get(PARENT.get(bone), (0, 0, 0))
            out.append(f'\t\tPartDefinition {camel(bone)} = bone({camel(PARENT.get(bone, "root"))}, "{bone}", {num(p[0] - q[0])}, {num(p[1] - q[1])}, {num(p[2] - q[2])});')
        for i, (bone, x, y, z, w, h, d, _, rx, ry, rz) in enumerate(rig.boxes):
            u, v = places[rig.name][i]
            rot = ", ".join(num(math.radians(a)) for a in (rx, ry, rz))
            out.append(f"\t\tbox({camel(bone)}, {i}, {u}, {v}, {num(x + w / 2)}, {num(y + h / 2)}, {num(z + d / 2)}, {w}, {h}, {d}, {rot});")
        out += [f"\t\treturn LayerDefinition.create(mesh, {WIDTH}, {heights[rig.name]});", "\t}"]
    out += ["}", ""]
    os.makedirs(os.path.dirname(JAVA), exist_ok=True)
    open(JAVA, "w", newline="\n").write("\n".join(out))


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
    gear()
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


def gear():
    """Map items (32 x 32) and the wristband on the arm."""
    from PIL import ImageDraw, ImageFilter

    def canvas():
        im = Image.new("RGBA", (128, 128))
        return im, ImageDraw.Draw(im)

    def save(im, name, glow=None):
        if glow is not None:
            halo = glow.filter(ImageFilter.GaussianBlur(5))
            im.alpha_composite(halo)
            im.alpha_composite(glow)
        os.makedirs(TEX + "/item", exist_ok=True)
        small = im.resize((32, 32), Image.BOX)
        a = np.asarray(small).copy()
        a[..., 3] = np.where(a[..., 3] > 110, 255, 0)
        Image.fromarray(a).save(f"{TEX}/item/{name}.png")

    cyan, dim = (120, 250, 255, 255), (32, 120, 140, 255)
    im, d = canvas()
    d.rounded_rectangle((10, 18, 118, 110), 14, (28, 32, 42, 255))
    d.rounded_rectangle((14, 22, 114, 106), 11, (70, 78, 96, 255))
    d.rounded_rectangle((20, 28, 108, 100), 6, (6, 24, 32, 255))
    glow, g = canvas()
    for r in (34, 24, 13):
        g.arc((62 - r - 6, 66 - r, 62 + r + 10, 66 + r - 4), 150, 400 - r, dim, 4)
    g.line((24, 82, 44, 62, 58, 72, 78, 44, 104, 58), cyan, 4)
    g.polygon((70, 60, 78, 80, 70, 75, 62, 80), (255, 201, 77, 255))
    for x, y in ((14, 22), (106, 22), (14, 98), (106, 98)):
        g.rectangle((x, y, x + 8, y + 8), cyan)
    save(im, "cyber_map", glow)

    im, d = canvas()
    d.polygon((18, 12, 104, 20, 112, 112, 24, 118), (16, 56, 116, 255))
    d.polygon((22, 16, 100, 24, 108, 108, 28, 114), (26, 84, 160, 255))
    glow, g = canvas()
    for i in range(1, 7):
        g.line((22 + i * 12, 18 + i, 27 + i * 12, 112 - i), (70, 140, 214, 255), 2)
        g.line((23 + i, 14 + i * 14, 104 + i, 20 + i * 14), (70, 140, 214, 255), 2)
    white = (226, 244, 255, 255)
    g.rectangle((50, 36, 78, 48), outline=white, width=4)
    g.rectangle((42, 50, 86, 76), outline=white, width=4)
    for x0, x1 in ((44, 52), (76, 84)):
        g.line((x0 + 4, 78, x0 + 2, 100), white, 5)
    g.line((36, 52, 34, 82), white, 5)
    g.line((92, 52, 94, 82), white, 5)
    save(im, "map_blueprint", glow)

    for name, screen in (("cyber_wristband", (20, 40, 50, 255)), ("cyber_wristband_linked", (10, 80, 96, 255))):
        im, d = canvas()
        d.ellipse((12, 30, 116, 108), (30, 34, 44, 255))
        d.ellipse((18, 34, 110, 98), (84, 92, 112, 255))
        d.ellipse((30, 46, 98, 88), (0, 0, 0, 0))
        d.ellipse((24, 40, 104, 92), None, (52, 58, 72, 255), 6)
        d.rounded_rectangle((34, 66, 94, 116), 8, (30, 34, 44, 255))
        d.rounded_rectangle((40, 72, 88, 110), 5, screen)
        glow, g = canvas()
        if name.endswith("linked"):
            g.line((44, 100, 56, 86, 66, 94, 84, 78), cyan, 5)
            g.rectangle((62, 80, 68, 86), (255, 201, 77, 255))
        else:
            g.line((46, 91, 82, 91), dim, 4)
        save(im, name, glow)

    im, glow = Image.new("RGBA", (128, 64)), Image.new("RGBA", (128, 64))
    d, g = ImageDraw.Draw(im), ImageDraw.Draw(glow)
    rnd = random.Random(3)
    for y in range(64):
        for x in range(128):
            k = rnd.uniform(0.9, 1.08) * (1.15 if y % 28 < 3 else 0.85 if y % 28 > 24 else 1)
            im.putpixel((x, y), clamp(v * k for v in (66, 74, 92)) + (255,))
    for y in (21, 26):
        d.line((0, y, 79, y), (34, 38, 48, 255), 1)
    d.rectangle((16, 44, 27, 59), (8, 30, 38, 255))
    g.line((0, 24, 79, 24), (60, 190, 210, 255), 1)
    g.rectangle((17, 45, 26, 58), (18, 90, 104, 255))
    g.line((17, 55, 20, 50, 23, 53, 26, 47), cyan, 1)
    g.rectangle((21, 48, 22, 49), (255, 201, 77, 255))
    im.save(TEX + "/entity/wristband.png")
    glow.save(TEX + "/entity/wristband_glow.png")


def euler(rx, ry, rz):
    """Same order as ModelPart: z, then y, then x."""
    cx, sx, cy, sy, cz, sz = (f(a) for a in (rx, ry, rz) for f in (math.cos, math.sin))
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])


def preview(rig, place, image, size=520, turn=0.55):
    tex = np.asarray(image)
    out, depth = np.full((size * size, 3), 150.0), np.full(size * size, 1e9)
    view = rot(0.2, turn)
    bend = {"l_fore": (-0.35, 0, 0), "r_fore": (-0.35, 0, 0)}

    def frame(bone):
        parent = PARENT.get(bone)
        m, o = frame(parent) if parent else (np.eye(3), np.zeros(3))
        p, q = np.array(rig.pivots[bone], float), np.array(rig.pivots.get(parent, (0, 0, 0)), float)
        return m @ euler(*bend.get(bone, (0, 0, 0))), o + m @ (p - q)
    for i, (bone, x, y, z, w, h, d, _, rx, ry, rz) in enumerate(rig.boxes):
        m, o = frame(bone)
        if bone.startswith("orbit"):
            a = (int(bone[-1]) - 1) * math.pi / 2 + 0.4
            o = o + np.array([math.cos(a) * 28, 0, math.sin(a) * 28])
        mm = m @ euler(*(math.radians(a) for a in (rx, ry, rz)))
        c = o + m @ np.array([x + w / 2, y + h / 2, z + d / 2])
        f = faces(*place[i], w, h, d)
        W, H, D = w / 2, h / 2, d / 2
        quads = {"front": ((-W, -H, -D), (w, 0, 0), (0, h, 0)), "back": ((W, -H, D), (-w, 0, 0), (0, h, 0)), "right": ((-W, -H, D), (0, 0, -d), (0, h, 0)),
                 "left": ((W, -H, -D), (0, 0, d), (0, h, 0)), "up": ((-W, -H, D), (w, 0, 0), (0, 0, -d)), "down": ((-W, H, D), (w, 0, 0), (0, 0, -d))}
        for face, (p0, a, b) in quads.items():
            u, v, fw, fh = f[face]
            k = 7
            s, t = np.meshgrid((np.arange(fw * k) + .5) / (fw * k), (np.arange(fh * k) + .5) / (fh * k))
            p = np.array(p0)[None, None] + s[..., None] * np.array(a) + t[..., None] * np.array(b)
            q = (p @ mm.T + c) @ view.T
            sx = (q[..., 0] * size / 104 + size / 2).astype(int).ravel()
            sy = (q[..., 1] * size / 104 + size * 0.66).astype(int).ravel()
            px = tex[((v + t * fh) * DENSITY).astype(int), ((u + s * fw) * DENSITY).astype(int)].reshape(-1, 4)
            ok = (sx >= 0) & (sx < size) & (sy >= 0) & (sy < size) & (px[:, 3] > 0)
            idx, z_, col = (sy * size + sx)[ok], q[..., 2].ravel()[ok], px[ok, :3] * {"up": 1, "front": .95, "back": .7, "left": .82, "right": .75, "down": .5}[face]
            order = np.argsort(-z_)
            idx, z_, col = idx[order], z_[order], col[order]
            near = np.full(size * size, 1e9); near[idx] = z_
            colour = np.zeros((size * size, 3)); colour[idx] = col
            win = near < depth
            depth[win], out[win] = near[win], colour[win]
    return Image.fromarray(out.reshape(size, size, 3).astype("uint8"))


if __name__ == "__main__":
    places, heights, shots = {}, {}, []
    materials = Materials()
    for rig in MODELS:
        places[rig.name], image, heights[rig.name] = build(rig, materials)
        print(rig.name, len(rig.boxes), "boxes, sheet", WIDTH, "x", heights[rig.name])
        if "--preview" in sys.argv:
            shots.append(preview(rig, places[rig.name], image))
    java(places, heights)
    dragon()
    blocks()
    icon = Image.new("RGBA", (128, 128), (20, 16, 30, 255))
    skin = Image.open(TEX + "/block/citadel_seal_top_dormant.png").resize((112, 112), 0)
    icon.paste(skin, (8, 8), skin)
    icon.save(TEX + "/../icon.png")
    if shots:
        sheet = Image.new("RGB", (520 * 3, 520 * 2))
        for i, shot in enumerate(shots):
            sheet.paste(shot, (520 * (i % 3), 520 * (i // 3)))
        sheet.save("/tmp/models.png")
