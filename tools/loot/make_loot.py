"""Per-layer barrel loot tables for tiercity (data/tiercity/loot_tables/chests/*.json)."""
import json, os, sys

def item(name, weight, lo=1, hi=1):
    e = {"type": "minecraft:item", "name": name, "weight": weight}
    if hi > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}}]
    return e

def table(rolls, entries, extra=None):
    pools = [{"rolls": {"type": "minecraft:uniform", "min": rolls[0], "max": rolls[1]}, "entries": entries}]
    if extra:
        pools.append(extra)
    return {"type": "minecraft:chest", "pools": pools}

EMPTY = {"type": "minecraft:empty", "weight": 1}


def note(layer, weight):
    """쪽지·일기(tiercity:note): 층별 연작/단편, 연작은 플레이어마다 순서대로(NoteItem). 글은 tools/notes/make_notes.py."""
    return {"type": "minecraft:item", "name": "tiercity:note", "weight": weight,
            "functions": [{"function": "tiercity:note", "layer": layer}]}

T = {
    # 1층 폐허: 먹을 것이 귀하다. 고철, 종이, 녹슨 잡동사니
    "ruins": table((1, 4), [
        item("tiercity:ration", 10, 1, 2), item("minecraft:bread", 6, 1, 2), item("minecraft:dried_kelp", 6, 2, 5),
        item("minecraft:iron_nugget", 14, 2, 8), item("minecraft:paper", 10, 1, 4), item("minecraft:book", 4),
        item("minecraft:gunpowder", 8, 1, 2), item("minecraft:string", 6, 1, 3), item("minecraft:glass_bottle", 6, 1, 2),
        item("minecraft:torch", 6, 2, 6), item("tiercity:fuel_can", 3), item("minecraft:bowl", 3),
        item("minecraft:stick", 6, 2, 6),
        item("tiercity:rifle_round", 5, 2, 6), item("tiercity:empty_can", 5, 1, 2), note("ruins", 7)]),
    # 2층 도시: 사람이 살던 흔적. 식량과 생활용품이 조금 더 많다
    "city": table((2, 5), [
        item("tiercity:ration", 14, 1, 3), item("minecraft:bread", 8, 1, 3), item("minecraft:potato", 6, 1, 3),
        item("minecraft:sugar", 4, 1, 3), item("minecraft:apple", 4, 1, 2), item("minecraft:paper", 8, 2, 6),
        item("minecraft:book", 6, 1, 2), item("minecraft:writable_book", 2), item("minecraft:candle", 4, 1, 3),
        item("minecraft:white_wool", 4, 1, 2), item("minecraft:glass_bottle", 6, 1, 3), item("minecraft:clock", 1),
        item("minecraft:compass", 1), item("tiercity:fuel_can", 4), item("minecraft:iron_nugget", 6, 2, 6),
        item("tiercity:rifle_round", 3, 2, 5), item("tiercity:empty_can", 6, 1, 3), item("tiercity:camera", 1), item("minecraft:bowl", 3), note("city", 8)]),
    # 3층 시설: 연료와 부품이 많다(탈것용). 소총·손전등·케텐크라트는 통에서 나오지 않고 처음 시작할 때 지급(TierCityEvents)
    "facility": table((2, 5), [
        item("tiercity:fuel_can", 14, 1, 2), item("tiercity:ration", 10, 1, 2), item("minecraft:iron_ingot", 6, 1, 3),
        item("minecraft:iron_nugget", 10, 3, 9), item("minecraft:copper_ingot", 6, 1, 4), item("minecraft:redstone", 6, 2, 6),
        item("minecraft:gunpowder", 8, 1, 3), item("minecraft:bucket", 2), item("minecraft:glass_bottle", 4, 1, 3),
        item("minecraft:dried_kelp", 4, 2, 5), item("tiercity:rifle_round", 6, 3, 8), note("facility", 6)]),
    # 잠수함 보관함(캐비닛, 탄약 상자): 탄약과 전투식량을 넉넉히
    "submarine": table((1, 3), [
        item("tiercity:rifle_round", 14, 2, 6), item("tiercity:ration", 12, 1, 2), item("tiercity:empty_can", 5, 1, 2),
        item("tiercity:fuel_can", 3), item("minecraft:gunpowder", 6, 1, 3), item("minecraft:paper", 5, 1, 4),
        item("minecraft:copper_ingot", 3, 1, 2), item("minecraft:iron_nugget", 5, 2, 6), item("minecraft:bowl", 2),
        item("minecraft:dried_kelp", 4, 1, 4), item("minecraft:compass", 1), item("minecraft:clock", 1), note("facility", 3), EMPTY | {"weight": 10}]),
    # 급유탑 둘레의 누운 연료통(원작 3화의 급유소): 연료통이 거의 확실히
    "fuel": table((1, 2), [
        item("tiercity:fuel_can", 12, 1, 2), item("tiercity:ration", 1), item("minecraft:iron_nugget", 2, 1, 4), EMPTY | {"weight": 3}]),
    # 맨 위층: 거의 아무것도 없다
    "summit": table((1, 2), [
        item("tiercity:ration", 4), item("minecraft:snowball", 6, 2, 8), item("minecraft:paper", 3, 1, 2),
        item("minecraft:book", 2), note("summit", 4), EMPTY | {"weight": 6}]),
}

out = sys.argv[1]
os.makedirs(out, exist_ok=True)
for name, t in T.items():
    with open(os.path.join(out, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(t, f, ensure_ascii=False, indent=2)
        f.write("\n")
print("ok", sorted(T))
