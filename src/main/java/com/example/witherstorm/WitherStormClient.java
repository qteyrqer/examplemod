package com.example.witherstorm;

import com.example.witherstorm.client.render.StormDebrisRenderer;
import com.example.witherstorm.client.render.StormSkullRenderer;
import com.example.witherstorm.client.render.WitherStormRenderer;
import com.example.witherstorm.config.ClientConfig;
import com.example.witherstorm.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Client entry point. This class is never loaded on a dedicated server, so it may reference client
 * only classes directly.
 */
@Mod(value = WitherStormMod.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = WitherStormMod.MOD_ID, value = Dist.CLIENT)
public final class WitherStormClient {
    public WitherStormClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.WITHER_STORM.get(), WitherStormRenderer::new);
        event.registerEntityRenderer(ModEntities.STORM_SKULL.get(), StormSkullRenderer::new);
        event.registerEntityRenderer(ModEntities.STORM_DEBRIS.get(), StormDebrisRenderer::new);
    }
}
