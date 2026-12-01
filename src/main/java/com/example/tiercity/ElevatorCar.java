package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 층을 잇는 탑 바깥의 낡은 임시 승강기 객실(원작 3화: 탑 안의 진짜 승강기는 아무도 움직일 줄 몰라 바깥에 따로 만든 것, 백 년도 더 된 것, 오르다 흔들리며 기욺).
 * 5x5 바닥판(엔티티 충돌 상자, 높이 0.5) 위에 철골·창이 달린 객실(모양은 client/ElevatorRenderer). 월드 생성 때 아래 승강장에 놓인다.
 * 바닥을 우클릭하거나 승강장 조작반(콘솔)을 우클릭하면 다른 승강장으로 움직인다. 타고 있던 사람·케텐크라트·물건은 움직이는 동안 승객이 되어
 * 같은 자리에 선 채로 함께 오르내린다(움직이는 동안 내릴 수 없음). 오르는 도중 가끔 덜컥 내려앉으며 기울었다가 다시 움직인다.
 * 부서지지 않는다(창작 모드에서 치면 사라짐).
 */
public class ElevatorCar extends Entity {
    static final EntityDataAccessor<Integer> BOTTOM = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> TOP = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> HEAD = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.INT);
    /** 0 멈춤, 1 오름, 2 내림, 3 덜컥(멈칫). */
    static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.BYTE);
    /** 열린 쪽 방향(0 S, 1 N, 2 E, 3 W). */
    static final EntityDataAccessor<Byte> DIR = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Float> TILT = SynchedEntityData.defineId(ElevatorCar.class, EntityDataSerializers.FLOAT);

    public static final float FLOOR = 0.5F;
    /** 오르내리는 속도(칸/틱): 160칸 약 40초. */
    static final double SPEED = 0.2;
    public static final byte STOPPED = 0, UP = 1, DOWN = 2, JOLT = 3;

    private final Map<UUID, Vec3> offsets = new HashMap<>();
    private int timer, joltT;
    private double joltY = Double.NaN;
    private byte resume;
    public Object client;        // 클라이언트 소리·흔들림 상태(client/ElevatorClient)
    public float gateO, gateC;   // 앞 접이문(클라이언트): 0 열림, 1 닫힘

    public ElevatorCar(EntityType<? extends ElevatorCar> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = true;
        this.setNoGravity(true);
    }

    /** 월드 생성: 아래 승강장에 놓는다. */
    void setSite(CityLayout.Elev e) {
        entityData.set(BOTTOM, e.carBottom());
        entityData.set(TOP, e.carTop());
        entityData.set(HEAD, e.headY());
        entityData.set(DIR, (byte) e.openDir());
        moveTo(e.carX(), e.carBottom(), e.carZ(), 0.0F, 0.0F);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(BOTTOM, 0);
        entityData.define(TOP, 0);
        entityData.define(HEAD, 0);
        entityData.define(STATE, STOPPED);
        entityData.define(DIR, (byte) 0);
        entityData.define(TILT, 0.0F);
    }

    public int bottomY() { return entityData.get(BOTTOM); }
    public int topY() { return entityData.get(TOP); }
    public int headY() { return entityData.get(HEAD); }
    public byte state() { return entityData.get(STATE); }
    public boolean moving() { return state() != STOPPED; }
    public int openDir() { return entityData.get(DIR); }
    public float tilt() { return entityData.get(TILT); }
    /** 열린 쪽(바깥) 방향 각도(렌더러용, 로컬 +z가 이쪽을 보게). */
    public float openYaw() {
        return switch (openDir()) { case 0 -> 0.0F; case 1 -> 180.0F; case 2 -> 90.0F; default -> -90.0F; };
    }

    // ---------------- 서버 ----------------
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            gateO = gateC;
            gateC += Mth.clamp((moving() ? 1.0F : 0.0F) - gateC, -0.05F, 0.05F);
            if (tickCount <= 1) gateO = gateC;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.tiercity.client.ElevatorClient.tick(this));
            return;
        }
        if (topY() <= bottomY()) return;
        byte st = state();
        if (st == STOPPED) return;
        if (timer > 0) { timer--; return; }                                   // 출발 전 덜컹
        if (st == JOLT) {                                                     // 덜컥 내려앉고 기울었다가 바로잡음
            joltT++;
            if (joltT <= 6) setPos(getX(), getY() - 0.1, getZ());
            float want = joltT < 50 ? 4.5F : 0.0F;
            entityData.set(TILT, tilt() + Mth.clamp(want - tilt(), -0.25F, 1.2F));
            if (joltT == 1) level().playSound(null, getX(), getY() + 2, getZ(), TierCityMod.SND_ELEVATOR_JOLT.get(), SoundSource.BLOCKS, 1.6F, 0.9F + random.nextFloat() * 0.15F);
            if (joltT >= 75) {
                entityData.set(TILT, 0.0F);
                entityData.set(STATE, resume);
            }
            return;
        }
        double target = st == UP ? topY() : bottomY();
        double ny = getY() + (st == UP ? SPEED : -SPEED);
        if (!Double.isNaN(joltY) && (st == UP ? ny >= joltY : ny <= joltY)) {
            joltY = Double.NaN;
            resume = st;
            joltT = 0;
            entityData.set(STATE, JOLT);
        }
        if (st == UP ? ny >= target : ny <= target) {
            setPos(getX(), target, getZ());
            arrive();
            return;
        }
        setPos(getX(), ny, getZ());
    }

    /** 다른 승강장으로(또는 부른 승강장으로) 출발. 바닥 위에 있는 것들을 태운다. */
    void depart(boolean up) {
        if (moving()) return;
        if (up ? getY() >= topY() - 0.01 : getY() <= bottomY() + 0.01) return;
        AABB box = getBoundingBox().inflate(-0.05, 0, -0.05).expandTowards(0, 3.0, 0).move(0, FLOOR - 0.3, 0);
        List<Entity> on = level().getEntities(this, box, e -> !e.isPassenger() && !(e instanceof ElevatorCar) && !e.isSpectator()
                && (e instanceof LivingEntity || e instanceof HalftrackEntity || e instanceof ItemEntity));
        offsets.clear();
        for (Entity e : on) {
            offsets.put(e.getUUID(), new Vec3(e.getX() - getX(), 0, e.getZ() - getZ()));
            e.startRiding(this, true);
        }
        joltY = random.nextFloat() < 0.6F ? Mth.lerp(0.3 + random.nextDouble() * 0.4, bottomY(), topY()) : Double.NaN;
        timer = 20;
        entityData.set(STATE, up ? UP : DOWN);
        level().playSound(null, getX(), getY() + 2, getZ(), TierCityMod.SND_ELEVATOR_START.get(), SoundSource.BLOCKS, 1.4F, 0.95F + random.nextFloat() * 0.1F);
    }

    private void arrive() {
        entityData.set(STATE, STOPPED);
        entityData.set(TILT, 0.0F);
        level().playSound(null, getX(), getY() + 2, getZ(), TierCityMod.SND_ELEVATOR_STOP.get(), SoundSource.BLOCKS, 1.4F, 0.95F + random.nextFloat() * 0.1F);
        for (Entity e : List.copyOf(getPassengers())) {
            Vec3 at = seat(e);
            e.stopRiding();
            e.teleportTo(at.x, at.y, at.z);
        }
        offsets.clear();
    }

    /** 승강장 조작반이 부름: 그 높이에 가까운 승강장으로. 이미 거기 있으면 종만 울림. */
    void call(int y) {
        if (moving()) return;
        boolean up = Math.abs(y + 1 - topY()) < Math.abs(y + 1 - bottomY());
        if (up ? getY() >= topY() - 0.01 : getY() <= bottomY() + 0.01) {
            level().playSound(null, getX(), getY() + 2, getZ(), TierCityMod.SND_ELEVATOR_STOP.get(), SoundSource.BLOCKS, 0.5F, 1.3F);
            return;
        }
        depart(up);
    }

    /** 조작반(콘솔) 둘레의 승강기를 부른다(승강기가 있으면 true). */
    public static boolean callNear(Level level, BlockPos pos) {
        List<ElevatorCar> cars = level.getEntitiesOfClass(ElevatorCar.class, new AABB(pos).inflate(10, 200, 10));
        ElevatorCar best = null;
        double bd = Double.MAX_VALUE;
        for (ElevatorCar c : cars) {
            if (pos.getY() < c.bottomY() - 3 || pos.getY() > c.topY() + 3) continue;
            double d = Mth.square(c.getX() - pos.getX() - 0.5) + Mth.square(c.getZ() - pos.getZ() - 0.5);
            if (d < bd) { bd = d; best = c; }
        }
        if (best == null) return false;
        if (!level.isClientSide) best.call(pos.getY());
        return true;
    }

    private Vec3 seat(Entity e) {
        Vec3 o = offsets.get(e.getUUID());
        if (o == null) {
            o = new Vec3(Mth.clamp(e.getX() - getX(), -2.1, 2.1), 0, Mth.clamp(e.getZ() - getZ(), -2.1, 2.1));
            offsets.put(e.getUUID(), o);
        }
        return new Vec3(getX() + o.x, getY() + FLOOR, getZ() + o.z);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (!level().isClientSide && !moving()) depart(getY() < (bottomY() + topY()) / 2.0);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        Vec3 p = seat(passenger);
        move.accept(passenger, p.x, p.y, p.z);
    }

    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < 12; }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity e) { return seat(e); }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (!level().isClientSide && src.getEntity() instanceof Player p && p.getAbilities().instabuild) {
            entityData.set(STATE, STOPPED);
            ejectPassengers();
            discard();
            return true;
        }
        return false;
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }

    /** 객실과 머리 틀까지 이어지는 줄이 보이도록 그리기 상자를 크게. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(getX() - 3.5, getY() - 1, getZ() - 3.5, getX() + 3.5, Math.max(getY() + 5, headY() + 1), getZ() + 3.5);
    }

    // ---------------- 저장 ----------------
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        entityData.set(BOTTOM, t.getInt("Bottom"));
        entityData.set(TOP, t.getInt("Top"));
        entityData.set(HEAD, t.getInt("Head"));
        entityData.set(DIR, t.getByte("Dir"));
        byte st = t.getByte("State");
        entityData.set(STATE, st == JOLT ? t.getByte("Resume") : st);
        entityData.set(TILT, 0.0F);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("Bottom", bottomY());
        t.putInt("Top", topY());
        t.putInt("Head", headY());
        t.putByte("Dir", (byte) openDir());
        t.putByte("State", state());
        t.putByte("Resume", resume);
    }
}
