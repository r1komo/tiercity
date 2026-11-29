package com.example.tiercity.client;

import com.example.tiercity.CameraItem;
import com.example.tiercity.PhotoItem;
import com.example.tiercity.TierCityMod;
import com.example.tiercity.TierCityNetwork;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.concurrent.ThreadLocalRandom;

/**
 * 카메라 조작(클라이언트): 우클릭 = 뷰파인더(손·HUD 숨김, 4:3 틀), 휠 = 줌(1~6배), 왼쪽 클릭 = 셔터,
 * 웅크려 우클릭 = 사진 목록. 셔터를 누르면 다음 화면에서 HUD를 그리기 전에 틀 안을 160x120으로 떠서 서버에 올린다.
 * 사진 아이템은 우클릭으로 크게 본다. 엔티티(액자 등)를 보고 있으면 바닐라 동작을 그대로 둔다.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class CameraClient {
    private CameraClient() {}

    private static boolean on, shoot, useWasDown;
    private static float zoom = 1.0F;
    private static int flash, cooldown;

    static ItemStack camera(Player p) {
        for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).getItem() instanceof CameraItem) return p.getItemInHand(h);
        return ItemStack.EMPTY;
    }

    public static boolean viewfinder() { return on; }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        useWasDown = mc.options.keyUse.isDown();
        if (flash > 0) flash--;
        if (cooldown > 0) cooldown--;
        if (on && (mc.player == null || camera(mc.player).isEmpty())) on = false;
    }

    @SubscribeEvent
    public static void onKey(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null) return;
        ItemStack held = p.getItemInHand(e.getHand());
        boolean entity = mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
        if (e.isUseItem() && !entity && held.getItem() instanceof CameraItem) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (useWasDown) return;                       // 누르고 있는 동안 반복되지 않게
            useWasDown = true;
            if (p.isShiftKeyDown()) {
                on = false;
                mc.setScreen(new CameraScreen());
            } else {
                on = !on;
                zoom = 1.0F;
                p.playSound(on ? SoundEvents.SPYGLASS_USE : SoundEvents.SPYGLASS_STOP_USING, 0.6F, 1.5F);
            }
        } else if (e.isUseItem() && !entity && held.getItem() instanceof PhotoItem) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (useWasDown) return;
            useWasDown = true;
            mc.setScreen(new PhotoScreen(PhotoItem.id(held)));
        } else if (e.isAttack() && on) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (cooldown > 0) return;
            if (CameraItem.photos(camera(p)).size() >= CameraItem.MAX) {
                p.displayClientMessage(Component.translatable("tiercity.camera.full"), true);
                cooldown = 10;
                return;
            }
            shoot = true;
            cooldown = 16;
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent e) {
        if (!on || Minecraft.getInstance().screen != null) return;
        zoom = Math.max(1.0F, Math.min(6.0F, zoom * (e.getScrollDelta() > 0 ? 1.25F : 0.8F)));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        if (on) e.setNewFovModifier(e.getNewFovModifier() / zoom);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (on) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        if (on) e.setCanceled(true);
    }

    /** 세계는 다 그려졌고 HUD는 아직 → 이때 화면을 뜬다. */
    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre e) {
        if (!shoot) return;
        shoot = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        capture(mc);
        flash = 3;
        mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 1.9F);
        mc.player.playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.6F, 1.6F);
    }

    /** 4:3 틀의 가로·세로(화면 크기 기준). 사진과 뷰파인더가 같은 영역을 쓴다. */
    private static int[] frame(int w, int h) {
        int cw = Math.min(w, h * 4 / 3), ch = cw * 3 / 4;
        return new int[]{(w - cw) / 2, (h - ch) / 2, cw, ch};
    }

    private static void capture(Minecraft mc) {
        int W = PhotoTextures.W, H = PhotoTextures.H;
        try (NativeImage shot = Screenshot.takeScreenshot(mc.getMainRenderTarget()); NativeImage out = new NativeImage(W, H, false)) {
            int[] f = frame(shot.getWidth(), shot.getHeight());
            for (int oy = 0; oy < H; oy++) {
                int sy0 = f[1] + oy * f[3] / H, sy1 = Math.max(sy0 + 1, f[1] + (oy + 1) * f[3] / H);
                for (int ox = 0; ox < W; ox++) {
                    int sx0 = f[0] + ox * f[2] / W, sx1 = Math.max(sx0 + 1, f[0] + (ox + 1) * f[2] / W);
                    int step = Math.max(1, (sx1 - sx0) / 4);
                    long r = 0, g = 0, b = 0, n = 0;
                    for (int y = sy0; y < sy1; y += step)
                        for (int x = sx0; x < sx1; x += step) {
                            int c = shot.getPixelRGBA(x, y);              // ABGR
                            r += c & 255; g += (c >> 8) & 255; b += (c >> 16) & 255; n++;
                        }
                    double dx = (ox - W / 2.0) / (W / 2.0), dy = (oy - H / 2.0) / (H / 2.0);
                    double v = 1.0 - 0.22 * Math.min(1.0, (dx * dx + dy * dy) * 0.6);   // 가장자리가 살짝 어두운 옛 렌즈
                    int R = (int) Math.min(255, r / n * v), G = (int) Math.min(255, g / n * v), B = (int) Math.min(255, b / n * v * 0.97);
                    out.setPixelRGBA(ox, oy, 0xFF000000 | (B << 16) | (G << 8) | R);
                }
            }
            byte[] png = out.asByteArray();
            int parts = (png.length + TierCityNetwork.PART - 1) / TierCityNetwork.PART;
            int nonce = ThreadLocalRandom.current().nextInt();
            for (int i = 0; i < parts; i++) {
                int a = i * TierCityNetwork.PART, len = Math.min(TierCityNetwork.PART, png.length - a);
                byte[] chunk = new byte[len];
                System.arraycopy(png, a, chunk, 0, len);
                TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.PhotoPart(nonce, i, parts, chunk));
            }
        } catch (Exception ex) {
            TierCityMod.LOGGER.warn("camera capture failed", ex);
        }
    }

    @SubscribeEvent
    public static void onGuiPost(RenderGuiEvent.Post e) {
        if (!on && flash == 0) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (on) {
            int[] f = frame(w, h);
            int x0 = f[0], y0 = f[1], x1 = f[0] + f[2], y1 = f[1] + f[3];
            int black = 0xFF000000;
            g.fill(0, 0, w, y0, black);
            g.fill(0, y1, w, h, black);
            g.fill(0, y0, x0, y1, black);
            g.fill(x1, y0, w, y1, black);
            int c = 0xD0FFFFFF, L = 14, m = 10;
            g.fill(x0 + m, y0 + m, x0 + m + L, y0 + m + 1, c); g.fill(x0 + m, y0 + m, x0 + m + 1, y0 + m + L, c);
            g.fill(x1 - m - L, y0 + m, x1 - m, y0 + m + 1, c); g.fill(x1 - m - 1, y0 + m, x1 - m, y0 + m + L, c);
            g.fill(x0 + m, y1 - m - 1, x0 + m + L, y1 - m, c); g.fill(x0 + m, y1 - m - L, x0 + m + 1, y1 - m, c);
            g.fill(x1 - m - L, y1 - m - 1, x1 - m, y1 - m, c); g.fill(x1 - m - 1, y1 - m - L, x1 - m, y1 - m, c);
            int cx = w / 2, cy = h / 2;
            g.fill(cx - 4, cy, cx + 5, cy + 1, 0x90FFFFFF);
            g.fill(cx, cy - 4, cx + 1, cy + 5, 0x90FFFFFF);
            Minecraft mc = Minecraft.getInstance();
            int n = mc.player == null ? 0 : CameraItem.photos(camera(mc.player)).size();
            g.drawString(mc.font, String.format("x%.1f", zoom), x0 + m + 4, y1 - m - 12, 0xE0FFFFFF);
            String cnt = n + " / " + CameraItem.MAX;
            g.drawString(mc.font, cnt, x1 - m - 4 - mc.font.width(cnt), y1 - m - 12, n >= CameraItem.MAX ? 0xFFFF6060 : 0xE0FFFFFF);
        }
        if (flash > 0) g.fill(0, 0, w, h, (flash * 70) << 24 | 0xFFFFFF);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        on = false;
        shoot = false;
    }
}
