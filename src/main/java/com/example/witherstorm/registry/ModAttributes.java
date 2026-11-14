package com.example.witherstorm.registry;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.entity.WitherStormEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES =
        DeferredRegister.create(Registries.ATTRIBUTE, WitherStormMod.MOD_ID);

    /**
     * Multiplier applied to the mass the storm gains while absorbing. {@code 1.0} is the tuned default,
     * lower values evolve faster (minimum {@code 0.1}), higher values slower (maximum {@code 10}).
     * Registered as a real attribute so it can be changed in game with {@code /attribute}.
     */
    public static final DeferredHolder<Attribute, Attribute> EVOLUTION_RATE = ATTRIBUTES.register(
        "evolution_rate",
        () -> new RangedAttribute("attribute.witherstorm.evolution_rate", 1.0D, 0.1D, 10.0D).setSyncable(true)
    );

    private ModAttributes() {
    }

    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(ModEntities.WITHER_STORM.get(), WitherStormEntity.createAttributes().build());
    }
}
