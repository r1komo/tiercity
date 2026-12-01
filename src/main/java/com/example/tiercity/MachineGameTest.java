package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * 건설 기계 동작 시험(gradlew.bat runGameTestServer, 창 없음): 빈 마당에 3칸짜리 한 단 작업 벽과 기계를 놓고,
 * 기계가 자재 칸에서 블록을 집어 세 자리를 모두 채우는지 본다(약 2~3분).
 */
@GameTestHolder(TierCityMod.MODID)
@PrefixGameTestTemplate(false)
public class MachineGameTest {
    @GameTest(template = "machine_yard", timeoutTicks = 12000)
    public static void laysWall(GameTestHelper h) {
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        DistrictLayout.Works w = new DistrictLayout.Works();
        w.alongX = true;
        w.sgn = 1;
        int base = o.getY() - 1;                                   // 마당 바닥(돌) 높이 찾기: 위가 비어 있는 돌
        while (base < o.getY() + 3 && !(h.getLevel().getBlockState(new BlockPos(o.getX() + 4, base, o.getZ() + 4)).is(Blocks.STONE)
                && h.getLevel().getBlockState(new BlockPos(o.getX() + 4, base + 1, o.getZ() + 4)).isAir())) base++;
        w.base = base;
        w.H = 1;
        w.a0 = o.getX() + 8;
        w.a1 = o.getX() + 10;
        w.wb = o.getZ() + 2;
        w.farB = w.wb - 1;
        w.laneB = w.wb + 6;
        w.A0 = o.getX(); w.A1 = o.getX() + 23; w.B0 = o.getZ(); w.B1 = o.getZ() + 11;
        w.x0 = w.A0; w.x1 = w.A1; w.z0 = w.B0; w.z1 = w.B1;
        ConstructionMachine m = TierCityMod.MACHINE.get().create(h.getLevel());
        if (m == null) {
            h.fail("기계를 만들 수 없음");
            return;
        }
        m.setJob(w);
        h.getLevel().addFreshEntity(m);
        h.succeedWhen(() -> {
            for (int a = w.a0; a <= w.a1; a++) {
                h.assertTrue(h.getLevel().getBlockState(new BlockPos(a, w.base + 1, w.wb)).is(Blocks.LIGHT_GRAY_CONCRETE), "빈자리 " + (a - w.a0));
            }
            m.discard();
        });
    }
}
