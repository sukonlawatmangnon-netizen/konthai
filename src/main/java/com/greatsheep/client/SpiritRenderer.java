package com.greatsheep.client;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.client.model.BossModel;
import com.greatsheep.client.model.ModelSpecs;
import com.greatsheep.entity.SpiritSheep;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class SpiritRenderer extends MobRenderer<SpiritSheep, BossModel<SpiritSheep>> {
    private static final ResourceLocation TEX = new ResourceLocation(GreatSheepMod.MOD_ID, "textures/entity/spirit.png");
    private static final ResourceLocation GLOW = new ResourceLocation(GreatSheepMod.MOD_ID, "textures/entity/spirit_glow.png");

    public SpiritRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BossModel<>(ctx.bakeLayer(ClientSetup.SPIRIT), ModelSpecs.PATHS_SPIRIT, 4), 0.3f);
        this.addLayer(new GlowLayer<>(this, e -> GLOW));
    }

    @Override public ResourceLocation getTextureLocation(SpiritSheep e) { return TEX; }

    @Override
    protected RenderType getRenderType(SpiritSheep e, boolean body, boolean translucent, boolean glowing) {
        return RenderType.entityTranslucent(TEX);
    }

    @Override protected void scale(SpiritSheep e, PoseStack ps, float pt) { ps.scale(1.5f, 1.5f, 1.5f); }
    @Override protected boolean shouldShowName(SpiritSheep e) { return false; }
    @Override protected float getFlipDegrees(SpiritSheep e) { return 0f; }
}
