package com.greatsheep.entity;

import com.greatsheep.ModRegistry;
import com.greatsheep.data.GreatSheepData;
import com.greatsheep.logic.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.*;

/**
 * The Forgotten Great One. Phase 1: golem-shaped sheep (slow, heavy, charge attack).
 * Phase 2: Ancient Guardian (spirit flocks, Void Dominion). Phase 3: The Forgotten King (full arsenal).
 */
public class GreatSheepBoss extends Monster {
    public static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(GreatSheepBoss.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> ANIM = SynchedEntityData.defineId(GreatSheepBoss.class, EntityDataSerializers.INT);

    public static final int ANIM_IDLE = 0, ANIM_SMASH = 1, ANIM_WINDUP = 2, ANIM_CHARGE = 3, ANIM_STOMP = 4,
            ANIM_CHANNEL = 5, ANIM_STUN = 6, ANIM_SUMMON = 7, ANIM_COMBO = 8;

    private static final int A_NONE = 0, A_SMASH = 1, A_CHARGE = 2, A_SPIRITS = 3, A_DOMINION = 4, A_GRAVITY = 5,
            A_DIVINE = 6, A_APOC = 7, A_WRATH = 8, A_COMBO = 9;
    private static final double DOM_R = 26.0;
    private static final Set<Mob> HOSTILE = Collections.newSetFromMap(new WeakHashMap<>());

    private final ServerBossEvent bossEvent = new ServerBossEvent(Component.translatable("boss.greatsheep.phase1"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    /** client-side: ticks since the current animation started */
    public int animTicks;

    private int attack, attackTick, cooldown = 40, stunTicks, intro, transformTick = -1, transformTo, lastAttack;
    private final int[] cd = new int[10];
    private Vec3 chargeDir = Vec3.ZERO;
    private final Set<UUID> hitSet = new HashSet<>();
    private int dominionTicks, dominionWaveCd;
    private Vec3 dominionCenter = Vec3.ZERO;
    private final List<ShockRing> rings = new ArrayList<>();
    private boolean hostileWorld, registered;

    public GreatSheepBoss(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = 0;
        this.noCulling = true;
        this.setPersistenceRequired();
        cd[A_DOMINION] = 260;
        cd[A_SPIRITS] = 80;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 800.0D).add(Attributes.MOVEMENT_SPEED, 0.16D).add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D).add(Attributes.FOLLOW_RANGE, 90.0D)
                .add(Attributes.ARMOR, 8.0D).add(Attributes.ARMOR_TOUGHNESS, 4.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(PHASE, 1);
        this.entityData.define(ANIM, 0);
    }

    public int getPhase() { return this.entityData.get(PHASE); }
    public int getAnim() { return this.entityData.get(ANIM); }
    private void setAnim(int a) { if (this.entityData.get(ANIM) != a) this.entityData.set(ANIM, a); }
    public void beginIntro(int ticks) { this.intro = ticks; }
    public boolean isIntro() { return intro > 0; }

    /** admin helper: jump straight to a phase */
    public void forcePhase(int ph) {
        setPhaseInternal(ph);
        setHealth(getMaxHealth() * (ph == 1 ? 1f : ph == 2 ? 0.64f : 0.32f));
        if (ph == 3) hostileWorld = true;
        intro = 0;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return switch (getPhase()) {
            case 2 -> EntityDimensions.scalable(5.0F, 6.2F);
            case 3 -> EntityDimensions.scalable(7.0F, 9.5F);
            default -> EntityDimensions.scalable(1.7F, 2.9F);
        };
    }

    @Override
    protected float getStandingEyeHeight(Pose pose, EntityDimensions d) { return d.height * 0.8F; }

    @Override
    public float maxUpStep() { return getPhase() == 1 ? 1.2F : getPhase() == 2 ? 2.5F : 4.0F; }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        if (PHASE.equals(key)) refreshDimensions();
        if (ANIM.equals(key)) animTicks = 0;
        super.onSyncedDataUpdated(key);
    }

    @Nullable
    @Override
    public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(ServerLevelAccessor lvl, DifficultyInstance diff, MobSpawnType type,
                                                                   @Nullable net.minecraft.world.entity.SpawnGroupData data, @Nullable CompoundTag tag) {
        if (intro <= 0 && getPhase() == 1) intro = 100;
        return super.finalizeSpawn(lvl, diff, type, data, tag);
    }

    @Override protected void registerGoals() {}
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance e) { return e.getEffect().getCategory() != MobEffectCategory.HARMFUL; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override protected void dropAllDeathLoot(DamageSource s) {}
    @Override public boolean causeFallDamage(float f, float m, DamageSource s) { return false; }

    @Override
    public boolean isInvulnerableTo(DamageSource s) {
        return super.isInvulnerableTo(s) || s.is(DamageTypeTags.IS_FALL) || s.is(DamageTypeTags.IS_DROWNING) || s.is(DamageTypeTags.IS_FIRE)
                || s.is(DamageTypeTags.IS_EXPLOSION) || s.is(DamageTypes.IN_WALL) || s.is(DamageTypes.CRAMMING) || s.is(DamageTypes.FALLING_BLOCK);
    }

    @Override
    public boolean hurt(DamageSource s, float amount) {
        if (!s.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (intro > 0 || transformTick >= 0)) return false;
        return super.hurt(s, amount);
    }

    @Override
    protected void actuallyHurt(DamageSource s, float amount) {
        boolean bypass = s.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
        int ph = getPhase();
        if (!bypass) {
            amount = Math.min(amount, 40f);
            if (stunTicks > 0) amount *= 1.4f;
            if (attack == A_WRATH && attackTick < 95) amount *= 0.5f;
            if (ph < 3) {
                float floor = getMaxHealth() * (ph == 1 ? 0.66f : 0.33f);
                if (getHealth() - amount < floor) amount = Math.max(0, getHealth() - floor);
            }
        }
        super.actuallyHurt(s, amount);
        if (!bypass && !this.level().isClientSide && transformTick < 0 && !isDeadOrDying()) {
            if (ph == 1 && getHealth() <= getMaxHealth() * 0.66f + 2f) startTransform(2);
            else if (ph == 2 && getHealth() <= getMaxHealth() * 0.33f + 2f) startTransform(3);
        }
    }

    // ----------------------------------------------------------------- sounds
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SHEEP_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.SHEEP_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SHEEP_DEATH; }
    @Override protected float getSoundVolume() { return 3.0F; }
    @Override public float getVoicePitch() { return getPhase() == 1 ? 0.55F : getPhase() == 2 ? 0.4F : 0.28F; }

