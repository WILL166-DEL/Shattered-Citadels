"""Builds the five 64x64 boss arenas and writes them as Minecraft structure files (.nbt).

Each arena is cut into four 32x32 pieces (nw, ne, sw, se) that jigsaw blocks join together again in the world.
Run from the repository root:  python3 tools/make_arenas.py
To use your own build instead, see "Using your own builds" in README.md.
"""
import gzip, io, math, os, random, struct, sys

DATA_VERSION = 4790  # Minecraft 26.1.2
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/data/shatteredcitadels/structure")
C = 32
M = "shatteredcitadels:"
AIR = "air"


# ---------------------------------------------------------------- NBT

class Int(int):
    pass


def tag_id(v):
    if isinstance(v, Int) or isinstance(v, int):
        return 3
    if isinstance(v, str):
        return 8
    if isinstance(v, list):
        return 9
    return 10


def payload(o, v):
    t = tag_id(v)
    if t == 3:
        o.write(struct.pack(">i", v))
    elif t == 8:
        b = v.encode()
        o.write(struct.pack(">H", len(b)) + b)
    elif t == 9:
        o.write(struct.pack(">bi", tag_id(v[0]) if v else 0, len(v)))
        for e in v:
            payload(o, e)
    else:
        for k, e in v.items():
            o.write(struct.pack(">bH", tag_id(e), len(k)) + k.encode())
            payload(o, e)
        o.write(b"\0")


