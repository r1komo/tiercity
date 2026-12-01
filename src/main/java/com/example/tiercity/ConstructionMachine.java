package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.Optional;

/**
 * 아직 움직이는 거대 건설 기계(철거 현장마다 하나, 월드 생성 때 놓임). 원작 9화의 '긴 다리를 가진 거대한 로봇':
 * 구역을 정비하는 건설 기계로, 해체 목록에 든 시설을 허문다(원작에서는 양식장을 허물다 폭약에 쓰러짐). 크레인·팔은 없다.
 * 몸통보다 높이 꺾이는 가는 다리 넷 위에 회색 원통형 몸통이 떠 있고, 등 위 감지기 통이 가까운 사람 쪽으로 돈다.
 * 하는 일: 철거 중인 건물의 앞벽(작업 벽)을 맨 위 단부터 한 칸씩, 벽 쪽 앞(또는 뒤) 다리를 들어 올려 발끝으로 내리찍어 부순다.
 * 세 번 찍으면 블록이 부서지고, 절반쯤은 콘크리트 덩어리가 벽 앞으로 떨어져 잔해가 쌓인다. 한 칸에 약 30초, 다 허물면 1분마다 다시 확인.
 * 목표가 다리 닿는 자리에 오도록 길을 따라 천천히 걷는다(쿵, 쿵). 부서지지 않는다(창작 모드에서 치면 사라짐). 다리 사이로 지나갈 수 있다.
 * 모양은 client/MachineRenderer, 걸음·감지기·땅 울림은 client/MachineClient.
 */
