package com.example.tiercity.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/** 인화한 사진을 크게 본다(아무 데나 누르면 닫힘). */
public class PhotoScreen extends Screen {
    @Nullable private final String id;

    public PhotoScreen(@Nullable String id) {
        super(Component.translatable("item.tiercity.photo"));
        this.id = id;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int[] sz = PhotoTextures.size(id);
        int dw = Math.min(width - 40, (height - 40) * sz[0] / sz[1]), dh = dw * sz[1] / sz[0];
        int x = (width - dw) / 2, y = (height - dh) / 2;
        g.fill(x - 8, y - 8, x + dw + 8, y + dh + 8, 0xFFEDE6D6);           // 인화지 흰 테두리
        ResourceLocation tex = PhotoTextures.get(id);
        if (tex != null) g.blit(tex, x, y, dw, dh, 0, 0, sz[0], sz[1], sz[0], sz[1]);
        else g.fill(x, y, x + dw, y + dh, 0xFF303030);
        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        onClose();
        return true;
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
