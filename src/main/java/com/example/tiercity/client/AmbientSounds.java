package com.example.tiercity.client;

import com.example.tiercity.CanBlock;
import com.example.tiercity.FixtureBlocks;
import com.example.tiercity.LayeredCityChunkGenerator;
import com.example.tiercity.TierCityMod;
import com.example.tiercity.CityLayout;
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
 * 층상 도시의 환경음(클라이언트만, 바닐라 소리를 음높이·크기를 바꿔 씀).
 * - 비(세계 날씨): 판 아래 층에서는 위층 판을 때리는 둔한 빗소리 + 판 틈의 정해진 자리(새는 곳)로 빗물이 떨어져
 *   떨어진 곳의 재질마다 다른 소리(드럼통 = 낮게 울림, 깡통 = 높게 땡, 쇠·배관 = 울림, 물 = 똑, 유리 = 짤랑, 나무 = 톡, 돌 = 툭).
 *   맨 위층은 비 대신 눈송이와 바람.
 * - 날씨와 상관없이: 시설층은 낮은 기계 웅웅거림(계속), 배관 삐걱·꾸르륵·김 새는 소리, 멀리서 쇠 부딪는 소리.
 *   1층 폐허는 가끔 멀리서 무너지는 소리, 판 아래 배관 공간은 배관에 맺힌 물방울.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class AmbientSounds {
    private static Hum hum;
    private static int rumble, wind, distant, pipeCd;

    private AmbientSounds() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null || mc.isPaused()) return;
        if (!TierCityEffects.ID.equals(level.dimensionType().effectsLocation())) { humTarget(mc, 0); return; }
        RandomSource r = level.random;
        int k = LayeredCityChunkGenerator.layerAt(p.getEyeY());
        String role = LayeredCityChunkGenerator.roleAt(k);
        float rain = level.getRainLevel(1.0F);
        humTarget(mc, role.equals("facility") ? 0.12F : 0.0F);
        if (k >= 0 && rain > 0.05F) {
            if (LayeredCityChunkGenerator.deckAbove(k)) deckRain(mc, level, p, r, k, rain);
            else snow(mc, level, p, r, rain);
        } else if (k >= 0 && !LayeredCityChunkGenerator.deckAbove(k) && --wind <= 0) {
            wind = 300 + r.nextInt(400);                                         // 맨 위층: 맑아도 가끔 바람
            mc.getSoundManager().play(global(SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 0.05F, 0.5F + r.nextFloat() * 0.15F, r));
        }
        if (k < 0) pipeDrips(mc, level, p, r);
        if (role.equals("facility")) facility(mc, level, p, r);
        if (role.equals("ruins") && --distant <= 0) {
            distant = 400 + r.nextInt(800);
            double[] q = away(p, r, 11);                                         // 멀리서 무너지는 소리(돌 + 자갈 몇 번)
            mc.getSoundManager().play(at(SoundEvents.STONE_BREAK, SoundSource.AMBIENT, 0.9F, 0.5F, r, q));
            for (int i = 0; i < 3; i++) {
                mc.getSoundManager().playDelayed(at(SoundEvents.GRAVEL_STEP, SoundSource.AMBIENT, 0.7F, 0.6F + r.nextFloat() * 0.2F, r, q), 3 + i * 4 + r.nextInt(3));
            }
        }
    }

    // ---------------- 비: 판 위 빗소리와 새는 빗물 ----------------

    private static void deckRain(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r, int k, float rain) {
        float deep = LayeredCityChunkGenerator.deckAbove(k + 1) ? 0.6F : 1.0F;      // 판이 여러 겹이면 더 멀게
        if (--rumble <= 0) {
            rumble = 5 + r.nextInt(9);
            mc.getSoundManager().play(global(SoundEvents.WEATHER_RAIN_ABOVE, SoundSource.WEATHER, 0.16F * rain * deep, 0.45F + r.nextFloat() * 0.1F, r));
        }
        int ceil = CityLayout.layerBottom(k + 1) - 1;
        int n = Math.round(4 * rain);
        for (int i = 0; i < n; i++) {
            int x = p.getBlockX() + r.nextInt(25) - 12, z = p.getBlockZ() + r.nextInt(25) - 12;
            if (leak(x, z) >= 0.08) continue;                                    // 새는 곳은 자리가 정해져 있다
            int y0 = Math.min(ceil, p.getBlockY() + 24);
            BlockPos hit = landing(level, x, y0, z, p.getBlockY() - 12);
            if (hit == null) continue;
            double h = Math.min(y0 - hit.getY(), 3 + r.nextInt(7));
            double px = x + 0.3 + r.nextDouble() * 0.4, pz = z + 0.3 + r.nextDouble() * 0.4, top = hit.getY() + 1.0;
            level.addParticle(ParticleTypes.FALLING_WATER, px, top + h, pz, 0, 0, 0);
            int delay = (int) Math.sqrt(2 * h / 0.06);
            Drop d = drop(level.getBlockState(hit), r);
            if (d != null) {
                mc.getSoundManager().playDelayed(new SimpleSoundInstance(d.ev, SoundSource.WEATHER, d.vol * (0.5F + 0.5F * rain), d.pitch, r,
                        px, top, pz), delay);
            }
        }
    }

    private record Drop(SoundEvent ev, float vol, float pitch) {}

    /** 빗방울이 떨어진 재질의 소리. */
    private static Drop drop(BlockState s, RandomSource r) {
        Block b = s.getBlock();
        SoundType t = s.getSoundType();
        float j = r.nextFloat();
        if (s.getFluidState().is(FluidTags.WATER)) return new Drop(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 0.5F, 1.3F + j * 0.3F);
        if (b instanceof CanBlock) return new Drop(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, 0.7F, 1.7F + j * 0.3F);      // 깡통: 땡
        if (b == Blocks.BARREL) return new Drop(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, 0.8F, 0.55F + j * 0.15F);       // 드럼통: 둥
        if (b instanceof FixtureBlocks.Pipe || b == Blocks.CAULDRON || b == Blocks.WATER_CAULDRON || t == SoundType.METAL || t == SoundType.ANVIL
                || t == SoundType.CHAIN || t == SoundType.COPPER || t == SoundType.LANTERN || t == SoundType.NETHERITE_BLOCK) {
            return new Drop(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, 0.5F, 0.95F + j * 0.35F);                          // 쇠·배관: 울림
        }
        if (t == SoundType.GLASS) return new Drop(SoundEvents.GLASS_HIT, 0.25F, 1.8F + j * 0.2F);
        if (t == SoundType.WOOD || t == SoundType.BAMBOO_WOOD || t == SoundType.CHERRY_WOOD || t == SoundType.NETHER_WOOD) {
            return new Drop(SoundEvents.WOOD_HIT, 0.25F, 1.4F + j * 0.3F);
        }
        if (t == SoundType.WOOL || t == SoundType.SNOW || t == SoundType.GRASS || t == SoundType.MOSS) return null;                    // 거의 안 들림
        return new Drop(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, 0.35F, 0.85F + j * 0.25F);                                          // 돌·콘크리트: 툭
    }

    /** 위에서 내려가며 처음 닿는 블록(물 포함). 없으면 null. */
    private static BlockPos landing(ClientLevel level, int x, int y0, int z, int y1) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = y0; y >= y1; y--) {
            BlockState s = level.getBlockState(m.set(x, y, z));
            if (s.isAir()) continue;
            if (!s.getFluidState().isEmpty() || !s.getCollisionShape(level, m).isEmpty()) return m.immutable();
        }
        return null;
    }

    /** 칸마다 고정된 0..1 값(새는 자리). */
    private static double leak(int x, int z) {
        long h = (x >> 1) * 0x9E3779B97F4A7C15L ^ (z >> 1) * 0xC2B2AE3D27D4EB4FL ^ 0x5EEDL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 29;
        return (h >>> 11) * 0x1.0p-53;
    }

    // ---------------- 맨 위층: 눈과 바람 ----------------

    private static void snow(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r, float rain) {
        int n = Math.round(10 * rain);
        for (int i = 0; i < n; i++) {
            double x = p.getX() + r.nextDouble() * 28 - 14, z = p.getZ() + r.nextDouble() * 28 - 14, y = p.getY() + r.nextDouble() * 12 - 2;
            if (!level.canSeeSky(BlockPos.containing(x, y, z))) continue;
            level.addParticle(ParticleTypes.SNOWFLAKE, x, y, z, 0.04 + r.nextDouble() * 0.04, -0.03 - r.nextDouble() * 0.03, 0.02);
        }
        if (--wind <= 0) {
            wind = 50 + r.nextInt(90);
            mc.getSoundManager().play(global(SoundEvents.ELYTRA_FLYING, SoundSource.WEATHER, 0.06F + 0.1F * rain, 0.45F + r.nextFloat() * 0.2F, r));
        }
    }

    // ---------------- 시설층과 배관 공간 ----------------

    private static void facility(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r) {
        if (--distant <= 0) {                                                    // 멀리서 쇠 부딪는 소리
            distant = 240 + r.nextInt(500);
            double[] q = away(p, r, 12);
            SoundEvent ev = r.nextBoolean() ? SoundEvents.ANVIL_LAND : SoundEvents.IRON_DOOR_CLOSE;
            mc.getSoundManager().play(at(ev, SoundSource.AMBIENT, 0.45F, 0.4F + r.nextFloat() * 0.15F, r, q));
        }
        if (pipeCd > 0) { pipeCd--; return; }
        for (int i = 0; i < 3; i++) {                                            // 가까운 배관에서 가끔
            BlockPos q = BlockPos.containing(p.getX() + r.nextInt(21) - 10, p.getY() + r.nextInt(13) - 4, p.getZ() + r.nextInt(21) - 10);
            if (!(level.getBlockState(q).getBlock() instanceof FixtureBlocks.Pipe) || r.nextFloat() > 0.04F) continue;
            pipeCd = 30 + r.nextInt(60);
            double[] c = {q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5};
            switch (r.nextInt(4)) {
                case 0 -> mc.getSoundManager().play(at(SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.AMBIENT, 0.12F, 0.5F, r, c));           // 삐걱
                case 1 -> mc.getSoundManager().play(at(SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_AMBIENT, SoundSource.AMBIENT, 0.18F, 0.6F, r, c)); // 꾸르륵
                case 2 -> mc.getSoundManager().play(at(SoundEvents.FIRE_EXTINGUISH, SoundSource.AMBIENT, 0.06F, 1.7F, r, c));               // 김
                default -> {                                                                                                                   // 식으며 똑딱
                    for (int t = 0; t < 3; t++) {
                        mc.getSoundManager().playDelayed(at(SoundEvents.COPPER_STEP, SoundSource.AMBIENT, 0.25F, 0.55F + r.nextFloat() * 0.2F, r, c), t * (5 + r.nextInt(6)));
                    }
                }
            }
            return;
        }
    }

    /** 판 아래 배관 공간: 날씨와 상관없이 배관에 맺힌 물이 떨어진다. */
    private static void pipeDrips(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r) {
        if (r.nextInt(3) != 0) return;
        int x = p.getBlockX() + r.nextInt(25) - 12, z = p.getBlockZ() + r.nextInt(25) - 12;
        if (leak(x + 7, z - 3) >= 0.05) return;
        BlockPos hit = landing(level, x, p.getBlockY() + 16, z, p.getBlockY() - 16);
        if (hit == null || !(level.getBlockState(hit).getBlock() instanceof FixtureBlocks.Pipe)) return;
        double px = x + 0.5, pz = z + 0.5, top = hit.getY() + 1.0;
        level.addParticle(ParticleTypes.DRIPPING_WATER, px, top + 0.9, pz, 0, 0, 0);
        mc.getSoundManager().playDelayed(new SimpleSoundInstance(SoundEvents.POINTED_DRIPSTONE_DRIP_WATER_INTO_CAULDRON, SoundSource.AMBIENT,
                0.45F, 0.8F + r.nextFloat() * 0.4F, r, px, top, pz), 10 + r.nextInt(20));
    }

    // ---------------- 도움 ----------------

    private static double[] away(LocalPlayer p, RandomSource r, double d) {
        double a = r.nextDouble() * Math.PI * 2;
        return new double[]{p.getX() + Math.cos(a) * d, p.getEyeY() + r.nextDouble() * 6 - 2, p.getZ() + Math.sin(a) * d};
    }

    private static SimpleSoundInstance at(SoundEvent ev, SoundSource src, float vol, float pitch, RandomSource r, double[] q) {
        return new SimpleSoundInstance(ev, src, vol, pitch, r, q[0], q[1], q[2]);
    }

    /** 위치 없이 들리는 소리(판 위 빗소리, 바람). */
    private static SimpleSoundInstance global(SoundEvent ev, SoundSource src, float vol, float pitch, RandomSource r) {
        return new SimpleSoundInstance(ev.getLocation(), src, vol, pitch, r, false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
    }

    private static void humTarget(Minecraft mc, float v) {
        if (v > 0 && (hum == null || hum.isStopped())) {
            hum = new Hum();
            mc.getSoundManager().play(hum);
        }
        if (hum != null) hum.target = v;
    }

    /** 시설층의 낮은 기계 웅웅거림(계속 도는 소리, 층을 벗어나면 서서히 꺼짐). */
    private static final class Hum extends AbstractTickableSoundInstance {
        float target;

        Hum() {
            super(SoundEvents.BEACON_AMBIENT, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            volume = 0.001F;
            pitch = 0.5F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            volume += (target - volume) * 0.03F;
            if (target <= 0 && volume < 0.003F) stop();
        }
    }
}
