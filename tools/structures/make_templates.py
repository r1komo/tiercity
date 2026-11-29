"""기본 템플릿 구조물(.nbt)을 만든다. 순수 파이썬 NBT 쓰기(구조물 블록 저장 형식, DataVersion 3465 = 1.20.1).
결과: src/main/resources/data/tiercity/structures/{ruins|city|facility|summit}/*.nbt
층마다 폴더가 정해져 있고, 같은 폴더에 .nbt 를 더 넣으면(구조물 블록으로 저장한 것) 자동으로 섞여 나온다. 발자국은 15x15 이하.
사용: python tools/structures/make_templates.py
"""
import gzip, io, os, struct

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "data", "tiercity", "structures")

# ---------------- NBT ----------------
END, BYTE, INT, STRING, LIST, COMPOUND = 0, 1, 3, 8, 9, 10


class Int(int):
    pass


def _name(s):
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def _tag_type(v):
    if isinstance(v, dict):
        return COMPOUND
    if isinstance(v, list):
        return LIST
    if isinstance(v, str):
        return STRING
    if isinstance(v, int):
        return INT
    raise TypeError(v)


def _payload(v):
    t = _tag_type(v)
    if t == COMPOUND:
        out = b""
        for k, x in v.items():
            out += bytes([_tag_type(x)]) + _name(k) + _payload(x)
        return out + bytes([END])
    if t == LIST:
        et = _tag_type(v[0]) if v else END
        return bytes([et]) + struct.pack(">i", len(v)) + b"".join(_payload(x) for x in v)
    if t == STRING:
        return _name(v)
    return struct.pack(">i", v)


def write_nbt(path, root):
    data = bytes([COMPOUND]) + _name("") + _payload(root)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    buf = io.BytesIO()
    with gzip.GzipFile(fileobj=buf, mode="wb", mtime=0) as g:
        g.write(data)
    with open(path, "wb") as f:
        f.write(buf.getvalue())


# ---------------- 템플릿 그리기 ----------------
def state(name, **props):
    return (name, tuple(sorted(props.items())))


class Tpl:
    def __init__(self, sx, sy, sz):
        self.size = (sx, sy, sz)
        self.blocks = {}          # (x,y,z) -> (state, nbt)

    def set(self, x, y, z, st, nbt=None):
        sx, sy, sz = self.size
        assert 0 <= x < sx and 0 <= y < sy and 0 <= z < sz, (x, y, z)
        self.blocks[(x, y, z)] = (st, nbt)

    def box(self, x0, y0, z0, x1, y1, z1, st):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.set(x, y, z, st)

    def barrel(self, x, y, z, role):
        self.set(x, y, z, state("minecraft:barrel", facing="up", open="false"),
                 {"id": "minecraft:barrel", "LootTable": "tiercity:chests/" + role.split("_")[0]})

    def save(self, role, name):
        palette, index, blocks = [], {}, []
        for pos in sorted(self.blocks):
            st, nbt = self.blocks[pos]
            if st not in index:
                index[st] = len(palette)
                e = {"Name": st[0]}
                if st[1]:
                    e["Properties"] = {k: v for k, v in st[1]}
                palette.append(e)
            b = {"pos": [Int(pos[0]), Int(pos[1]), Int(pos[2])], "state": Int(index[st])}
            if nbt:
                b["nbt"] = nbt
            blocks.append(b)
        root = {"DataVersion": Int(3465), "size": [Int(v) for v in self.size], "palette": palette, "blocks": blocks, "entities": []}
        write_nbt(os.path.join(OUT, role, name + ".nbt"), root)
        print(role + "/" + name, self.size, len(blocks), "blocks")


