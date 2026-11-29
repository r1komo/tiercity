package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 개량어: 수조 시설에서 기르던 물고기(원작의 양식 생선). 떼 지어 헤엄치고, 물 밖에서는 퍼덕인다.
 * 수조 시설·잠수함 독의 물에 월드 생성 때 놓이고(사라지지 않음), 물이 2칸 이상인 곳에서 드물게 자연 생성된다.
 */
public class ImprovedFish extends AbstractSchoolingFish {
    public ImprovedFish(EntityType<? extends ImprovedFish> type, Level level) {
        super(type, level);
    }

    @Override
    public ItemStack getBucketItemStack() { return new ItemStack(TierCityMod.FISH_BUCKET.get()); }

    @Override
    protected SoundEvent getFlopSound() { return SoundEvents.COD_FLOP; }

    @Override
    protected SoundEvent getAmbientSound() { return SoundEvents.COD_AMBIENT; }

    @Override
    protected SoundEvent getDeathSound() { return SoundEvents.COD_DEATH; }

    @Override
    protected SoundEvent getHurtSound(DamageSource src) { return SoundEvents.COD_HURT; }

    @Override
    public int getMaxSchoolSize() { return 6; }

    static boolean canSpawn(EntityType<ImprovedFish> t, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource r) {
        return level.getFluidState(pos).is(FluidTags.WATER) && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void attributes(EntityAttributeCreationEvent e) {
            e.put(TierCityMod.FISH.get(), AbstractFish.createAttributes().build());
        }

        @SubscribeEvent
        public static void placements(SpawnPlacementRegisterEvent e) {
            e.register(TierCityMod.FISH.get(), SpawnPlacements.Type.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    ImprovedFish::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        }
    }
}
