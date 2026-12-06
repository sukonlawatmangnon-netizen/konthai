package com.greatsheep.item;

import com.greatsheep.ModRegistry;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

public enum JudgmentTier implements Tier {
    INSTANCE;

    @Override public int getUses() { return 9999; }
    @Override public float getSpeed() { return 10.0F; }
    @Override public float getAttackDamageBonus() { return 8.0F; }
    @Override public int getLevel() { return 5; }
    @Override public int getEnchantmentValue() { return 25; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(ModRegistry.DIVINE_CORE.get()); }
}
