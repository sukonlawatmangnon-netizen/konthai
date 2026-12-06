package com.greatsheep.item;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/** Hero's Armor (เกราะของวีรบุรุษ): +4 hearts per piece and a powerful full-set bonus. */
public class HeroArmorItem extends ArmorItem {
    public HeroArmorItem(Type type, Properties props) { super(HeroArmorMaterial.INSTANCE, type, props); }

    @Override public boolean isFoil(ItemStack s) { return true; }

    @Override
    public Multimap<Attribute, AttributeModifier> getAttributeModifiers(EquipmentSlot slot, ItemStack stack) {
        Multimap<Attribute, AttributeModifier> base = super.getAttributeModifiers(slot, stack);
        if (slot != getType().getSlot()) return base;
        UUID id = UUID.nameUUIDFromBytes(("greatsheep_hero_" + slot.getName()).getBytes());
        ImmutableMultimap.Builder<Attribute, AttributeModifier> b = ImmutableMultimap.builder();
        b.putAll(base);
        b.put(Attributes.MAX_HEALTH, new AttributeModifier(id, "Hero's vitality", 4.0, AttributeModifier.Operation.ADDITION));
        return b.build();
    }

    public static boolean fullSet(Player p) {
        for (ItemStack s : p.getInventory().armor) if (!(s.getItem() instanceof HeroArmorItem)) return false;
        return true;
    }

    @Override
    public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (level.isClientSide || getType() != Type.HELMET || player.tickCount % 20 != 0 || !fullSet(player)) return;
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 260, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 440, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 260, 1, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 260, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 260, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 260, 1, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 260, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 260, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.JUMP, 260, 0, true, false, true));
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tips, TooltipFlag f) {
        tips.add(Component.translatable("tooltip.greatsheep.hero.1").withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("tooltip.greatsheep.hero.2").withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.add(Component.translatable("tooltip.greatsheep.hero.3").withStyle(ChatFormatting.GRAY));
    }
}