def camp(role):
    """야영 흔적: 꺼진 모닥불, 통나무 의자, 천을 친 작은 지붕, 전리품 통, 깔개."""
    t = Tpl(9, 4, 9)
    t.set(4, 0, 4, state("minecraft:campfire", lit="false", facing="north", signal_fire="false", waterlogged="false"))
    for x in (2, 6):
        t.box(x, 0, 3, x, 0, 5, state("minecraft:spruce_log", axis="z"))
    t.box(3, 0, 7, 5, 0, 7, state("minecraft:spruce_log", axis="x"))
    for x, z in ((0, 0), (3, 0), (0, 2), (3, 2)):          # 천막 기둥
        t.box(x, 0, z, x, 1, z, state("minecraft:spruce_fence", north="false", south="false", east="false", west="false", waterlogged="false"))
    t.box(0, 2, 0, 3, 2, 2, state("minecraft:gray_wool"))
    t.box(1, 0, 1, 2, 0, 1, state("minecraft:light_gray_carpet"))
    t.barrel(8, 0, 8, role)
    t.save(role, "camp")


def tank_wreck():
    """버려진 전차: 바퀴가 보이는 궤도와 흙받이, 비스듬한 앞뒤판, 포탑(큐폴라·열린 해치)과 긴 포신, 녹슨 자국."""
    t = Tpl(14, 6, 8)
    track = state("minecraft:black_concrete")
    wheel = state("minecraft:polished_blackstone")
    hull = state("minecraft:green_terracotta")
    rust = state("minecraft:brown_terracotta")
    dark = state("minecraft:polished_deepslate")
    for z in (0, 7):
        t.box(1, 0, z, 10, 0, z, track)
        t.set(0, 1, z, track); t.set(11, 1, z, track)
        t.box(1, 1, z, 10, 1, z, wheel)
        for x in range(2, 10, 2):
            t.set(x, 1, z, track)
        t.box(0, 2, z, 11, 2, z, state("minecraft:dark_oak_slab", type="bottom"))     # 흙받이
    t.box(1, 1, 1, 10, 2, 6, hull)
    for z in range(1, 7):                                                                 # 비스듬한 앞뒤판
        t.set(11, 2, z, state("minecraft:mud_brick_stairs", facing="west", half="bottom"))
        t.set(0, 2, z, state("minecraft:mud_brick_stairs", facing="east", half="bottom"))
    t.box(1, 3, 1, 10, 3, 6, hull)
    for x, z in ((2, 1), (3, 5), (9, 2), (7, 6)):
        t.set(x, 3, z, rust)
    t.box(4, 4, 2, 8, 4, 5, hull)                                                        # 포탑
    t.box(5, 5, 2, 7, 5, 4, state("minecraft:mud_brick_slab", type="bottom"))
    t.set(5, 5, 4, state("minecraft:polished_blackstone_wall"))                          # 큐폴라
    del t.blocks[(6, 5, 3)]                                                              # 열린 해치
    t.set(6, 5, 2, state("minecraft:dark_oak_trapdoor", facing="south", half="top", open="true"))
    t.box(9, 4, 3, 13, 4, 3, dark)                                                       # 포신
    t.set(13, 4, 3, state("minecraft:polished_blackstone_wall"))
    t.barrel(6, 4, 4, "ruins")
    t.save("ruins", "tank_wreck")


