package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 자율 관리 기계(원작 9화 양식장의 기계, 사용자가 준 장면 기준): 두꺼운 판자 같은 흰 몸통(넓은 면에 엇갈린 세로 홈 둘, 모서리 나사),
 * 가는 두 다리(홈 아래로 나옴), 좁은 옆면 위쪽에 꽂혀 있는 렌즈 머리가 지그재그로 접힌 이음 팔을 펴고 나온다.
 * 수조 시설에 놓여(월드 생성) 자기 자리 둘레 16칸을 천천히 돌아다니며 둘러보고, 가까이 온 사람을 머리로 따라 본다.
 * 우클릭하면 멈춰서 그 사람을 보고 짧은 전자음과 함께 한 줄 말한다(화면 아래 글). 부서지지 않는다(창작 모드로 치면 사라짐).
 * 모양은 client/CaretakerRenderer.
 */
public class CaretakerRobot extends PathfinderMob {
    static final int LINES = 8;
    static final int RANGE = 16;
    private int talk;
    /** 머리 펼침(클라이언트): 0 = 몸통 위 모서리에 꽂혀 있음, 1 = 접힌 이음 팔을 펴고 앞으로 나옴(걸을 때 접고 서면 약 1초에 펼침). */
    public float unfoldO, unfoldC;
    private Player talkTo;

    public CaretakerRobot(EntityType<? extends CaretakerRobot> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setMaxUpStep(1.0F);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.6).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 16.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F, 0.6F));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.7, 0.001F));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    /** 돌아다닐 자리(월드 생성이나 처음 깨어날 때). */
    void setHome(BlockPos p) {
        restrictTo(p, RANGE);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            unfoldO = unfoldC;
            boolean moving = walkAnimation.speed() > 0.08F;
            unfoldC += net.minecraft.util.Mth.clamp((moving ? 0.0F : 1.0F) - unfoldC, -0.06F, 0.04F);
            if (tickCount <= 1) unfoldO = unfoldC;
            return;
        }
        if (!hasRestriction()) setHome(blockPosition());
        if (talk > 0) {
            talk--;
            getNavigation().stop();
            if (talkTo != null && talkTo.isAlive()) getLookControl().setLookAt(talkTo, 30.0F, 30.0F);
            if (talk == 0) talkTo = null;
        }
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!level().isClientSide) {
            talk = 80;
            talkTo = p;
            getNavigation().stop();
            playSound(TierCityMod.SND_ROBOT_TALK.get(), 0.8F, 0.95F + random.nextFloat() * 0.1F);
            p.displayClientMessage(Component.translatable("entity.tiercity.caretaker.say." + random.nextInt(LINES)), true);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** 체력 40(v0.71): 맞으면 쇠 소리, 쓰러지면 쇳조각을 떨굼. */
    @Override
    protected void dropCustomDeathLoot(DamageSource src, int looting, boolean hit) {
        spawnAtLocation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 3 + random.nextInt(4)));
        if (random.nextFloat() < 0.5F) spawnAtLocation(net.minecraft.world.item.Items.IRON_INGOT);
    }

    @Override protected SoundEvent getAmbientSound() { return TierCityMod.SND_ROBOT_BEEP.get(); }
    @Override public int getAmbientSoundInterval() { return 260; }
    @Override protected float getSoundVolume() { return 0.6F; }
    @Override protected SoundEvent getHurtSound(DamageSource src) { return net.minecraft.sounds.SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return net.minecraft.sounds.SoundEvents.IRON_GOLEM_DEATH; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(TierCityMod.SND_ROBOT_STEP.get(), 0.3F, 0.9F + random.nextFloat() * 0.2F);
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dim) { return 1.9F; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBreatheUnderwater() { return true; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (hasRestriction()) {
            BlockPos h = getRestrictCenter();
            t.putIntArray("Home", new int[]{h.getX(), h.getY(), h.getZ()});
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        int[] h = t.getIntArray("Home");
        if (h.length == 3) setHome(new BlockPos(h[0], h[1], h[2]));
    }

    @Mod.EventBusSubscriber(modid = TierCityMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void caretakerAttributes(EntityAttributeCreationEvent e) {   // 이름이 ImprovedFish.Setup.attributes와 겹치면 Forge 이벤트 처리기 클래스가 겹침
            e.put(TierCityMod.CARETAKER.get(), CaretakerRobot.attributes().build());
        }
    }
}
