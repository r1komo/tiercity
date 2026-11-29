package com.example.tiercity.client;

import com.example.tiercity.CameraItem;
import com.example.tiercity.TierCityNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * 카메라 뒷면을 들여다보는 화면: 옅은 회녹색 몸통, 윗면 다이얼·버튼, 왼쪽 위 뷰파인더 창과 月 L-700 표시,
 * 큰 화면 안에 찍은 사진. 오른쪽 버튼으로 넘겨 보고, 인화(종이 1장)하거나 지운다. 방향키로도 넘긴다.
 */
public class CameraScreen extends Screen {
    private int index = Integer.MAX_VALUE;                 // 처음엔 마지막(가장 최근) 사진
    private Button prev, next, print, delete;
    private int bx, by, bw, bh;                            // 몸통
    private int lx, ly, lw, lh;                            // 화면

    public CameraScreen() { super(Component.translatable("item.tiercity.camera")); }

    private ListTag photos() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? new ListTag() : CameraItem.photos(CameraClient.camera(mc.player));
    }

    @Override
    protected void init() {
        bw = Math.min(width - 24, 460);
        bh = Math.min(height - 40, (int) (bw * 0.56F));
        bw = Math.min(bw, (int) (bh / 0.56F));
        bx = (width - bw) / 2;
        by = (height - bh) / 2 + 8;
        int side = Math.max(86, bw / 4);                    // 오른쪽 버튼 칸
        lw = bw - side - 24;
        lh = lw * 9 / 16;
        if (lh > bh - 44) { lh = bh - 44; lw = lh * 16 / 9; }
        lx = bx + 12;
        ly = by + bh - lh - 12;
        int rx = bx + bw - side + 2, rw = side - 14, y = ly;
        prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> index--).bounds(rx, y, rw / 2 - 2, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> index++).bounds(rx + rw / 2 + 2, y, rw / 2 - 2, 20).build());
        print = addRenderableWidget(Button.builder(Component.translatable("tiercity.camera.print"),
                b -> TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.CameraAction(0, index))).bounds(rx, y + 26, rw, 20).build());
        delete = addRenderableWidget(Button.builder(Component.translatable("tiercity.camera.delete"), b -> {
            TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.CameraAction(1, index));
            if (index > 0) index--;
        }).bounds(rx, y + 52, rw, 20).build());
    }

    @Override
    public void tick() {
        int n = photos().size();
        index = Math.max(0, Math.min(index, n - 1));
        prev.active = index > 0;
        next.active = index < n - 1;
        print.active = delete.active = n > 0;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 263) { index = Math.max(0, index - 1); return true; }
        if (key == 262) { index++; return true; }
        return super.keyPressed(key, scan, mods);
    }

    private static void circle(GuiGraphics g, int cx, int cy, int r, int c) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, c);
        }
    }

    private void body(GuiGraphics g) {
        int edge = 0xFF7E857C, face = 0xFFC6CCC2, dark = 0xFF2A2D2A;
        // 윗면 다이얼·버튼(몸통 위로 살짝 보임)
        int top = by;
        circle(g, bx + bw / 8, top - 2, bw / 22, edge);
        circle(g, bx + bw / 8, top - 2, bw / 22 - 2, 0xFFB4BAB0);
        g.fill(bx + bw / 4, top - 6, bx + bw / 4 + bw / 10, top + 2, edge);
        g.fill(bx + bw / 4 + 1, top - 5, bx + bw / 4 + bw / 10 - 1, top + 2, 0xFFB4BAB0);
        circle(g, bx + bw * 3 / 5, top - 1, bw / 30, edge);
        circle(g, bx + bw * 7 / 10, top - 1, bw / 30, edge);
        circle(g, bx + bw * 7 / 8, top - 1, bw / 34, edge);
        // 몸통(양끝 둥글게)
        g.fill(bx + 4, by, bx + bw - 4, by + bh, edge);
        g.fill(bx, by + 4, bx + bw, by + bh - 4, edge);
        g.fill(bx + 5, by + 1, bx + bw - 5, by + bh - 1, face);
        g.fill(bx + 1, by + 5, bx + bw - 1, by + bh - 5, face);
        // 끈 고리
        g.fill(bx + bw - 2, by + bh / 4, bx + bw + 4, by + bh / 4 + 10, 0xFF5A5F58);
        g.fill(bx + bw + 1, by + bh / 4 + 8, bx + bw + 4, by + bh, 0xFF1C1C1E);
        // 뷰파인더 창과 로고
        int vx = lx + lw / 7, vy = by + 8;
        g.fill(vx - 2, vy - 2, vx + 28, vy + 18, dark);
        g.fill(vx, vy, vx + 26, vy + 16, 0xFF5E7480);
        g.fill(vx + 2, vy + 2, vx + 10, vy + 6, 0xFF8FA6B0);
        int ox = vx + 38;
        g.fill(ox, vy + 1, ox + 14, vy + 15, dark);
        g.fill(ox + 1, vy + 2, ox + 13, vy + 14, 0xFFE4E6E0);
        g.drawString(font, "月", ox + 3, vy + 4, 0xFF2A2D2A, false);
        g.drawString(font, "L-700", ox + 18, vy + 4, 0xFF3A3F3A, false);
        // 화면 테두리
        g.fill(lx - 4, ly - 4, lx + lw + 4, ly + lh + 4, 0xFF3C403C);
        g.fill(lx - 2, ly - 2, lx + lw + 2, ly + lh + 2, 0xFF0C0D0E);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        tick();
        body(g);
        ListTag l = photos();
        if (l.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("tiercity.camera.empty"), lx + lw / 2, ly + lh / 2 - 4, 0xFF8A9A90);
        } else {
            String id = l.getString(index);
            ResourceLocation tex = PhotoTextures.get(id);
            if (tex != null) {
                int[] s = PhotoTextures.size(id);
                int dw = lw, dh = lw * s[1] / s[0];
                if (dh > lh) { dh = lh; dw = lh * s[0] / s[1]; }
                g.blit(tex, lx + (lw - dw) / 2, ly + (lh - dh) / 2, dw, dh, 0, 0, s[0], s[1], s[0], s[1]);
            } else {
                g.drawCenteredString(font, "...", lx + lw / 2, ly + lh / 2 - 4, 0xFF8A9A90);
            }
            String c = (index + 1) + "/" + l.size();
            g.drawString(font, c, lx + lw - 4 - font.width(c), ly + lh - 11, 0xF0FFFFFF, true);
        }
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
