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
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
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

    // 조준 정도(0 = 평소, 1 = 가늠자를 눈에 댐, 4틱에 걸쳐 바뀜)와 사격 반동 시간
    private static float aim, aimO;
    private static int kickT = 99;

    public static float aim(float pt) { return aimO + (aim - aimO) * pt; }

    public static float kick(float pt) { return Math.max(0.0F, 1.0F - (kickT + pt) / 4.0F); }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        aimO = aim;
        boolean aiming = p != null && p.isUsingItem() && p.getUseItem().getItem() instanceof RifleItem;
        aim = aiming ? Math.min(1.0F, aim + 0.25F) : Math.max(0.0F, aim - 0.25F);
        slowMouse(mc, aiming && mc.screen == null);
        if (kickT < 99) kickT++;
        if (p == null || mc.screen != null || !holdingRifle(p)) return;
        boolean clicked = false;
        while (mc.options.keyAttack.consumeClick()) clicked = true;
        if (!clicked) return;
        ItemStack s = p.getMainHandItem();
        if (p.getCooldowns().isOnCooldown(s.getItem())) return;
        boolean live = p.getAbilities().instabuild || hasRound(p);
        RifleItem.clientFire(p, s);
        if (live) kickT = 0;
        TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.FireRifle());
    }

    /** 조준 중 마우스 민감도를 절반으로(설정값을 잠시 바꿨다가 조준을 풀면 되돌림). */
    private static Double savedSens;

    private static void slowMouse(Minecraft mc, boolean on) {
        var opt = mc.options.sensitivity();
        if (on && savedSens == null) {
            savedSens = opt.get();
            // 회전 속도는 (민감도*0.6+0.2)^3에 비례 → 절반이 되도록
            double d = (savedSens * 0.6 + 0.2) * Math.cbrt(0.5);
            opt.set(Math.max(0.0, Math.min(1.0, (d - 0.2) / 0.6)));
        } else if (!on && savedSens != null) {
            opt.set(savedSens);
            savedSens = null;
        }
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) {
        slowMouse(Minecraft.getInstance(), false);
    }

    private static boolean hasRound(Player p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(TierCityMod.RIFLE_ROUND.get())) return true;
        return false;
    }

    /** 조준 중에는 십자선을 숨긴다(가늠자로 겨눔). */
    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        if (aim > 0.5F && e.getOverlay().id().equals(VanillaGuiOverlay.CROSSHAIR.id())) e.setCanceled(true);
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
