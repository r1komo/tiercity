package com.example.tiercity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import javax.annotation.Nullable;
import java.util.List;

/** 반궤도 차량 아이템: 블록에 대고 우클릭하면 바라보는 방향으로 놓인다(남은 연료 유지). */
public class HalftrackItem extends Item {
    public HalftrackItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        HalftrackEntity e = TierCityMod.HALFTRACK.get().create(sl);
        if (e == null) return InteractionResult.FAIL;
        Player player = ctx.getPlayer();
        e.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, player != null ? player.getYRot() : 0.0F, 0.0F);
        if (!level.noCollision(e, e.getBoundingBox())) return InteractionResult.FAIL;
        ItemStack stack = ctx.getItemInHand();
        if (stack.hasTag()) {
            e.setFuel(stack.getTag().getInt("Fuel"));
            e.loadCargo(stack.getTag().getList("Cargo", 10));
        }
        level.addFreshEntity(e);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        int fuel = stack.hasTag() ? stack.getTag().getInt("Fuel") : 0;
        tooltip.add(Component.translatable("message.tiercity.fuel", fuel * 100 / HalftrackEntity.FUEL_MAX).withStyle(ChatFormatting.GRAY));
        int cargo = stack.hasTag() ? stack.getTag().getList("Cargo", 10).size() : 0;
        if (cargo > 0) tooltip.add(Component.translatable("message.tiercity.cargo", cargo).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.tiercity.halftrack.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
