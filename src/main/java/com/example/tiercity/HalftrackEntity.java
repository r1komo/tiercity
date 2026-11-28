package com.example.tiercity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 케텐크라트풍 반궤도 차량: 앞바퀴 하나와 양옆 궤도, 운전석과 뒤를 보는 뒷좌석(2인).
 * 운전은 보트처럼 운전자의 클라이언트가 하고(W/S 가감속, A/D 방향), 서버는 연료를 쓰고 전조등을 비춘다.
 * 한 칸 높이 턱은 넘어간다. 연료통을 들고 우클릭하면 주유, 웅크리고 빈손 우클릭하면 아이템으로 회수.
 */
public class HalftrackEntity extends Entity {
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(HalftrackEntity.class, EntityDataSerializers.INT);
    public static final int FUEL_PER_CAN = 6000;          // 연료통 하나 = 주행 5분
    public static final int FUEL_MAX = FUEL_PER_CAN * 4;
    static final float MAX_SPEED = 0.42F, MAX_BACK = 0.14F;
    static final int LIGHT_RANGE = 28;

    private float speed;
    private float deltaYaw;
    private float damage;
    private double lastX, lastZ;
    // 다른 사람이 모는 차량의 부드러운 위치 보간(보트와 같은 방식)
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot;

    public HalftrackEntity(EntityType<? extends HalftrackEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.setMaxUpStep(1.0F);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(FUEL, 0);
    }

    public int getFuel() { return this.entityData.get(FUEL); }

