package com.example.tiercity.client;

import com.example.tiercity.TierCityMod;
import com.example.tiercity.TierCityNetwork;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 사진 이미지 캐시: 처음 필요할 때 서버에 요청하고, 받으면 텍스처로 등록한다. */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class PhotoTextures {
    private PhotoTextures() {}

    public static final int W = 160, H = 120;
    public static final ResourceLocation BLANK = new ResourceLocation(TierCityMod.MODID, "textures/item/photo_blank.png");
    private static final Map<String, ResourceLocation> LOADED = new HashMap<>();
    private static final Set<String> ASKED = new HashSet<>();

    /** 텍스처(아직 없으면 요청하고 null). */
    @Nullable
    public static ResourceLocation get(@Nullable String id) {
        if (id == null) return null;
        ResourceLocation r = LOADED.get(id);
        if (r == null && ASKED.add(id)) TierCityNetwork.CHANNEL.sendToServer(new TierCityNetwork.PhotoRequest(id));
        return r;
    }

    public static void accept(String id, byte[] data) {
        if (data.length == 0 || LOADED.containsKey(id)) return;
        try {
            NativeImage img = NativeImage.read(new ByteArrayInputStream(data));
            ResourceLocation loc = new ResourceLocation(TierCityMod.MODID, "photo/" + id);
            Minecraft.getInstance().getTextureManager().register(loc, new DynamicTexture(img));
            LOADED.put(id, loc);
        } catch (Exception e) {
            TierCityMod.LOGGER.warn("photo {} unreadable", id);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        for (ResourceLocation r : LOADED.values()) Minecraft.getInstance().getTextureManager().release(r);
        LOADED.clear();
        ASKED.clear();
    }
}
