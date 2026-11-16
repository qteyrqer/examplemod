package com.example.witherstorm.client.render;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.client.model.WitherStormGeoModel;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.layer.builtin.TextureLayerGeoLayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * The vanilla wither's energy armour, ported to the Wither Storm.
 *
 * <p>Vanilla's powered wither re-renders its model through an {@code EnergySwirlLayer}: the model is
 * drawn a second time with {@code textures/entity/wither/wither_armor.png} and a render type that
 * scrolls the UVs, so crackling energy plates crawl over the body. This layer does the same for the
 * storm - it re-renders the baked model with the scroll pass while the storm is powered (at or below
 * half health), which also covers most of the materialising phase, exactly like the vanilla wither.</p>
 *
 * <p>GeckoLib's render-layer generics are bounded on {@code GeoRenderState}, which
 * {@code LivingEntityRenderState} only implements at runtime through GeckoLib's interface injection, so
 * the layer is written against the raw types - the same reason {@code WitherStormRenderer} takes a raw
 * {@code RenderPassInfo}.</p>
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class StormArmorLayer extends TextureLayerGeoLayer {
    /** 128x128 upscale of vanilla's 64x64 {@code wither_armor.png}, see tools/energy_armor_texture.py. */
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
        WitherStormMod.MOD_ID,
        "textures/entity/wither_storm_armor.png"
    );

    public StormArmorLayer(GeoEntityRenderer renderer) {
        super(renderer, TEXTURE);
    }

    @Override
    protected @Nullable RenderType getRenderType(GeoRenderState renderState) {
        if (!renderState.getOrDefaultGeckolibData(WitherStormGeoModel.POWERED, false)) {
            return null;
        }
        // Same scroll as vanilla's EnergySwirlLayer: a slow horizontal wobble plus a steady vertical drift.
        float age = renderState instanceof EntityRenderState state ? state.ageInTicks : 0.0F;
        float uOffset = Mth.cos(age * 0.02F) * 3.0F % 1.0F;
        float vOffset = age * 0.01F % 1.0F;
        return RenderTypes.energySwirl(TEXTURE, uOffset, vOffset);
    }
}
