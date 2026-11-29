package com.example.tiercity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.phys.AABB;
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
 * 한 칸 높이 턱은 넘어간다. 연료통을 들고 우클릭하면 주유, 앞쪽을 웅크리고 빈손 우클릭하면 아이템으로 회수.
 * 뒤쪽 짐칸: 우클릭하면 보관함(27칸), 웅크리고 우클릭하면 짐칸에 누워 잔다(밤·뇌우, 침대처럼 밤을 넘김).
 * 보관함 앞쪽 몇 칸의 물건은 짐칸 위에 쌓인 모습으로 보이고, 흙받이 위 연료통은 남은 연료만큼 보인다.
 */
public class HalftrackEntity extends Entity {
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(HalftrackEntity.class, EntityDataSerializers.INT);
    public static final int FUEL_PER_CAN = 6000;          // 연료통 하나 = 주행 5분
    public static final int FUEL_MAX = FUEL_PER_CAN * 4;
    static final float MAX_SPEED = 0.42F, MAX_BACK = 0.14F;
    static final int LIGHT_RANGE = 28;
    private static final EntityDataAccessor<CompoundTag> CARGO_SHOWN = SynchedEntityData.defineId(HalftrackEntity.class, EntityDataSerializers.COMPOUND_TAG);
    public static final int CARGO_SIZE = 27, SHOWN = 6;
    /** 차량 중심에서 뒤로 이만큼(블록) 넘어서 누르면 짐칸. */
    static final double REAR = 0.3D;
    /** 짐칸 바닥 높이(블록). */
    public static final double DECK_Y = 0.8125D;

