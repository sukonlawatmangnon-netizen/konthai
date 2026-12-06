package com.greatsheep.client;

import com.greatsheep.client.model.BossModel;
import com.greatsheep.entity.GreatSheepBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Swirling purple energy shell around the boss (like a charged creeper, but way cooler). */
public class AuraLayer extends RenderLayer<GreatSheepBoss, BossModel<GreatSheepBoss>> {
    private static final ResourceLocation SWIRL = new ResourceLocation("textures/entity/creeper/creeper_armor.png");

    public AuraLayer(RenderLayerParent<GreatSheepBoss, BossModel<GreatSheepBoss>> parent) { super(parent); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, GreatSheepBoss e, float ls, float lsa, float pt, float age, float yaw, float pitch) {
        if (e.isInvisible()) return;
        float t = age * 0.012f;
        int ph = e.getPhase();
        float r = ph == 3 ? 0.75f : 0.55f, g = ph == 3 ? 0.25f : 0.12f, b = 1.0f;
        float pulse = 0.75f + 0.25f * (float) Math.sin(age * 0.15f);
        ps.pushPose();
        float s = 1.035f + 0.01f * (float) Math.sin(age * 0.2f);
        ps.scale(s, s, s);
        getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.energySwirl(SWIRL, t % 1f, (t * 0.8f) % 1f)), 0xF000F0,
                OverlayTexture.NO_OVERLAY, r * pulse, g * pulse, b * pulse, 1f);
        ps.popPose();
    }
}
