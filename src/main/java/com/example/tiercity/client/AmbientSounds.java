package com.example.tiercity.client;

import com.example.tiercity.CanBlock;
import com.example.tiercity.CityLayout;
import com.example.tiercity.FixtureBlocks;
import com.example.tiercity.LayeredCityChunkGenerator;
import com.example.tiercity.TierCityMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 층상 도시의 환경음(클라이언트). 소리는 tools/sounds/make_sounds.py로 합성한 것(tiercity:facility.*, rain.*, summit.wind, ruins.collapse).
 * - 비(세계 날씨) + 판 아래 층: 층 전체에 비가 내린다(위층 판의 배수 = 판에서 떨어지는 빗물, 그림은 RainRenderer).
 *   위층 판을 때리는 둔한 빗소리(고리), 가까운 땅의 빗소리와 튀는 물방울, 떨어진 물건마다 다른 소리(깡통·드럼통·쇠·유리).
 *   맨 위층은 비 대신 눈송이 + 바람(고리, 맑아도 약하게).
 * - 시설층: 계속 도는 낮은 기계 웅웅거림(고리), 멀리(24~44칸) 큰 홀에 울리는 쇠 충격·김 빠지는 소리, 가까운 배관의 삐걱임·물 흐름.
 *   모두 같은 저음 계열과 잔향이라 '아직 돌아가는 설비 하나'처럼 들린다. 1층 폐허는 멀리서 무너지는 소리, 배관 공간은 물방울.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class AmbientSounds {
    private static Loop drone, deck, wind;
    private static int patter, distant, steam, pipeCd;

    private AmbientSounds() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null || mc.isPaused()) return;
        if (!TierCityEffects.ID.equals(level.dimensionType().effectsLocation())) {
            drone = Loop.to(mc, drone, TierCityMod.SND_FACILITY_DRONE.get(), SoundSource.AMBIENT, 0);
            deck = Loop.to(mc, deck, TierCityMod.SND_RAIN_DECK.get(), SoundSource.WEATHER, 0);
            wind = Loop.to(mc, wind, TierCityMod.SND_SUMMIT_WIND.get(), SoundSource.WEATHER, 0);
            return;
        }
        RandomSource r = level.random;
        int k = LayeredCityChunkGenerator.layerAt(p.getEyeY());
        String role = LayeredCityChunkGenerator.roleAt(k);
        float rain = level.getRainLevel(1.0F);
        boolean under = k >= 0 && LayeredCityChunkGenerator.deckAbove(k), summit = k >= 0 && !under;
        float deep = under && LayeredCityChunkGenerator.deckAbove(k + 1) ? 0.6F : 1.0F;          // 판이 여러 겹이면 더 멀게
        drone = Loop.to(mc, drone, TierCityMod.SND_FACILITY_DRONE.get(), SoundSource.AMBIENT, role.equals("facility") ? 0.45F : 0);
        deck = Loop.to(mc, deck, TierCityMod.SND_RAIN_DECK.get(), SoundSource.WEATHER, under ? 0.6F * rain * deep : 0);
        wind = Loop.to(mc, wind, TierCityMod.SND_SUMMIT_WIND.get(), SoundSource.WEATHER, summit ? 0.12F + 0.5F * rain : 0);
        if (under && rain > 0.05F) rainUnderDeck(mc, level, p, r, k, rain);
        if (summit && rain > 0.05F) snow(level, p, r, rain);
        if (k < 0) pipeDrips(mc, level, p, r);
        if (role.equals("facility")) facility(mc, level, p, r);
        if (role.equals("ruins") && --distant <= 0) {
            distant = 900 + r.nextInt(1200);
            mc.getSoundManager().play(at(TierCityMod.SND_RUINS_COLLAPSE.get(), SoundSource.AMBIENT, 1.0F, 0.85F + r.nextFloat() * 0.3F, r, away(p, r, 30, 45)));
        }
    }

    // ---------------- 판 아래의 비 ----------------

    private static void rainUnderDeck(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r, int k, float rain) {
        int ceil = CityLayout.layerBottom(k + 1) - 1;
        int n = 3 + Math.round(5 * rain);
        BlockPos last = null;
        for (int i = 0; i < n; i++) {
            int x = p.getBlockX() + r.nextInt(21) - 10, z = p.getBlockZ() + r.nextInt(21) - 10;
            BlockPos hit = landing(level, x, Math.min(ceil, p.getBlockY() + 16), z, p.getBlockY() - 10);
            if (hit == null) continue;
            last = hit;
            BlockState s = level.getBlockState(hit);
            double px = x + r.nextDouble(), pz = z + r.nextDouble();
            net.minecraft.world.phys.shapes.VoxelShape sh = s.getCollisionShape(level, hit);
            double top = hit.getY() + (!s.getFluidState().isEmpty() ? 0.9 : sh.isEmpty() ? 1.0 : sh.max(net.minecraft.core.Direction.Axis.Y));
            level.addParticle(s.getFluidState().isEmpty() ? ParticleTypes.RAIN : ParticleTypes.SPLASH, px, top, pz, 0, 0, 0);
            if (r.nextFloat() < 0.3F) {
                SoundEvent d = drop(s);
                if (d != null) mc.getSoundManager().play(new SimpleSoundInstance(d, SoundSource.WEATHER, 0.35F + 0.3F * rain,
                        0.9F + r.nextFloat() * 0.25F, r, px, top, pz));
            }
        }
        if (last != null && --patter <= 0) {                                    // 가까운 빗소리(바닐라처럼 땅에 떨어지는 곳에서)
            patter = 3 + r.nextInt(4);
            boolean above = last.getY() > p.getY() + 1;
            mc.getSoundManager().play(new SimpleSoundInstance(above ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN, SoundSource.WEATHER,
                    (above ? 0.08F : 0.16F) * rain, above ? 0.5F : 1.0F, r, last.getX() + 0.5, last.getY() + 1.0, last.getZ() + 0.5));
        }
    }

    /** 빗물이 떨어진 물건의 소리(깡통·드럼통·쇠·유리만, 나머지는 빗소리에 묻힘). */
    private static SoundEvent drop(BlockState s) {
        Block b = s.getBlock();
        SoundType t = s.getSoundType();
        if (b instanceof CanBlock) return TierCityMod.SND_RAIN_DRIP_CAN.get();
        if (b == Blocks.BARREL) return TierCityMod.SND_RAIN_DRIP_DRUM.get();
        if (b instanceof FixtureBlocks.Pipe || b == Blocks.CAULDRON || b == Blocks.WATER_CAULDRON || t == SoundType.METAL || t == SoundType.ANVIL
                || t == SoundType.CHAIN || t == SoundType.COPPER || t == SoundType.LANTERN || t == SoundType.NETHERITE_BLOCK) {
            return TierCityMod.SND_RAIN_DRIP_METAL.get();
        }
        if (t == SoundType.GLASS) return TierCityMod.SND_RAIN_DRIP_GLASS.get();
        return null;
    }

    /** 위에서 내려가며 처음 막히는 블록(물 포함). 없으면 null. */
    static BlockPos landing(ClientLevel level, int x, int y0, int z, int y1) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = y0; y >= y1; y--) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (s.isAir()) continue;
            if (!s.getFluidState().isEmpty() || s.blocksMotion()) return m.immutable();
        }
        return null;
    }

    // ---------------- 맨 위층: 눈 ----------------

    private static void snow(ClientLevel level, LocalPlayer p, RandomSource r, float rain) {
        int n = Math.round(10 * rain);
        for (int i = 0; i < n; i++) {
            double x = p.getX() + r.nextDouble() * 28 - 14, z = p.getZ() + r.nextDouble() * 28 - 14, y = p.getY() + r.nextDouble() * 12 - 2;
            if (!level.canSeeSky(BlockPos.containing(x, y, z))) continue;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.04 + r.nextDouble() * 0.04, -0.03 - r.nextDouble() * 0.03, 0.02);
        }
    }

    // ---------------- 시설층과 배관 공간 ----------------

    private static void facility(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r) {
        if (--distant <= 0) {                                                    // 먼 쇠 충격(큰 홀에 울림)
            distant = 700 + r.nextInt(900);
            mc.getSoundManager().play(at(TierCityMod.SND_FACILITY_CLANG.get(), SoundSource.AMBIENT, 1.0F, 0.85F + r.nextFloat() * 0.25F, r, away(p, r, 24, 44)));
        }
        if (--steam <= 0) {                                                      // 먼 김 빠지는 소리
            steam = 1100 + r.nextInt(1400);
            mc.getSoundManager().play(at(TierCityMod.SND_FACILITY_STEAM.get(), SoundSource.AMBIENT, 0.9F, 0.8F + r.nextFloat() * 0.3F, r, away(p, r, 26, 44)));
        }
        if (pipeCd > 0) { pipeCd--; return; }
        for (int i = 0; i < 2; i++) {                                            // 가까운 배관(드물게)
            BlockPos q = BlockPos.containing(p.getX() + r.nextInt(21) - 10, p.getY() + r.nextInt(13) - 4, p.getZ() + r.nextInt(21) - 10);
            if (!(level.getBlockState(q).getBlock() instanceof FixtureBlocks.Pipe) || r.nextFloat() > 0.05F) continue;
            pipeCd = 220 + r.nextInt(380);
            double[] c = {q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5};
            boolean groan = r.nextFloat() < 0.55F;
            mc.getSoundManager().play(at(groan ? TierCityMod.SND_FACILITY_GROAN.get() : TierCityMod.SND_FACILITY_FLOW.get(), SoundSource.AMBIENT,
                    groan ? 0.7F : 0.5F, 0.85F + r.nextFloat() * 0.3F, r, c));
            return;
        }
    }

    /** 판 아래 배관 공간: 날씨와 상관없이 배관에 맺힌 물이 떨어진다. */
    private static void pipeDrips(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r) {
        if (r.nextInt(12) != 0) return;
        int x = p.getBlockX() + r.nextInt(25) - 12, z = p.getBlockZ() + r.nextInt(25) - 12;
        BlockPos hit = landing(level, x, p.getBlockY() + 16, z, p.getBlockY() - 16);
        if (hit == null || !(level.getBlockState(hit).getBlock() instanceof FixtureBlocks.Pipe)) return;
        double px = x + 0.5, pz = z + 0.5, top = hit.getY() + 1.0;
        level.addParticle(ParticleTypes.DRIPPING_WATER, px, top + 0.9, pz, 0, 0, 0);
        mc.getSoundManager().playDelayed(new SimpleSoundInstance(TierCityMod.SND_RAIN_DRIP_METAL.get(), SoundSource.AMBIENT,
                0.3F, 0.7F + r.nextFloat() * 0.3F, r, px, top, pz), 10 + r.nextInt(20));
    }

    // ---------------- 도움 ----------------

    private static double[] away(LocalPlayer p, RandomSource r, double d0, double d1) {
        double a = r.nextDouble() * Math.PI * 2, d = d0 + r.nextDouble() * (d1 - d0);
        return new double[]{p.getX() + Math.cos(a) * d, p.getEyeY() + r.nextDouble() * 10 - 2, p.getZ() + Math.sin(a) * d};
    }

    private static SimpleSoundInstance at(SoundEvent ev, SoundSource src, float vol, float pitch, RandomSource r, double[] q) {
        return new SimpleSoundInstance(ev, src, vol, pitch, r, q[0], q[1], q[2]);
    }

    /** 계속 도는 배경 소리(위치 없음). 목표 크기로 천천히 바뀌고 0이 되면 멈춘다. */
    private static final class Loop extends AbstractTickableSoundInstance {
        float target;

        Loop(SoundEvent ev, SoundSource src) {
            super(ev, src, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.001F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        static Loop to(Minecraft mc, Loop l, SoundEvent ev, SoundSource src, float v) {
            if (v > 0.001F && (l == null || l.isStopped())) {
                l = new Loop(ev, src);
                mc.getSoundManager().play(l);
            }
            if (l != null) l.target = v;
            return l;
        }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            volume += (target - volume) * 0.025F;
            if (target <= 0.001F && volume < 0.004F) stop();
        }
    }
}
