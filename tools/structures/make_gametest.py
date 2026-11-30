"""GameTest용 빈 마당 구조물(data/tiercity/structures/machine_yard.nbt): 24x8x12, 바닥(y 0)만 돌.
건설 기계 시험(MachineGameTest)이 이 위에 짧은 작업 벽과 기계를 놓는다.
사용: python tools/structures/make_gametest.py
"""
import os
import make_templates as mt

t = mt.Tpl(24, 8, 12)
t.box(0, 0, 0, 23, 0, 11, mt.state("minecraft:stone"))
palette = [{"Name": "minecraft:stone"}]
blocks = [{"pos": [mt.Int(x), mt.Int(y), mt.Int(z)], "state": mt.Int(0)} for (x, y, z) in sorted(t.blocks)]
root = {"DataVersion": mt.Int(3465), "size": [mt.Int(v) for v in t.size], "palette": palette, "blocks": blocks, "entities": []}
mt.write_nbt(os.path.join(mt.OUT, "machine_yard.nbt"), root)
print("machine_yard", t.size, len(blocks), "blocks")
