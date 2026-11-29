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

T = {
    # 1층 폐허: 먹을 것이 귀하다. 고철, 종이, 녹슨 잡동사니
    "ruins": table((1, 4), [
        item("tiercity:ration", 10, 1, 2), item("minecraft:bread", 6, 1, 2), item("minecraft:dried_kelp", 6, 2, 5),
        item("minecraft:iron_nugget", 14, 2, 8), item("minecraft:paper", 10, 1, 4), item("minecraft:book", 4),
        item("minecraft:gunpowder", 8, 1, 2), item("minecraft:string", 6, 1, 3), item("minecraft:glass_bottle", 6, 1, 2),
        item("minecraft:torch", 6, 2, 6), item("tiercity:fuel_can", 3), item("minecraft:bowl", 3),
        item("minecraft:stick", 6, 2, 6),
        item("tiercity:rifle_round", 5, 2, 6), item("tiercity:empty_can", 5, 1, 2)]),
    # 2층 도시: 사람이 살던 흔적. 식량과 생활용품이 조금 더 많다
    "city": table((2, 5), [
        item("tiercity:ration", 14, 1, 3), item("minecraft:bread", 8, 1, 3), item("minecraft:potato", 6, 1, 3),
        item("minecraft:sugar", 4, 1, 3), item("minecraft:apple", 4, 1, 2), item("minecraft:paper", 8, 2, 6),
        item("minecraft:book", 6, 1, 2), item("minecraft:writable_book", 2), item("minecraft:candle", 4, 1, 3),
        item("minecraft:white_wool", 4, 1, 2), item("minecraft:glass_bottle", 6, 1, 3), item("minecraft:clock", 1),
        item("minecraft:compass", 1), item("tiercity:fuel_can", 4), item("minecraft:iron_nugget", 6, 2, 6),
        item("tiercity:rifle_round", 3, 2, 5), item("tiercity:empty_can", 6, 1, 3), item("tiercity:camera", 1), item("minecraft:bowl", 3)]),
    # 3층 시설: 연료와 부품이 많다(탈것용). 소총·손전등·케텐크라트는 통에서 나오지 않고 처음 시작할 때 지급(TierCityEvents)
    "facility": table((2, 5), [
        item("tiercity:fuel_can", 14, 1, 2), item("tiercity:ration", 10, 1, 2), item("minecraft:iron_ingot", 6, 1, 3),
        item("minecraft:iron_nugget", 10, 3, 9), item("minecraft:copper_ingot", 6, 1, 4), item("minecraft:redstone", 6, 2, 6),
        item("minecraft:gunpowder", 8, 1, 3), item("minecraft:bucket", 2), item("minecraft:glass_bottle", 4, 1, 3),
        item("minecraft:dried_kelp", 4, 2, 5), item("tiercity:rifle_round", 6, 3, 8)]),
    # 잠수함 보관함(캐비닛, 탄약 상자): 탄약과 전투식량을 넉넉히
    "submarine": table((3, 6), [
        item("tiercity:rifle_round", 18, 4, 12), item("tiercity:ration", 16, 1, 4), item("tiercity:empty_can", 6, 1, 3),
        item("tiercity:fuel_can", 5, 1, 2), item("minecraft:gunpowder", 8, 2, 5), item("minecraft:paper", 6, 2, 6),
        item("minecraft:copper_ingot", 5, 1, 3), item("minecraft:iron_nugget", 6, 3, 9), item("minecraft:bowl", 3, 1, 2),
        item("minecraft:dried_kelp", 4, 2, 6), item("minecraft:compass", 1), item("minecraft:clock", 1)],
        {"rolls": 1, "entries": [item("tiercity:rifle_round", 1, 6, 16)]}),
    # 맨 위층: 거의 아무것도 없다
    "summit": table((1, 2), [
        item("tiercity:ration", 4), item("minecraft:snowball", 6, 2, 8), item("minecraft:paper", 3, 1, 2),
        item("minecraft:book", 2), EMPTY | {"weight": 6}]),
}

out = sys.argv[1]
os.makedirs(out, exist_ok=True)
for name, t in T.items():
    with open(os.path.join(out, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(t, f, ensure_ascii=False, indent=2)
        f.write("\n")
print("ok", sorted(T))