    @Override
    protected void playStepSound(BlockPos pos, BlockState st) {
        this.playSound(SoundEvents.IRON_GOLEM_STEP, 1.6F, getPhase() == 1 ? 0.7F : 0.45F);
        if (getPhase() > 1 && this.level() instanceof ServerLevel sl) Fx.shake(sl, position(), 48, 0.25f * getPhase(), 5);
    }

    // ----------------------------------------------------------------- bar / saving
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossEvent.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossEvent.removePlayer(p); }

    @Override
    public void remove(RemovalReason r) {
        super.remove(r);
        bossEvent.removeAllPlayers();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("GSPhase", getPhase());
        t.putInt("GSIntro", intro);
        t.putBoolean("GSHostile", hostileWorld);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if (t.contains("GSPhase")) setPhaseInternal(Math.max(1, Math.min(3, t.getInt("GSPhase"))));
        intro = t.getInt("GSIntro");
        hostileWorld = t.getBoolean("GSHostile");
    }

    private void setPhaseInternal(int ph) {
        this.entityData.set(PHASE, ph);
        refreshDimensions();
        double speed = ph == 1 ? 0.16 : ph == 2 ? 0.26 : 0.34;
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        bossEvent.setName(Component.translatable("boss.greatsheep.phase" + ph));
        bossEvent.setColor(ph == 1 ? BossEvent.BossBarColor.PURPLE : ph == 2 ? BossEvent.BossBarColor.PINK : BossEvent.BossBarColor.RED);
        bossEvent.setPlayBossMusic(ph == 3);
    }

    // ----------------------------------------------------------------- client tick
    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) animTicks++;
    }

    @Override
    public void aiStep() {
        if (this.level().isClientSide && !isDeadOrDying()) {
            int ph = getPhase();
            double w = getBbWidth() * 0.55, h = getBbHeight();
            for (int i = 0; i < ph + 1; i++) {
                double a = random.nextDouble() * Math.PI * 2, r = w * (0.5 + random.nextDouble());
                this.level().addParticle(new DustParticleOptions(new Vector3f(0.6f, 0.15f, 1f), 1.2f + ph * 0.5f),
                        getX() + Math.cos(a) * r, getY() + random.nextDouble() * h, getZ() + Math.sin(a) * r, 0, 0.06, 0);
            }
            if (random.nextInt(2) == 0) {
                double a = random.nextDouble() * Math.PI * 2, r = w * (0.4 + random.nextDouble() * 0.8);
                this.level().addParticle(ph == 3 ? ParticleTypes.DRAGON_BREATH : ParticleTypes.PORTAL,
                        getX() + Math.cos(a) * r, getY() + random.nextDouble() * h, getZ() + Math.sin(a) * r,
                        (random.nextDouble() - 0.5) * 0.4, random.nextDouble() * 0.2, (random.nextDouble() - 0.5) * 0.4);
            }
            if (ph == 3 && random.nextInt(3) == 0)
                this.level().addParticle(ParticleTypes.END_ROD, getX() + (random.nextDouble() - 0.5) * w * 2, getY() + h * random.nextDouble(),
                        getZ() + (random.nextDouble() - 0.5) * w * 2, 0, 0.12, 0);
        }
        super.aiStep();
    }

    // ----------------------------------------------------------------- helpers
    private double hd(Entity e) {
        double dx = e.getX() - getX(), dz = e.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private void stopMoving() {
        getNavigation().stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
        setZza(0);
    }

    private void faceToward(Vec3 p, float step) {
        double dx = p.x - getX(), dz = p.z - getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * 57.2957795D) - 90F;
        float ny = Mth.approachDegrees(getYRot(), yaw, step);
        setYRot(ny); this.yBodyRot = ny; this.yHeadRot = ny;
    }

    private void faceDir(Vec3 d) {
        float yaw = (float) (Mth.atan2(-d.x, d.z) * 57.2957795D);
        setYRot(yaw); this.yBodyRot = yaw; this.yHeadRot = yaw;
    }

    private void speak(ServerLevel sl, String text) { Fx.say(sl, position(), 140, Lines.boss(text)); }

    private DamageSource melee() { return damageSources().mobAttack(this); }

    private void register(ServerLevel sl) {
        registered = true;
        GreatSheepData d = GreatSheepData.get(sl.getServer());
        d.bossActive = true; d.boss = getUUID(); d.setDirty();
    }

    private void syncBar(ServerLevel sl) {
        for (ServerPlayer sp : sl.players()) {
            if (sp.distanceToSqr(this) < 150 * 150) bossEvent.addPlayer(sp); else bossEvent.removePlayer(sp);
        }
    }

    // ----------------------------------------------------------------- main server AI
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(this.level() instanceof ServerLevel sl)) return;
        bossEvent.setProgress(Mth.clamp(getHealth() / getMaxHealth(), 0f, 1f));
        if (tickCount % 40 == 1) syncBar(sl);
        if (!registered) register(sl);
        for (int i = 0; i < cd.length; i++) if (cd[i] > 0) cd[i]--;
        if (tickCount % 4 == 0) carve(sl);
        rings.removeIf(r -> !r.tick(sl, this));
        tickDominion(sl);

        if (intro > 0) { intro--; tickIntro(sl); return; }
        if (transformTick >= 0) { tickTransform(sl); return; }
        if (getPhase() == 3 && hostileWorld && tickCount % 20 == 0) tickHostile(sl);

        Player target = sl.getNearestPlayer(this, 90.0);
        if (target == null) {
            stopMoving();
            if (attack != A_NONE) endAttack(30);
            return;
        }
        setTarget(target);
        getLookControl().setLookAt(target, 30f, 30f);

        if (stunTicks > 0) {
            stunTicks--;
            stopMoving();
            setAnim(ANIM_STUN);
            if (stunTicks == 0) setAnim(ANIM_IDLE);
            return;
        }
        if (attack != A_NONE) { runAttack(sl, target); return; }

        double d = hd(target);
        double stop = getPhase() == 1 ? 2.5 : getPhase() == 2 ? 5.5 : 8.0;
        if (d > stop) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.0);
        else { stopMoving(); faceToward(target.position(), 8f); }
        if (--cooldown <= 0) chooseAttack(target, d);
    }

    private void chooseAttack(Player t, double d) {
        int ph = getPhase();
        List<Integer> o = new ArrayList<>();
        if (ph == 1) {
            if (d < 9) { o.add(A_SMASH); o.add(A_SMASH); }
            if (cd[A_CHARGE] <= 0 && d > 5) { o.add(A_CHARGE); o.add(A_CHARGE); }
        } else if (ph == 2) {
            if (d < 13) { o.add(A_COMBO); o.add(A_COMBO); }
            if (cd[A_CHARGE] <= 0 && d > 9) o.add(A_CHARGE);
            if (cd[A_SPIRITS] <= 0) o.add(A_SPIRITS);
            if (cd[A_DOMINION] <= 0 && dominionTicks <= 0) { o.add(A_DOMINION); o.add(A_DOMINION); }
        } else {
            if (d < 16) { o.add(A_COMBO); o.add(A_COMBO); }
            if (cd[A_GRAVITY] <= 0) o.add(A_GRAVITY);
            if (cd[A_SPIRITS] <= 0) o.add(A_SPIRITS);
            if (cd[A_DIVINE] <= 0 && d > 7) o.add(A_DIVINE);
            if (cd[A_APOC] <= 0) o.add(A_APOC);
            if (cd[A_DOMINION] <= 0 && dominionTicks <= 0) o.add(A_DOMINION);
            if (cd[A_WRATH] <= 0 && getHealth() < getMaxHealth() * 0.2f) { o.clear(); o.add(A_WRATH); }
        }
        if (o.isEmpty()) { cooldown = 12; return; }
        int id = o.get(random.nextInt(o.size()));
        if (id == lastAttack && o.size() > 1) id = o.get(random.nextInt(o.size()));
        startAttack(id);
    }

    private void startAttack(int id) {
        attack = id; attackTick = 0; lastAttack = id; hitSet.clear(); chargeDir = Vec3.ZERO;
        int ph = getPhase();
        switch (id) {
            case A_CHARGE -> cd[id] = ph == 1 ? 140 : 170;
            case A_SPIRITS -> cd[id] = ph == 2 ? 330 : 240;
            case A_DOMINION -> cd[id] = ph == 2 ? 760 : 620;
            case A_GRAVITY -> cd[id] = 280;
            case A_DIVINE -> cd[id] = 260;
            case A_APOC -> cd[id] = 560;
            case A_WRATH -> cd[id] = 900;
            default -> {}
        }
    }

    private void endAttack(int cooldownTicks) {
        attack = A_NONE; attackTick = 0;
        setAnim(ANIM_IDLE);
        cooldown = cooldownTicks;
    }

    private int baseCooldown() { return getPhase() == 1 ? 55 : getPhase() == 2 ? 34 : 14; }

    private void runAttack(ServerLevel sl, Player target) {
        attackTick++;
        switch (attack) {
            case A_SMASH -> doSmash(sl, target);
            case A_COMBO -> doCombo(sl, target);
            case A_CHARGE, A_DIVINE -> doCharge(sl, target);
            case A_SPIRITS -> doSpirits(sl, target);
            case A_DOMINION -> doDominionCast(sl);
            case A_GRAVITY -> doGravity(sl, target);
            case A_APOC -> doApocalypse(sl);
            case A_WRATH -> doWrath(sl);
            default -> endAttack(20);
        }
    }

    // ----------------------------------------------------------------- attacks
    private void smashHit(ServerLevel sl, double radius, float dmg, double off, double kb) {
        Vec3 f = Vec3.directionFromRotation(0, getYRot());
        Vec3 c = position().add(f.scale(off));
        for (ServerPlayer sp : Fx.playersNear(sl, c, radius + 6)) {
            if (!Fx.targetable(sp)) continue;
            double dx = sp.getX() - c.x, dz = sp.getZ() - c.z;
            if (Math.sqrt(dx * dx + dz * dz) <= radius && Math.abs(sp.getY() - getY()) < 6) {
                sp.hurt(melee(), dmg);
                Fx.knock(sp, new Vec3(dx, 0, dz), kb, 0.7);
            }
        }
        BlockParticleOption crack = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        sl.sendParticles(crack, c.x, c.y + 0.3, c.z, 60, radius * 0.4, 0.3, radius * 0.4, 0.2);
        sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y + 0.5, c.z, 3, radius * 0.3, 0.2, radius * 0.3, 0);
        sl.sendParticles(Fx.PURPLE_BIG, c.x, c.y + 0.5, c.z, 20, radius * 0.4, 0.3, radius * 0.4, 0.05);
        Fx.sound(sl, c, SoundEvents.IRON_GOLEM_ATTACK, 2.0f, 0.5f);
        Fx.sound(sl, c, SoundEvents.ANVIL_LAND, 1.6f, 0.5f);
        Fx.shake(sl, c, 36, 0.7f, 8);
    }

    private void doSmash(ServerLevel sl, Player target) {
        int t = attackTick;
        stopMoving();
        if (t == 1) { setAnim(ANIM_SMASH); Fx.sound(sl, position(), SoundEvents.RAVAGER_ROAR, 2f, 0.5f); }
        if (t < 18) faceToward(target.position(), 12f);
        if (t == 22) smashHit(sl, 5.5, 18f, 3.0, 1.3);
        if (t >= 42) endAttack(baseCooldown());
    }

    private void doCombo(ServerLevel sl, Player target) {
        int ph = getPhase();
        int period = ph == 3 ? 10 : 14;
        int t = attackTick;
        if (t == 1) { setAnim(ANIM_COMBO); Fx.sound(sl, position(), SoundEvents.RAVAGER_ROAR, 2.5f, 0.4f); }
        if (t < period * 3) faceToward(target.position(), 14f);
        // keep closing the distance while striking
        if (hd(target) > (ph == 3 ? 9 : 6)) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), 1.2); else stopMoving();
        int hits = ph == 3 ? 4 : 3;
        for (int i = 0; i < hits; i++) {
            if (t == period / 2 + i * period) smashHit(sl, ph == 3 ? 10.5 : 7.5, ph == 3 ? 7f : 10f, ph == 3 ? 5.0 : 4.0, 1.0);
        }
        if (t >= period * hits + 8) endAttack(baseCooldown());
    }

    private void doCharge(ServerLevel sl, Player target) {
        boolean divine = attack == A_DIVINE;
        int ph = getPhase();
        int wind = divine ? 24 : ph == 1 ? 36 : 28;
        int dash = divine ? 32 : ph == 1 ? 28 : 32;
        double v = divine ? 1.5 : ph == 1 ? 0.85 : 1.1;
        float dmg = divine ? 12f : ph == 1 ? 24f : 16f;
        int t = attackTick;
        if (t <= wind) {
            if (t == 1) { setAnim(ANIM_WINDUP); Fx.sound(sl, position(), SoundEvents.RAVAGER_ROAR, 2.5f, divine ? 0.5f : 0.7f); }
            stopMoving();
            if (t < wind - 12) faceToward(target.position(), 18f);
            else if (t == wind - 12) {
                Vec3 d = target.position().subtract(position()).multiply(1, 0, 1);
                chargeDir = d.lengthSqr() < 1.0E-4 ? Vec3.directionFromRotation(0, getYRot()) : d.normalize();
            }
            if (chargeDir != Vec3.ZERO) faceDir(chargeDir);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 2, getBbWidth() * 0.3, 0.1, getBbWidth() * 0.3, 0.02);
            if (t >= wind - 14 && t % 2 == 0 && chargeDir != Vec3.ZERO) {
                double len = dash * v;
                for (double i = 2; i < len; i += 1.8)
                    sl.sendParticles(Fx.RED, getX() + chargeDir.x * i, getY() + 0.25, getZ() + chargeDir.z * i, 1, 0.1, 0.02, 0.1, 0);
            }
            return;
        }
        int dt = t - wind;
        if (dt == 1) { setAnim(ANIM_CHARGE); Fx.sound(sl, position(), SoundEvents.RAVAGER_ATTACK, 2.5f, 0.5f); }
        Vec3 mv = chargeDir.scale(v);
        setDeltaMovement(mv.x, getDeltaMovement().y, mv.z);
        faceDir(chargeDir);
        AABB box = getBoundingBox().inflate(0.9, 0.3, 0.9);
        for (ServerPlayer sp : Fx.playersNear(sl, position(), getBbWidth() + 6)) {
            if (!Fx.targetable(sp) || hitSet.contains(sp.getUUID())) continue;
            if (box.intersects(sp.getBoundingBox())) {
                hitSet.add(sp.getUUID());
                sp.hurt(melee(), dmg);
                Fx.knock(sp, chargeDir, 1.7, 0.7);
            }
        }
        sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.2, getZ(), 6, getBbWidth() * 0.4, 0.1, getBbWidth() * 0.4, 0.05);
        if (divine) sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + 0.4, getZ(), 6, getBbWidth() * 0.4, 0.2, getBbWidth() * 0.4, 0.02);
        if (dt % 3 == 0) Fx.shake(sl, position(), 40, 0.5f, 5);
        boolean blocked = this.horizontalCollision && dt > 4;
        if (dt >= dash || blocked) {
            stopMoving();
            setDeltaMovement(0, getDeltaMovement().y, 0);
            if (divine) {
                rings.add(new ShockRing(position(), 3, 1.0, 24, 10f));
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 2, 2, 0.2, 2, 0);
                Fx.sound(sl, position(), SoundEvents.GENERIC_EXPLODE, 3f, 0.6f);
                Fx.shake(sl, position(), 60, 1.5f, 16);
                endAttack(baseCooldown());
            } else {
                if (blocked) { smashHit(sl, 7, 12f, 0, 1.4); Fx.shake(sl, position(), 60, 1.2f, 14); }
                if (ph == 1) { stunTicks = 50; endAttack(40); } else { stunTicks = 16; endAttack(baseCooldown()); }
            }
        }
    }

    private void doSpirits(ServerLevel sl, Player target) {
        int ph = getPhase();
        int t = attackTick;
        stopMoving();
        if (t == 1) {
            setAnim(ANIM_SUMMON);
            Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 3f, 0.7f);
            if (ph == 3) speak(sl, "Eternal Stampede — ฝูงวิญญาณนิรันดร์ จงตามล่ามัน!");
            else speak(sl, "จงมาเถิด... ฝูงวิญญาณแห่งป่าโบราณ!");
        }
        faceToward(target.position(), 15f);
        if (t < 30) sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + getBbHeight() * 0.6, getZ(), 6, getBbWidth() * 0.5, 1.0, getBbWidth() * 0.5, 0.05);
        if (t == 30) {
            int n = ph == 3 ? 11 : 6;
            for (int i = 0; i < n; i++) {
                double a = i / (double) n * Math.PI * 2, r = getBbWidth() * 0.7;
                SpiritSheep s = ModRegistry.SPIRIT.get().create(sl);
                if (s == null) continue;
                s.moveTo(getX() + Math.cos(a) * r, getY() + getBbHeight() * 0.4 + random.nextDouble() * 2, getZ() + Math.sin(a) * r, 0, 0);
                s.setup(target.getUUID(), 14 + i * 3, ph == 3 ? 5f : 7f);
                sl.addFreshEntity(s);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, s.getX(), s.getY() + 0.5, s.getZ(), 8, 0.3, 0.3, 0.3, 0.05);
            }
            Fx.sound(sl, position(), SoundEvents.SOUL_ESCAPE, 3f, 0.6f);
        }
        if (t >= 52) endAttack(baseCooldown() + 10);
    }

    private void doDominionCast(ServerLevel sl) {
        int t = attackTick;
        stopMoving();
        if (t == 1) {
            setAnim(ANIM_CHANNEL);
            speak(sl, "Void Dominion — จงจมลงสู่ความว่างเปล่า...");
            Fx.sound(sl, position(), SoundEvents.PORTAL_TRIGGER, 2f, 0.4f);
        }
        if (t < 40) {
            Fx.circle(sl, position(), 4 + t * 0.6, 28, 0.3, Fx.PURPLE_BIG, t * 0.3);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 2, getZ(), 20, 6, 3, 6, 0.1);
        }
        if (t == 40) {
            dominionTicks = getPhase() == 2 ? 340 : 300;
            dominionCenter = position();
            dominionWaveCd = 30;
            Fx.titleNear(sl, position(), 100, Component.literal("§5§lVOID DOMINION"), Component.literal("§dอาณาเขตแห่งความว่างเปล่า — กระโดดหลบคลื่นพลัง!"), 5, 50, 20);
            Fx.flash(sl, position(), 100, 0x3A0070, 25);
            Fx.shake(sl, position(), 80, 1.2f, 20);
            Fx.sound(sl, position(), SoundEvents.END_PORTAL_SPAWN, 3f, 0.6f);
        }
        if (t >= 60) endAttack(baseCooldown() + 20);
    }

    private void tickDominion(ServerLevel sl) {
        if (dominionTicks <= 0) return;
        dominionTicks--;
        Vec3 c = dominionCenter;
        for (int i = 0; i < 8; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            ParticleOptions o = random.nextInt(3) == 0 ? ParticleTypes.REVERSE_PORTAL : Fx.PURPLE_BIG;
            sl.sendParticles(o, c.x + Math.cos(a) * DOM_R, c.y + random.nextDouble() * 12, c.z + Math.sin(a) * DOM_R, 1, 0.2, 0.6, 0.2, 0.02);
        }
        for (ServerPlayer sp : Fx.playersNear(sl, c, DOM_R + 50)) {
            if (!Fx.targetable(sp)) continue;
            double dx = sp.getX() - c.x, dz = sp.getZ() - c.z;
            double d = Math.sqrt(dx * dx + dz * dz);
            if (tickCount % 4 == 0) sl.sendParticles(ParticleTypes.PORTAL, sp.getX(), sp.getY() + 1, sp.getZ(), 6, 6, 3, 6, 0.2);
            if (d > DOM_R) {
                Fx.knock(sp, new Vec3(-dx, 0, -dz), 0.6, 0.2);
                if (tickCount % 10 == 0) {
                    sp.hurt(damageSources().indirectMagic(this, this), 2f);
                    sp.displayClientMessage(Component.literal("§5✦ ถูกจำกัดอยู่ในอาณาเขตแห่งความว่างเปล่า ✦"), true);
                }
            } else if (tickCount % 20 == 0) {
                sp.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, true, false, false));
            }
        }
        if (--dominionWaveCd <= 0) {
            dominionWaveCd = getPhase() == 3 ? 38 : 52;
            rings.add(new ShockRing(position(), 2, 0.7, DOM_R + 8, getPhase() == 3 ? 7f : 9f));
            Fx.sound(sl, position(), SoundEvents.WARDEN_SONIC_CHARGE, 2f, 0.5f);
        }
        if (dominionTicks == 0) {
            Fx.say(sl, c, 120, Component.literal("§5อาณาเขตแห่งความว่างเปล่าสลายไป..."));
            Fx.sound(sl, c, SoundEvents.BEACON_DEACTIVATE, 3f, 0.5f);
        }
    }

    private void doGravity(ServerLevel sl, Player target) {
        int t = attackTick;
        stopMoving();
        faceToward(target.position(), 15f);
        if (t == 1) {
            setAnim(ANIM_CHANNEL);
            speak(sl, "King's Gravity — จงคุกเข่าต่อราชา!");
            GravityFields.add(sl, target.position(), 11, 40, 55, 9f, 2.4, getUUID(), true);
        }
        if (t >= 105) endAttack(baseCooldown());
    }

    private void doApocalypse(ServerLevel sl) {
        int t = attackTick;
        stopMoving();
        if (t == 1) {
            setAnim(ANIM_CHANNEL);
            speak(sl, "Wool Apocalypse — ขนแกะแห่งหายนะ จงถล่มลงมา!");
            Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 3f, 0.5f);
            Fx.titleNear(sl, position(), 100, Component.literal("§8§lWOOL APOCALYPSE"), Component.literal("§7จับตาวงแดงบนพื้น!"), 5, 40, 15);
        }
        if (t >= 30 && t <= 120 && t % 3 == 0) spawnOrb(sl);
        if (t >= 150) endAttack(baseCooldown());
    }

    private void spawnOrb(ServerLevel sl) {
        List<ServerPlayer> ps = Fx.playersNear(sl, position(), 70);
        ps.removeIf(p -> !Fx.targetable(p));
        double x, z;
        if (!ps.isEmpty() && random.nextFloat() < 0.65f) {
            ServerPlayer p = ps.get(random.nextInt(ps.size()));
            x = p.getX() + (random.nextDouble() - 0.5) * 10; z = p.getZ() + (random.nextDouble() - 0.5) * 10;
        } else {
            double a = random.nextDouble() * Math.PI * 2, r = 6 + random.nextDouble() * 24;
            x = getX() + Math.cos(a) * r; z = getZ() + Math.sin(a) * r;
        }
        double gy = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
        if (gy < sl.getMinBuildHeight() + 1) gy = getY();
        WoolOrb orb = ModRegistry.WOOL_ORB.get().create(sl);
        if (orb == null) return;
        orb.setup(gy, 4.0f, 9f, getUUID());
        orb.setPos(x, gy + 34, z);
        sl.addFreshEntity(orb);
    }

    private void doWrath(ServerLevel sl) {
        int t = attackTick;
        stopMoving();
        if (t == 1) {
            setAnim(ANIM_CHANNEL);
            speak(sl, "Divine Wrath — ความพิโรธของเทพ! ข้าจะลบทุกสิ่ง!");
            Fx.titleNear(sl, position(), 120, Component.literal("§4§lDIVINE WRATH"), Component.literal("§cกระโดดหลบคลื่นทั้ง ๓ ลูก!"), 5, 70, 20);
            Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 4f, 0.4f);
        }
        if (t < 90) {
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + getBbHeight() * 0.5, getZ(), 40, 14, 5, 14, 0.2);
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + getBbHeight(), getZ(), 4, 0.5, 4, 0.5, 0.05);
            if (t % 10 == 0) Fx.shake(sl, position(), 80, 0.3f + t / 90f, 12);
            if (t % 20 == 0) Fx.circle(sl, position(), 8 + t * 0.2, 36, 0.3, Fx.GOLD, t * 0.1);
        }
        if (t == 90 || t == 104 || t == 118) {
            rings.add(new ShockRing(position(), 2, 1.1, 50, 14f));
            Fx.sound(sl, position(), SoundEvents.GENERIC_EXPLODE, 4f, 0.5f);
            Fx.sound(sl, position(), SoundEvents.WARDEN_SONIC_BOOM, 4f, 0.6f);
            Fx.flash(sl, position(), 100, 0xB06CFF, 14);
            Fx.shake(sl, position(), 90, 1.8f, 20);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 3, 3, 0.5, 3, 0);
        }
        if (t >= 135) { stunTicks = 50; endAttack(60); }
    }

    // ----------------------------------------------------------------- intro / transformations
    private void tickIntro(ServerLevel sl) {
        int t = intro;
        stopMoving();
        setAnim(t > 25 ? ANIM_CHANNEL : ANIM_IDLE);
        sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + 1.4, getZ(), 6, 0.9, 1.2, 0.9, 0.02);
        sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.4, getZ(), 6, 1.2, 1.2, 1.2, 0.1);
        if (t % 12 == 0) Fx.shake(sl, position(), 40, 0.5f, 10);
        if (t == 95) speak(sl, "ข้า... เคยเชื่อใจเจ้า...");
        if (t == 66) speak(sl, "แต่ตอนนี้... ข้าจะไม่ทนอีกต่อไป!");
        if (t == 42) {
            Fx.lightning(sl, position().add(3, 0, 0)); Fx.lightning(sl, position().add(-3, 0, 2));
            Fx.sound(sl, position(), SoundEvents.WITHER_SPAWN, 3f, 0.7f);
            Fx.flash(sl, position(), 80, 0x9B30FF, 20);
            Fx.shake(sl, position(), 60, 1.4f, 24);
        }
        if (t == 1) {
            Fx.titleNear(sl, position(), 100, Component.literal("§5§lผู้ยิ่งใหญ่ที่ถูกลืม"), Component.literal("§dThe Forgotten Great One"), 5, 60, 20);
            Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 3f, 0.5f);
            setAnim(ANIM_IDLE);
            cooldown = 40;
        }
    }

    private void startTransform(int to) {
        transformTo = to; transformTick = 0; attack = A_NONE; stunTicks = 0;
        setAnim(ANIM_CHANNEL);
        setHealth(Math.max(getHealth(), getMaxHealth() * (to == 2 ? 0.66f : 0.33f)));
    }

    private void tickTransform(ServerLevel sl) {
        int t = transformTick++;
        stopMoving();
        if (transformTo == 2) {
            sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + 1.5, getZ(), 12, 1.2, 1.5, 1.2, 0.05);
            if (t % 10 == 0) Fx.shake(sl, position(), 60, 0.8f, 12);
            if (t == 0) { speak(sl, "ข้า... ยังไม่ยอมแพ้!"); Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 3f, 0.6f); }
            if (t == 20 || t == 40) Fx.lightning(sl, position().add(random.nextInt(9) - 4, 0, random.nextInt(9) - 4));
            if (t == 50) {
                setPhaseInternal(2);
                carve(sl);
                Fx.flash(sl, position(), 100, 0xD9A6FF, 25);
                Fx.sound(sl, position(), SoundEvents.WITHER_SPAWN, 4f, 0.5f);
                Fx.shake(sl, position(), 80, 1.8f, 30);
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 1, getZ(), 3, 2, 1, 2, 0);
                Fx.titleNear(sl, position(), 120, Component.literal("§5§lผู้พิทักษ์โบราณ"), Component.literal("§dAncient Guardian — ผู้พิทักษ์ป่าโบราณ"), 5, 70, 25);
                speak(sl, "จงเห็นร่างที่แท้จริงของผู้พิทักษ์ป่าโบราณ!");
            }
            if (t >= 100) {
                transformTick = -1; setAnim(ANIM_IDLE); cooldown = 40;
                cd[A_DOMINION] = 200; cd[A_SPIRITS] = 60; cd[A_CHARGE] = 100;
            }
        } else {
            sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + 3, getZ(), 18, 2.5, 3, 2.5, 0.05);
            if (t < 40 && t % 8 == 0) Fx.shake(sl, position(), 90, 1.0f + t / 30f, 12);
            if (t == 0) { speak(sl, "พอแล้ว... ข้าคือราชา... ผู้ที่ถูกลืม!"); Fx.sound(sl, position(), SoundEvents.ENDER_DRAGON_GROWL, 4f, 0.4f); }
            if (t == 15 || t == 30) Fx.lightning(sl, position().add(random.nextInt(15) - 7, 0, random.nextInt(15) - 7));
            if (t == 40) {
                setPhaseInternal(3);
                carve(sl);
                Fx.flash(sl, position(), 140, 0xFFFFFF, 30);
                Fx.sound(sl, position(), SoundEvents.WITHER_SPAWN, 5f, 0.4f);
                Fx.shake(sl, position(), 100, 2.2f, 40);
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 2, getZ(), 5, 4, 2, 4, 0);
                Fx.titleNear(sl, position(), 140, Component.literal("§5§lราชันผู้ถูกลืม"), Component.literal("§dThe Forgotten King — ร่างเอาจริง"), 5, 80, 25);
            }
            if (t == 45) setAnim(ANIM_STOMP);
            if (t == 60 || t == 85 || t == 110) stomp(sl, t == 110);
            if (t >= 140) {
                transformTick = -1; setAnim(ANIM_IDLE); cooldown = 30;
                cd[A_DOMINION] = 240; cd[A_SPIRITS] = 40; cd[A_GRAVITY] = 60; cd[A_APOC] = 200; cd[A_DIVINE] = 80; cd[A_WRATH] = 400;
            }
        }
    }

    private void stomp(ServerLevel sl, boolean last) {
        Fx.sound(sl, position(), SoundEvents.ANVIL_LAND, 4f, 0.4f);
        Fx.sound(sl, position(), SoundEvents.GENERIC_EXPLODE, 3f, 0.5f);
        Fx.shake(sl, position(), 110, 2.2f, 24);
        rings.add(new ShockRing(position(), 3, 0.9, 26, 6f));
        sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEEPSLATE.defaultBlockState()), getX(), getY() + 0.3, getZ(), 120, 5, 0.3, 5, 0.4);
        if (last) {
            hostileWorld = true;
            speak(sl, "จงดู... ทุกสิ่งมีชีวิตจะมองเจ้าเป็นศัตรู!");
            Fx.titleNear(sl, position(), 160, Component.literal("§c§lสิ่งมีชีวิตทุกตัวเป็นศัตรู!"), Component.literal("§7ทั้งป่าตกอยู่ใต้บัญชาของราชา"), 5, 70, 25);
            tickHostile(sl);
        }
    }

    private void tickHostile(ServerLevel sl) {
        Player nearest = sl.getNearestPlayer(this, 100.0);
        if (nearest == null) return;
        AABB box = getBoundingBox().inflate(64);
        for (Mob m : sl.getEntitiesOfClass(Mob.class, box, e -> !(e instanceof GreatSheepBoss) && !(e instanceof SpiritSheep)
                && !(e instanceof GreatSheepPet) && !(e instanceof EnderDragon) && !(e instanceof TamableAnimal t && t.isTame()))) {
            if (m instanceof PathfinderMob pm && HOSTILE.add(pm)) {
                pm.goalSelector.addGoal(1, new MeleeAttackGoal(pm, 1.35D, true));
                pm.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(pm, Player.class, false));
            }
            m.setTarget(nearest);
            m.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 80, 1, true, false));
            m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 0, true, false));
        }
    }

    // ----------------------------------------------------------------- terrain carving
    private void carve(ServerLevel sl) {
        if (!sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        int ph = getPhase();
        AABB bb = getBoundingBox().inflate(0.4, 0, 0.4);
        int y0 = Mth.floor(bb.minY + 0.35), y1 = Mth.floor(bb.maxY);
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(Mth.floor(bb.minX), y0, Mth.floor(bb.minZ), Mth.floor(bb.maxX), y1, Mth.floor(bb.maxZ))) {
            if (count > 600) break;
            BlockState st = sl.getBlockState(pos);
            if (st.isAir()) continue;
            if (ph == 1 && !st.is(BlockTags.LEAVES)) continue;
            float h = st.getDestroySpeed(sl, pos);
            if (h < 0 || h >= 50f || !st.getFluidState().isEmpty()) continue;
            if (count < 2) sl.levelEvent(2001, pos, Block.getId(st));
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            count++;
        }
    }

    // ----------------------------------------------------------------- death
    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (!(this.level() instanceof ServerLevel sl)) return;
        int t = this.deathTime;
        Vec3 p = position();
        if (t == 1) {
            rings.clear(); dominionTicks = 0;
            GreatSheepData d = GreatSheepData.get(sl.getServer());
            d.bossActive = false; d.bossDefeated = true; d.setDirty();
            Ending.bossEnding(sl);
            Fx.sound(sl, p, SoundEvents.ENDER_DRAGON_DEATH, 5f, 0.5f);
        }
        if (t < 170) {
            sl.sendParticles(Fx.PURPLE_BIG, getX(), getY() + getBbHeight() * random.nextDouble(), getZ(), 10, getBbWidth() * 0.4, 0.5, getBbWidth() * 0.4, 0.05);
            sl.sendParticles(ParticleTypes.SOUL, getX(), getY() + getBbHeight() * 0.5, getZ(), 3, getBbWidth() * 0.4, getBbHeight() * 0.4, getBbWidth() * 0.4, 0.05);
            if (t % 10 == 0) Fx.shake(sl, p, 100, 0.4f + t / 120f, 14);
            if (t == 60 || t == 110 || t == 150) Fx.lightning(sl, p.add(random.nextInt(11) - 5, 0, random.nextInt(11) - 5));
            if (t % 25 == 0) Fx.sound(sl, p, SoundEvents.WITHER_HURT, 3f, 0.4f);
        }
        if (t == 170) {
            Fx.flash(sl, p, 200, 0xFFFFFF, 50);
            Fx.shake(sl, p, 120, 3f, 40);
            Fx.sound(sl, p, SoundEvents.GENERIC_EXPLODE, 6f, 0.5f);
            Fx.sound(sl, p, SoundEvents.TOTEM_USE, 4f, 0.6f);
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 2, getZ(), 8, 4, 2, 4, 0);
            sl.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 150, 3, 4, 3, 0.4);
            Fx.firework(sl, p.add(0, 6, 0), new int[]{0xB06CFF, 0xFFD966});
            drop(sl, new ItemStack(ModRegistry.JUDGMENT.get()), 0, 0);
            drop(sl, new ItemStack(ModRegistry.KINGS_HORN.get(), 2), 1.2, 0.3);
            drop(sl, new ItemStack(ModRegistry.DIVINE_CORE.get()), -1.2, -0.3);
            ExperienceOrb.award(sl, p, 25000);
        }
        if (t >= 200) {
            bossEvent.removeAllPlayers();
            sl.broadcastEntityEvent(this, (byte) 60);
            this.discard();
        }
    }

    private void drop(ServerLevel sl, ItemStack st, double dx, double dz) {
        ItemEntity ie = new ItemEntity(sl, getX() + dx, getY() + 1.5, getZ() + dz, st);
        ie.setDeltaMovement(dx * 0.1, 0.4, dz * 0.1);
        ie.setUnlimitedLifetime();
        ie.setGlowingTag(true);
        ie.setInvulnerable(true);
        sl.addFreshEntity(ie);
    }
}
