package com.example.tiercity;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 오래된 카메라. 조작은 클라이언트(client/CameraClient)가 맡는다:
 * 우클릭 = 뷰파인더 켜고 끄기, 왼쪽 클릭 = 셔터, 휠 = 줌, 웅크려 우클릭 = 사진 목록(넘겨 보기·인화·삭제).
 * 찍은 사진은 서버의 월드 폴더(tiercity_photos)에 저장되고, 카메라에는 사진 번호 목록만 남는다(최대 MAX장).
 */
public class CameraItem extends Item {
    public static final int MAX = 32;
    public static final String TAG = "Photos";

    public CameraItem(Properties p) { super(p); }

    public static ListTag photos(ItemStack s) {
        return s.hasTag() ? s.getTag().getList(TAG, Tag.TAG_STRING) : new ListTag();
    }

    public static void addPhoto(ItemStack s, String id) {
        ListTag l = photos(s);
        l.add(StringTag.valueOf(id));
        s.getOrCreateTag().put(TAG, l);
    }

    /** 1인칭 들기·얼굴에 대기(client/CameraHand), 3인칭 자세. */
    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        consumer.accept(new com.example.tiercity.client.CameraHand());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tiercity.camera.count", photos(stack).size(), MAX).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.tiercity.camera.hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
