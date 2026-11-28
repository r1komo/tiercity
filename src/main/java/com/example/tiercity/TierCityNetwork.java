package com.example.tiercity;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

/** 클라이언트 → 서버 메시지(소총 사격). */
public final class TierCityNetwork {
    private TierCityNetwork() {}

    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(TierCityMod.MODID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    static void register() {
        CHANNEL.messageBuilder(FireRifle.class, 0, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, buf) -> {})
                .decoder(buf -> new FireRifle())
                .consumerMainThread(FireRifle::handle)
                .add();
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
}
