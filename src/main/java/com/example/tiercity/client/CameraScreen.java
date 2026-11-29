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

/** 카메라 뒷면 화면: 찍은 사진을 넘겨 보고, 골라서 인화(종이 1장)하거나 지운다. */
public class CameraScreen extends Screen {
    private int index = Integer.MAX_VALUE;                 // 처음엔 마지막(가장 최근) 사진
    private Button prev, next, print, delete;

    public CameraScreen() { super(Component.translatable("item.tiercity.camera")); }

    private ListTag photos() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? new ListTag() : CameraItem.photos(CameraClient.camera(mc.player));
    }

    private int[] area() {
        int dw = Math.min(width - 60, 320), dh = dw * 3 / 4;
        if (dh > height - 90) { dh = height - 90; dw = dh * 4 / 3; }
        return new int[]{(width - dw) / 2, 24, dw, dh};
    }

    @Override
    protected void init() {
        int[] a = area();
        int y = a[1] + a[3] + 12, cx = width / 2;
        prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> index--).bounds(cx - 160, y, 30, 20).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), b -> index++).bounds(cx + 130, y, 30, 20).build());
        print = addRenderableWidget(Button.builder(Component.translatable("tiercity.camera.print"),
                b -> TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.CameraAction(0, index))).bounds(cx - 122, y, 120, 20).build());
        delete = addRenderableWidget(Button.builder(Component.translatable("tiercity.camera.delete"), b -> {
            TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.CameraAction(1, index));
            if (index > 0) index--;
        }).bounds(cx + 2, y, 120, 20).build());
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

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        tick();
        ListTag l = photos();
        int[] a = area();
        if (l.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("tiercity.camera.empty"), width / 2, a[1] + a[3] / 2, 0xFFC8C8C8);
        } else {
            g.fill(a[0] - 5, a[1] - 5, a[0] + a[2] + 5, a[1] + a[3] + 5, 0xFF1A1A1A);
            ResourceLocation tex = PhotoTextures.get(l.getString(index));
            if (tex != null) g.blit(tex, a[0], a[1], a[2], a[3], 0, 0, PhotoTextures.W, PhotoTextures.H, PhotoTextures.W, PhotoTextures.H);
            else g.drawCenteredString(font, "...", width / 2, a[1] + a[3] / 2, 0xFF909090);
            g.drawCenteredString(font, (index + 1) + " / " + l.size(), width / 2, a[1] + a[3] + 18 + 20, 0xFFE0E0E0);
        }
        g.drawCenteredString(font, title, width / 2, 8, 0xFFFFFFFF);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
