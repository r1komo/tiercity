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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * 아직 움직이는 거대 건설 기계(공사 현장마다 하나, 월드 생성 때 놓임). 원작 9화의 '긴 다리를 가진 거대한 로봇'처럼
 * 몸통보다 높이 꺾이는 가는 다리 넷 위에 회색 원통형 몸통이 떠 있고, 등에 도는 원통 기둥과 늘어나는 팔, 팔 끝 도르래에 매달린 집게.
 * 자기 등의 자재 칸에서 콘크리트 블록을 집어 팔을 돌려 작업 벽의 가장 낮은 빈자리에 내려놓는다(단마다 왼쪽→오른쪽, 다음 단은 반대로).
 * 빈자리가 탑 앞에 오도록 길을 따라 천천히 걷는다(쿵, 쿵). 한 개에 약 40~60초, 벽이 다 차면 쉬면서 가끔 다시 확인한다(빼면 다시 채움).
 * 부서지지 않는다(창작 모드에서 치면 사라짐). 다리 사이로 지나갈 수 있다. 모양은 client/MachineRenderer, 걸음은 client/MachineClient.
 */
public class ConstructionMachine extends Entity {
    /** 팔 방향(도, 팔이 가리키는 월드 방향 = (sin, cos)), 팔 길이(탑 중심 → 도르래), 집은 블록 아랫면 높이(엔티티 기준), 들고 있는지, 하는 일(0 쉼 1 팔 2 주행). */
    static final EntityDataAccessor<Float> SLEW = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> REACH = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Float> HOOK = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Boolean> CARRY = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Byte> ACT = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.BYTE);
    static final EntityDataAccessor<Float> BODY = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Integer> HEIGHT = SynchedEntityData.defineId(ConstructionMachine.class, EntityDataSerializers.INT);

    /** 몸통·탑·팔을 그리는 배율(원작처럼 사람 키의 십수 배: 9단 벽 현장에서 무릎 약 28칸, 꼭대기 약 31칸). */
    public static final float S = 1.5F;
    /** 자재 칸(몸통 등 뒤쪽): 팔 길이. 팔을 거둔 길이. */
    public static final float BIN_REACH = 3.6F, REACH_IN = 3.6F;
    /** 탑이 길 가운데, 작업 벽은 6칸 옆. */
    public static final float WALL_REACH = 6.0F;

    private static final int S_FIND = 0, S_MOVE = 1, S_TO_BIN = 2, S_PICK = 3, S_LIFT = 4, S_SWING = 5, S_LOWER = 6, S_RAISE = 7, S_IDLE = 8;
    private static final BlockState WALL = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();

    // 할 일(공사 현장에서 받아 저장)
    boolean alongX;
    int sgn, a0, a1, wb, base, wallH;
    private int state = S_FIND, timer, targetA, targetRel;

    // 클라이언트 보간
    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    float slewO, slewC, reachO, reachC, hookO, hookC;
    public Object client;            // 클라이언트 소리 상태(client/MachineClient)
    /** 걸음(클라이언트): 걸음 주기 수(앞으로 걸으면 늘고 뒤로 걸으면 줆), 발 들기 정도(걷는 동안 1, 서면 0으로). */
    public float walkO, walkC, liftO, liftC;

    public ConstructionMachine(EntityType<? extends ConstructionMachine> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.blocksBuilding = true;
        this.setNoGravity(true);
    }

    /** 공사 현장에서 할 일과 처음 자리를 정한다(월드 생성). */
    void setJob(DistrictLayout.Works w) {
        alongX = w.alongX; sgn = w.sgn; a0 = w.a0; a1 = w.a1; wb = w.wb; base = w.base; wallH = w.H;
        moveTo(w.spawnX() + 0.5, w.base + 1, w.spawnZ() + 0.5, 0.0F, 0.0F);
        float fwd = (float) Math.toDegrees(Math.atan2(alongX ? 1 : 0, alongX ? 0 : 1));
        entityData.set(BODY, fwd);
        entityData.set(HEIGHT, wallH);
        entityData.set(SLEW, fwd);
        entityData.set(REACH, REACH_IN);
        entityData.set(HOOK, park());
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(SLEW, 0.0F);
        entityData.define(REACH, REACH_IN);
        entityData.define(HOOK, 10.0F);
        entityData.define(CARRY, false);
        entityData.define(ACT, (byte) 0);
        entityData.define(BODY, 0.0F);
        entityData.define(HEIGHT, DistrictLayout.WORKS_H);
    }

    /** 몸통 아랫면(다리 길이), 등(갑판) 높이, 팔(가로대) 높이, 자재 칸 블록 아랫면 높이. 엔티티(땅) 기준. */
    public static float bellyY(int h) { return Math.max(h, 6) + 13.0F; }
    public static float deckY(int h) { return bellyY(h) + 1.6F * S; }
    public static float jibY(int h) { return deckY(h) + 3.6F * S; }
    public static float binHook(int h) { return deckY(h) + 0.15F; }
    /** 옮길 때 높이: 벽 꼭대기와 등의 자재 더미를 넘게. */
    float travel() { return Math.max(wallH + 0.7F, binHook(wallH) + 0.9F); }
    float park() { return Math.max(jibY(wallH) - 2.6F, travel()); }

    public float bodyYaw() { return entityData.get(BODY); }
    public int wallHeight() { return entityData.get(HEIGHT); }
    public boolean carrying() { return entityData.get(CARRY); }
    public int activity() { return entityData.get(ACT); }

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

    private float wallDir() {                      // 작업 벽 쪽(b의 -sgn 방향)
        return alongX ? (sgn > 0 ? 180.0F : 0.0F) : (sgn > 0 ? -90.0F : 90.0F);
    }

    private float binDir() { return entityData.get(BODY) + 180.0F; }

    private BlockPos slot(int a, int rel) {
        return alongX ? new BlockPos(a, base + rel, wb) : new BlockPos(wb, base + rel, a);
    }

    private boolean free(BlockPos p) {
        return level().getBlockState(p).canBeReplaced() && level().getEntities(this, new AABB(p)).isEmpty();
    }

    /** 가장 낮은 단의 빈자리(단마다 방향을 바꿔 가며). 없으면 false. */
    private boolean findTarget() {
        for (int rel = 1; rel <= wallH; rel++) {
            boolean fwd = (rel & 1) == 1;
            for (int i = 0; i <= a1 - a0; i++) {
                int a = fwd ? a0 + i : a1 - i;
                if (free(slot(a, rel))) {
                    targetA = a;
                    targetRel = rel;
                    return true;
                }
            }
        }
        return false;
    }

    /** 값을 목표로 천천히(끝에서 부드럽게). 도착하면 true. */
    private boolean approach(EntityDataAccessor<Float> key, float goal, float rate) {
        float v = entityData.get(key), d = goal - v;
        if (Math.abs(d) < 0.005F) {
            if (v != goal) entityData.set(key, goal);
            return true;
        }
        float step = Math.min(rate, Math.max(rate * 0.15F, Math.abs(d) * 0.08F));
        entityData.set(key, v + Math.signum(d) * Math.min(step, Math.abs(d)));
        return false;
    }

    private boolean slewTo(float goal) {
        float v = entityData.get(SLEW), d = Mth.wrapDegrees(goal - v);
        if (Math.abs(d) < 0.1F) {
            entityData.set(SLEW, v + d);
            return true;
        }
        float step = Math.min(0.9F, Math.max(0.15F, Math.abs(d) * 0.04F));
        entityData.set(SLEW, v + Math.signum(d) * Math.min(step, Math.abs(d)));
        return false;
    }

    private void serverTick() {
        byte act = 1;
        if (timer > 0) {
            timer--;
            entityData.set(ACT, (byte) (state == S_IDLE || state == S_FIND ? 0 : 1));
            return;
        }
        switch (state) {
            case S_IDLE, S_FIND -> {
                act = 0;
                if (findTarget()) state = Math.abs(laneA() - (targetA + 0.5)) > 0.02 ? S_MOVE : S_TO_BIN;
                else {
                    state = S_IDLE;
                    timer = 1200;                                         // 벽이 다 참: 1분마다 다시 확인
                    slewTo(entityData.get(BODY));
                }
            }
            case S_MOVE -> {
                boolean up = approach(HOOK, park(), 0.06F);
                boolean in = approach(REACH, REACH_IN, 0.04F);
                if (up && in) {
                    double goal = targetA + 0.5, d = goal - laneA();
                    double step = Math.min(0.045, Math.abs(d));
                    double na = laneA() + Math.signum(d) * step;
                    setPos(alongX ? na : getX(), getY(), alongX ? getZ() : na);
                    act = 2;
                    if (Math.abs(goal - laneA()) < 0.005) state = carrying() ? S_SWING : S_TO_BIN;
                }
            }
            case S_TO_BIN -> {
                boolean a = approach(HOOK, Math.max(travel(), binHook(wallH) + 1.2F), 0.06F);
                boolean c = approach(REACH, BIN_REACH, 0.04F);
                boolean b = entityData.get(REACH) < BIN_REACH + 0.3F && slewTo(binDir());   // 팔을 거둔 뒤에 돌림(무릎에 안 걸리게)
                if (a && b && c) state = S_PICK;
            }
            case S_PICK -> {
                if (approach(HOOK, binHook(wallH), 0.05F)) {
                    entityData.set(CARRY, true);
                    level().playSound(null, getX(), getY() + binHook(wallH), getZ(), TierCityMod.SND_MACHINE_GRAB.get(), SoundSource.BLOCKS, 0.8F, 0.9F + random.nextFloat() * 0.2F);
                    timer = 20;
                    state = S_LIFT;
                }
            }
            case S_LIFT -> {
                if (approach(HOOK, travel(), 0.12F)) state = S_SWING;
            }
            case S_SWING -> {
                boolean a = slewTo(wallDir());
                boolean b = Math.abs(Mth.wrapDegrees(wallDir() - entityData.get(SLEW))) < 6.0F    // 벽 쪽으로 다 돌린 뒤에 늘림
                        && approach(REACH, WALL_REACH, 0.04F);
                boolean c = approach(HOOK, travel(), 0.06F);
                if (a && b && c) state = S_LOWER;
            }
            case S_LOWER -> {
                float goal = targetRel - 1;                                // 블록 아랫면 = 자리 y - 엔티티 y
                if (approach(HOOK, goal, 0.12F)) {
                    BlockPos p = slot(targetA, targetRel);
                    if (free(p)) {
                        level().setBlock(p, WALL, 3);
                        level().playSound(null, p, TierCityMod.SND_MACHINE_PLACE.get(), SoundSource.BLOCKS, 1.0F, 0.9F + random.nextFloat() * 0.2F);
                        ((ServerLevel) level()).sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, WALL), p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 12, 0.4, 0.05, 0.4, 0.05);
                        entityData.set(CARRY, false);
                    }
                    timer = 15;
                    state = S_RAISE;
                }
            }
            case S_RAISE -> {
                if (approach(HOOK, travel(), 0.12F)) {
                    timer = 40 + random.nextInt(60);
                    state = carrying() ? S_FIND_CARRY : S_FIND;
                }
            }
            case S_FIND_CARRY -> {                                         // 자리를 누가 막아서 못 놓음: 다른 빈자리로
                if (findTarget()) state = Math.abs(laneA() - (targetA + 0.5)) > 0.02 ? S_MOVE : S_SWING;
                else state = S_TO_BIN_RETURN;
            }
            case S_TO_BIN_RETURN -> {                                      // 놓을 곳이 없으면 자재 칸에 되돌려 놓음
                boolean c = approach(REACH, BIN_REACH, 0.04F), b = entityData.get(REACH) < BIN_REACH + 0.3F && slewTo(binDir());
                if (b && c && approach(HOOK, binHook(wallH), 0.05F)) {
                    entityData.set(CARRY, false);
                    state = S_IDLE;
                    timer = 600;
                }
            }
            default -> state = S_FIND;
        }
        entityData.set(ACT, act);
    }

    private static final int S_FIND_CARRY = 9, S_TO_BIN_RETURN = 10;

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (!level().isClientSide && src.getEntity() instanceof Player p && p.getAbilities().instabuild) {
            discard();
            return true;
        }
        return false;
    }

    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double d) { return d < 160 * 160; }

    /** 탑과 팔까지 보이도록 그리기 상자를 크게. */
    @Override
    public AABB getBoundingBoxForCulling() {
        float top = jibY(wallHeight()) + 2.0F;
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
        slewO = slewC; reachO = reachC; hookO = hookC; walkO = walkC; liftO = liftC;
        double bd = Math.toRadians(bodyYaw());
        double moved = (getX() - xo) * Math.sin(bd) + (getZ() - zo) * Math.cos(bd);
        if (tickCount > 1 && Math.abs(moved) < 0.2) walkC += (float) (moved / CYCLE);
        boolean walking = Math.abs(moved) > 0.004 || activity() == 2;
        liftC += Mth.clamp((walking ? 1F : 0F) - liftC, -0.04F, 0.04F);
        float s = entityData.get(SLEW);
        slewC = tickCount <= 1 ? s : slewC + Mth.wrapDegrees(s - slewC);
        reachC = entityData.get(REACH);
        hookC = entityData.get(HOOK);
        if (tickCount <= 1) { slewO = slewC; reachO = reachC; hookO = hookC; }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.tiercity.client.MachineClient.tick(this));
    }

    /** 걸음 한 주기 동안 몸통이 가는 거리(블록). 네 다리가 차례로 한 번씩 딛는다. */
    public static final float CYCLE = 4.8F;
    public float walk(float pt) { return walkO + (walkC - walkO) * pt; }
    public float lift(float pt) { return liftO + (liftC - liftO) * pt; }

    public float slew(float pt) { return slewO + (slewC - slewO) * pt; }
    public float reach(float pt) { return reachO + (reachC - reachO) * pt; }
    public float hook(float pt) { return hookO + (hookC - hookO) * pt; }

    // ---------------- 저장 ----------------
    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        alongX = t.getBoolean("AlongX");
        sgn = t.getInt("Sgn"); a0 = t.getInt("A0"); a1 = t.getInt("A1"); wb = t.getInt("Wb"); base = t.getInt("Base"); wallH = t.getInt("WallH");
        entityData.set(SLEW, t.getFloat("Slew"));
        entityData.set(REACH, t.contains("Reach") ? t.getFloat("Reach") : REACH_IN);
        entityData.set(HOOK, t.getFloat("Hook"));
        entityData.set(CARRY, t.getBoolean("Carry"));
        entityData.set(BODY, t.getFloat("Body"));
        entityData.set(HEIGHT, wallH > 0 ? wallH : DistrictLayout.WORKS_H);
        state = t.getBoolean("Carry") ? S_FIND_CARRY : S_FIND;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putBoolean("AlongX", alongX);
        t.putInt("Sgn", sgn); t.putInt("A0", a0); t.putInt("A1", a1); t.putInt("Wb", wb); t.putInt("Base", base); t.putInt("WallH", wallH);
        t.putFloat("Slew", entityData.get(SLEW));
        t.putFloat("Reach", entityData.get(REACH));
        t.putFloat("Hook", entityData.get(HOOK));
        t.putBoolean("Carry", entityData.get(CARRY));
        t.putFloat("Body", entityData.get(BODY));
    }
}
