package com.greatsheep.client;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.ModRegistry;
import com.greatsheep.client.model.ModelSpecs;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.SheepRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = GreatSheepMod.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    public static final ModelLayerLocation P1 = layer("p1"), P2 = layer("p2"), P3 = layer("p3"), SPIRIT = layer("spirit");

    private static ModelLayerLocation layer(String n) { return new ModelLayerLocation(new ResourceLocation(GreatSheepMod.MOD_ID, n), "main"); }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(P1, ModelSpecs::p1);
        e.registerLayerDefinition(P2, ModelSpecs::p2);
        e.registerLayerDefinition(P3, ModelSpecs::p3);
        e.registerLayerDefinition(SPIRIT, ModelSpecs::spirit);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(ModRegistry.PET.get(), SheepRenderer::new);
        e.registerEntityRenderer(ModRegistry.BOSS.get(), BossRenderer::new);
        e.registerEntityRenderer(ModRegistry.SPIRIT.get(), SpiritRenderer::new);
        e.registerEntityRenderer(ModRegistry.WOOL_ORB.get(), WoolOrbRenderer::new);
    }
}
