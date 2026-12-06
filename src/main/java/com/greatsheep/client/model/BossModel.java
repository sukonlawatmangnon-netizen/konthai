package com.greatsheep.client.model;

import com.greatsheep.entity.GreatSheepBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/** One model class for all forms: kind 1 = golem sheep, 2/3 = quadruped guardian/king, 4 = spirit sheep. */
public class BossModel<T extends LivingEntity> extends EntityModel<T> {
    private static final float DEG = (float) Math.PI / 180f;
    private final ModelPart root;
    private final Map<String, ModelPart> parts = new HashMap<>();
    private final int kind;

    public BossModel(ModelPart root, Map<String, String> paths, int kind) {
        this.root = root;
        this.kind = kind;
        for (Map.Entry<String, String> en : paths.entrySet()) {
            ModelPart r = root;
            for (String s : en.getValue().split("/")) r = r.getChild(s);
            parts.put(en.getKey(), r);
        }
    }

    private void rot(String n, float x, float y, float z) {
        ModelPart m = parts.get(n);
        if (m != null) { m.xRot += x; m.yRot += y; m.zRot += z; }
    }

    private void pos(String n, float x, float y, float z) {
        ModelPart m = parts.get(n);
        if (m != null) { m.x += x; m.y += y; m.z += z; }
    }

    private static float smash(float t) {
        if (t < 20) return -Mth.clamp(t / 20f, 0f, 1f);
        if (t < 26) return -1 + 2f * Mth.clamp((t - 20f) / 6f, 0f, 1f);
        return Mth.clamp(1 - (t - 26f) / 14f, 0f, 1f);
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float walk = limbSwing * 0.6662f;
        float amt = Math.min(1f, limbSwingAmount);
        float hy = Mth.clamp(yaw, -50f, 50f) * DEG, hx = Mth.clamp(pitch, -35f, 35f) * DEG;
        int anim = 0;
        float at = 0;
        if (e instanceof GreatSheepBoss b) {
            anim = b.getAnim();
            at = b.animTicks + (age - (float) Math.floor(age));
        }
        if (kind == 1) golem(anim, at, walk, amt, hy, hx, age);
        else if (kind == 4) spirit(walk, amt, hy, hx, age);
        else quad(anim, at, walk, amt, hy, hx, age);
        if (e.deathTime > 0) {
            float k = e.deathTime / 60f;
            pos("body", Mth.sin(age * 2.7f) * k, 0, Mth.cos(age * 2.1f) * k);
        }
    }

    private void golem(int anim, float at, float walk, float amt, float hy, float hx, float age) {
        float la = Mth.cos(walk) * 1.2f * amt;
        rot("leg_l", la, 0, 0); rot("leg_r", -la, 0, 0);
        rot("arm_l", -la * 0.8f, 0, -0.05f); rot("arm_r", la * 0.8f, 0, 0.05f);
        rot("head", hx, hy, 0);
        float breathe = Mth.sin(age * 0.08f) * 0.5f;
        pos("body", 0, breathe, 0);
        switch (anim) {
            case GreatSheepBoss.ANIM_SMASH -> {
                float s = smash(at);
                float a = s < 0 ? s * 2.6f : s * 0.4f;
                rot("arm_l", a, 0, 0); rot("arm_r", a, 0, 0);
                rot("head", s * 0.4f, 0, 0); rot("body", s * 0.15f, 0, 0);
            }
            case GreatSheepBoss.ANIM_WINDUP -> {
                rot("body", 0.25f, 0, 0); rot("head", 0.5f, 0, 0);
                rot("arm_l", 0.7f, 0, 0); rot("arm_r", 0.7f, 0, 0);
                rot("leg_l", Mth.sin(at * 0.9f) * 0.5f, 0, 0);
            }
            case GreatSheepBoss.ANIM_CHARGE -> {
                float r = Mth.cos(at * 0.9f) * 1.1f;
                rot("body", 0.3f, 0, 0); rot("head", 0.5f, 0, 0);
                rot("arm_l", 1.0f, 0, 0); rot("arm_r", 1.0f, 0, 0);
                rot("leg_l", r, 0, 0); rot("leg_r", -r, 0, 0);
            }
            case GreatSheepBoss.ANIM_CHANNEL, GreatSheepBoss.ANIM_SUMMON -> {
                float w = Mth.sin(at * 0.4f) * 0.12f;
                rot("arm_l", -2.8f + w, 0, -0.35f); rot("arm_r", -2.8f - w, 0, 0.35f);
                rot("head", -0.5f, 0, 0); rot("body", -0.1f, 0, 0);
            }
            case GreatSheepBoss.ANIM_STUN -> {
                rot("body", 0.5f, 0, 0); rot("head", 0.7f, 0, 0);
                rot("arm_l", 0.3f, 0, 0); rot("arm_r", 0.3f, 0, 0);
            }
            default -> {}
        }
    }

