package com.example.tiercity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 이 월드 유형(층상 도시)에서만 동작한다. 다른 월드에는 영향 없음. */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID)
public final class TierCityEvents {
    private TierCityEvents() {}

    /** 월드 최초 생성 시 스폰: 설정 파일의 spawnX/spawnZ에서 가장 가까운 최하층 판 위. */
    @SubscribeEvent
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        LevelAccessor accessor = event.getLevel();
        if (!(accessor instanceof ServerLevel level)) return;
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) return;

        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        CityLayout.Params params = TierCityConfig.params();
        StartComplex.enabled = TierCityConfig.startInPipeHall();
        if (StartComplex.active(params)) {
            int[] sp = StartComplex.spawnPos(params, seed);
            event.getSettings().setSpawn(new BlockPos(sp[0], sp[1], sp[2]), 90.0F);
            event.setCanceled(true);
            return;
        }
        int[] d = CityLayout.nearestDeck(params, seed, params.spawnX(), params.spawnZ(), 2048, 0);
        if (d == null) return;

        event.getSettings().setSpawn(new BlockPos(d[0], d[2], d[1]), 90.0F);
        event.setCanceled(true);
    }

    private static final String STARTED = "tiercity_started";

    /** 배관 공간 시작 지점으로 옮김(바닐라 스폰 보정은 지상으로 올려 버리므로 직접 옮긴다). */
    private static boolean sendToHall(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return false;
        if (level.dimension() != Level.OVERWORLD) return false;
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) return false;
        StartComplex.enabled = TierCityConfig.startInPipeHall();
        CityLayout.Params params = TierCityConfig.params();
        if (!StartComplex.active(params)) return false;
        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        int[] sp = StartComplex.spawnPos(params, seed);
        player.teleportTo(level, sp[0] + 0.5, sp[1], sp[2] + 0.5, -90.0F, 0.0F);
        return true;
    }

    /** 처음 들어온 플레이어는 배관 공간에서 시작. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CompoundTag root = player.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);   // 죽어도 유지되는 영역
        if (!data.getBoolean(KIT)) {
            giveStartKit(player);
            data.putBoolean(KIT, true);
            root.put(Player.PERSISTED_NBT_TAG, data);
        }
        if (data.getBoolean(STARTED)) return;
        if (sendToHall(player)) {
            data.putBoolean(STARTED, true);
            root.put(Player.PERSISTED_NBT_TAG, data);
        }
    }

    private static final String KIT = "tiercity_kit";

    /** 처음 들어온 플레이어에게 한 번만: 소총, 손전등, 케텐크라트(연료 없음), 소총탄 5, 전투식량 2, 빈 깡통 3, 연료통 4. */
    private static void giveStartKit(ServerPlayer player) {
        net.minecraft.world.item.Item[] items = {TierCityMod.RIFLE.get(), TierCityMod.FLASHLIGHT.get(), TierCityMod.HALFTRACK_ITEM.get(),
                TierCityMod.RIFLE_ROUND.get(), TierCityMod.RATION.get(), TierCityMod.EMPTY_CAN_ITEM.get(), TierCityMod.FUEL_CAN.get()};
        int[] counts = {1, 1, 1, 5, 2, 3, 4};
        for (int i = 0; i < items.length; i++)
            player.getInventory().placeItemBackInInventory(new net.minecraft.world.item.ItemStack(items[i], counts[i]));   // 가득 차면 발밑에 떨굼
    }

    /** 케텐크라트 짐칸에서 자는 동안은 침대가 없어도 깨우지 않는다. */
    @SubscribeEvent
    public static void onSleepCheck(net.minecraftforge.event.entity.player.SleepingLocationCheckEvent event) {
        if (HalftrackEntity.near(event.getEntity().level(), event.getSleepingLocation()) != null)
            event.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }

    /** 짐칸에서 깨면 차 옆으로 내려선다. */
    @SubscribeEvent
    public static void onWake(net.minecraftforge.event.entity.player.PlayerWakeUpEvent event) {
        Player p = event.getEntity();
        if (p.level().isClientSide) return;
        p.getSleepingPos().ifPresent(pos -> {
            if (p.level().getBlockState(pos).isBed(p.level(), pos, p)) return;
            HalftrackEntity h = HalftrackEntity.near(p.level(), pos);
            if (h != null) h.standUp(p);
        });
    }

    /** 침대 없이 되살아나면 다시 배관 공간에서. */
    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered()) return;
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.getRespawnPosition() != null) return;
        sendToHall(player);
    }

    /** 허공으로 떨어져 죽으면 아이템을 가장 가까운 남아 있는 판(위층 우선) 위로 옮긴다. */
    @SubscribeEvent
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) return;
        if (!(player.level() instanceof ServerLevel level)) return;
        if (!(level.getChunkSource().getGenerator() instanceof LayeredCityChunkGenerator)) return;
        if (event.getDrops().isEmpty()) return;

        long seed = LayeredCityChunkGenerator.layoutSeed(level.getChunkSource().randomState());
        CityLayout.Params params = TierCityConfig.params();
        int[] d = CityLayout.nearestDeck(params, seed, (int) Math.floor(player.getX()), (int) Math.floor(player.getZ()), 4096, -1);
        if (d == null) return;

        int tx = d[0], tz = d[1], ty = d[2];
        // 가장자리에 걸치지 않도록 사망 지점에서 멀어지는 방향으로 3블록 더 안쪽을 시도
        double vx = d[0] - player.getX(), vz = d[1] - player.getZ();
        double len = Math.sqrt(vx * vx + vz * vz);
        if (len > 0.5) {
            int qx = (int) Math.round(d[0] + vx / len * 3.0);
            int qz = (int) Math.round(d[1] + vz / len * 3.0);
            int qy = CityLayout.standAt(params, seed, d[3], qx, qz);
            if (qy >= 0) {
                tx = qx;
                tz = qz;
                ty = qy;
            }
        }

        for (ItemEntity item : event.getDrops()) {
            item.setPos(tx + 0.5 + (level.random.nextDouble() - 0.5) * 0.8, ty,
                    tz + 0.5 + (level.random.nextDouble() - 0.5) * 0.8);
            item.setDeltaMovement(Vec3.ZERO);
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
        }
        player.sendSystemMessage(Component.translatable("message.tiercity.items_recovered", tx, ty, tz));
    }

    /** 승강장 조작반(콘솔)을 우클릭하면 둘레의 승강기 객실을 부른다. */
    @SubscribeEvent
    public static void onUseConsole(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(TierCityMod.CONSOLE.get())) return;
        if (ElevatorCar.callNear(event.getLevel(), event.getPos())) {
            event.getLevel().playSound(event.getEntity(), event.getPos(), net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON,
                    net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 0.8F);
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        }
    }

    /** 움직이는 승강기에서는 내릴 수 없다. */
    @SubscribeEvent
    public static void onMount(net.minecraftforge.event.entity.EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityBeingMounted() instanceof ElevatorCar car && car.moving() && !car.isRemoved()
                && event.getEntityMounting().isAlive()) {
            event.setCanceled(true);
        }
    }
}
