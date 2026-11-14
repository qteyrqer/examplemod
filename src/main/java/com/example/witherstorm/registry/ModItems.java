package com.example.witherstorm.registry;

import com.example.witherstorm.WitherStormMod;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(WitherStormMod.MOD_ID);

    public static final DeferredItem<SpawnEggItem> WITHER_STORM_SPAWN_EGG = ITEMS.registerItem(
        "wither_storm_spawn_egg",
        properties -> new SpawnEggItem(properties.spawnEgg(ModEntities.WITHER_STORM.get()))
    );

    private ModItems() {
    }

    /** Marker to make sure the class is loaded before registry events run. */
    public static void touch() {
    }
}
