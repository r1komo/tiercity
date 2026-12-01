package com.example.tiercity.client;

import com.example.tiercity.TierCityMod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 클라이언트 등록: 반궤도 차량 모델과 렌더러. */
@Mod.EventBusSubscriber(modid = TierCityMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class TierCityClientSetup {
    private TierCityClientSetup() {}

    /** 쪽지 종류(0~3)별 그림: models/item/note.json의 overrides. */
    @SubscribeEvent
    public static void setup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> net.minecraft.client.renderer.item.ItemProperties.register(TierCityMod.NOTE.get(),
                new net.minecraft.resources.ResourceLocation(TierCityMod.MODID, "kind"),
                (stack, level, entity, seed) -> com.example.tiercity.NoteItem.kind(stack) / 10.0F));
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HalftrackModel.LAYER, HalftrackModel::createLayer);
        event.registerLayerDefinition(ImprovedFishRenderer.LAYER, ImprovedFishRenderer::createLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TierCityMod.HALFTRACK.get(), HalftrackRenderer::new);
        event.registerEntityRenderer(TierCityMod.FISH.get(), ImprovedFishRenderer::new);
        event.registerEntityRenderer(TierCityMod.MACHINE.get(), MachineRenderer::new);
        event.registerEntityRenderer(TierCityMod.CARETAKER.get(), CaretakerRenderer::new);
        event.registerEntityRenderer(TierCityMod.ELEVATOR.get(), ElevatorRenderer::new);
    }
}
