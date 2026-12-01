package com.example.tiercity.client;

import com.example.tiercity.ElevatorCar;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 승강기 객실의 클라이언트 쪽: 움직이는 동안 덜컹이는 구동 소리(객실을 따라감), 탄 사람 화면의 잔떨림과 덜컥할 때 큰 흔들림. */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class ElevatorClient {
    private static float jolt;
    private static long joltAt;

    private ElevatorClient() {}

    public static void tick(ElevatorCar car) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        Run r = car.client instanceof Run rr && !rr.isStopped() ? rr : null;
        boolean go = car.moving() && !car.isRemoved();
        if (go && r == null && mc.player.distanceToSqr(car) < 64 * 64) {
            r = new Run(car);
            mc.getSoundManager().play(r);
            car.client = r;
        }
        if (r != null) r.target = go ? (car.state() == ElevatorCar.JOLT ? 0.35F : 0.85F) : 0.0F;
        if (car.state() == ElevatorCar.JOLT && car.tilt() < 0.5F && mc.player.distanceToSqr(car) < 24 * 24) {
            jolt = 1.0F;
            joltAt = System.nanoTime();
        }
    }

    /** 탄 사람: 움직이는 동안 아주 작은 잔떨림, 덜컥할 때 크게 흔들렸다 잦아듦. */
    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        float t = (mc.player.tickCount + (float) e.getPartialTick());
        float amp = 0.0F;
        if (mc.player.getVehicle() instanceof ElevatorCar car && car.moving()) amp = car.state() == ElevatorCar.JOLT ? 0.0F : 0.12F;
        float jt = (System.nanoTime() - joltAt) / 1.0e9F;
        float ja = jolt > 0 ? 1.4F * (float) Math.exp(-jt * 1.8F) : 0.0F;
        if (jt > 3.0F) jolt = 0;
        if (amp <= 0 && ja <= 0.001F) return;
        e.setPitch(e.getPitch() + amp * Mth.sin(t * 2.3F) * Mth.sin(t * 0.37F) + ja * Mth.sin(jt * 34.0F));
        e.setRoll(e.getRoll() + amp * 0.6F * Mth.sin(t * 1.7F + 1.0F) + ja * 0.7F * Mth.sin(jt * 27.0F + 0.5F));
    }

    /** 객실을 따라다니는 구동 고리 소리. */
    private static final class Run extends AbstractTickableSoundInstance {
        final ElevatorCar car;
        float target = 0.85F;

        Run(ElevatorCar car) {
            super(TierCityMod.SND_ELEVATOR_RUN.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.car = car;
            looping = true;
            delay = 0;
            volume = 0.001F;
            x = car.getX(); y = car.getY() + 2; z = car.getZ();
        }

        @Override public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            if (car.isRemoved()) target = 0;
            x = car.getX(); y = car.getY() + 2; z = car.getZ();
            volume += (target - volume) * 0.08F;
            pitch = 0.95F + 0.05F * Mth.sin(car.tickCount * 0.05F);
            if (target <= 0.001F && volume < 0.01F) stop();
        }
    }
}
