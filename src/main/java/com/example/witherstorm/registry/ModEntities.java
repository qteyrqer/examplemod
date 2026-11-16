package com.example.witherstorm.registry;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.entity.StormDebrisEntity;
import com.example.witherstorm.entity.StormSkullEntity;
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

    /** The flaming skull projectiles. Rendered by GeckoLib, spawn-only via the storm's heads. */
    public static final DeferredHolder<EntityType<?>, EntityType<StormSkullEntity>> STORM_SKULL =
        ENTITY_TYPES.registerEntityType(
            "storm_skull",
            StormSkullEntity::new,
            MobCategory.MISC,
            builder -> builder
                .noLootTable()
                .sized(StormSkullEntity.SIZE, StormSkullEntity.SIZE)
                .clientTrackingRange(8)
                .updateInterval(5)
                .fireImmune()
        );

    /** One block torn out of the terrain and dragged into the storm's chest. Presentation only. */
    public static final DeferredHolder<EntityType<?>, EntityType<StormDebrisEntity>> STORM_DEBRIS =
        ENTITY_TYPES.registerEntityType(
            "storm_debris",
            StormDebrisEntity::new,
            MobCategory.MISC,
            builder -> builder
                .noLootTable()
                .noSave()
                .sized(0.98F, 0.98F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .fireImmune()
        );

    private ModEntities() {
    }
}
