package com.greatsheep;

import com.greatsheep.entity.*;
import com.greatsheep.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private ModRegistry() {}

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GreatSheepMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GreatSheepMod.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GreatSheepMod.MOD_ID);

    public static final RegistryObject<EntityType<GreatSheepPet>> PET = ENTITIES.register("great_sheep",
            () -> EntityType.Builder.of(GreatSheepPet::new, MobCategory.CREATURE).sized(0.9F, 1.3F).clientTrackingRange(10).build("great_sheep"));
    public static final RegistryObject<EntityType<GreatSheepBoss>> BOSS = ENTITIES.register("forgotten_one",
            () -> EntityType.Builder.of(GreatSheepBoss::new, MobCategory.MONSTER).sized(1.7F, 2.9F).fireImmune().clientTrackingRange(32).updateInterval(1).build("forgotten_one"));
    public static final RegistryObject<EntityType<SpiritSheep>> SPIRIT = ENTITIES.register("spirit_sheep",
            () -> EntityType.Builder.of(SpiritSheep::new, MobCategory.MONSTER).sized(0.9F, 1.1F).fireImmune().clientTrackingRange(16).updateInterval(1).build("spirit_sheep"));
    public static final RegistryObject<EntityType<WoolOrb>> WOOL_ORB = ENTITIES.register("wool_orb",
            () -> EntityType.Builder.<WoolOrb>of(WoolOrb::new, MobCategory.MISC).sized(2.4F, 2.4F).fireImmune().clientTrackingRange(24).updateInterval(1).build("wool_orb"));

    public static final RegistryObject<Item> JUDGMENT = ITEMS.register("judgment",
            () -> new JudgmentSword(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> HERO_HELMET = ITEMS.register("hero_helmet",
            () -> new HeroArmorItem(ArmorItem.Type.HELMET, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> HERO_CHESTPLATE = ITEMS.register("hero_chestplate",
            () -> new HeroArmorItem(ArmorItem.Type.CHESTPLATE, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> HERO_LEGGINGS = ITEMS.register("hero_leggings",
            () -> new HeroArmorItem(ArmorItem.Type.LEGGINGS, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> HERO_BOOTS = ITEMS.register("hero_boots",
            () -> new HeroArmorItem(ArmorItem.Type.BOOTS, new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> KINGS_HORN = ITEMS.register("kings_horn",
            () -> new FoilItem(new Item.Properties().rarity(Rarity.RARE).fireResistant(), "tooltip.greatsheep.kings_horn"));
    public static final RegistryObject<Item> DIVINE_CORE = ITEMS.register("divine_core",
            () -> new FoilItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant(), "tooltip.greatsheep.divine_core"));
    public static final RegistryObject<Item> PET_EGG = ITEMS.register("great_sheep_spawn_egg",
            () -> new ForgeSpawnEggItem(PET, 0x6b6b75, 0xa14bff, new Item.Properties()));
    public static final RegistryObject<Item> BOSS_EGG = ITEMS.register("forgotten_one_spawn_egg",
            () -> new ForgeSpawnEggItem(BOSS, 0x120f19, 0xd36bff, new Item.Properties()));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.greatsheep"))
            .icon(() -> new ItemStack(JUDGMENT.get()))
            .displayItems((params, out) -> {
                out.accept(JUDGMENT.get());
                out.accept(HERO_HELMET.get());
                out.accept(HERO_CHESTPLATE.get());
                out.accept(HERO_LEGGINGS.get());
                out.accept(HERO_BOOTS.get());
                out.accept(KINGS_HORN.get());
                out.accept(DIVINE_CORE.get());
                out.accept(PET_EGG.get());
                out.accept(BOSS_EGG.get());
            }).build());
}