def write_nbt(path, root):
    o = io.BytesIO()
    o.write(b"\x0a\0\0")
    payload(o, root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(gzip.compress(o.getvalue(), mtime=0))


def state(s):
    name, _, props = s.partition("[")
    out = {"Name": name if ":" in name else "minecraft:" + name}
    if props:
        out["Properties"] = dict(p.split("=") for p in props[:-1].split(","))
    return out


# ---------------------------------------------------------------- building helpers

class Arena:
    def __init__(self, name):
        self.name, self.b, self.rnd = name, {}, random.Random(name)

    def set(self, x, y, z, s):
        x, y, z = round(x), round(y), round(z)
        if 0 <= x < 64 and 0 <= z < 64 and 0 <= y < 48:
            self.b[x, y, z] = self.rnd.choice(s) if isinstance(s, (list, tuple)) else s

    def polar(self, r, deg):
        a = math.radians(deg)
        return C + r * math.cos(a), C + r * math.sin(a)

    def disc(self, r, y, s, inner=-1, cx=C, cz=C):
        for x in range(64):
            for z in range(64):
                if inner < math.hypot(x - cx, z - cz) <= r:
                    self.set(x, y, z, s)

    def box(self, x, y, z, w, h, d, s):
        for i in range(w):
            for j in range(h):
                for k in range(d):
                    self.set(x + i, y + j, z + k, s)

    def clear(self, height):
        """Air dome over the floor, so hills and trees do not fill the arena."""
        for y in range(1, height + 1):
            self.disc(31 - max(0, y - height + 6), y, AIR)

    def wobble(self, x, z, k=1.0):
        return math.sin(x * 0.55 * k) + math.cos(z * 0.47 * k) + math.sin((x + z) * 0.31 * k)

    def rim(self, peak, height, s, top=None, gates=4, gate_width=9):
        """Raised, uneven ring that slopes down to the surrounding land, with gaps to walk through."""
        for x in range(64):
            for z in range(64):
                r = math.hypot(x - C, z - C)
                if not 21 <= r <= 31.5:
                    continue
                deg = math.degrees(math.atan2(z - C, x - C)) % 360
                if gates and abs((deg + 180 / gates) % (360 / gates) - 180 / gates) * math.pi / 180 * r < gate_width / 2:
                    continue
                k = 1 - abs(r - peak) / (31.5 - peak if r > peak else peak - 20.5)
                h = int(height * max(0, k) ** 0.8 + self.wobble(x, z) * height * 0.09)
                for y in range(1, h + 1):
                    self.set(x, y, z, top if top and y == h else s)

    def pillar(self, x, z, h, size, body, cap=None, ruined=0):
        o = size // 2
        for i in range(size):
            for k in range(size):
                hh = h - (self.rnd.randint(0, ruined) if ruined else 0)
                for y in range(1, hh + 1):
                    self.set(x - o + i, y, z - o + k, body)
        if cap:
            self.set(x, h + 1, z, cap)

    def dais(self, r, floor, lamp=M + "warded_lamp"):
        self.disc(r, 0, floor)
        for deg in range(45, 360, 90):
            self.set(*self._at(r - 1, deg, 0), lamp)
        self.set(C, 0, C, M + "warded_bricks")
        self.set(C, 1, C, f"{M}citadel_seal[boss={self.name},state=dormant]")

    def _at(self, r, deg, y):
        x, z = self.polar(r, deg)
        return x, y, z


# ---------------------------------------------------------------- the five arenas

def bastion_colossus():
    a = Arena("bastion_colossus")
    floor = ["deepslate_tiles"] * 5 + ["cracked_deepslate_tiles"] * 2 + ["mossy_stone_bricks"] * 2 + ["prismarine"] * 2 + ["mossy_cobblestone"]
    wall = ["deepslate_bricks"] * 4 + ["cracked_deepslate_bricks"] * 2 + ["mossy_stone_bricks"] * 3 + ["prismarine_bricks"]
    a.disc(31, 0, floor)
    a.clear(20)
    a.rim(28, 5, ["mossy_cobblestone", "stone", "andesite", "coarse_dirt"], ["moss_block", "grass_block", "coarse_dirt"])
    # Sunken: knee-deep pools between the ribs of the old hall.
    for x in range(64):
        for z in range(64):
            if 7 < math.hypot(x - C, z - C) < 21 and a.wobble(x, z, 0.8) > 1.35:
                a.set(x, 0, z, "water[level=0]")
    # Broken curtain wall with a walkway and arrow slits.
    for deg10 in range(0, 3600, 12):
        deg = deg10 / 10
        gate = abs((deg + 45) % 90 - 45)
        if gate < 10:
            continue
        h = 7 + int(2.2 * a.wobble(deg / 9, deg / 5))
        for r in (22, 23, 24):
            x, z = a.polar(r, deg)
            for y in range(1, max(2, h - (r == 23))):
                if not (y in (3, 4) and int(deg) % 11 == 0):
                    a.set(x, y, z, wall)
    for deg in range(22, 382, 45):
        x, z = a.polar(23, deg)
        x, z = round(x), round(z)
        h = a.rnd.choice((9, 12, 15))
        for i in range(-3, 4):
            for k in range(-3, 4):
                d = math.hypot(i, k)
                if d <= 3.3:
                    top = h - (max(0, i + k) + a.rnd.randint(0, 2))
                    for y in range(1, top + 1):
                        a.set(x + i, y, z + k, wall if d > 2 or y % 5 == 0 else AIR)
        a.set(x, 1, z, "sea_lantern")
    # Protected core: four square pillars carrying lamps, joined by a ring.
    for deg in range(45, 405, 90):
        x, z = a.polar(13, deg)
        a.pillar(round(x), round(z), 9, 3, M + "warded_bricks", M + "warded_lamp")
    # Fallen columns.
    for deg, r in ((100, 16), (205, 17), (330, 15)):
        x, z = a.polar(r, deg)
        for i in range(7):
            a.box(round(x) + i, 1, round(z) + i // 3, 1, 2, 2, "polished_deepslate")
    a.dais(5, M + "warded_bricks")
    return a


def caldera_forgemaster():
    a = Arena("caldera_forgemaster")
    floor = ["blackstone"] * 4 + ["basalt"] * 2 + ["smooth_basalt"] * 3 + ["polished_blackstone_bricks"] * 3 + ["magma_block"]
    rock = ["smooth_basalt"] * 4 + ["basalt"] * 3 + ["blackstone"] * 3 + ["magma_block"] + ["gilded_blackstone"] * 0
    a.disc(31, 0, floor)
    a.clear(24)
    a.rim(26, 15, rock, ["smooth_basalt", "blackstone", "magma_block"], gate_width=8)
    # Lava runs from the crater wall towards the forge.
    for deg in range(45, 405, 90):
        for step in range(8 * 4, 20 * 4):
            r = step / 4
            x, z = a.polar(r, deg + 9 * math.sin(r * 0.6))
            a.set(x, 0, z, "lava[level=0]")
    # Chimneys of the forge: destructible brick around a protected core.
    for deg in range(0, 360, 90):
        x, z = a.polar(15, deg + 22)
        x, z = round(x), round(z)
        a.pillar(x, z, 12, 5, ["polished_blackstone_bricks", "cracked_polished_blackstone_bricks", "nether_bricks"], ruined=2)
        a.pillar(x, z, 13, 3, M + "warded_bricks")
        a.box(x, 13, z, 1, 1, 1, "magma_block")
        a.box(x, 14, z, 1, 1, 1, "campfire[lit=true,signal_fire=true]")
        for i, k in ((2, 0), (-2, 0), (0, 2), (0, -2)):
            a.set(x + i, 3, z + k, "shroomlight")
    # Work floor: anvils, chains and ore heaps.
    for deg in range(10, 370, 30):
        x, z = a.polar(18.5, deg)
        kind = a.rnd.choice(("anvil", "heap", "heap", "cauldron"))
        if kind == "heap":
            a.box(round(x), 1, round(z), 2, a.rnd.randint(1, 2), 2, ["raw_iron_block", "coal_block", "raw_gold_block", "blackstone"])
        else:
            a.set(x, 1, z, "damaged_anvil[facing=north]" if kind == "anvil" else "cauldron")
    a.disc(7, 0, "polished_blackstone_bricks")
    a.dais(5, M + "warded_bricks")
    return a


def storm_herald():
    a = Arena("storm_herald")
    floor = ["polished_diorite"] * 4 + ["calcite"] * 3 + ["smooth_quartz"] * 2 + ["diorite"]
    a.disc(31, 0, ["diorite", "calcite", "stone", "andesite"])
    a.disc(24, 0, floor)
    a.disc(20, 0, "waxed_cut_copper", 19)
    a.disc(12, 0, "waxed_oxidized_cut_copper", 11)
    a.clear(30)
    a.rim(28, 6, ["calcite", "diorite", "stone", "andesite"], ["snow_block", "calcite", "diorite"])
    # Eight spires: stone skirts that shatter, protected needles that do not.
    for n, deg in enumerate(range(0, 360, 45)):
        big = n % 2 == 0
        x, z = a.polar(20 if big else 15, deg + 22.5)
        x, z, h = round(x), round(z), (26 if big else 15)
        for y in range(1, h + 1):
            w = (2.9 if big else 1.8) * (1 - y / h) + 0.4
            for i in range(-3, 4):
                for k in range(-3, 4):
                    if math.hypot(i, k) <= w:
                        a.set(x + i, y, z + k, ["calcite", "polished_diorite", "smooth_quartz"])
            a.set(x, y, z, M + "warded_pillar[axis=y]")
        a.set(x, h + 1, z, M + "warded_lamp")
        a.set(x, h + 2, z, "lightning_rod[facing=up]")
    # Broken arches between the big spires.
    for deg in range(0, 360, 90):
        for t in range(0, 91, 2):
            if 32 < t < 50 and deg % 180 == 0:
                continue
            x, z = a.polar(20, deg + 22.5 + t)
            y = 9 + 7 * math.sin(math.radians(t * 2))
            for dy in (0, 1):
                a.set(x, y + dy, z, ["polished_diorite", "calcite", "waxed_weathered_cut_copper"])
    a.dais(5, M + "warded_bricks")
    return a


def abyssal_monolith():
    a = Arena("abyssal_monolith")
    floor = ["sculk"] * 5 + ["blackstone"] * 3 + ["obsidian"] * 2 + ["crying_obsidian"] + ["cobbled_deepslate"] * 3
    a.disc(31, 0, floor)
    a.clear(28)
    a.rim(28, 4, ["cobbled_deepslate", "blackstone", "sculk"], ["sculk", "blackstone"])
    # Jagged spines lean inwards around the pit.
    for n, deg in enumerate(range(9, 369, 18)):
        if abs((deg + 45) % 90 - 45) < 13:
            continue
        h = 9 + (n * 7) % 9
        for y in range(1, h + 1):
            r = 25 - 5 * (y / h) ** 2
            x, z = a.polar(r, deg)
            w = 1.9 * (1 - y / h) + 0.5
            for i in range(-2, 3):
                for k in range(-2, 3):
                    if math.hypot(i, k) <= w:
                        a.set(x + i, y, z + k, ["blackstone", "obsidian", "cobbled_deepslate", "crying_obsidian"])
    # Four protected monoliths.
    for deg in range(45, 405, 90):
        x, z = a.polar(15, deg)
        x, z = round(x), round(z)
        for y in range(1, 17):
            for i in range(-1, 2):
                for k in range(-1, 2):
                    a.set(x + i, y, z + k, M + ("warded_lamp" if y in (5, 10) and (i == 0) != (k == 0) else "warded_bricks"))
        for i, k in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
            a.set(x + i, 17, z + k, M + "warded_pillar[axis=y]")
        a.set(x, 18, z, M + "warded_lamp")
    # A broken ring hangs in the air above the seal.
    for deg in range(0, 360, 3):
        if deg % 60 < 44:
            for r in (9, 10):
                x, z = a.polar(r, deg)
                a.set(x, 20 + round(1.5 * math.sin(math.radians(deg * 2))), z, ["obsidian", "crying_obsidian", "blackstone"])
    for r in (8, 11, 18):
        for deg in range(0, 360, 2):
            if (deg // 10) % 3:
                a.set(*a._at(r, deg, 0), "crying_obsidian" if r != 11 else "amethyst_block")
    a.dais(5, M + "warded_bricks")
    return a


def world_shatterer():
    a = Arena("world_shatterer")
    floor = ["end_stone_bricks"] * 4 + ["end_stone"] * 3 + ["purpur_block"] * 3 + ["blackstone"]
    a.disc(31, 0, floor)
    a.clear(30)
    a.rim(28, 7, ["end_stone", "blackstone", "end_stone_bricks"], ["end_stone", "purpur_block"])
    # The crown: twelve curved fangs with gilded bands.
    for n, deg in enumerate(range(15, 375, 30)):
        h = 24 if n % 2 else 17
        for y in range(1, h + 1):
            t = y / h
            r = 22 + 4 * math.sin(t * math.pi) - 5 * t * t
            x, z = a.polar(r, deg)
            w = 2.3 * (1 - t) + 0.5
            for i in range(-3, 4):
                for k in range(-3, 4):
                    if math.hypot(i, k) <= w:
                        a.set(x + i, y, z + k, "gold_block" if y in (4, h - 5) else ["purpur_block", "purpur_pillar[axis=y]", "end_stone_bricks"])
        a.set(x, h + 1, z, "end_rod[facing=up]")
    for deg in range(0, 360, 60):
        x, z = a.polar(14, deg)
        a.pillar(round(x), round(z), 8, 3, M + "warded_bricks", M + "warded_lamp")
    # Cracks of light radiate from the throne.
    for deg in range(15, 375, 30):
        for r in range(6, 21):
            a.set(*a._at(r, deg + 6 * math.sin(r * 0.9), 0), ["amethyst_block", "magma_block", "crying_obsidian"])
    a.dais(5, M + "warded_bricks")
    return a


# ---------------------------------------------------------------- cutting and saving

def jigsaw(own, target, piece, final, arena):
    return {"id": "minecraft:jigsaw", "name": M + own, "target": M + target, "pool": f"{M}{arena}/{piece}" if piece else "minecraft:empty",
            "final_state": final, "joint": "aligned", "placement_priority": 0, "selection_priority": 0}


def save(a):
    links = {  # position -> (facing, own name, wanted name, piece to attach)
        (31, 0, 16): ("east_up", "nw_east", "ne_west", "ne"), (32, 0, 16): ("west_up", "ne_west", "nw_east", None),
        (16, 0, 31): ("south_up", "nw_south", "sw_north", "sw"), (16, 0, 32): ("north_up", "sw_north", "nw_south", None),
        (48, 0, 31): ("south_up", "ne_south", "se_north", "se"), (48, 0, 32): ("north_up", "se_north", "ne_south", None)}
    height = max(y for _, y, _ in a.b) + 1
    total = 0
    for piece, ox, oz in (("nw", 0, 0), ("ne", 32, 0), ("sw", 0, 32), ("se", 32, 32)):
        palette, index, blocks = [], {}, []
        for (x, y, z), s in sorted(a.b.items(), key=lambda e: (e[0][1], e[0][2], e[0][0])):
            if not (ox <= x < ox + 32 and oz <= z < oz + 32):
                continue
            nbt = None
            if (x, y, z) in links:
                facing, own, target, attach = links[x, y, z]
                nbt = jigsaw(own, target, attach, state(s)["Name"], a.name)
                s = f"jigsaw[orientation={facing}]"
            if s not in index:
                index[s] = len(palette)
                palette.append(state(s))
            block = {"pos": [x - ox, y, z - oz], "state": index[s]}
            if nbt:
                block["nbt"] = nbt
            blocks.append(block)
        total += len(blocks)
        write_nbt(f"{OUT}/{a.name}/{piece}.nbt", {"DataVersion": DATA_VERSION, "size": [32, height, 32], "palette": palette, "blocks": blocks, "entities": []})
    print(a.name, "height", height, "blocks", total)


ARENAS = (bastion_colossus, caldera_forgemaster, storm_herald, abyssal_monolith, world_shatterer)
COLOURS = dict(deepslate=(70, 70, 76), mossy=(98, 112, 80), prismarine=(90, 150, 140), stone=(125, 125, 125), grass=(100, 150, 70), moss=(90, 120, 50), dirt=(120, 90, 65),
               water=(60, 90, 200), lantern=(200, 230, 225), warded_lamp=(230, 210, 255), warded=(88, 80, 112), seal=(150, 90, 240), blackstone=(42, 36, 42), basalt=(74, 74, 80),
               magma=(200, 90, 30), lava=(255, 130, 20), nether=(60, 26, 32), shroom=(250, 180, 110), diorite=(190, 190, 192), calcite=(222, 224, 220), quartz=(236, 232, 226),
               copper=(120, 160, 130), snow=(245, 250, 250), sculk=(14, 40, 50), crying=(70, 20, 140), obsidian=(22, 16, 36), amethyst=(140, 100, 200), purpur=(170, 126, 170),
               end_stone=(220, 222, 160), gold=(250, 210, 60), end_rod=(255, 250, 240), raw_iron=(170, 140, 120), coal=(24, 24, 24), andesite=(136, 136, 138))


def preview(arenas):
    from PIL import Image, ImageDraw
    sheet = Image.new("RGB", (640 * len(arenas), 560), (170, 190, 215))
    for n, a in enumerate(arenas):
        d = ImageDraw.Draw(sheet)
        solid = {p: s for p, s in a.b.items() if s != AIR}
        for (x, y, z), s in sorted(solid.items(), key=lambda e: e[0][0] + e[0][1] + e[0][2]):
            if (x + 1, y, z) in solid and (x, y + 1, z) in solid and (x, y, z + 1) in solid:
                continue
            c = next((v for k, v in COLOURS.items() if k in s), (255, 0, 255))
            sx, sy = 640 * n + 320 + (x - z) * 5, 215 + (x + z) * 2.5 - y * 6
            d.polygon([(sx, sy - 6), (sx + 5, sy - 3.5), (sx, sy - 1), (sx - 5, sy - 3.5)], fill=c)
            d.polygon([(sx - 5, sy - 3.5), (sx, sy - 1), (sx, sy + 5), (sx - 5, sy + 2.5)], fill=tuple(int(v * .78) for v in c))
            d.polygon([(sx + 5, sy - 3.5), (sx, sy - 1), (sx, sy + 5), (sx + 5, sy + 2.5)], fill=tuple(int(v * .6) for v in c))
    sheet.resize((sheet.width // 2, sheet.height // 2), 1).save("/tmp/arenas.png")


if __name__ == "__main__":
    built = [f() for f in ARENAS]
    for arena in built:
        save(arena)
    if "--preview" in sys.argv:
        preview(built)
    names = {state(s)["Name"].removeprefix("minecraft:") for a in built for s in a.b.values()}
    open("/tmp/used_blocks.txt", "w").write("\n".join(sorted(names)))
