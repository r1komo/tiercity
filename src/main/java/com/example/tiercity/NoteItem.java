package com.example.tiercity;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 쪽지·일기(옛 사람들이 남긴 글). NBT: Layer(층), Series(연작/단편 id, "*" = 아직 안 정한 단편), Kind(그림), Part(읽은 뒤 정해지는 편 번호).
 * 연작은 플레이어마다 1편부터 순서대로: 처음 읽을 때(우클릭) 그 플레이어가 아직 안 읽은 다음 편이 정해진다(영구 태그 tiercity_notes).
 * 이미 다 읽은 연작이면 같은 층의 다른 연작 다음 편, 그것도 없으면 안 읽은 단편. 글은 lang note.tiercity.<id>.<편>(tools/notes/make_notes.py).
 */
public class NoteItem extends Item {
    static final String LAYER = "Layer", SERIES = "Series", KIND = "Kind", PART = "Part", PROGRESS = "tiercity_notes";

    public NoteItem(Properties p) { super(p); }

    @Nullable
    static NoteData.Entry entry(String id) {
        for (NoteData.Entry e : NoteData.ALL) if (e.id().equals(id)) return e;
        return null;
    }

    /** 읽었으면 {id, 편}, 아니면 null. */
    @Nullable
    public static String[] read(ItemStack s) {
        CompoundTag t = s.getTag();
        if (t == null || !t.contains(PART) || entry(t.getString(SERIES)) == null) return null;
        return new String[]{t.getString(SERIES), Integer.toString(t.getInt(PART))};
    }

    public static int kind(ItemStack s) { return s.hasTag() ? s.getTag().getInt(KIND) : 0; }

    /** 연작이면 전체 편 수, 단편이면 0. */
    public static int total(String id) {
        NoteData.Entry e = entry(id);
        return e == null || e.single() ? 0 : e.parts();
    }

    @Override
    public Component getName(ItemStack s) {
        String[] r = read(s);
        if (r == null) return Component.translatable("item.tiercity.note.kind" + kind(s));
        Component title = Component.translatable("note.tiercity." + r[0] + ".title");
        int n = total(r[0]);
        return n > 0 ? Component.translatable("item.tiercity.note.titled", title, r[1], n) : title;
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        String[] r = read(s);
        if (r == null) tip.add(Component.translatable("item.tiercity.note.unread").withStyle(ChatFormatting.DARK_GRAY));
        else if (total(r[0]) > 0) tip.add(Component.translatable("item.tiercity.note.part", r[1], total(r[0])).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack s = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp && read(s) == null) assign(sp, s);
        if (level.isClientSide) com.example.tiercity.client.NoteScreen.open(hand);
        player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.0F);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    private static CompoundTag progress(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag prog = data.getCompound(PROGRESS);
        data.put(PROGRESS, prog);
        root.put(Player.PERSISTED_NBT_TAG, data);
        return prog;
    }

    /** 처음 읽을 때: 이 플레이어 기준으로 다음 편(또는 안 읽은 단편)을 정한다. */
    static void assign(ServerPlayer p, ItemStack s) {
        CompoundTag t = s.getOrCreateTag();
        CompoundTag prog = progress(p);
        String layer = t.contains(LAYER) ? t.getString(LAYER) : "ruins";
        RandomSource rnd = p.getRandom();
        NoteData.Entry e = entry(t.getString(SERIES));
        boolean single = "*".equals(t.getString(SERIES)) || e != null && e.single();
        if (!single && (e == null || prog.getInt(e.id()) >= e.parts())) {             // 다 읽은 연작이면 같은 층의 다른 연작
            List<NoteData.Entry> open = unfinished(prog, layer);
            e = open.isEmpty() ? null : open.get(rnd.nextInt(open.size()));
        }
        if (!single && e != null) {
            int next = prog.getInt(e.id()) + 1;
            prog.putInt(e.id(), next);
            set(t, e, next);
            return;
        }
        List<NoteData.Entry> singles = new ArrayList<>(), unseen = new ArrayList<>();
        for (NoteData.Entry x : NoteData.ALL) {
            if (!x.single() || !x.layer().equals(layer)) continue;
            singles.add(x);
            if (!prog.getBoolean("s:" + x.id())) unseen.add(x);
        }
        List<NoteData.Entry> from = !unseen.isEmpty() ? unseen : singles;
        if (from.isEmpty()) return;
        e = from.get(rnd.nextInt(from.size()));
        prog.putBoolean("s:" + e.id(), true);
        set(t, e, 1);
    }

    private static void set(CompoundTag t, NoteData.Entry e, int part) {
        t.putString(SERIES, e.id());
        t.putInt(KIND, e.kind());
        t.putInt(PART, part);
    }

    private static List<NoteData.Entry> unfinished(@Nullable CompoundTag prog, String layer) {
        List<NoteData.Entry> out = new ArrayList<>();
        for (NoteData.Entry x : NoteData.ALL) {
            if (!x.single() && x.layer().equals(layer) && (prog == null || prog.getInt(x.id()) < x.parts())) out.add(x);
        }
        return out;
    }

    /**
     * 루트 함수 tiercity:note {"layer": "..."}: 통을 연 플레이어가 아직 다 읽지 않은 이 층 연작 하나(65%) 또는 단편.
     * 편 번호는 읽을 때 정하므로 통에 남겨 두어도 순서가 꼬이지 않는다.
     */
    public static class Loot extends LootItemConditionalFunction {
        final String layer;

        Loot(LootItemCondition[] conds, String layer) {
            super(conds);
            this.layer = layer;
        }

        @Override
        public LootItemFunctionType getType() { return TierCityMod.NOTE_LOOT.get(); }

        @Override
        protected ItemStack run(ItemStack s, LootContext ctx) {
            Entity who = ctx.getParamOrNull(LootContextParams.THIS_ENTITY);
            CompoundTag prog = who instanceof ServerPlayer sp ? progress(sp) : null;
            List<NoteData.Entry> open = unfinished(prog, layer);
            CompoundTag t = s.getOrCreateTag();
            t.putString(LAYER, layer);
            if (!open.isEmpty() && ctx.getRandom().nextFloat() < 0.65F) {
                NoteData.Entry e = open.get(ctx.getRandom().nextInt(open.size()));
                t.putString(SERIES, e.id());
                t.putInt(KIND, e.kind());
            } else {
                t.putString(SERIES, "*");
                List<NoteData.Entry> singles = new ArrayList<>();
                for (NoteData.Entry x : NoteData.ALL) if (x.single() && x.layer().equals(layer)) singles.add(x);
                t.putInt(KIND, singles.isEmpty() ? 0 : singles.get(ctx.getRandom().nextInt(singles.size())).kind());
            }
            return s;
        }

        public static class Serializer extends LootItemConditionalFunction.Serializer<Loot> {
            @Override
            public void serialize(JsonObject json, Loot f, JsonSerializationContext ctx) {
                super.serialize(json, f, ctx);
                json.addProperty("layer", f.layer);
            }

            @Override
            public Loot deserialize(JsonObject json, JsonDeserializationContext ctx, LootItemCondition[] conds) {
                return new Loot(conds, GsonHelper.getAsString(json, "layer", "ruins"));
            }
        }
    }
}
