package com.greatsheep;

import com.greatsheep.entity.*;
import com.greatsheep.net.NetHandler;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(GreatSheepMod.MOD_ID)
public class GreatSheepMod {
    public static final String MOD_ID = "greatsheep";

    public GreatSheepMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.ENTITIES.register(bus);
        ModRegistry.ITEMS.register(bus);
        ModRegistry.TABS.register(bus);
        bus.addListener(this::commonSetup);
        bus.addListener(this::attributes);
        bus.addListener(this::attributeMods);
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(NetHandler::register);
    }

    private void attributes(EntityAttributeCreationEvent e) {
        e.put(ModRegistry.PET.get(), GreatSheepPet.createAttributes().build());
        e.put(ModRegistry.BOSS.get(), GreatSheepBoss.createAttributes().build());
        e.put(ModRegistry.SPIRIT.get(), SpiritSheep.createAttributes().build());
    }

    /** Give every living entity an attack attribute so that, in phase 3, even cows and chickens can fight. */
    private void attributeMods(EntityAttributeModificationEvent e) {
        for (EntityType<? extends LivingEntity> t : e.getTypes()) {
            if (!e.has(t, Attributes.ATTACK_DAMAGE)) e.add(t, Attributes.ATTACK_DAMAGE, 2.0D);
            if (!e.has(t, Attributes.ATTACK_KNOCKBACK)) e.add(t, Attributes.ATTACK_KNOCKBACK, 0.0D);
        }
    }
}
