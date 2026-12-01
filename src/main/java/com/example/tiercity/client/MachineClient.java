package com.example.tiercity.client;

import com.example.tiercity.ConstructionMachine;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * 건설 기계(클라이언트): 네 다리의 걸음새, 발을 딛을 때의 '쿵' 소리·먼지·땅 울림(화면이 살짝 흔들림), 가까이 있으면 도는 낮은 구동음.
 * 걸음새: 왼뒤 → 왼앞 → 오른뒤 → 오른앞 차례로 한 다리씩 든다(주기의 1/4 동안 들고 3/4은 땅에 붙어 몸통이 가는 만큼 뒤로 밀림).
 * 집기·내려놓기 소리는 서버가 튼다(ConstructionMachine).
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class MachineClient {
    private MachineClient() {}

    /** 다리: 옆(-1 왼, +1 오른), 앞뒤(+1 앞), 걸음 주기 안의 차례. */
    static final float[][] LEGS = {{-1, -1, 0F}, {-1, 1, 0.25F}, {1, -1, 0.5F}, {1, 1, 0.75F}};
    /** 엉덩이(몸통 옆), 서 있을 때 발끝 자리, 무릎(엉덩이에서 위·바깥·앞뒤로), 발목(발끝에서 위·안쪽으로). */
    static final float HIP_X = 1.8F, HIP_Z = 3.3F, FOOT_X = 3.6F, FOOT_Z = 9.5F;
    static final float KNEE_X = 2.4F, KNEE_Y = 5.0F, KNEE_Z = 3.5F, ANKLE_UP = 2.2F, ANKLE_IN = 0.8F;
    static final float STANCE = 0.75F, STRIDE = ConstructionMachine.CYCLE * STANCE, LIFT = 2.0F;

    private static float shake;
    private static long shakeAt;

    private static final class State {
        Follow hum;
    }

    /** 다리 하나의 걸음 위치(0~1, 0.75부터 듦). */
    static float phase(float walk, int leg) {
        float p = walk + LEGS[leg][2];
        return p - Mth.floor(p);
    }

    /** 발 위치(몸통 기준, 앞 +z): 땅에 붙은 동안은 몸통이 가는 만큼 뒤로, 드는 동안은 앞으로 옮기며 들어 올림. */
    static Vector3f foot(int leg, float walk, float lift) {
        float p = phase(walk, leg);
        float dz, dy = 0;
        if (p < STANCE) dz = STRIDE * (0.5F - p / STANCE);
        else {
            float s = (p - STANCE) / (1 - STANCE), e = s * s * (3 - 2 * s);
            dz = STRIDE * (-0.5F + e);
            dy = LIFT * lift * Mth.sin(s * Mth.PI);
        }
        // 서 있으면(lift 0) 들던 발도 그 자리에 내려놓는다
        return new Vector3f(LEGS[leg][0] * FOOT_X, dy, LEGS[leg][1] * FOOT_Z + dz);
    }

    /** 걸을 때 몸통이 오르내림. */
    static float bob(float walk, float lift) {
        return 0.12F * lift * Mth.cos(walk * 4 * Mth.TWO_PI);
    }

    public static void tick(ConstructionMachine m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        State s = m.client instanceof State st ? st : new State();
        m.client = s;
        double d2 = mc.player.distanceToSqr(m);
        boolean near = d2 < 40 * 40 && !m.isRemoved();
        int act = m.activity();
        s.hum = Follow.to(mc, s.hum, m, TierCityMod.SND_MACHINE_HUM.get(), near ? (act == 0 ? 0.3F : 0.7F) : 0, act == 0 ? 0.9F : 1.03F);
        if (m.liftC < 0.3F || d2 > 64 * 64) return;
        double yaw = Math.toRadians(m.bodyYaw());
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        for (int i = 0; i < 4; i++) {                                         // 발을 딛는 순간(들던 다리가 땅에 닿음)
            if (!(phase(m.walkO, i) >= STANCE && phase(m.walkC, i) < STANCE)) continue;
            Vector3f f = foot(i, m.walkC, 0);
            double wx = m.getX() + f.x * cos + f.z * sin, wz = m.getZ() - f.x * sin + f.z * cos, wy = m.getY();
            mc.getSoundManager().play(new SimpleSoundInstance(TierCityMod.SND_MACHINE_STEP.get(), SoundSource.BLOCKS, 1.0F,
                    0.72F + mc.level.random.nextFloat() * 0.16F, mc.level.random, wx, wy, wz));
            BlockState ground = mc.level.getBlockState(BlockPos.containing(wx, wy - 0.5, wz));
            if (!ground.isAir()) {
                for (int k = 0; k < 16; k++) {
                    double a = mc.level.random.nextDouble() * Mth.TWO_PI;
                    mc.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), wx + Math.cos(a) * 0.9, wy + 0.1, wz + Math.sin(a) * 0.9,
                            Math.cos(a) * 0.12, 0.06, Math.sin(a) * 0.12);
                }
            }
            double dist = Math.sqrt(mc.player.distanceToSqr(wx, wy, wz));
            shake = Math.max(shake, (float) Math.max(0, 1 - dist / 45));
            shakeAt = System.nanoTime();
        }
    }

    /** 발이 땅을 딛으면 가까이 있는 사람의 화면이 아주 조금 흔들린다(땅 울림). */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        if (shake <= 0.001F) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        float shakeT = (System.nanoTime() - shakeAt) / 1.0e9F;
        float amp = 0.45F * shake * (float) Math.exp(-shakeT * 2.5F);
        e.setPitch(e.getPitch() + amp * Mth.sin(shakeT * 40.0F));
        e.setRoll(e.getRoll() + amp * 0.5F * Mth.sin(shakeT * 31.0F + 1.0F));
        if (shakeT > 2.5F) shake = 0;
    }

    /** 기계를 따라다니는 고리 소리(크기·높이가 천천히 바뀜). */
    private static final class Follow extends AbstractTickableSoundInstance {
        final ConstructionMachine m;
        float target, pitchTarget;

        Follow(SoundEvent ev, ConstructionMachine m) {
            super(ev, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.m = m;
            looping = true;
            delay = 0;
            volume = 0.001F;
            pitch = 1.0F;
            x = m.getX(); y = m.getY() + ConstructionMachine.bellyY(m.wallHeight()); z = m.getZ();
        }

        static Follow to(Minecraft mc, Follow f, ConstructionMachine m, SoundEvent ev, float vol, float pitch) {
            if (vol > 0.001F && (f == null || f.isStopped())) {
                f = new Follow(ev, m);
                mc.getSoundManager().play(f);
            }
            if (f != null) {
                f.target = vol;
                f.pitchTarget = pitch;
            }
            return f;
        }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            if (m.isRemoved()) target = 0;
            x = m.getX(); y = m.getY() + ConstructionMachine.bellyY(m.wallHeight()); z = m.getZ();
            volume += (target - volume) * 0.05F;
            pitch += (pitchTarget - pitch) * 0.03F;
            if (target <= 0.001F && volume < 0.005F) stop();
        }
    }
}
