package com.example.tiercity;

import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

/** 소총 사격, 카메라 사진 올리기·받기·인화·삭제. */
public final class TierCityNetwork {
    private TierCityNetwork() {}

    private static final String VERSION = "2";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TierCityMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);
    /** 클라이언트 → 서버 한 묶음 크기(바닐라 한도 32767 아래). */
    public static final int PART = 30000;

    static void register() {
        CHANNEL.messageBuilder(FireRifle.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, buf) -> {})
                .decoder(buf -> new FireRifle())
                .consumerMainThread(FireRifle::handle)
                .add();
        CHANNEL.messageBuilder(PhotoPart.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder(PhotoPart::write).decoder(PhotoPart::read).consumerMainThread(PhotoPart::handle).add();
        CHANNEL.messageBuilder(PhotoRequest.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> b.writeUtf(m.id, 32)).decoder(b -> new PhotoRequest(b.readUtf(32)))
                .consumerMainThread(PhotoRequest::handle).add();
        CHANNEL.messageBuilder(PhotoData.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeUtf(m.id, 32); b.writeByteArray(m.data); })
                .decoder(b -> new PhotoData(b.readUtf(32), b.readByteArray(PhotoStore.MAX_BYTES)))
                .consumerMainThread(PhotoData::handle).add();
        CHANNEL.messageBuilder(CameraAction.class, 4, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> { b.writeVarInt(m.action); b.writeVarInt(m.index); })
                .decoder(b -> new CameraAction(b.readVarInt(), b.readVarInt()))
                .consumerMainThread(CameraAction::handle).add();
        CHANNEL.messageBuilder(CameraMode.class, 5, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> b.writeBoolean(m.on)).decoder(b -> new CameraMode(b.readBoolean()))
                .consumerMainThread(CameraMode::handle).add();
        CHANNEL.messageBuilder(CameraPose.class, 6, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeVarInt(m.entity); b.writeBoolean(m.on); })
                .decoder(b -> new CameraPose(b.readVarInt(), b.readBoolean()))
                .consumerMainThread(CameraPose::handle).add();
    }

    /** 왼쪽 클릭으로 소총을 쐈음(판정은 서버가 한다). */
    public record FireRifle() {
        static void handle(FireRifle m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p == null) return;
            ItemStack s = p.getMainHandItem();
            if (s.getItem() instanceof RifleItem) RifleItem.fire(p.level(), p, s);
        }
    }

    // ---------------- 카메라 ----------------
    static ItemStack heldCamera(ServerPlayer p) {
        for (InteractionHand h : InteractionHand.values()) if (p.getItemInHand(h).getItem() instanceof CameraItem) return p.getItemInHand(h);
        return ItemStack.EMPTY;
    }

    private static final Map<UUID, ByteArrayOutputStream> UPLOADS = new HashMap<>();
    private static final Map<UUID, Integer> UPLOAD_NONCE = new HashMap<>();

    /** 찍은 사진(PNG)을 몇 조각으로 나눠 올린다. 마지막 조각을 받으면 저장하고 든 카메라에 번호를 붙인다. */
    public record PhotoPart(int nonce, int index, int total, byte[] data) {
        void write(FriendlyByteBuf b) { b.writeVarInt(nonce); b.writeVarInt(index); b.writeVarInt(total); b.writeByteArray(data); }

        static PhotoPart read(FriendlyByteBuf b) { return new PhotoPart(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readByteArray(PART)); }

        static void handle(PhotoPart m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p == null || m.total < 1 || m.total > 8 || m.index < 0 || m.index >= m.total) return;
            UUID u = p.getUUID();
            if (m.index == 0) {
                UPLOADS.put(u, new ByteArrayOutputStream());
                UPLOAD_NONCE.put(u, m.nonce);
            }
            ByteArrayOutputStream out = UPLOADS.get(u);
            if (out == null || !Integer.valueOf(m.nonce).equals(UPLOAD_NONCE.get(u))) return;
            out.writeBytes(m.data);
            if (out.size() > PhotoStore.MAX_BYTES) { UPLOADS.remove(u); return; }
            if (m.index != m.total - 1) return;
            UPLOADS.remove(u);
            byte[] png = out.toByteArray();
            ItemStack cam = heldCamera(p);
            if (cam.isEmpty() || !PhotoStore.isPng(png)) return;
            if (CameraItem.photos(cam).size() >= CameraItem.MAX) {
                p.displayClientMessage(Component.translatable("tiercity.camera.full"), true);
                return;
            }
            String id = Long.toHexString(ThreadLocalRandom.current().nextLong() & Long.MAX_VALUE);
            try {
                PhotoStore.save(p.server, id, png);
            } catch (java.io.IOException e) {
                TierCityMod.LOGGER.warn("photo save failed", e);
                return;
            }
            CameraItem.addPhoto(cam, id);
            p.level().playSound(p, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.8F);
        }
    }

    /** 사진 이미지를 달라(목록·액자·사진 아이템을 그릴 때). */
    public record PhotoRequest(String id) {
        static void handle(PhotoRequest m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p == null || !PhotoStore.validId(m.id)) return;
            byte[] b = PhotoStore.load(p.server, m.id);
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new PhotoData(m.id, b == null ? new byte[0] : b));
        }
    }

    public record PhotoData(String id, byte[] data) {
        static void handle(PhotoData m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.tiercity.client.PhotoTextures.accept(m.id, m.data));
        }
    }

    /** 뷰파인더를 켰다/껐다(다른 사람에게 카메라를 얼굴에 댄 모습을 보여 주려고 전달). */
    public record CameraMode(boolean on) {
        static void handle(CameraMode m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p != null) CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> p), new CameraPose(p.getId(), m.on));
        }
    }

    public record CameraPose(int entity, boolean on) {
        static void handle(CameraPose m, Supplier<NetworkEvent.Context> ctx) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.example.tiercity.client.CameraLayer.setRaised(m.entity, m.on));
        }
    }

    /** 사진 목록에서: 0 = 인화(종이 1장 → 사진 아이템), 1 = 삭제. */
    public record CameraAction(int action, int index) {
        static void handle(CameraAction m, Supplier<NetworkEvent.Context> ctx) {
            ServerPlayer p = ctx.get().getSender();
            if (p == null) return;
            ItemStack cam = heldCamera(p);
            ListTag l = CameraItem.photos(cam);
            if (cam.isEmpty() || m.index < 0 || m.index >= l.size()) return;
            String id = l.getString(m.index);
            if (m.action == 0) {
                if (!p.getAbilities().instabuild) {
                    int slot = p.getInventory().findSlotMatchingItem(new ItemStack(Items.PAPER));
                    if (slot < 0) {
                        p.displayClientMessage(Component.translatable("tiercity.camera.no_paper"), true);
                        return;
                    }
                    p.getInventory().getItem(slot).shrink(1);
                }
                ItemStack photo = new ItemStack(TierCityMod.PHOTO.get());
                photo.getOrCreateTag().putString(PhotoItem.TAG, id);
                if (!p.getInventory().add(photo)) p.drop(photo, false);
                p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
            } else if (m.action == 1) {
                l.remove(m.index);
                cam.getOrCreateTag().put(CameraItem.TAG, l);
            }
        }
    }
}
