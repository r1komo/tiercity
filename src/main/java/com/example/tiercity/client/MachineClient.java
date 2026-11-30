package com.example.tiercity.client;

import com.example.tiercity.ConstructionMachine;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * 건설 기계 소리(클라이언트): 가까이(40칸) 있으면 계속 도는 낮은 구동음(쉴 때 작게, 팔이 움직이면 크고 조금 높게),
 * 길을 따라 움직일 때 궤도 덜컹임. 집기·내려놓기 소리는 서버가 튼다(ConstructionMachine).
 */
public final class MachineClient {
    private MachineClient() {}

    private static final class State {
        Follow hum, tread;
    }

    public static void tick(ConstructionMachine m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        State s = m.client instanceof State st ? st : new State();
        m.client = s;
        boolean near = mc.player.distanceToSqr(m) < 40 * 40 && !m.isRemoved();
        int act = m.activity();
        s.hum = Follow.to(mc, s.hum, m, TierCityMod.SND_MACHINE_HUM.get(), near ? (act == 0 ? 0.35F : 0.8F) : 0, act == 0 ? 0.9F : 1.03F);
        s.tread = Follow.to(mc, s.tread, m, TierCityMod.SND_MACHINE_TREAD.get(), near && act == 2 ? 0.7F : 0, 1.0F);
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
            x = m.getX(); y = m.getY() + 2.0; z = m.getZ();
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
            x = m.getX(); y = m.getY() + 2.0; z = m.getZ();
            volume += (target - volume) * 0.05F;
            pitch += (pitchTarget - pitch) * 0.03F;
            if (target <= 0.001F && volume < 0.005F) stop();
        }
    }
}
