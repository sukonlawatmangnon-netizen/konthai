package com.greatsheep.client;

import com.greatsheep.client.model.BossModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.Function;

/** Emissive (full-bright) overlay: glowing eyes, runes, veins, halos. */
public class GlowLayer<T extends LivingEntity> extends RenderLayer<T, BossModel<T>> {
    private final Function<T, ResourceLocation> tex;

    public GlowLayer(RenderLayerParent<T, BossModel<T>> parent, Function<T, ResourceLocation> tex) {
        super(parent);
        this.tex = tex;
    }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float ls, float lsa, float pt, float age, float yaw, float pitch) {
        if (e.isInvisible()) return;
        getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(tex.apply(e))), 0xF000F0, OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
    }
}
