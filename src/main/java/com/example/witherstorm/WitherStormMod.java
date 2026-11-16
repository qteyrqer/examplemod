package com.example.witherstorm;

import com.example.witherstorm.config.CommonConfig;
import com.example.witherstorm.config.ServerConfig;
import com.example.witherstorm.registry.ModAttributes;
import com.example.witherstorm.registry.ModEntities;
import com.example.witherstorm.registry.ModItems;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.minecraft.world.item.CreativeModeTabs;
import org.slf4j.Logger;

/**
 * Entry point of the Wither Storm mod.
 *
 * <p>Milestone M0/M1 scaffolding: the mod currently registers the storm entity, its attributes,
 * the spawn egg and the {@code /witherstorm} command tree. Gameplay systems (absorption, evolution,
 * targeting, the Bowels dimension and the command block boss fight) are added in later milestones.</p>
 */
@Mod(WitherStormMod.MOD_ID)
public final class WitherStormMod {
    public static final String MOD_ID = "witherstorm";
    public static final Logger LOGGER = LogUtils.getLogger();

    public WitherStormMod(IEventBus modEventBus, ModContainer modContainer) {
        ModItems.ITEMS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModAttributes.ATTRIBUTES.register(modEventBus);

        modEventBus.addListener(ModAttributes::onEntityAttributeCreation);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::addCreativeTabContents);

        modContainer.registerConfig(ModConfig.Type.LOCAL, CommonConfig.SPEC);
        modContainer.registerConfig(ModConfig.Type.SYNCED, ServerConfig.SPEC);

        NeoForge.EVENT_BUS.register(this);

        LOGGER.info("[Wither Storm] common entry point loaded");
    }

    /**
     * Headless verification hook: run with {@code -Dwitherstorm.selftest=true} to execute
     * {@link com.example.witherstorm.storm.StormSelftest} once the server has loaded and then stop.
     */
    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        if (!Boolean.getBoolean("witherstorm.selftest")) {
            return;
        }
        // Run on the first server tick rather than inside the startup event: chunks and their entity
        // sections are only fully live once the server is ticking, and the test spawns entities and
        // immediately queries them.
        event.getServer().execute(() -> {
            boolean ok = com.example.witherstorm.storm.StormSelftest.run(
                event.getServer().overworld(),
                line -> LOGGER.info("[selftest] {}", line)
            );
            LOGGER.info("[selftest] result: {}", ok ? "PASS" : "FAIL");
            event.getServer().halt(false);
        });
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.debug("[Wither Storm] common setup, evolution rate default = {}", CommonConfig.EVOLUTION_RATE_DEFAULT.get());
    }

    private void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(ModItems.WITHER_STORM_SPAWN_EGG);
        }
    }
}
