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

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 카메라 조작(클라이언트).
 * 우클릭: 카메라를 눈앞으로 올리고(0.25초, CameraHand) 다 올라가면 뷰파인더 화면(손·HUD 숨김, 화면 가득 찬 틀 모서리, 가운데 십자,
 * 왼쪽 위 플래시 표시, 오른쪽 위 남은 필름, 오른쪽 아래 날짜 = 기기 시각의 년+1200.월.일.시.분, 왼쪽 아래 배율). 다시 우클릭하면 내림.
 * 휠 = 줌(1~6배), 왼쪽 클릭 = 셔터, 가운데 버튼(블록 고르기) = 플래시 켜고 끄기(켜면 어두운 장면을 밝게 찍음).
 * 웅크려 우클릭 = 사진 목록(CameraScreen). 사진 아이템은 우클릭으로 크게 본다. 엔티티(액자·차)를 보고 있으면 바닐라 동작 그대로.
 */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class CameraClient {
    private CameraClient() {}

    private static boolean on, shoot, useWasDown, flashOn;
    private static float zoom = 1.0F, raise, raiseO;
    private static int flash, cooldown, vfTicks;

    static ItemStack camera(Player p) {
        for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).getItem() instanceof CameraItem) return p.getItemInHand(h);
        return ItemStack.EMPTY;
    }

    /** 뷰파인더를 켜려는 중(올리는 중 포함). */
    static boolean viewfinderWanted() { return on; }

    /** 카메라가 눈앞까지 다 올라와 뷰파인더 화면인지. */
    public static boolean viewfinder() { return on && raise >= 1.0F; }

    static float raise(float pt) { return raiseO + (raise - raiseO) * pt; }

    private static void setOn(boolean v) {
        if (on == v) return;
        on = v;
        zoom = 1.0F;
        if (Minecraft.getInstance().getConnection() != null) TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.CameraMode(v));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.phase == TickEvent.Phase.START) {
            // 가운데 버튼(블록 고르기 키) = 플래시. 바닐라는 바라보는 블록이 없으면 이 키를 이벤트 없이 버리므로 먼저 꺼내 쓴다
            while (on && mc.player != null && mc.screen == null && mc.options.keyPickItem.consumeClick()) {
                flashOn = !flashOn;
                mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.3F, flashOn ? 2.0F : 1.4F);
            }
            return;
        }
        useWasDown = mc.options.keyUse.isDown();
        if (flash > 0) flash--;
        if (cooldown > 0) cooldown--;
        if (on && (mc.player == null || camera(mc.player).isEmpty())) setOn(false);
        raiseO = raise;
        raise = on ? Math.min(1.0F, raise + 0.2F) : Math.max(0.0F, raise - 0.25F);
        vfTicks = viewfinder() ? vfTicks + 1 : 0;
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
                setOn(false);
                mc.setScreen(new CameraScreen());
            } else {
                setOn(!on);
                p.playSound(on ? SoundEvents.SPYGLASS_USE : SoundEvents.SPYGLASS_STOP_USING, 0.6F, 1.5F);
            }
        } else if (e.isUseItem() && !entity && held.getItem() instanceof PhotoItem) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (useWasDown) return;
            useWasDown = true;
            mc.setScreen(new PhotoScreen(PhotoItem.id(held)));
        } else if (e.isPickBlock() && on) {
            e.setCanceled(true);                          // (보통은 onTick에서 먼저 꺼내 씀)
        } else if (e.isAttack() && on) {
            e.setCanceled(true);
            e.setSwingHand(false);
            if (cooldown > 0 || !viewfinder()) return;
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
        if (!viewfinder() || Minecraft.getInstance().screen != null) return;
        zoom = Math.max(1.0F, Math.min(6.0F, zoom * (e.getScrollDelta() > 0 ? 1.25F : 0.8F)));
        e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFov(ComputeFovModifierEvent e) {
        if (viewfinder()) e.setNewFovModifier(e.getNewFovModifier() / zoom);
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent e) {
        if (viewfinder()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onOverlay(RenderGuiOverlayEvent.Pre e) {
        if (viewfinder()) e.setCanceled(true);
    }

    /** 세계는 다 그려졌고 HUD는 아직 → 이때 화면을 뜬다. */
    @SubscribeEvent
    public static void onGuiPre(RenderGuiEvent.Pre e) {
        if (!shoot) return;
        shoot = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        capture(mc);
        flash = flashOn ? 5 : 3;
        mc.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.5F, 1.9F);
        mc.player.playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.6F, 1.6F);
    }

    /**
     * 뷰파인더 틀(x, y, 폭, 높이): 화면 전체(16:9보다 넓은 화면만 16:9로 자름). 사진도 같은 영역을 같은 비율로 찍는다.
     * (예전에는 늘 16:9로 잘라서 4:3 창에서는 위아래가 크게 가려져 납작해 보였음)
     */
    private static int[] frame(int w, int h) {
        int cw = Math.min(w, h * 16 / 9), ch = h;
        return new int[]{(w - cw) / 2, 0, cw, ch};
    }

    private static void capture(Minecraft mc) {
        try (NativeImage shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            int[] f = frame(shot.getWidth(), shot.getHeight());
            int W = PhotoTextures.W, H = Math.max(PhotoTextures.H, Math.min(160, Math.round(W * f[3] / (float) f[2])));
            capture(shot, f, W, H);
        } catch (Exception ex) {
            TierCityMod.LOGGER.warn("camera capture failed", ex);
        }
    }

    private static void capture(NativeImage shot, int[] f, int W, int H) throws java.io.IOException {
        try (NativeImage out = new NativeImage(W, H, false)) {
            double[][] px = new double[W * H][3];
            double lum = 0;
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
                    double[] q = px[oy * W + ox];
                    q[0] = (double) r / n; q[1] = (double) g / n; q[2] = (double) b / n;
                    lum += 0.3 * q[0] + 0.59 * q[1] + 0.11 * q[2];
                }
            }
            lum /= W * H;
            // 플래시: 어두운 장면일수록 가운데부터 밝게(가까운 곳을 비춘 느낌)
            double gain = flashOn ? Math.max(1.0, Math.min(2.6, 105.0 / Math.max(8.0, lum))) : 1.0;
            for (int oy = 0; oy < H; oy++)
                for (int ox = 0; ox < W; ox++) {
                    double dx = (ox - W / 2.0) / (W / 2.0), dy = (oy - H / 2.0) / (H / 2.0);
                    double d2 = Math.min(1.0, (dx * dx + dy * dy) * 0.6);
                    double v = (1.0 - 0.22 * d2) * (1.0 + (gain - 1.0) * (1.0 - 0.55 * d2));   // 옛 렌즈의 어두운 가장자리
                    double[] q = px[oy * W + ox];
                    int R = (int) Math.min(255, q[0] * v), G = (int) Math.min(255, q[1] * v), B = (int) Math.min(255, q[2] * v * 0.97);
                    out.setPixelRGBA(ox, oy, 0xFF000000 | (B << 16) | (G << 8) | R);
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
        }
    }

    // ---------------- 뷰파인더 화면 ----------------
    private static final int WHITE = 0xF0FFFFFF;
    /** 7획 숫자: a b c d e f g(위, 오른위, 오른아래, 아래, 왼아래, 왼위, 가운데). */
    private static final int[] SEG = {0b1111110, 0b0110000, 0b1101101, 0b1111001, 0b0110011, 0b1011011, 0b1011111, 0b1110000, 0b1111111, 0b1111011};

    private static void digit(GuiGraphics g, int x, int y, int d, int w, int h, int c) {
        int s = SEG[d], m = h / 2;
        if ((s & 0b1000000) != 0) g.fill(x, y, x + w, y + 1, c);
        if ((s & 0b0100000) != 0) g.fill(x + w - 1, y, x + w, y + m + 1, c);
        if ((s & 0b0010000) != 0) g.fill(x + w - 1, y + m, x + w, y + h, c);
        if ((s & 0b0001000) != 0) g.fill(x, y + h - 1, x + w, y + h, c);
        if ((s & 0b0000100) != 0) g.fill(x, y + m, x + 1, y + h, c);
        if ((s & 0b0000010) != 0) g.fill(x, y, x + 1, y + m + 1, c);
        if ((s & 0b0000001) != 0) g.fill(x, y + m, x + w, y + m + 1, c);
    }

    /** "3230.08.06.13.09"처럼 7획 숫자로(오른쪽 끝 기준). */
    private static void segText(GuiGraphics g, String s, int right, int y, int c) {
        int w = 5, h = 9, gap = 2, x = right;
        for (int i = s.length() - 1; i >= 0; i--) {
            char ch = s.charAt(i);
            if (ch == '.') { x -= 3; g.fill(x, y + h - 1, x + 1, y + h, c); }
            else { x -= w + gap; digit(g, x, y, ch - '0', w, h, c); }
        }
    }

    /** 왼쪽 위 플래시 표시: 사각 틀 안에 꺼짐 = 빗금, 켜짐 = 번개. */
    private static void flashIcon(GuiGraphics g, int x, int y) {
        int s = 9;
        g.fill(x, y, x + s, y + 1, WHITE); g.fill(x, y + s - 1, x + s, y + s, WHITE);
        g.fill(x, y, x + 1, y + s, WHITE); g.fill(x + s - 1, y, x + s, y + s, WHITE);
        if (flashOn) {
            int[][] bolt = {{5, 2}, {4, 3}, {3, 4}, {4, 4}, {5, 4}, {4, 5}, {3, 6}};
            for (int[] p : bolt) g.fill(x + p[0], y + p[1], x + p[0] + 1, y + p[1] + 1, WHITE);
        } else {
            for (int i = 1; i < s - 1; i++) g.fill(x + s - 1 - i, y + i, x + s - i, y + i + 1, WHITE);
        }
    }

    @SubscribeEvent
    public static void onGuiPost(RenderGuiEvent.Post e) {
        boolean vf = viewfinder();
        float pt = e.getPartialTick();
        // 눈에 대는 순간: 올리는 끝 무렵 화면이 어두워졌다가 뷰파인더가 밝아짐
        float r = raise(pt), dark = 0.0F;
        if (on && !vf && r > 0.55F) dark = (r - 0.55F) / 0.45F;
        else if (vf && vfTicks < 3) dark = 1.0F - (vfTicks + pt) / 3.0F;
        dark = Math.max(0.0F, Math.min(1.0F, dark * dark * (3.0F - 2.0F * dark)));
        if (!vf && flash == 0 && dark <= 0.0F) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        if (vf) {
            int[] f = frame(w, h);
            int x0 = f[0], y0 = f[1], x1 = f[0] + f[2], y1 = f[1] + f[3];
            g.fill(0, 0, w, y0, 0xFF000000);
            g.fill(0, y1, w, h, 0xFF000000);
            g.fill(0, y0, x0, y1, 0xFF000000);
            g.fill(x1, y0, w, y1, 0xFF000000);
            int L = Math.max(16, f[2] / 22), m = Math.max(10, f[2] / 36);
            g.fill(x0 + m, y0 + m, x0 + m + L, y0 + m + 1, WHITE); g.fill(x0 + m, y0 + m, x0 + m + 1, y0 + m + L, WHITE);
            g.fill(x1 - m - L, y0 + m, x1 - m, y0 + m + 1, WHITE); g.fill(x1 - m - 1, y0 + m, x1 - m, y0 + m + L, WHITE);
            g.fill(x0 + m, y1 - m - 1, x0 + m + L, y1 - m, WHITE); g.fill(x0 + m, y1 - m - L, x0 + m + 1, y1 - m, WHITE);
            g.fill(x1 - m - L, y1 - m - 1, x1 - m, y1 - m, WHITE); g.fill(x1 - m - 1, y1 - m - L, x1 - m, y1 - m, WHITE);
            int cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, a = Math.max(8, f[3] / 14);
            g.fill(cx - a, cy, cx + a + 1, cy + 1, 0xC0FFFFFF);
            g.fill(cx, cy - a, cx + 1, cy + a + 1, 0xC0FFFFFF);
            Minecraft mc = Minecraft.getInstance();
            flashIcon(g, x0 + m + L / 2 + 4, y0 + m + 3);
            int n = mc.player == null ? 0 : CameraItem.photos(camera(mc.player)).size();
            String cnt = (CameraItem.MAX - n) + "";
            g.drawString(mc.font, cnt, x1 - m - L / 2 - 6 - mc.font.width(cnt), y0 + m + 4, n >= CameraItem.MAX ? 0xFFFF6060 : WHITE, false);
            LocalDateTime t = LocalDateTime.now();
            String date = String.format("%04d.%02d.%02d.%02d.%02d", t.getYear() + 1200, t.getMonthValue(), t.getDayOfMonth(), t.getHour(), t.getMinute());
            segText(g, date, x1 - m - L / 2 - 4, y1 - m - 14, WHITE);
            g.drawString(mc.font, String.format("x%.1f", zoom), x0 + m + L / 2 + 4, y1 - m - 13, WHITE, false);
        }
        if (dark > 0.0F) g.fill(0, 0, w, h, ((int) (dark * 255.0F)) << 24);
        if (flash > 0) g.fill(0, 0, w, h, (Math.min(255, flash * (flashOn ? 50 : 70))) << 24 | 0xFFFFFF);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        on = false;
        shoot = false;
        raise = raiseO = 0.0F;
        vfTicks = 0;
    }
}