def truck(role, name, cab, cloth):
    """버려진 군용 트럭: 앞바퀴·뒤 이중 바퀴, 철창 그릴, 깨진 앞유리, 짐칸 나무 바닥과 찢어진 천막 덮개, 짐칸 통."""
    t = Tpl(12, 5, 5)
    tire = state("minecraft:black_concrete")
    hub = state("minecraft:polished_blackstone")
    for x in (1, 7, 8):
        for z in (0, 4):
            t.set(x, 0, z, tire)
            t.set(x, 1, z, hub if x != 8 else tire)
    t.box(0, 1, 1, 11, 1, 3, state("minecraft:polished_deepslate"))                      # 차대
    t.box(0, 2, 0, 3, 3, 4, cab)                                                         # 운전석
    t.box(1, 4, 0, 3, 4, 4, state("minecraft:mud_brick_slab", type="bottom"))
    for z in (1, 2, 3):
        t.set(0, 2, z, state("minecraft:iron_bars", north="true", south="true"))        # 그릴
    t.set(1, 3, 1, state("minecraft:gray_stained_glass_pane", north="true", south="true"))
    del t.blocks[(1, 3, 2)]; del t.blocks[(1, 3, 3)]                                    # 깨진 앞유리
    del t.blocks[(2, 3, 0)]; del t.blocks[(2, 3, 4)]                                    # 옆 창
    t.box(4, 2, 0, 11, 2, 4, state("minecraft:spruce_planks"))                          # 짐칸 바닥
    for x in range(4, 12):
        for z in (0, 4):
            t.set(x, 3, z, state("minecraft:spruce_fence", east="true", west="true"))
    for x in range(5, 12, 2):                                                           # 천막 덮개(군데군데 찢어짐)
        for z in range(0, 5):
            if (x * 7 + z * 3) % 5 != 0:
                t.set(x, 4, z, cloth)
    t.barrel(9, 3, 2, role)
    t.set(6, 3, 1, state("minecraft:barrel", facing="east"))
    t.save(role, name)


def car(role, name, color):
    """작은 승용차 잔해: 네 바퀴, 차체, 유리창(일부 깨짐), 낮은 지붕, 떨어진 문."""
    t = Tpl(7, 4, 4)
    tire = state("minecraft:black_concrete")
    for x in (1, 5):
        for z in (0, 3):
            t.set(x, 0, z, tire)
    t.box(2, 0, 1, 4, 0, 2, state("minecraft:polished_deepslate_slab", type="top"))
    t.box(0, 1, 0, 6, 1, 3, color)
    for x in (2, 3, 4):
        for z in (0, 3):
            if not (x == 3 and z == 0):
                t.set(x, 2, z, state("minecraft:light_gray_stained_glass_pane", east="true", west="true"))
    t.set(1, 2, 1, state("minecraft:light_gray_stained_glass_pane", north="true", south="true"))
    t.set(5, 2, 2, state("minecraft:light_gray_stained_glass_pane", north="true", south="true"))
    t.box(2, 3, 0, 4, 3, 3, state("minecraft:smooth_stone_slab", type="bottom"))
    del t.blocks[(3, 1, 0)]                                                              # 떨어져 나간 문
    t.save(role, name)


def barricade(role):
    """검문소 흔적: 콘크리트 방벽 줄, 모래주머니 진지, 철조망(철창), 거미줄, 통."""
    t = Tpl(11, 3, 7)
    for x in range(0, 11):
        if x in (4, 5):
            continue
        t.set(x, 0, 0, state("minecraft:smooth_stone"))
        t.set(x, 1, 0, state("minecraft:andesite_wall", east="low", west="low", up="false"))
    sand = state("minecraft:smooth_sandstone_slab", type="bottom")
    sand2 = state("minecraft:smooth_sandstone")
    for x, z in ((1, 3), (2, 3), (3, 3), (1, 4), (1, 5), (3, 4)):
        t.set(x, 0, z, sand2)
        t.set(x, 1, z, sand)
    for x in range(6, 11):
        t.set(x, 0, 6, state("minecraft:iron_bars", east="true", west="true"))
    t.set(7, 0, 4, state("minecraft:cobweb"))
    t.barrel(2, 0, 4, role)
    t.save(role, "barricade")