    private void quad(int anim, float at, float walk, float amt, float hy, float hx, float age) {
        float a = Mth.cos(walk) * 1.0f * amt;
        rot("leg_fr", a, 0, 0); rot("leg_bl", a, 0, 0);
        rot("leg_fl", -a, 0, 0); rot("leg_br", -a, 0, 0);
        rot("head", hx, hy, 0);
        pos("body", 0, Mth.sin(age * 0.07f) * 0.6f, 0);
        rot("tail", 0, 0, Mth.sin(age * 0.1f) * 0.25f);
        float spin = 1f;
        switch (anim) {
            case GreatSheepBoss.ANIM_SMASH -> {
                float s = smash(at);
                rot("head", s * 0.9f, 0, 0);
                rot("leg_fr", s * 1.0f, 0, 0); rot("leg_fl", s * 1.0f, 0, 0);
                rot("body", s * 0.25f, 0, 0);
            }
            case GreatSheepBoss.ANIM_COMBO -> {
                float period = kind == 3 ? 10f : 14f;
                float s = Math.abs(Mth.sin(at * (float) Math.PI / period));
                rot("head", -0.5f + 1.4f * s, 0, 0);
                rot("leg_fr", -0.7f * s, 0, 0); rot("leg_fl", -0.7f * s, 0, 0);
                rot("body", -0.12f * (1 - s), 0, 0);
            }
            case GreatSheepBoss.ANIM_WINDUP -> {
                rot("head", 0.7f, 0, 0); rot("body", 0.08f, 0, 0);
                rot("leg_fr", -0.8f + Mth.sin(at * 0.9f) * 0.45f, 0, 0);
            }
            case GreatSheepBoss.ANIM_CHARGE -> {
                float r = Mth.cos(at * 0.9f) * 1.1f;
                rot("head", 0.6f, 0, 0); rot("body", 0.05f, 0, 0);
                rot("leg_fr", r, 0, 0); rot("leg_fl", r, 0, 0);
                rot("leg_br", -r, 0, 0); rot("leg_bl", -r, 0, 0);
            }
            case GreatSheepBoss.ANIM_STOMP -> {
                float ph = (at % 25f) / 25f;
                float lift = ph < 0.6f ? Mth.sin(ph / 0.6f * (float) Math.PI) : 0f;
                boolean right = ((int) (at / 25f)) % 2 == 0;
                rot(right ? "leg_fr" : "leg_fl", -1.1f * lift, 0, 0);
                rot("head", 0.25f * lift - 0.15f, 0, 0);
                rot("body", -0.05f * lift, 0, 0);
                spin = 2f;
            }
            case GreatSheepBoss.ANIM_CHANNEL, GreatSheepBoss.ANIM_SUMMON -> {
                rot("head", -0.65f, Mth.sin(at * 0.3f) * 0.08f, 0);
                rot("body", -0.35f, 0, 0);
                rot("leg_fr", -0.8f, 0, 0); rot("leg_fl", -0.8f, 0, 0);
                spin = 3f;
            }
            case GreatSheepBoss.ANIM_STUN -> {
                rot("head", 0.9f, 0, 0);
                rot("leg_fr", 0.25f, 0, 0); rot("leg_fl", 0.25f, 0, 0);
                pos("body", 0, 2f, 0);
            }
            default -> {}
        }
        rot("halo_a", 0, age * 0.03f * spin, 0);
        rot("halo_b", 0, -age * 0.045f * spin, 0);
        rot("halo_c", 0, age * 0.02f * spin, 0);
        rot("orbit_a", 0, age * 0.05f * spin, 0);
        rot("orbit_b", 0, age * 0.05f * spin, 0);
        rot("orbit_c", 0, -age * 0.03f * spin, 0);
    }

    private void spirit(float walk, float amt, float hy, float hx, float age) {
        float a = Mth.cos(walk * 2f) * 0.9f * Math.max(0.4f, amt);
        rot("leg_fr", a, 0, 0); rot("leg_bl", a, 0, 0); rot("leg_fl", -a, 0, 0); rot("leg_br", -a, 0, 0);
        rot("head", hx, hy, 0);
        pos("body", 0, Mth.sin(age * 0.25f) * 1.2f, 0);
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
        root.render(ps, vc, light, overlay, r, g, b, a);
    }
}