public class ConstructionMachine extends Entity {
    /** 내리찍는 블록(없으면 비어 있음), 다리 뻗기(0 땅 → 1 발끝이 블록 윗면, 1 넘으면 그만큼 들어 올림), 하는 일(0 쉼 1 다리 2 주행), 몸통 방향, 벽 높이. */
    static final EntityDataAccessor<Optional<BlockPos>> STRIKE = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    static final EntityDataAccessor<Float> POKE = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Float> BODY = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Integer> HEIGHT = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.INT);

    /** 몸통을 그리는 배율(원작처럼 사람 키의 십수 배: 9단 벽 현장에서 무릎 약 28칸). */
    public static final float S = 1.5F;
    /** 내리찍을 때 몸통 중심에서 목표까지의 앞뒤 거리(길 방향). */
    public static final int STRIKE_A = 5;
    /** 들어 올린 높이(POKE 1.6 = 발끝이 블록 위 약 2칸). */
    static final float RAISED = 1.6F;

    /** 길을 따라 걷는 속도(칸/틱). */
    static final double WALK = 0.075;
    private static final int S_FIND = 0, S_MOVE = 1, S_REACH = 2, S_LIFT = 3, S_HIT = 4, S_BREAK = 5, S_RETRACT = 6, S_IDLE = 7;
    private static final BlockState WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();

    // 할 일(철거 현장에서 받아 저장)
    boolean alongX;
    int sgn, a0, a1, wb, base, wallH;
    private int state = S_FIND, timer, targetA, targetRel, standA, hits;

    // 클라이언트 보간
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    public float pokeO, pokeC;
    public Object client;            // 클라이언트 소리 상태(client/MachineClient)
    /** 걸음(클라이언트): 걸음 주기 수, 발 들기 정도(걷는 동안 1, 서면 0으로). 감지기 통 방향(몸통 기준 도). */
    public float walkO, walkC, liftO, liftC, lookO, lookC;

    public ConstructionMachine(EntityType<? extends ConstructionMachine> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = true;
        this.setNoGravity(true);
    }

    /** 철거 현장에서 할 일과 처음 자리를 정한다(월드 생성). */
    void setJob(DistrictLayout.Works w) {
        alongX = w.alongX; sgn = w.sgn; a0 = w.a0; a1 = w.a1; wb = w.wb; base = w.base; wallH = w.H;
        moveTo(w.spawnX() + 0.5, w.base + 1, w.spawnZ() + 0.5, 0.0F, 0.0F);
        entityData.set(BODY, (float) Math.toDegrees(Math.atan2(alongX ? 1 : 0, alongX ? 0 : 1)));
        entityData.set(HEIGHT, wallH);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(STRIKE, Optional.empty());
        entityData.define(POKE, 0.0F);
        entityData.define(ACT, (byte) 0);
        entityData.define(BODY, 0.0F);
        entityData.define(HEIGHT, DistrictLayout.WORKS_H);
    }

    /** 몸통 아랫면(다리 길이), 등 높이. 엔티티(땅) 기준. */
    public static float bellyY(int h) { return Math.max(h, 6) + 13.0F; }
    public static float deckY(int h) { return bellyY(h) + 1.6F * S; }

    public float bodyYaw() { return entityData.get(BODY); }
    public int wallHeight() { return entityData.get(HEIGHT); }
    public int activity() { return entityData.get(ACT); }
    public Optional<BlockPos> strikePos() { return entityData.get(STRIKE); }

    // ---------------- 서버 ----------------
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            clientTick();
            return;
        }
        if (wallH <= 0) return;                    // 할 일이 없음(명령어로 소환된 것)
        serverTick();
    }

    private double laneA() { return alongX ? getX() : getZ(); }

    private BlockPos slot(int a, int rel) {
        return alongX ? new BlockPos(a, base + rel, wb) : new BlockPos(wb, base + rel, a);
    }

    /** 허물 블록이 남아 있는지(공기·물·부술 수 없는 블록이 아니면 무엇이든: 철거 현장 콘크리트, 수조 시설 외벽·유리·기둥). */
    private boolean standing(BlockPos p) {
        BlockState st = level().getBlockState(p);
        return !st.isAir() && st.getFluidState().isEmpty() && st.getDestroySpeed(level(), p) >= 0;
    }

    /** 남은 벽 블록 중 가장 높은 단(단마다 방향을 바꿔 가며). 서는 자리는 앞 다리가 닿게, 안 되면 뒤 다리가 닿게. 위가 막힌 칸은 건너뜀. */
    private boolean findTarget() {
        for (int rel = wallH; rel >= 1; rel--) {
            boolean fwd = (rel & 1) == 1;
            for (int i = 0; i <= a1 - a0; i++) {
                int a = fwd ? a0 + i : a1 - i;
                if (standing(slot(a, rel)) && (rel == wallH || !standing(slot(a, rel).above()))) {
                    targetA = a;
                    targetRel = rel;
                    standA = a - STRIKE_A >= a0 ? a - STRIKE_A : a + STRIKE_A;
                    return true;
                }
            }
        }
        return false;
    }

    /** 값을 목표로 일정한 빠르기로. 도착하면 true. */
    private boolean toward(EntityDataAccessor<Float> key, float goal, float rate) {
        float v = entityData.get(key), d = goal - v;
        if (Math.abs(d) <= rate) {
            entityData.set(key, goal);
            return true;
        }
        entityData.set(key, v + Math.signum(d) * rate);
        return false;
    }

    private void serverTick() {
        byte act = (byte) (state == S_IDLE || state == S_FIND ? 0 : 1);
        if (timer > 0) {
            timer--;
            entityData.set(ACT, act);
            return;
        }
        BlockPos p = slot(targetA, targetRel);
        switch (state) {
            case S_IDLE, S_FIND -> {
                act = 0;
                if (findTarget()) state = Math.abs(laneA() - (standA + 0.5)) > 0.02 ? S_MOVE : S_REACH;
                else {
                    state = S_IDLE;
                    timer = 1200;                                          // 다 허묾: 1분마다 다시 확인
                }
            }
            case S_MOVE -> {
                double goal = standA + 0.5, d = goal - laneA();
                double na = laneA() + Math.signum(d) * Math.min(WALK, Math.abs(d));
                setPos(alongX ? na : getX(), getY(), alongX ? getZ() : na);
                act = 2;
                if (Math.abs(goal - laneA()) < 0.005) {
                    state = S_REACH;
                    timer = 20;                                            // 서서 발을 고름
                }
            }
            case S_REACH -> {                                              // 다리를 들어 목표 위로(약 4.5초)
                if (!standing(p)) { state = S_RETRACT; break; }
                entityData.set(STRIKE, Optional.of(p));
                if (toward(POKE, 1.0F, 0.011F)) {
                    hits = 0;
                    state = S_LIFT;
                }
            }
            case S_LIFT -> {
                if (!standing(p)) { state = S_RETRACT; break; }
                if (toward(POKE, RAISED, 0.02F)) state = S_HIT;
            }
            case S_HIT -> {                                                // 내리찍기
                if (!standing(p)) { state = S_RETRACT; break; }
                if (toward(POKE, 1.0F, 0.09F)) {
                    impact(p);
                    hits++;
                    timer = 14 + random.nextInt(14);
                    state = hits >= 3 ? S_BREAK : S_LIFT;
                }
            }
            case S_BREAK -> {
                if (standing(p)) crumble(p);
                state = S_RETRACT;
                timer = 30;
            }
            case S_RETRACT -> {                                            // 다리를 거둬 땅에
                level().destroyBlockProgress(getId(), p, -1);
                if (toward(POKE, 0.0F, 0.014F)) {
                    entityData.set(STRIKE, Optional.empty());
                    timer = 80 + random.nextInt(120);
                    state = S_FIND;
                }
            }
            default -> state = S_FIND;
        }
        entityData.set(ACT, act);
    }

    /** 발끝이 블록을 찍음: 쇠와 콘크리트가 부딪는 소리, 부스러기, 금 가는 모양. */
    private void impact(BlockPos p) {
        level().playSound(null, p, TierCityMod.SND_MACHINE_STRIKE.get(), SoundSource.BLOCKS, 1.3F, 0.85F + random.nextFloat() * 0.2F);
        ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level().getBlockState(p)), p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5,
                14, 0.35, 0.05, 0.35, 0.12);
        level().destroyBlockProgress(getId(), p, Math.min(9, 3 * (hits + 1)));
    }

    /** 블록이 부서짐. 절반쯤은 콘크리트 덩어리가 벽 앞(길 쪽 1~2칸)으로 떨어져 잔해가 된다. */
    private void crumble(BlockPos p) {
        level().destroyBlockProgress(getId(), p, -1);
        level().destroyBlock(p, false);
        level().playSound(null, p, TierCityMod.SND_MACHINE_CRUMBLE.get(), SoundSource.BLOCKS, 1.2F, 0.9F + random.nextFloat() * 0.2F);
        if (random.nextFloat() < 0.55F) {
            int a = targetA + random.nextInt(3) - 1, b = wb + sgn * (1 + random.nextInt(2));
            BlockPos d = alongX ? new BlockPos(a, p.getY(), b) : new BlockPos(b, p.getY(), a);
            if (level().isEmptyBlock(d)) {
                FallingBlockEntity f = FallingBlockEntity.fall(level(), d, random.nextFloat() < 0.7F ? WALL : Blocks.GRAVEL.defaultBlockState());
                f.dropItem = false;
            }
        }
    }

    /** 체력(v0.71): 쇠 몸이라 오래 버틴다(소총 약 30발). 맞으면 불꽃과 쇠 소리, 다 닳으면 무너져 쇠붙이를 떨굼. */
    public static final float MAX_HP = 400.0F;
    private float health = MAX_HP;

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (level().isClientSide || isRemoved()) return false;
        if (src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            discard();
            return true;
        }
        if (isInvulnerableTo(src) || amount <= 0) return false;
        health -= amount;
        double by = getY() + bellyY(wallHeight()) + 1.2;
        ServerLevel sl = (ServerLevel) level();
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), by, getZ(), 12, 1.2, 0.8, 1.2, 0.3);
        sl.sendParticles(ParticleTypes.SMOKE, getX(), by, getZ(), 4, 0.8, 0.5, 0.8, 0.02);
        level().playSound(null, getX(), by, getZ(), net.minecraft.sounds.SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.5F, 1.5F + random.nextFloat() * 0.3F);
        if (health <= 0) breakDown(sl, by);
        return true;
    }

    /** 다 망가짐: 무너지는 소리·연기·폭발 입자, 쇠붙이(철 주괴·쇳조각)를 떨구고 사라짐. */
    private void breakDown(ServerLevel sl, double by) {
        level().destroyBlockProgress(getId(), BlockPos.containing(getX(), getY(), getZ()), -1);
        strikePos().ifPresent(p -> level().destroyBlockProgress(getId(), p, -1));
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), by, getZ(), 6, 2.0, 1.0, 2.0, 0.0);
        sl.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), by, getZ(), 40, 2.5, 1.5, 2.5, 0.05);
        level().playSound(null, getX(), by, getZ(), TierCityMod.SND_MACHINE_CRUMBLE.get(), SoundSource.HOSTILE, 3.0F, 0.6F);
        level().playSound(null, getX(), getY(), getZ(), TierCityMod.SND_MACHINE_STEP.get(), SoundSource.HOSTILE, 3.0F, 0.5F);
        spawnAtLocation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 6 + random.nextInt(5)), 1.0F);
        spawnAtLocation(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_NUGGET, 12 + random.nextInt(12)), 1.0F);
        discard();
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }

    /** 다리 끝까지 보이도록 그리기 상자를 크게. */
    @Override
    public AABB getBoundingBoxForCulling() {
        float top = bellyY(wallHeight()) + 9.0F;
        return new AABB(getX() - 14, getY(), getZ() - 14, getX() + 14, getY() + top, getZ() + 14);
    }

    // ---------------- 클라이언트 ----------------
    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        lerpX = x; lerpY = y; lerpZ = z;
        lerpSteps = 3;
    }

    private void clientTick() {
        if (lerpSteps > 0) {
            setPos(getX() + (lerpX - getX()) / lerpSteps, getY() + (lerpY - getY()) / lerpSteps, getZ() + (lerpZ - getZ()) / lerpSteps);
            lerpSteps--;
        }
        pokeO = pokeC; walkO = walkC; liftO = liftC; lookO = lookC;
        double bd = Math.toRadians(bodyYaw());
        double moved = (getX() - xo) * Math.sin(bd) + (getZ() - zo) * Math.cos(bd);
        if (tickCount > 1 && Math.abs(moved) < 0.2) walkC += (float) (moved / CYCLE);
        boolean walking = Math.abs(moved) > 0.004 || activity() == 2;
        liftC += net.minecraft.util.Mth.clamp((walking ? 1F : 0F) - liftC, -0.04F, 0.04F);
        pokeC = entityData.get(POKE);
        if (tickCount <= 1) pokeO = pokeC;
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.tiercity.client.MachineClient.tick(this));
    }

    /** 걸음 한 주기 동안 몸통이 가는 거리(블록). 네 다리가 차례로 한 번씩 딛는다. */
    public static final float CYCLE = 4.8F;
    public float walk(float pt) { return walkO + (walkC - walkO) * pt; }
    public float lift(float pt) { return liftO + (liftC - liftO) * pt; }
    public float poke(float pt) { return pokeO + (pokeC - pokeO) * pt; }
    public float look(float pt) { return lookO + net.minecraft.util.Mth.wrapDegrees(lookC - lookO) * pt; }

    // ---------------- 저장 ----------------
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        alongX = t.getBoolean("AlongX");
        sgn = t.getInt("Sgn"); a0 = t.getInt("A0"); a1 = t.getInt("A1"); wb = t.getInt("Wb"); base = t.getInt("Base"); wallH = t.getInt("WallH");
        entityData.set(BODY, t.getFloat("Body"));
        health = t.contains("Health") ? t.getFloat("Health") : MAX_HP;
        entityData.set(HEIGHT, wallH > 0 ? wallH : DistrictLayout.WORKS_H);
        entityData.set(POKE, 0.0F);
        entityData.set(STRIKE, Optional.empty());
        state = S_FIND;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putBoolean("AlongX", alongX);
        t.putInt("Sgn", sgn); t.putInt("A0", a0); t.putInt("A1", a1); t.putInt("Wb", wb); t.putInt("Base", base); t.putInt("WallH", wallH);
        t.putFloat("Body", entityData.get(BODY));
        t.putFloat("Health", health);
    }
}
