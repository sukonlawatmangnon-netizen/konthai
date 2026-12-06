package com.greatsheep.item;

import com.greatsheep.GreatSheepMod;
import com.greatsheep.ModRegistry;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

public enum HeroArmorMaterial implements ArmorMaterial {
    INSTANCE;

    private static final int[] DURABILITY = {11, 16, 15, 13};   // boots, legs, chest, helmet (vanilla order)
    private static final int[] DEFENSE = {5, 8, 10, 5};

    @Override public int getDurabilityForType(ArmorItem.Type t) { return DURABILITY[t.getSlot().getIndex()] * 70; }
    @Override public int getDefenseForType(ArmorItem.Type t) { return DEFENSE[t.getSlot().getIndex()]; }
    @Override public int getEnchantmentValue() { return 30; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModRegistry.DIVINE_CORE.get()); }
    @Override public String getName() { return GreatSheepMod.MOD_ID + ":hero"; }
    @Override public float getToughness() { return 5.0F; }
    @Override public float getKnockbackResistance() { return 0.15F; }
}
