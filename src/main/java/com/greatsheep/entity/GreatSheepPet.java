package com.greatsheep.entity;

import com.greatsheep.logic.Lines;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.UUID;

/** "อยากยิ่งใหญ่" - the loyal grey sheep. Follows its owner, does nothing else, cannot be hurt by anything but players. */
public class GreatSheepPet extends Sheep {
    private UUID ownerId;
    public int lastWarnTick = -100;

    public GreatSheepPet(EntityType<? extends Sheep> type, Level level) {
        super(type, level);
        this.setColor(DyeColor.GRAY);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Sheep.createAttributes().add(Attributes.MAX_HEALTH, 40.0D).add(Attributes.MOVEMENT_SPEED, 0.28D);
    }

    public void setOwnerId(UUID id) { this.ownerId = id; }

    public void applyName() {
        this.setCustomName(Lines.petName());
        this.setCustomNameVisible(false); // shows only when you look at it, like a name tag
    }

    @Override
    protected void registerGoals() {
        super.registerGoals(); // creates the (private) eat goal that Sheep expects to exist
        this.goalSelector.removeAllGoals(g -> true);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FollowOwnerGoal(this));
        this.goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override public void setColor(DyeColor c) { super.setColor(DyeColor.GRAY); }
    @Override public boolean readyForShearing() { return false; }

    @Override
    public boolean hurt(DamageSource s, float a) {
        if (this.level().isClientSide) return super.hurt(s, a);
        if (s.getEntity() instanceof Player || s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(s, a);
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player p, InteractionHand h) {
        if (!this.level().isClientSide) {
            ((ServerLevel) this.level()).sendParticles(ParticleTypes.HEART, getX(), getY() + 1.2, getZ(), 5, 0.4, 0.3, 0.4, 0.02);
            this.playSound(SoundEvents.SHEEP_AMBIENT, 1.0F, 1.2F);
            if (this.random.nextInt(3) == 0) p.displayClientMessage(Lines.pet("บาาา... ข้าจะอยู่กับเจ้าจนถึงที่สุด"), true);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide && this.random.nextInt(7) == 0) {
            this.level().addParticle(new DustParticleOptions(new Vector3f(0.7f, 0.4f, 1.0f), 0.8f),
                    getRandomX(0.7), getY() + this.random.nextDouble() * 1.3, getRandomZ(0.7), 0, 0.02, 0);
        }
    }

    public Player findOwner() {
        Player p = ownerId == null ? null : this.level().getPlayerByUUID(ownerId);
        if (p == null || p.isSpectator()) p = this.level().getNearestPlayer(this, 64.0);
        return p;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if (ownerId != null) t.putUUID("GSOwner", ownerId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.hasUUID("GSOwner")) ownerId = t.getUUID("GSOwner");
    }

    static class FollowOwnerGoal extends Goal {
        private final GreatSheepPet pet;
        private Player owner;
        private int recalc;

        FollowOwnerGoal(GreatSheepPet pet) { this.pet = pet; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            owner = pet.findOwner();
            return owner != null && owner.level() == pet.level() && pet.distanceToSqr(owner) > 16.0;
        }

        @Override public boolean canContinueToUse() {
            return owner != null && owner.isAlive() && owner.level() == pet.level() && pet.distanceToSqr(owner) > 5.0;
        }

        @Override public void tick() {
            pet.getLookControl().setLookAt(owner, 10.0F, pet.getMaxHeadXRot());
            if (--recalc > 0) return;
            recalc = 8;
            if (pet.distanceToSqr(owner) > 400.0) teleport();
            else pet.getNavigation().moveTo(owner, 1.3D);
        }

        private void teleport() {
            for (int i = 0; i < 12; i++) {
                double x = owner.getX() + pet.getRandom().nextInt(7) - 3, z = owner.getZ() + pet.getRandom().nextInt(7) - 3, y = owner.getY();
                if (pet.level().noCollision(pet, pet.getBoundingBox().move(x - pet.getX(), y - pet.getY(), z - pet.getZ()))) {
                    pet.moveTo(x, y, z, pet.getYRot(), pet.getXRot());
                    pet.getNavigation().stop();
                    return;
                }
            }
        }

        @Override public void stop() { pet.getNavigation().stop(); }
    }
}
