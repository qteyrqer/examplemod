package com.example.witherstorm.client.render;

import com.example.witherstorm.client.model.StormSkullGeoModel;
import com.example.witherstorm.entity.StormSkullEntity;
import com.geckolib.renderer.specialty.DirectionalProjectileRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/**
 * GeckoLib renderer for the Wither Storm's skull volleys.
 *
 * <p>{@link DirectionalProjectileRenderer} aims the model along the projectile's motion. The Blockbench
 * export looks the other way round (its skull face is on -Z and the flames on +Z, which put the fire
 * plume in front), so {@code tools/prepare_skull_assets.py} wraps it in a root bone rotated 180 about
 * Y: the face now leads and the fire trails. The same script centres the model on its origin, so no
 * extra scale or translation is needed here - the skull is exactly the vanilla wither skull's size.</p>
 */
public class StormSkullRenderer extends DirectionalProjectileRenderer<StormSkullEntity, EntityRenderState> {
    public StormSkullRenderer(EntityRendererProvider.Context context) {
        super(context, new StormSkullGeoModel());
    }
}
