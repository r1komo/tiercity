package com.example.tiercity;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** 인화한 사진. 우클릭하면 크게 보고, 액자에 걸면 사진이 보인다(client/PhotoItemRenderer). NBT "Photo" = 사진 번호. */
public class PhotoItem extends Item {
    public static final String TAG = "Photo";

    public PhotoItem(Properties p) { super(p); }

    @Nullable
    public static String id(ItemStack s) {
        return s.hasTag() && s.getTag().contains(TAG) ? s.getTag().getString(TAG) : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tiercity.photo.hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return com.example.tiercity.client.PhotoItemRenderer.get();
            }
        });
    }
}
