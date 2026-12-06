package com.greatsheep.client;

import com.greatsheep.entity.WoolOrb;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;

/** A big spinning black-wool cube with crying-obsidian spikes poking through its corners. */
public class WoolOrbRenderer extends EntityRenderer<WoolOrb> {
    public WoolOrbRenderer(EntityRendererProvider.Context ctx) { super(ctx); this.shadowRadius = 0f; }

    @Override
    public void render(WoolOrb e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        float t = e.tickCount + pt;
        var br = Minecraft.getInstance().getBlockRenderer();
        ps.pushPose();
        ps.translate(0, 1.2, 0);
        ps.mulPose(Axis.YP.rotationDegrees(t * 7f));
        ps.mulPose(Axis.XP.rotationDegrees(t * 4.5f));
        ps.pushPose();
        ps.scale(2.0f, 2.0f, 2.0f);
        ps.translate(-0.5, -0.5, -0.5);
        br.renderSingleBlock(Blocks.BLACK_WOOL.defaultBlockState(), ps, buf, 0xF000F0, OverlayTexture.NO_OVERLAY);
        ps.popPose();
        ps.mulPose(Axis.YP.rotationDegrees(45f));
        ps.mulPose(Axis.ZP.rotationDegrees(45f));
        ps.scale(1.75f, 1.75f, 1.75f);
        ps.translate(-0.5, -0.5, -0.5);
        br.renderSingleBlock(Blocks.CRYING_OBSIDIAN.defaultBlockState(), ps, buf, 0xF000F0, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    @Override public ResourceLocation getTextureLocation(WoolOrb e) { return InventoryMenu.BLOCK_ATLAS; }
}
