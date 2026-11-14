package com.example.witherstorm.registry;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.entity.WitherStormEntity;
import com.example.witherstorm.storm.StormPhase;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister.Entities ENTITY_TYPES = DeferredRegister.createEntities(WitherStormMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<WitherStormEntity>> WITHER_STORM =
        ENTITY_TYPES.registerEntityType(
            "wither_storm",
            WitherStormEntity::new,
            MobCategory.MONSTER,
            builder -> builder
                .sized(StormPhase.BASE_WIDTH, StormPhase.BASE_HEIGHT)
                .clientTrackingRange(16)
                .updateInterval(2)
                .fireImmune()
                .canSpawnFarFromPlayer()
                .notInPeaceful()
        );

    private ModEntities() {
    }
}
