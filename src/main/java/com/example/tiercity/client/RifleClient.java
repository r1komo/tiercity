package com.example.tiercity.client;

import com.example.tiercity.RifleItem;
import com.example.tiercity.TierCityMod;
import com.example.tiercity.TierCityNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 소총 조작: 우클릭을 누르고 있으면 조준(시야 0.55배로 좁아짐), 왼쪽 클릭으로 사격.
 * 조준 중에는 바닐라가 왼쪽 클릭을 버리므로, 틱 시작에서 먼저 클릭을 꺼내 쓴다. 소총을 든 채 블록을 캐거나 때리지 않는다.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class RifleClient {
    private RifleClient() {}

    static final float ZOOM = 0.55F;

    private static boolean holdingRifle(Player p) {
        return p != null && p.getMainHandItem().getItem() instanceof RifleItem;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null || !holdingRifle(p)) return;
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        if (!clicked) return;
        ItemStack s = p.getMainHandItem();
        if (p.getCooldowns().isOnCooldown(s.getItem())) return;
        RifleItem.clientFire(p, s);
        TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.FireRifle());
    }

    /** 소총을 든 채 왼쪽 버튼을 누르고 있어도 블록을 캐거나 휘두르지 않게. */
    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        if (e.isAttack() && holdingRifle(Minecraft.getInstance().player)) {
            e.setCanceled(true);
            e.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        Player p = e.getPlayer();
        if (p.isUsingItem() && p.getUseItem().getItem() instanceof RifleItem) e.setNewFovModifier(e.getNewFovModifier() * ZOOM);
    }
}
