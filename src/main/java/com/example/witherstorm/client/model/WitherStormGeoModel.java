package com.example.witherstorm.client.model;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.entity.WitherStormEntity;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.model.GeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

/**
 * GeckoLib model for the Wither Storm.
 *
 * <p>Assets live in the GeckoLib 5 layout:</p>
 * <ul>
 *   <li>{@code assets/witherstorm/geckolib/models/entity/wither_storm.geo.json}</li>
 *   <li>{@code assets/witherstorm/geckolib/animations/entity/wither_storm.animation.json}</li>
 *   <li>{@code assets/witherstorm/textures/entity/wither_storm.png}</li>
 * </ul>
 *
 * <p>The geometry and animation files come from the Blockbench export and are normalised by
 * {@code tools/prepare_geckolib_assets.py} (duplicate bone names are made unique).</p>
 */
public class WitherStormGeoModel extends GeoModel<WitherStormEntity> {
    /** {@code assets/witherstorm/geckolib/models/entity/wither_storm.geo.json} */
    public static final Identifier MODEL = Identifier.fromNamespaceAndPath(WitherStormMod.MOD_ID, "entity/wither_storm");
    /** {@code assets/witherstorm/geckolib/animations/entity/wither_storm.animation.json} */
    public static final Identifier ANIMATIONS = Identifier.fromNamespaceAndPath(WitherStormMod.MOD_ID, "entity/wither_storm");
    /** {@code assets/witherstorm/textures/entity/wither_storm.png} */
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
        WitherStormMod.MOD_ID,
        "textures/entity/wither_storm.png"
    );

    /** Whether the storm is at or below half health, which drives the vanilla style energy armour layer. */
    public static final DataTicket<Boolean> POWERED =
        DataTicket.create("witherstorm:powered", Boolean.class);

    /** Remaining spawn invulnerability ticks, captured so the texture getter can flicker like vanilla. */
    public static final DataTicket<Integer> INVULNERABLE_TICKS =
        DataTicket.create("witherstorm:invulnerable_ticks", Integer.class);

    /**
     * Per head aim captured from the entity, laid out as
     * {@code [yawO0..2, yaw0..2, pitchO0..2, pitch0..2]} in degrees, relative to the body yaw.
     * The renderer interpolates these with the frame partial tick and applies them to the head bones.
     */
    public static final DataTicket<float[]> HEAD_ROTATIONS =
        DataTicket.create("witherstorm:head_rotations", float[].class);

    @Override
    public Identifier getModelResource(GeoRenderState renderState) {
        return MODEL;
    }

    /** Command block frames baked by tools/command_block_anim.py (4 authored frames -> 16 samples over 40 ticks). */
    private static final int CB_SAMPLES = 16;
    private static final float CB_LOOP_TICKS = 40.0F;

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        // Vanilla command block: the nine buttons breathe on a four frame, 40 tick loop. The armour
        // variant carries its own baked loop, so the chest keeps moving while the storm materialises.
        float age = renderState instanceof net.minecraft.client.renderer.entity.state.EntityRenderState state
            ? state.ageInTicks
            : 0.0F;
        int frame = (int) ((age % CB_LOOP_TICKS) / CB_LOOP_TICKS * CB_SAMPLES) % CB_SAMPLES;

        Integer invulnerable = renderState.getGeckolibData(INVULNERABLE_TICKS);
        if (invulnerable != null && invulnerable > 0) {
            // Vanilla Wither: solid blue while far from done, then flicker every 5 ticks.
            boolean armour = invulnerable > 80 || invulnerable / 5 % 2 != 1;
            return armour ? invulnerableFrame(frame) : commandBlockFrame(frame);
        }
        return commandBlockFrame(frame);
    }

    private static Identifier commandBlockFrame(int frame) {
        return Identifier.fromNamespaceAndPath(WitherStormMod.MOD_ID,
            "textures/entity/wither_storm_cb_" + frame + ".png");
    }

    private static Identifier invulnerableFrame(int frame) {
        return Identifier.fromNamespaceAndPath(WitherStormMod.MOD_ID,
            "textures/entity/wither_storm_invulnerable_" + frame + ".png");
    }

    @Override
    public Identifier getAnimationResource(WitherStormEntity animatable) {
        return ANIMATIONS;
    }

    @Override
    public void addAdditionalStateData(WitherStormEntity animatable, @Nullable Object relatedObject,
                                       GeoRenderState renderState) {
        float[] data = new float[WitherStormEntity.HEAD_COUNT * 4];
        float bodyYaw = animatable.yBodyRot;
        for (int i = 0; i < WitherStormEntity.HEAD_COUNT; i++) {
            data[i] = Mth.wrapDegrees(animatable.getHeadYRot(0.0F, i) - bodyYaw);
            data[i + 3] = Mth.wrapDegrees(animatable.getHeadYRot(1.0F, i) - bodyYaw);
            data[i + 6] = animatable.getHeadXRot(0.0F, i);
            data[i + 9] = animatable.getHeadXRot(1.0F, i);
        }
        renderState.addGeckolibData(HEAD_ROTATIONS, data);
        renderState.addGeckolibData(INVULNERABLE_TICKS, animatable.getInvulnerableTicks());
        renderState.addGeckolibData(POWERED, animatable.isPowered());
    }
}
