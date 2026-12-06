package com.greatsheep.client;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.client.model.BossModel;
import com.greatsheep.client.model.ModelSpecs;
import com.greatsheep.entity.GreatSheepBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BossRenderer extends MobRenderer<GreatSheepBoss, BossModel<GreatSheepBoss>> {
    private static final ResourceLocation[] TEX = {tex("p1"), tex("p2"), tex("p3")};
    private static final ResourceLocation[] GLOW = {tex("p1_glow"), tex("p2_glow"), tex("p3_glow")};
    private final BossModel<GreatSheepBoss>[] models;

    private static ResourceLocation tex(String n) { return new ResourceLocation(GreatSheepMod.MOD_ID, "textures/entity/" + n + ".png"); }

    @SuppressWarnings("unchecked")
    public BossRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new BossModel<>(ctx.bakeLayer(ClientSetup.P1), ModelSpecs.PATHS_P1, 1), 1.5f);
        models = new BossModel[]{this.model,
                new BossModel<>(ctx.bakeLayer(ClientSetup.P2), ModelSpecs.PATHS_P2, 2),
                new BossModel<>(ctx.bakeLayer(ClientSetup.P3), ModelSpecs.PATHS_P3, 3)};
        this.addLayer(new GlowLayer<>(this, e -> GLOW[Mth.clamp(e.getPhase(), 1, 3) - 1]));
        this.addLayer(new AuraLayer(this));
    }

    @Override
    public void render(GreatSheepBoss e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        int ph = Mth.clamp(e.getPhase(), 1, 3);
        this.model = models[ph - 1];
        this.shadowRadius = ph == 1 ? 1.4f : ph == 2 ? 4.0f : 6.0f;
        super.render(e, yaw, pt, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(GreatSheepBoss e) { return TEX[Mth.clamp(e.getPhase(), 1, 3) - 1]; }

    @Override
    protected void scale(GreatSheepBoss e, PoseStack ps, float pt) {
        int ph = e.getPhase();
        float s = ph == 2 ? 2.6f : ph == 3 ? 3.2f : 1.15f;
        if (ph == 1 && e.tickCount < 100) s *= 0.55f + 0.45f * Mth.clamp((e.tickCount + pt) / 90f, 0f, 1f);
        if (e.deathTime > 150) s *= Math.max(0.02f, 1f - (e.deathTime + pt - 150f) / 50f);
        ps.scale(s, s, s);
    }

    @Override protected float getFlipDegrees(GreatSheepBoss e) { return 0f; }
    @Override protected boolean shouldShowName(GreatSheepBoss e) { return false; }
}
