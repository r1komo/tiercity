package com.example.tiercity.client;

import com.example.tiercity.TierCityMod;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** 새 세계 만들기 화면을 처음 열 때 세계 유형을 '층상 도시'로 골라 둔다(기본값인 '기본'일 때만, 사용자가 바꾼 것은 그대로). */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, value = Dist.CLIENT)
public final class DefaultWorldType {
    private DefaultWorldType() {}

    private static final ResourceLocation PRESET = new ResourceLocation(TierCityMod.MODID, "layered_city");
    private static final Set<CreateWorldScreen> DONE = Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post e) {
        if (!(e.getScreen() instanceof CreateWorldScreen s) || !DONE.add(s)) return;
        WorldCreationUiState ui = s.getUiState();
        WorldCreationUiState.WorldTypeEntry cur = ui.getWorldType();
        if (cur == null || !cur.preset().is(WorldPresets.NORMAL)) return;
        for (WorldCreationUiState.WorldTypeEntry t : ui.getNormalPresetList()) {
            if (t.preset().is(PRESET)) {
                ui.setWorldType(t);
                return;
            }
        }
    }
}
