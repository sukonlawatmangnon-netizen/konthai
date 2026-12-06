package com.greatsheep.entity;

import com.greatsheep.logic.Fx;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.UUID;

/** A ghostly sheep that charges at a player, ignoring leaves, glass, wool, planks and similar soft obstacles. */
public class SpiritSheep extends Monster {
    private UUID targetId;
    private int delay = 20, life = 170;
    private float damage = 6f;
    private Vec3 vel = Vec3.ZERO;
    private boolean launched;

    public SpiritSheep(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 6.0D).add(Attributes.MOVEMENT_SPEED, 0.3D).add(Attributes.FOLLOW_RANGE, 90.0D);
    }

    public void setup(UUID target, int delay, float damage) { this.targetId = target; this.delay = delay; this.damage = damage; }

    @Override protected void registerGoals() {}
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypeTags.IS_FIRE);
    }

    static boolean passable(BlockState st) {
        return st.is(BlockTags.LEAVES) || st.is(BlockTags.WOOL) || st.is(Tags.Blocks.GLASS) || st.is(Tags.Blocks.GLASS_PANES)
                || st.is(BlockTags.PLANKS) || st.is(BlockTags.FENCES) || st.is(BlockTags.ICE) || st.is(BlockTags.WOODEN_DOORS)
                || st.is(BlockTags.WOODEN_TRAPDOORS) || st.is(BlockTags.CROPS) || st.is(BlockTags.FLOWERS);
    }

    private void poof() {
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.5, getZ(), 12, 0.3, 0.3, 0.3, 0.05);
            sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + 0.5, getZ(), 8, 0.3, 0.3, 0.3, 0.05);
        }
        this.discard();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (--life <= 0) { poof(); return; }
        Player t = targetId == null ? null : this.level().getPlayerByUUID(targetId);
        if (t == null || !t.isAlive()) t = this.level().getNearestPlayer(this, 60.0);
        if (t == null) { poof(); return; }
        Vec3 to = t.getEyePosition().subtract(position());
        if (delay > 0) {
            delay--;
            setDeltaMovement(0, 0.05, 0);
            float yaw = (float) (Mth.atan2(-to.x, to.z) * 57.2957795D);
            setYRot(yaw); this.yBodyRot = yaw; this.yHeadRot = yaw;
            return;
        }
        if (!launched) {
            launched = true;
            vel = to.normalize().scale(0.72);
            this.playSound(SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.0F, 1.6F);
        } else if (life > 100) {
            vel = vel.scale(0.93).add(to.normalize().scale(0.72 * 0.07));
            vel = vel.normalize().scale(0.72);
        }
        Vec3 np = position().add(vel);
        BlockPos bp = BlockPos.containing(np.x, np.y + getBbHeight() / 2, np.z);
        BlockState st = this.level().getBlockState(bp);
        if (!st.getCollisionShape(this.level(), bp).isEmpty() && !passable(st)) { poof(); return; }
        setDeltaMovement(vel);
        float yaw = (float) (Mth.atan2(-vel.x, vel.z) * 57.2957795D);
        setYRot(yaw); this.yBodyRot = yaw; this.yHeadRot = yaw;
        for (Player p : this.level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.4))) {
            if (!Fx.targetable(p)) continue;
            p.hurt(damageSources().mobAttack(this), damage);
            Fx.knock(p, vel, 0.9, 0.35);
            poof();
            return;
        }
        if (this.level() instanceof ServerLevel sl && tickCount % 2 == 0)
            sl.sendParticles(Fx.PURPLE, getX(), getY() + 0.5, getZ(), 2, 0.2, 0.2, 0.2, 0);
    }
}
