package com.example.tiercity.client;

import com.example.tiercity.NoteItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 쪽지 읽기: 종류마다 다른 종이(낡은 쪽지 / 줄 친 일기장 / 머리띠와 도장의 공고 / 모눈 기록지) 위에 제목과 글.
 * 든 아이템을 매 프레임 다시 읽으므로, 서버가 편 번호를 정해 보내 주면 바로 글이 나타난다. 아무 데나 누르면 닫힘.
 */
public class NoteScreen extends Screen {
    private final InteractionHand hand;

    public NoteScreen(InteractionHand hand) {
        super(Component.translatable("item.tiercity.note"));
        this.hand = hand;
    }

    public static void open(InteractionHand hand) { Minecraft.getInstance().setScreen(new NoteScreen(hand)); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        ItemStack s = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemInHand(hand);
        if (!(s.getItem() instanceof NoteItem)) { onClose(); return; }
        int kind = NoteItem.kind(s);
        String[] r = NoteItem.read(s);
        int w = Math.min(width - 40, 240), tw = w - 36;
        List<FormattedCharSequence> body = r == null ? List.of(Component.literal("…").getVisualOrderText())
                : font.split(Component.translatable("note.tiercity." + r[0] + "." + r[1]), tw);
        int lh = 11;
        int h = Math.min(height - 30, 64 + body.size() * lh + 14);
        int x = (width - w) / 2, y = (height - h) / 2;
        int paper = new int[]{0xFFDED2B2, 0xFFE6DEC4, 0xFFE8E4D6, 0xFFE2E0D2}[kind];
        int ink = 0xFF4A3E34;
        if (kind == 3) g.fill(x - 6, y - 10, x + w + 6, y + h + 6, 0xFF785638);           // 기록지 판
        g.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x66000000);                            // 그림자
        g.fill(x, y, x + w, y + h, paper);
        g.renderOutline(x, y, w, h, 0xFF96845F);
        int top = y + 14;
        switch (kind) {
            case 1 -> {                                                                    // 일기장: 붉은 여백선, 푸른 줄
                g.fill(x + 12, y, x + 13, y + h, 0xFFC46E64);
                for (int ly = y + 44 + lh - 2; ly < y + h - 4; ly += lh) g.fill(x + 4, ly, x + w - 4, ly + 1, 0x5596AAC4);
            }
            case 2 -> {                                                                    // 공고: 검은 머리띠, 붉은 도장
                g.fill(x + 6, y + 6, x + w - 6, y + 10, 0xFF3C3A38);
                g.renderOutline(x + w - 44, y + h - 40, 30, 30, 0xAAB03C34);
                g.renderOutline(x + w - 41, y + h - 37, 24, 24, 0x88B03C34);
            }
            case 3 -> {                                                                    // 기록지: 모눈, 위에 쇠 집게
                for (int gx = x + 8; gx < x + w - 4; gx += 12) g.fill(gx, y + 2, gx + 1, y + h - 2, 0x33A8BAAA);
                for (int gy = y + 8; gy < y + h - 4; gy += 12) g.fill(x + 2, gy, x + w - 2, gy + 1, 0x33A8BAAA);
                g.fill(x + w / 2 - 16, y - 8, x + w / 2 + 16, y + 4, 0xFF96969C);
            }
            default -> {                                                                   // 낡은 쪽지: 가운데 접힌 자국
                g.fill(x + 4, y + h / 2, x + w - 4, y + h / 2 + 1, 0x33000000);
            }
        }
        Component title = r == null ? s.getHoverName() : Component.translatable("note.tiercity." + r[0] + ".title");
        g.drawString(font, title, x + (w - font.width(title)) / 2, top, ink, false);
        int n = r == null ? 0 : NoteItem.total(r[0]);
        if (n > 0) {
            Component part = Component.translatable("item.tiercity.note.part", r[1], n);
            g.drawString(font, part, x + (w - font.width(part)) / 2, top + 12, 0xFF8A7A62, false);
        }
        int by = y + 44;
        for (FormattedCharSequence line : body) {
            if (by > y + h - lh) break;
            g.drawString(font, line, x + 18, by, ink, false);
            by += lh;
        }
        Component close = Component.translatable("note.tiercity.close");
        g.drawString(font, close, (width - font.width(close)) / 2, y + h + 10, 0xFFAAAAAA, false);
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
