package com.example.tiercity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 볼트액션 소총: 우클릭 한 번에 소총탄 하나를 쏜다(즉시 판정, 96칸). 쏜 뒤 노리쇠를 당기는 동안(1.2초) 다시 못 쏜다.
 * 생물은 큰 피해를 입고, 빈 깡통에 맞으면 깡통이 튕겨 날아간다.
 */
public class RifleItem extends Item {
    static final double RANGE = 96.0D;
    static final float DAMAGE = 14.0F;
    static final int COOLDOWN = 24;

    public RifleItem(Properties p) {
        super(p);
    }

    /** 클라이언트 쪽 사격(반동·연기). 판정은 서버가 TierCityNetwork.FireRifle을 받아서 한다. */
    public static void clientFire(Player player, ItemStack stack) { fire(player.level(), player, stack); }

    /** 한 발 쏜다(왼쪽 클릭). 클라이언트에서는 반동·연기만, 서버에서 판정. 쐈으면 true. */
    static boolean fire(Level level, Player player, ItemStack stack) {
        Item self = stack.getItem();
        if (player.getCooldowns().isOnCooldown(self)) return false;
        if (!player.getAbilities().instabuild && !takeRound(player, true)) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.6F);
            player.getCooldowns().addCooldown(self, 8);
            return false;
        }
        player.getCooldowns().addCooldown(self, COOLDOWN);
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        if (level.isClientSide) {
            // 반동과 총구 연기
            player.setXRot(player.getXRot() - 2.5F);
            Vec3 m = eye.add(look.scale(1.2D)).add(0, -0.15D, 0);
            for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.SMOKE, m.x, m.y, m.z, look.x * 0.05, 0.02, look.z * 0.05);
            return true;
        }
        if (!player.getAbilities().instabuild) takeRound(player, false);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 2.0F, 0.55F);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.35F, 1.9F);
        ServerLevel sl = (ServerLevel) level;
        stack.getOrCreateTag().putInt(TAG_BOLT, 12);                       // 12틱 뒤 노리쇠 소리

        Vec3 end = eye.add(look.scale(RANGE));
        BlockHitResult bh = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        Vec3 stop = bh.getType() == HitResult.Type.MISS ? end : bh.getLocation();
        AABB box = player.getBoundingBox().expandTowards(stop.subtract(eye)).inflate(1.0D);
        EntityHitResult eh = ProjectileUtil.getEntityHitResult(level, player, eye, stop, box,
                e -> e.isPickable() && !e.isSpectator() && e != player.getVehicle() && !player.hasPassenger(e));
        if (eh != null) {
            Entity t = eh.getEntity();
            t.hurt(player.damageSources().playerAttack(player), DAMAGE);
            if (t instanceof LivingEntity le) le.knockback(0.4D, -look.x, -look.z);
            sl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, eh.getLocation().x, eh.getLocation().y, eh.getLocation().z, 3, 0.1, 0.1, 0.1, 0.1);
        } else if (bh.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bh.getBlockPos();
            BlockState s = level.getBlockState(pos);
            Vec3 h = bh.getLocation();
            if (s.getBlock() instanceof CanBlock) {
                // 맞은 깡통은 튕겨 날아간다(아이템이 되어 다시 세울 수 있음)
                level.removeBlock(pos, false);
                ItemEntity it = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, new ItemStack(TierCityMod.EMPTY_CAN_ITEM.get()));
                it.setDeltaMovement(look.x * 0.5 + (level.random.nextDouble() - 0.5) * 0.1, 0.35 + level.random.nextDouble() * 0.15, look.z * 0.5);
                it.setPickUpDelay(10);
                level.addFreshEntity(it);
                level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0F, 1.7F);
                level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.25F, 2.0F);
            } else {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), h.x, h.y, h.z, 8, 0.05, 0.05, 0.05, 0.1);
                sl.sendParticles(ParticleTypes.SMOKE, h.x, h.y, h.z, 2, 0.02, 0.02, 0.02, 0.01);
                level.playSound(null, pos, s.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.8F, 1.3F);
            }
        }
        return true;
    }

    /** 우클릭을 누르고 있는 동안 조준(망원경처럼 시야가 좁아짐, 클라이언트 RifleClient). */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        if (level.isClientSide) player.playSound(SoundEvents.SPYGLASS_USE, 0.5F, 0.8F);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) { return net.minecraft.world.item.UseAnim.SPYGLASS; }

    @Override
    public int getUseDuration(ItemStack stack) { return 72000; }

    @Override
    public void releaseUsing(ItemStack stack, Level level, net.minecraft.world.entity.LivingEntity e, int left) {
        if (level.isClientSide && e instanceof Player p) p.playSound(SoundEvents.SPYGLASS_STOP_USING, 0.5F, 0.8F);
    }

    /** 1인칭 조준 자세(가늠자·가늠쇠를 화면 가운데에 맞춤). */
    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new com.example.tiercity.client.RifleHand());
    }

    static final String TAG_BOLT = "Bolt";

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity e, int slot, boolean selected) {
        if (level.isClientSide || !stack.hasTag() || !stack.getTag().contains(TAG_BOLT)) return;
        int t = stack.getTag().getInt(TAG_BOLT) - 1;
        if (t > 0) { stack.getTag().putInt(TAG_BOLT, t); return; }
        stack.getTag().remove(TAG_BOLT);
        level.playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.CROSSBOW_LOADING_END, SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();      // 태그가 바뀌어도 손이 들썩이지 않게
    }

    /** 소총탄 하나를 찾는다(check면 확인만). */
    private static boolean takeRound(Player player, boolean check) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(TierCityMod.RIFLE_ROUND.get())) {
                if (!check) s.shrink(1);
                return true;
            }
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tiercity.rifle.hint").withStyle(ChatFormatting.GRAY));
    }
}