def field_gun():
    """버려진 야포: 방패판, 긴 포신, 바퀴 둘, 바닥에 끌리는 다리."""
    t = Tpl(10, 3, 5)
    for z in (0, 4):
        t.set(3, 0, z, state("minecraft:black_concrete")); t.set(3, 1, z, state("minecraft:polished_blackstone"))
    t.box(3, 1, 1, 3, 1, 3, state("minecraft:polished_deepslate"))
    t.box(4, 1, 0, 4, 2, 4, state("minecraft:green_terracotta"))                         # 방패
    t.box(5, 1, 2, 9, 1, 2, state("minecraft:polished_deepslate"))                       # 포신
    t.set(9, 1, 2, state("minecraft:polished_blackstone_wall"))
    t.box(0, 0, 1, 2, 0, 1, state("minecraft:dark_oak_slab", type="bottom"))             # 다리
    t.box(0, 0, 3, 2, 0, 3, state("minecraft:dark_oak_slab", type="bottom"))
    t.set(1, 0, 2, state("minecraft:barrel", facing="up"))
    t.save("ruins", "field_gun")


def crates(role):
    """쌓인 보급 상자: 나무 상자·누운 통·덮개 천, 그중 하나는 전리품 통."""
    t = Tpl(5, 3, 5)
    wood = state("minecraft:stripped_spruce_wood", axis="x")
    t.box(0, 0, 0, 1, 1, 1, wood)
    t.box(0, 2, 0, 1, 2, 1, state("minecraft:gray_carpet"))
    t.box(3, 0, 0, 4, 0, 1, state("minecraft:barrel", facing="east"))
    t.set(3, 1, 0, state("minecraft:barrel", facing="east"))
    t.set(0, 0, 3, state("minecraft:spruce_planks")); t.set(1, 0, 3, state("minecraft:spruce_slab", type="bottom"))
    t.barrel(3, 0, 3, role)
    t.save(role, "crates")


def fallen_pipe():
    """떨어진 큰 배관 토막: 속이 빈 원통, 양끝 이음쇠 테."""
    t = Tpl(11, 5, 5)
    for x in range(0, 11):
        for y in range(5):
            for z in range(5):
                d = (y - 2) ** 2 + (z - 2) ** 2
                if 2 <= d <= 5:
                    t.set(x, y, z, state("minecraft:iron_block" if x in (0, 10) else "minecraft:light_gray_concrete"))
    t.save("facility", "fallen_pipe")


def bus_stop():
    """정류장: 기둥 둘·지붕, 뒤 유리벽, 긴 의자, 휴지통."""
    t = Tpl(7, 4, 3)
    for x in (0, 6):
        t.box(x, 0, 0, x, 2, 0, state("minecraft:andesite_wall"))
    t.box(0, 3, 0, 6, 3, 2, state("minecraft:smooth_stone_slab", type="bottom"))
    t.box(1, 0, 0, 5, 1, 0, state("minecraft:light_gray_stained_glass_pane", east="true", west="true"))
    for x in (2, 3, 4):
        t.set(x, 0, 1, state("minecraft:spruce_stairs", facing="north"))
    t.set(6, 0, 2, state("minecraft:cauldron"))
    t.save("city", "bus_stop")


def vending():
    """자판기 세 대(불 켜진 진열창), 벤치, 휴지통."""
    t = Tpl(9, 3, 4)
    for i, x in enumerate((1, 2, 3)):
        t.set(x, 0, 1, state("minecraft:white_concrete" if i != 1 else "minecraft:red_concrete"))
        t.set(x, 1, 1, state("minecraft:sea_lantern" if i != 2 else "minecraft:light_gray_concrete"))
        t.set(x, 2, 1, state("minecraft:smooth_stone_slab", type="bottom", waterlogged="false"))
    for x in (5, 6, 7):
        t.set(x, 0, 2, state("minecraft:spruce_stairs", facing="north", half="bottom", shape="straight", waterlogged="false"))
    t.set(4, 0, 3, state("minecraft:cauldron"))
    t.barrel(8, 0, 1, "city")
    t.save("city", "vending")