    public void setFuel(int f) { this.entityData.set(FUEL, Mth.clamp(f, 0, FUEL_MAX)); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setFuel(tag.getInt("Fuel"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Fuel", getFuel());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }

    // ---------------- 타기 ----------------
    @Override
    public boolean isPickable() { return !this.isRemoved(); }

    @Override
    public boolean canBeCollidedWith() { return true; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    protected boolean canAddPassenger(Entity passenger) { return this.getPassengers().size() < 2; }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof Player p ? p : null;
    }

    @Override
    public double getPassengersRidingOffset() { return 0.62D; }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction fn) {
        if (!this.hasPassenger(passenger)) return;
        int i = this.getPassengers().indexOf(passenger);
        float off = i == 0 ? -0.25F : 0.62F;                  // 운전석(앞), 뒷좌석(뒤)
        Vec3 v = new Vec3(0.0D, 0.0D, -off).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        fn.accept(passenger, this.getX() + v.x, this.getY() + this.getPassengersRidingOffset() + passenger.getMyRidingOffset(), this.getZ() + v.z);
        passenger.setYRot(passenger.getYRot() + this.deltaYaw);
        passenger.setYHeadRot(passenger.getYHeadRot() + this.deltaYaw);
        // 고개는 차량 방향 기준 ±100도까지만(뒷좌석은 뒤 기준)
        float base = this.getYRot() + (i == 0 ? 0.0F : 180.0F);
        float d = Mth.clamp(Mth.wrapDegrees(passenger.getYRot() - base), -100.0F, 100.0F);
        passenger.yRotO += d - Mth.wrapDegrees(passenger.getYRot() - base);
        passenger.setYRot(base + d);
        passenger.setYHeadRot(passenger.getYRot());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(TierCityMod.FUEL_CAN.get())) {
            if (getFuel() > FUEL_MAX - FUEL_PER_CAN) return InteractionResult.PASS;
            if (!this.level().isClientSide) {
                setFuel(getFuel() + FUEL_PER_CAN);
                if (!player.getAbilities().instabuild) held.shrink(1);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.8F, 0.9F);
                player.displayClientMessage(Component.translatable("message.tiercity.fuel", getFuel() * 100 / FUEL_MAX), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (player.isSecondaryUseActive()) {
            if (!this.isVehicle() && held.isEmpty()) {
                if (!this.level().isClientSide) pickUp(player);
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
            return InteractionResult.PASS;
        }
        if (!this.level().isClientSide) return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    private void pickUp(Player player) {
        ItemStack item = new ItemStack(TierCityMod.HALFTRACK_ITEM.get());
        if (getFuel() > 0) item.getOrCreateTag().putInt("Fuel", getFuel());
        if (!player.getInventory().add(item)) this.spawnAtLocation(item);
        clearLight();
        this.discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) return true;
        if (source.getEntity() instanceof Player p && p.getAbilities().instabuild) {
            clearLight();
            this.discard();
            return true;
        }
        this.damage += amount;
        this.markHurt();
        if (this.damage > 12.0F) {
            ItemStack item = new ItemStack(TierCityMod.HALFTRACK_ITEM.get());
            if (getFuel() > 0) item.getOrCreateTag().putInt("Fuel", getFuel());
            this.spawnAtLocation(item);
            clearLight();
            this.discard();
        }
        return true;
    }

    // ---------------- 움직임 ----------------
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x; this.lerpY = y; this.lerpZ = z; this.lerpYRot = yRot;
        this.lerpSteps = 4;
    }

    private void tickLerp() {
        if (this.isControlledByLocalInstance()) {
            this.lerpSteps = 0;
            this.syncPacketPositionCodec(this.getX(), this.getY(), this.getZ());
        }
        if (this.lerpSteps <= 0) return;
        double nx = this.getX() + (this.lerpX - this.getX()) / this.lerpSteps;
        double ny = this.getY() + (this.lerpY - this.getY()) / this.lerpSteps;
        double nz = this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps;
        float dy = (float) Mth.wrapDegrees(this.lerpYRot - this.getYRot());
        this.setYRot(this.getYRot() + dy / this.lerpSteps);
        this.lerpSteps--;
        this.setPos(nx, ny, nz);
    }

    @Override
    public void tick() {
        super.tick();
        tickLerp();
        this.deltaYaw = 0.0F;
        if (this.isControlledByLocalInstance()) {
            float forward = 0.0F, turn = 0.0F;
            if (this.getControllingPassenger() instanceof Player p) {
                forward = p.zza;
                turn = p.xxa;
            }
            boolean fuel = getFuel() > 0;
            // 무한궤도: 가속은 빠르게 최고 속도에 붙고, 손을 떼면 엔진 브레이크로 1초 안에 선다(관성 약하게)
            boolean ground = this.onGround();
            if (forward > 0 && fuel) {
                if (this.speed < 0) this.speed = Math.min(0.0F, this.speed + 0.06F);           // 후진 중이면 먼저 멈춤
                else this.speed += (MAX_SPEED - this.speed) * 0.11F + 0.004F;
            } else if (forward < 0) {
                if (this.speed > 0) this.speed = Math.max(0.0F, this.speed - 0.07F);           // 브레이크
                else if (fuel) this.speed += (-MAX_BACK - this.speed) * 0.15F - 0.002F;
            } else if (ground) {
                this.speed *= 0.8F;                                                          // 엔진 브레이크
            } else {
                this.speed *= 0.98F;
            }
            if (Math.abs(this.speed) < 0.004F && forward == 0) this.speed = 0.0F;
            this.speed = Mth.clamp(this.speed, -MAX_BACK, MAX_SPEED);
            if (turn != 0) {
                // 궤도 차량이라 서 있어도 제자리에서 돈다. 빠를수록 조금 덜 돈다
                float rate = 3.4F + 1.6F * (1.0F - Math.abs(this.speed) / MAX_SPEED);
                this.deltaYaw = -turn * rate * (this.speed < -0.01F ? -1.0F : 1.0F);
                this.setYRot(this.getYRot() + this.deltaYaw);
            }
            Vec3 dir = new Vec3(-Mth.sin(this.getYRot() * Mth.DEG_TO_RAD), 0.0D, Mth.cos(this.getYRot() * Mth.DEG_TO_RAD));
            double vy = this.onGround() ? -0.04D : (this.getDeltaMovement().y - 0.08D) * 0.98D;
            this.setDeltaMovement(dir.x * this.speed, vy, dir.z * this.speed);
            this.move(MoverType.SELF, this.getDeltaMovement());
            if (this.horizontalCollision) this.speed *= 0.5F;
        } else if (!this.isVehicle() || !this.level().isClientSide) {
            this.speed = 0.0F;
        }
        if (!this.level().isClientSide) serverTick();
    }

    private void serverTick() {
        Entity driver = this.getControllingPassenger();
        double moved = Math.hypot(this.getX() - this.lastX, this.getZ() - this.lastZ);
        this.lastX = this.getX();
        this.lastZ = this.getZ();
        if (driver == null) {
            clearLight();
            return;
        }
        if (moved > 0.02D && getFuel() > 0) setFuel(getFuel() - 1);
        if ((this.tickCount & 1) == 0 && this.level() instanceof ServerLevel sl) {
            Vec3 dir = new Vec3(-Mth.sin(this.getYRot() * Mth.DEG_TO_RAD), -0.12D, Mth.cos(this.getYRot() * Mth.DEG_TO_RAD));
            Vec3 from = this.position().add(dir.x * 1.6D, 1.0D, dir.z * 1.6D);
            DynamicLights.beam(sl, this.getUUID(), from, dir, LIGHT_RANGE, this);
        }
        if (this.tickCount % 40 == 0 && driver instanceof ServerPlayer sp) {
            sp.displayClientMessage(getFuel() > 0
                    ? Component.translatable("message.tiercity.fuel", (getFuel() * 100 + FUEL_MAX - 1) / FUEL_MAX)
                    : Component.translatable("message.tiercity.no_fuel"), true);
        }
        if (moved > 0.05D && this.tickCount % 12 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.MINECART_RIDING, SoundSource.NEUTRAL, 0.25F, 0.6F);
        }
    }

    private void clearLight() {
        if (!this.level().isClientSide && DynamicLights.has(this.getUUID())) DynamicLights.clear(this.level().getServer(), this.getUUID());
    }

    @Override
    public void remove(RemovalReason reason) {
        clearLight();
        super.remove(reason);
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(TierCityMod.HALFTRACK_ITEM.get());
    }
}