    private final SimpleContainer cargo = new SimpleContainer(CARGO_SIZE) {
        @Override
        public boolean stillValid(Player p) {
            return !HalftrackEntity.this.isRemoved() && p.distanceToSqr(HalftrackEntity.this) < 64.0D;
        }
    };
    private ItemStack[] shown = new ItemStack[0];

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
        this.cargo.addListener(c -> { if (!this.level().isClientSide) syncCargo(); });
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(FUEL, 0);
        this.entityData.define(CARGO_SHOWN, new CompoundTag());
    }

    // ---------------- 짐칸 ----------------
    /** 보관함 앞쪽 SHOWN개(빈칸 건너뜀)를 클라이언트에 보낸다(보이는 짐). */
    private void syncCargo() {
        ListTag l = new ListTag();
        for (int i = 0; i < CARGO_SIZE && l.size() < SHOWN; i++) {
            ItemStack st = this.cargo.getItem(i);
            if (!st.isEmpty()) l.add(st.copyWithCount(1).save(new CompoundTag()));
        }
        CompoundTag t = new CompoundTag();
        t.put("I", l);
        this.entityData.set(CARGO_SHOWN, t);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CARGO_SHOWN.equals(key)) {
            ListTag l = this.entityData.get(CARGO_SHOWN).getList("I", 10);
            ItemStack[] a = new ItemStack[l.size()];
            for (int i = 0; i < a.length; i++) a[i] = ItemStack.of(l.getCompound(i));
            this.shown = a;
        }
    }

    /** 짐칸 위에 보이는 물건(클라이언트). */
    public ItemStack[] shownCargo() { return this.shown; }

    public ListTag saveCargo() {
        ListTag l = new ListTag();
        for (int i = 0; i < CARGO_SIZE; i++) {
            ItemStack st = this.cargo.getItem(i);
            if (st.isEmpty()) continue;
            CompoundTag t = st.save(new CompoundTag());
            t.putByte("Slot", (byte) i);
            l.add(t);
        }
        return l;
    }

    public void loadCargo(ListTag l) {
        this.cargo.clearContent();
        for (int i = 0; i < l.size(); i++) {
            CompoundTag t = l.getCompound(i);
            int slot = t.getByte("Slot") & 255;
            if (slot < CARGO_SIZE) this.cargo.setItem(slot, ItemStack.of(t));
        }
    }

    private Vec3 forward() {
        return new Vec3(-Mth.sin(this.getYRot() * Mth.DEG_TO_RAD), 0.0D, Mth.cos(this.getYRot() * Mth.DEG_TO_RAD));
    }

    /** 짐칸에서 잘 때 발 위치(머리는 앞쪽 운전석 위로). */
    public Vec3 sleepSpot() {
        Vec3 f = forward();
        return new Vec3(this.getX() - f.x * 0.85D, this.getY() + 1.1D, this.getZ() - f.z * 0.85D);   // 엔진 덮개·담요 위
    }

    /** 뒤쪽을 누르면 짐칸(우클릭 보관함, 웅크리면 잠). 그 밖은 interact(타기·주유·회수). */
    @Override
    public InteractionResult interactAt(Player player, Vec3 hit, InteractionHand hand) {
        if (player.getItemInHand(hand).is(TierCityMod.FUEL_CAN.get()) || player.isPassenger()) return InteractionResult.PASS;
        Vec3 f = forward();
        if (-(hit.x * f.x + hit.z * f.z) < REAR) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            if (sp.isSecondaryUseActive()) trySleep(sp);
            else {
                sp.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, this.cargo),
                        Component.translatable("container.tiercity.halftrack")));
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.NEUTRAL, 0.8F, 0.9F);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private void trySleep(ServerPlayer sp) {
        if (sp.isSleeping()) return;
        Level lv = this.level();
        if (lv.isDay()) {
            sp.displayClientMessage(Component.translatable("block.minecraft.bed.no_sleep"), true);
            return;
        }
        Vec3 c = this.position();
        AABB near = new AABB(c.x - 8, c.y - 5, c.z - 8, c.x + 8, c.y + 5, c.z + 8);
        if (!lv.getEntitiesOfClass(Monster.class, near, m -> m.isPreventingPlayerRest(sp)).isEmpty()) {
            sp.displayClientMessage(Component.translatable("block.minecraft.bed.not_safe"), true);
            return;
        }
        sp.startSleeping(this.blockPosition());
        Vec3 p = sleepSpot();
        sp.setPos(p.x, p.y, p.z);
        sp.connection.teleport(p.x, p.y, p.z, sp.getYRot(), sp.getXRot());
        ((ServerLevel) lv).updateSleepingPlayerList();
    }

    /** 짐칸에서 깨면 차 뒤나 옆의 빈자리로 내려선다(없으면 차 위). */
    public void standUp(Player p) {
        Vec3 f = forward();
        Vec3 side = new Vec3(f.z, 0.0D, -f.x);
        Vec3[] tries = {f.scale(-1.9D), side.scale(1.4D), side.scale(-1.4D), f.scale(2.4D)};
        for (Vec3 t : tries) {
            Vec3 at = this.position().add(t);
            AABB box = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at);
            if (this.level().noCollision(p, box) && !this.level().noCollision(p, box.move(0, -0.6D, 0))) {
                p.setPos(at.x, at.y, at.z);
                return;
            }
        }
        p.setPos(this.getX(), this.getY() + 1.25D, this.getZ());
    }

    /** 잠든 자리 근처의 케텐크라트. */
    @Nullable
    public static HalftrackEntity near(Level level, net.minecraft.core.BlockPos pos) {
        var l = level.getEntitiesOfClass(HalftrackEntity.class, new AABB(pos).inflate(2.5D));
        return l.isEmpty() ? null : l.get(0);
    }

    public int getFuel() { return this.entityData.get(FUEL); }

    public void setFuel(int f) { this.entityData.set(FUEL, Mth.clamp(f, 0, FUEL_MAX)); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setFuel(tag.getInt("Fuel"));
        loadCargo(tag.getList("Cargo", 10));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Fuel", getFuel());
        tag.put("Cargo", saveCargo());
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
    public double getPassengersRidingOffset() { return 0.52D; }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction fn) {
        if (!this.hasPassenger(passenger)) return;
        int i = this.getPassengers().indexOf(passenger);
        float off = i == 0 ? -0.33F : 0.62F;                  // 운전석(앞), 짐칸(뒤)
        Vec3 v = new Vec3(0.0D, 0.0D, -off).yRot(-this.getYRot() * Mth.DEG_TO_RAD);
        double up = i == 0 ? 0.0D : -0.1D;                    // 뒷사람은 짐칸 바닥에 앉음
        fn.accept(passenger, this.getX() + v.x, this.getY() + this.getPassengersRidingOffset() + up + passenger.getMyRidingOffset(), this.getZ() + v.z);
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
        if (!this.cargo.isEmpty()) item.getOrCreateTag().put("Cargo", saveCargo());     // 짐은 아이템에 실은 채로
        if (!player.getInventory().add(item)) this.spawnAtLocation(item);
        clearLight();
        this.discard();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) return true;
        if (source.getEntity() instanceof Player p && p.getAbilities().instabuild) {
            Containers.dropContents(this.level(), this, this.cargo);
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
            Containers.dropContents(this.level(), this, this.cargo);                   // 부서지면 짐은 쏟아진다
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