def watchtower():
    """철골 망루: 네 기둥, 사다리, 꼭대기 발판과 난간, 지붕과 매달린 등, 발판 위 전리품 통."""
    t = Tpl(5, 15, 5)
    steel = state("minecraft:polished_deepslate")
    for x, z in ((0, 0), (4, 0), (0, 4), (4, 4)):
        t.box(x, 0, z, x, 13, z, steel)
    for y in (4, 8):                                           # 가새
        t.box(1, y, 0, 3, y, 0, steel)
        t.box(1, y, 4, 3, y, 4, steel)
    t.box(0, 10, 0, 4, 10, 4, state("minecraft:smooth_stone"))
    t.set(2, 10, 1, state("minecraft:air")); del t.blocks[(2, 10, 1)]   # 사다리 구멍
    for y in range(0, 11):
        t.set(2, y, 1, state("minecraft:ladder", facing="south", waterlogged="false"))
    t.box(2, 0, 0, 2, 9, 0, steel)                              # 사다리가 붙는 벽
    bars = state("minecraft:iron_bars", north="false", south="false", east="true", west="true", waterlogged="false")
    for x in (1, 2, 3):
        t.set(x, 11, 0, bars); t.set(x, 11, 4, bars)
    bars2 = state("minecraft:iron_bars", north="true", south="true", east="false", west="false", waterlogged="false")
    for z in (1, 2, 3):
        t.set(0, 11, z, bars2); t.set(4, 11, z, bars2)
    t.box(0, 14, 0, 4, 14, 4, state("minecraft:smooth_stone_slab", type="bottom", waterlogged="false"))
    t.set(2, 13, 2, state("minecraft:lantern", hanging="true", waterlogged="false"))
    t.barrel(3, 11, 3, "facility")
    t.save("facility", "watchtower")


def cairn():
    """맨 위층: 돌을 쌓은 작은 돌무덤과 그 옆의 통."""
    t = Tpl(5, 4, 5)
    cob = state("minecraft:cobblestone")
    t.box(1, 0, 1, 3, 0, 3, cob)
    t.box(1, 1, 2, 3, 1, 2, cob)
    t.box(2, 1, 1, 2, 2, 3, cob)
    t.set(2, 3, 2, state("minecraft:cobblestone_wall", up="true", north="none", south="none", east="none", west="none", waterlogged="false"))
    t.barrel(4, 0, 4, "summit")
    t.save("summit", "cairn")


if __name__ == "__main__":
    camp("ruins")
    camp("city")
    tank_wreck()
    truck("ruins", "truck_wreck", state("minecraft:green_terracotta"), state("minecraft:brown_wool"))
    truck("city", "truck_wreck", state("minecraft:light_gray_terracotta"), state("minecraft:light_gray_wool"))
    truck("facility", "truck_wreck", state("minecraft:yellow_terracotta"), state("minecraft:gray_wool"))
    car("ruins", "car_wreck", state("minecraft:brown_terracotta"))
    car("city", "car_wreck", state("minecraft:white_terracotta"))
    car("city", "car_wreck_red", state("minecraft:red_terracotta"))
    barricade("ruins")
    barricade("city")
    field_gun()
    crates("city")
    crates("facility")
    fallen_pipe()
    bus_stop()
    # 큰길 위 차량 잔해(길 방향 = 템플릿 x)
    for role, cab, cloth, paint in (("ruins", "green_terracotta", "brown_wool", "brown_terracotta"),
                                    ("city", "light_gray_terracotta", "light_gray_wool", "white_terracotta"),
                                    ("facility", "yellow_terracotta", "gray_wool", "gray_terracotta")):
        truck(role + "_road", "truck", state("minecraft:" + cab), state("minecraft:" + cloth))
        car(role + "_road", "car", state("minecraft:" + paint))
    car("city_road", "car_red", state("minecraft:red_terracotta"))
    car("city_road", "car_blue", state("minecraft:blue_terracotta"))
    car("ruins_road", "car_burnt", state("minecraft:black_terracotta"))
    vending()
    watchtower()
    cairn()
