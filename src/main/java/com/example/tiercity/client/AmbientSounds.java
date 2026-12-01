package com.example.tiercity.client;

import com.example.tiercity.CanBlock;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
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
 * - 비(세계 날씨) + 판 아래 층: 층 전체에 비가 내린다(위층 판의 배수, 굵기는 RainState: 대부분 가랑비, 가끔 소나기).
 *   고리 소리: 위층 판을 때리는 먼 빗소리, 둘레의 가랑비·소나기(둘이 굵기에 따라 섞임, 지붕 아래면 줄어듦), 머리 위 지붕의 먹먹한 빗소리.
 *   빗방울 소리: 1초마다 둘레 21x21 기둥(RainMap)에서 비가 닿는 블록을 재질별로 모아(가까울수록 무겁게) 재질 몫을 정한다
 *   (몫 = WGT[재질] x 모은 무게^0.6). 소리는 두 줄기로 따로 센다:
 *   바탕 = 몫이 가장 큰 재질(보통 땅·웅덩이) 초당 약 1.1~5번, 곁소리 = 나머지 재질 초당 약 1~3번(나머지가 몇 칸뿐이어도 줄지 않음, 6칸 미만이면 그만큼만).
 *   곁소리는 몫 x 보정으로 뽑고, 뽑히지 않은 재질은 보정이 점점 커지다(뽑히지 않을 때마다 x1.45) 한 번 나오면 1로 돌아간다(깡통·유리처럼 드문 소리도 꼭 들림).
 *   재질 하나 → 그 재질 칸 하나(가까울수록 자주)를 뽑아 소리를 낸다. 웅덩이·물이면 물결.
 *   맨 위층은 비 대신 눈송이 + 바람(고리, 맑아도 약하게).
 * - 시설층: 계속 도는 낮은 기계 웅웅거림(고리), 멀리(24~44칸) 큰 홀에 울리는 쇠 충격·김 빠지는 소리, 가까운 배관의 삐걱임·물 흐름.
 *   모두 같은 저음 계열과 잔향이라 '아직 돌아가는 설비 하나'처럼 들린다. 1층 폐허는 멀리서 무너지는 소리, 배관 공간은 물방울.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class AmbientSounds {
    // 빗방울이 떨어진 곳의 재질
    static final byte M_SOFT = 0, M_PUDDLE = 1, M_WATER = 2, M_LEAF = 3, M_WOOD = 4, M_METAL = 5, M_DRUM = 6, M_CAN = 7, M_GLASS = 8;
    /** 재질 가중치: 흔하고 부드러운 소리는 높게, 튀는 소리는 낮게. */
    private static final float[] WGT = {1.0F, 1.3F, 1.1F, 1.0F, 0.8F, 0.55F, 0.6F, 0.6F, 0.35F};
    private static final int POOL = 160, SCAN_R = 10;
    /** 재질별 후보 칸(slot)과 누적 무게, 재질 몫. */
    private static final int[][] pool = new int[9][POOL];
    private static final float[][] poolW = new float[9][POOL];
    private static final int[] poolN = new int[9];
    private static final float[] share = new float[9];
    private static float shareSum, cover, dropAcc, accentAcc, accentCover;
    /** 바탕 재질(몫이 가장 큰 것), 곁소리 재질별 보정(안 나올수록 커짐). */
    private static int dominant = -1;
    private static final float[] boost = {1, 1, 1, 1, 1, 1, 1, 1, 1};
    private static int scanCd;
    /** 재질별 크기. */
    private static final float[] VOL = {0.5F, 0.75F, 0.7F, 0.5F, 0.75F, 0.8F, 0.9F, 0.8F, 0.6F};

    private static Loop drone, deck, wind, nearLight, nearShower, roof;
    private static int distant, steam, pipeCd;
    /** 둘레가 트였는지(1 = 머리 위가 비어 있음), 머리 위 12칸 안에 지붕이 있는지(천천히 바뀜). */
    private static float open = 1F, roofed;
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

    private AmbientSounds() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer p = mc.player;
        if (level == null || p == null || mc.isPaused()) return;
        if (!RainState.ours(level)) {
            drone = Loop.to(mc, drone, TierCityMod.SND_FACILITY_DRONE.get(), SoundSource.AMBIENT, 0);
            deck = Loop.to(mc, deck, TierCityMod.SND_RAIN_DECK.get(), SoundSource.WEATHER, 0);
            wind = Loop.to(mc, wind, TierCityMod.SND_SUMMIT_WIND.get(), SoundSource.WEATHER, 0);
            nearLight = Loop.to(mc, nearLight, TierCityMod.SND_RAIN_NEAR_LIGHT.get(), SoundSource.WEATHER, 0);
            nearShower = Loop.to(mc, nearShower, TierCityMod.SND_RAIN_NEAR_SHOWER.get(), SoundSource.WEATHER, 0);
            roof = Loop.to(mc, roof, TierCityMod.SND_RAIN_ROOF.get(), SoundSource.WEATHER, 0);
            return;
        }
        RandomSource r = level.random;
        int k = LayeredCityChunkGenerator.layerAt(p.getEyeY());
        String role = LayeredCityChunkGenerator.roleAt(k);
        float rain = level.getRainLevel(1.0F);
        float inten = RainState.intensity(level, 1.0F), shower = RainState.shower(level, 1.0F);
        boolean under = k >= 0 && LayeredCityChunkGenerator.deckAbove(k), summit = k >= 0 && !under;
        float deep = under && LayeredCityChunkGenerator.deckAbove(k + 1) ? 0.6F : 1.0F;          // 판이 여러 겹이면 더 멀게
        boolean wetDeck = under && rain > 0.01F;
        float o = 0.2F + 0.8F * open;
        drone = Loop.to(mc, drone, TierCityMod.SND_FACILITY_DRONE.get(), SoundSource.AMBIENT, role.equals("facility") ? 0.45F : 0);
        deck = Loop.to(mc, deck, TierCityMod.SND_RAIN_DECK.get(), SoundSource.WEATHER, wetDeck ? 0.45F * rain * (0.55F + 0.45F * shower) * deep : 0);
        nearLight = Loop.to(mc, nearLight, TierCityMod.SND_RAIN_NEAR_LIGHT.get(), SoundSource.WEATHER, wetDeck ? 0.55F * rain * (1 - shower) * o : 0);
        nearShower = Loop.to(mc, nearShower, TierCityMod.SND_RAIN_NEAR_SHOWER.get(), SoundSource.WEATHER, wetDeck ? 0.6F * rain * shower * o : 0);
        roof = Loop.to(mc, roof, TierCityMod.SND_RAIN_ROOF.get(), SoundSource.WEATHER, wetDeck ? 0.5F * rain * (0.45F + 0.55F * shower) * roofed : 0);
        wind = Loop.to(mc, wind, TierCityMod.SND_SUMMIT_WIND.get(), SoundSource.WEATHER, summit ? 0.12F + 0.5F * rain : 0);
        if (under && rain > 0.05F && RainMap.layer == k) rainUnderDeck(mc, level, p, r, inten);
        if (summit && rain > 0.05F) snow(level, p, r, rain);
        if (k < 0) pipeDrips(mc, level, p, r);
        if (role.equals("facility")) facility(mc, level, p, r);
        if (role.equals("ruins") && --distant <= 0) {
            distant = 900 + r.nextInt(1200);
            mc.getSoundManager().play(at(TierCityMod.SND_RUINS_COLLAPSE.get(), SoundSource.AMBIENT, 1.0F, 0.85F + r.nextFloat() * 0.3F, r, away(p, r, 30, 45)));
        }
    }

    // ---------------- 판 아래의 비 ----------------

    private static void rainUnderDeck(Minecraft mc, ClientLevel level, LocalPlayer p, RandomSource r, float inten) {
        double eye = p.getEyeY();
        int seen = 0, openN = 0, roofN = 0;                                       // 둘레 4칸: 머리 위가 막혔는지
        for (int i = 0; i < 4; i++) {
            float surf = RainMap.surface(p.getBlockX() + r.nextInt(9) - 4, p.getBlockZ() + r.nextInt(9) - 4);
            if (Float.isNaN(surf)) continue;
            seen++;
            if (surf <= eye) openN++;
            else if (surf - eye < 12) roofN++;
        }
        if (seen > 0) {
            open += (openN / (float) seen - open) * 0.05F;
            roofed += (roofN / (float) seen - roofed) * 0.05F;
        }

        if (--scanCd <= 0) {
            scanCd = 20;
            scanDrops(p);
        }
        dropAcc += (1.1F + 3.9F * inten) * cover / 20F;                           // 바탕: 초당 약 1.1(가랑비)~5(소나기)번
        int sounds = 0;
        while (dropAcc >= 1F && sounds < 2) {
            dropAcc -= 1F;
            if (r.nextFloat() < 0.15F) continue;                                  // 박자가 너무 고르지 않게
            sounds++;
            if (dominant >= 0) playDrop(mc, level, r, inten, dominant, 1.0F);
        }
        dropAcc = Math.min(dropAcc, 2F);
        accentAcc += (1.0F + 2.0F * inten) * accentCover / 20F;                   // 곁소리: 초당 약 1~3번(따로 셈)
        sounds = 0;
        while (accentAcc >= 1F && sounds < 2) {
            accentAcc -= 1F;
            if (r.nextFloat() < 0.15F) continue;
            int m = pickAccent(r);
            if (m < 0) break;
            sounds++;
            playDrop(mc, level, r, inten, m, 1.15F);
        }
        accentAcc = Math.min(accentAcc, 2F);

        int n = 2 + Math.round(6 * inten);                                        // 튀는 물방울·물결(소리 없음)
        for (int i = 0; i < n; i++) {
            int x = p.getBlockX() + r.nextInt(21) - 10, z = p.getBlockZ() + r.nextInt(21) - 10;
            if (!RainMap.known(x, z)) continue;
            double fx = r.nextDouble(), fz = r.nextDouble();
            int y = RainMap.hitAt(level, x, z, fx, fz);
            if (y == RainMap.NONE) continue;
            double px = x + fx, pz = z + fz, top = y + RainMap.lastTop;
            if (top > eye + 12 || top < eye - 14) continue;
            byte m = material(level.getBlockState(POS.set(x, y, z)));
            int s = RainMap.slot(x, z);
            if (m != M_WATER && y == RainMap.hitY[s] && (RainMap.flags[s] & RainMap.PUDDLE) != 0 && PuddleRenderer.waterAt(px, pz) > 0.4F) m = M_PUDDLE;
            boolean water = m == M_WATER || m == M_PUDDLE;
            level.addParticle(water ? ParticleTypes.SPLASH : ParticleTypes.RAIN, px, top, pz, 0, 0, 0);
            if (water) PuddleRenderer.ripple(px, top, pz, 0, 0.8F + 0.4F * r.nextFloat());
        }
        int ripples = Math.round(10 * inten);                                     // 웅덩이 물결(소리 없이 더)
        for (int i = 0; i < ripples; i++) {
            double px = p.getX() + r.nextDouble() * 18 - 9, pz = p.getZ() + r.nextDouble() * 18 - 9;
            if (PuddleRenderer.waterAt(px, pz) < 0.5F) continue;
            float surf = RainMap.surface(Mth.floor(px), Mth.floor(pz));
            if (!(surf > eye - 14 && surf < eye + 6)) continue;
            PuddleRenderer.ripple(px, surf, pz, r.nextInt(3), 0.7F + 0.5F * r.nextFloat());
        }
    }

    /** 둘레 기둥을 재질별로 모은다(1초마다). */
    private static void scanDrops(LocalPlayer p) {
        java.util.Arrays.fill(poolN, 0);
        float[] sum = new float[9];
        double eye = p.getEyeY();
        int px = p.getBlockX(), pz = p.getBlockZ(), cols = 0;
        for (int dz = -SCAN_R; dz <= SCAN_R; dz++) {
            for (int dx = -SCAN_R; dx <= SCAN_R; dx++) {
                int x = px + dx, z = pz + dz;
                if (!RainMap.known(x, z)) continue;
                int s = RainMap.slot(x, z);
                if (RainMap.hitY[s] == RainMap.NONE) continue;
                double top = RainMap.hitY[s] + RainMap.top[s];
                if (top > eye + 12 || top < eye - 14) continue;
                cols++;
                byte m = RainMap.mat[s];
                if (m != M_WATER && (RainMap.flags[s] & RainMap.PUDDLE) != 0 && PuddleRenderer.waterAt(x + 0.5, z + 0.5) > 0.4F) m = M_PUDDLE;
                float w = 1F / (1F + (dx * dx + dz * dz) / 25F);
                sum[m] += w;
                int n = poolN[m];
                if (n < POOL) {
                    pool[m][n] = s;
                    poolW[m][n] = sum[m];
                    poolN[m] = n + 1;
                }
            }
        }
        shareSum = 0;
        dominant = -1;
        int otherCols = 0;
        for (int m = 0; m < 9; m++) {
            share[m] = poolN[m] == 0 ? 0 : WGT[m] * (float) Math.pow(sum[m], 0.6);
            shareSum += share[m];
            if (share[m] > 0 && (dominant < 0 || share[m] > share[dominant])) dominant = m;
            if (poolN[m] == 0) boost[m] = 1;                                      // 없어진 재질은 보정도 처음부터
        }
        for (int m = 0; m < 9; m++) if (m != dominant) otherCols += poolN[m];
        cover = Math.min(1F, cols / 140F);                                        // 지붕 아래면 줄어듦
        accentCover = Math.min(1F, otherCols / 6F);
    }

    /** 곁소리 재질: 바탕이 아닌 재질 중 몫 x 보정으로 뽑고, 뽑힌 것은 보정 1, 나머지는 보정이 커짐. */
    private static int pickAccent(RandomSource r) {
        float tot = 0;
        for (int m = 0; m < 9; m++) if (m != dominant && poolN[m] > 0) tot += share[m] * boost[m];
        if (tot <= 0) return -1;
        float t = r.nextFloat() * tot;
        int pick = -1;
        for (int m = 0; m < 9; m++) {
            if (m == dominant || poolN[m] == 0) continue;
            pick = m;
            if ((t -= share[m] * boost[m]) <= 0) break;
        }
        for (int m = 0; m < 9; m++) if (m != dominant && poolN[m] > 0) boost[m] = m == pick ? 1 : Math.min(boost[m] * 1.45F, 400F);
        return pick;
    }

    /** 재질 m의 칸 하나(가까울수록 자주)를 뽑아 빗방울 소리. */
    private static void playDrop(Minecraft mc, ClientLevel level, RandomSource r, float inten, int m, float vol) {
        int n = poolN[m];
        if (n == 0) return;
        float u = r.nextFloat() * poolW[m][n - 1];
        int i = 0;
        while (i < n - 1 && poolW[m][i] < u) i++;
        int s = pool[m][i];
        if (RainMap.hitY[s] == RainMap.NONE) return;
        double px = RainMap.x(s) + 0.2 + r.nextDouble() * 0.6, pz = RainMap.z(s) + 0.2 + r.nextDouble() * 0.6;
        double top = RainMap.hitY[s] + RainMap.top[s];
        if (m == M_WATER || m == M_PUDDLE) PuddleRenderer.ripple(px, top, pz, 0, 0.9F + 0.3F * r.nextFloat());
        SoundEvent ev = dropSound((byte) m);
        mc.getSoundManager().play(new SimpleSoundInstance(ev, SoundSource.WEATHER, vol * 0.62F * VOL[m] * (0.6F + 0.4F * inten),
                0.85F + r.nextFloat() * 0.35F, r, px, top, pz));
    }

    /** 빗방울이 떨어진 블록의 재질. */
    static byte material(BlockState s) {
        if (!s.getFluidState().isEmpty()) return M_WATER;
        Block b = s.getBlock();
        if (b instanceof CanBlock) return M_CAN;
        if (b == Blocks.BARREL) return M_DRUM;
        SoundType t = s.getSoundType();
        if (b instanceof FixtureBlocks.Pipe || b == Blocks.CAULDRON || b == Blocks.WATER_CAULDRON || t == SoundType.METAL || t == SoundType.ANVIL
                || t == SoundType.CHAIN || t == SoundType.COPPER || t == SoundType.LANTERN || t == SoundType.NETHERITE_BLOCK) {
            return M_METAL;
        }
        if (t == SoundType.GLASS) return M_GLASS;
        if (s.is(BlockTags.LEAVES) || t == SoundType.GRASS || t == SoundType.WOOL || t == SoundType.MOSS || t == SoundType.MOSS_CARPET
                || t == SoundType.AZALEA_LEAVES || t == SoundType.CHERRY_LEAVES || t == SoundType.VINE || t == SoundType.CROP) {
            return M_LEAF;
        }
        if (t == SoundType.WOOD || t == SoundType.BAMBOO_WOOD || t == SoundType.CHERRY_WOOD || t == SoundType.NETHER_WOOD
                || t == SoundType.SCAFFOLDING || t == SoundType.LADDER) {
            return M_WOOD;
        }
        return M_SOFT;
    }

    static SoundEvent dropSound(byte m) {
        return switch (m) {
            case M_PUDDLE, M_WATER -> TierCityMod.SND_RAIN_DRIP_PUDDLE.get();
            case M_LEAF -> TierCityMod.SND_RAIN_DRIP_LEAF.get();
            case M_WOOD -> TierCityMod.SND_RAIN_DRIP_WOOD.get();
            case M_METAL -> TierCityMod.SND_RAIN_DRIP_METAL.get();
            case M_DRUM -> TierCityMod.SND_RAIN_DRIP_DRUM.get();
            case M_CAN -> TierCityMod.SND_RAIN_DRIP_CAN.get();
            case M_GLASS -> TierCityMod.SND_RAIN_DRIP_GLASS.get();
            default -> TierCityMod.SND_RAIN_DRIP_SOFT.get();
        };
    }

    static float dropVolume(byte m) {
        return VOL[m];
    }

    /** 위에서 내려가며 처음 막히는 블록(물 포함). 없으면 null(배관 공간 물방울). */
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
