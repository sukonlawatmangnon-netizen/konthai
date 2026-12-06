package com.greatsheep.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.greatsheep.logic.Fx;
import com.greatsheep.logic.GravityFields;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Judgment - legendary gravity blade of the Forgotten King. */
public class JudgmentSword extends SwordItem {
    private static final UUID U_ARMOR = UUID.fromString("5d1f0a62-7c0e-4b7b-9a40-1e6d2b8f0a01");
    private static final UUID U_TOUGH = UUID.fromString("5d1f0a62-7c0e-4b7b-9a40-1e6d2b8f0a02");
    private static final UUID U_HEALTH = UUID.fromString("5d1f0a62-7c0e-4b7b-9a40-1e6d2b8f0a03");
    private static final UUID U_SPEED = UUID.fromString("5d1f0a62-7c0e-4b7b-9a40-1e6d2b8f0a04");
    private static final UUID U_KB = UUID.fromString("5d1f0a62-7c0e-4b7b-9a40-1e6d2b8f0a05");

    public JudgmentSword(Properties p) { super(JudgmentTier.INSTANCE, 5, -2.0F, p); }

    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public boolean canBeDepleted() { return false; }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base = super.getAttributeModifiers(slot, stack);
        if (slot != EquipmentSlot.MAINHAND) return base;
        ImmutableMultimap.Builder<Attribute, AttributeModifier> b = ImmutableMultimap.builder();
        b.putAll(base);
        b.put(Attributes.ARMOR, new AttributeModifier(U_ARMOR, "Judgment armor", 8.0, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.ARMOR_TOUGHNESS, new AttributeModifier(U_TOUGH, "Judgment toughness", 4.0, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.MAX_HEALTH, new AttributeModifier(U_HEALTH, "Judgment vitality", 20.0, AttributeModifier.Operation.ADDITION));
        b.put(Attributes.MOVEMENT_SPEED, new AttributeModifier(U_SPEED, "Judgment swiftness", 0.12, AttributeModifier.Operation.MULTIPLY_BASE));
        b.put(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(U_KB, "Judgment weight", 0.4, AttributeModifier.Operation.ADDITION));
        return b.build();
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player p) || p.tickCount % 10 != 0) return;
        if (!selected && p.getOffhandItem() != stack) return;
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 330, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 1, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 1, true, false, true));
        p.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 1, true, false, true));
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker.level() instanceof ServerLevel sl) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 2));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            target.setDeltaMovement(target.getDeltaMovement().add(0, 0.35, 0));
            target.hurtMarked = true;
            sl.sendParticles(Fx.PURPLE_BIG, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 14, 0.4, 0.5, 0.4, 0.05);
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, target.getX(), target.getY() + target.getBbHeight() / 2, target.getZ(), 12, 0.4, 0.5, 0.4, 0.2);
            float cleave = (float) attacker.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.35f;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.5), x -> x != attacker && x != target && x instanceof Enemy && x.isAlive())) {
                e.hurt(attacker instanceof Player pl ? sl.damageSources().playerAttack(pl) : sl.damageSources().mobAttack(attacker), cleave);
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }

    /** Right click: King's Gravity - a gravity well at the point you look at. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack st = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(st);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            HitResult hr = player.pick(28.0, 0.0F, false);
            Vec3 c = hr.getLocation();
            GravityFields.add(sl, c, 9.0, 6, 34, 16f, 2.0, player.getUUID(), false);
            Fx.sound(sl, player.position(), SoundEvents.ENDER_DRAGON_GROWL, 1.0f, 1.4f);
            player.getCooldowns().addCooldown(this, 300);
        }
        player.swing(hand);
        return InteractionResultHolder.sidedSuccess(st, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tips, TooltipFlag f) {
        tips.add(Component.translatable("tooltip.greatsheep.judgment.1").withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.add(Component.translatable("tooltip.greatsheep.judgment.2").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.greatsheep.judgment.3").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable("tooltip.greatsheep.judgment.4").withStyle(ChatFormatting.GOLD));
    }
}
