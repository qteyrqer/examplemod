package com.example.witherstorm.client.render;

import com.example.witherstorm.client.model.WitherStormGeoModel;
import com.example.witherstorm.entity.WitherStormEntity;
import com.example.witherstorm.storm.StormPhase;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * GeckoLib renderer for the Wither Storm.
 *
 * <p>{@link GeoEntityRenderer} handles model baking, animation playback and the render-state pipeline.
 * On top of that this renderer</p>
 * <ul>
 *   <li>scales the authored model (about 1.5 blocks tall) up to boss size, and applies the per phase
 *       growth through {@link LivingEntityRenderState#scale};</li>
 *   <li>aims the {@code head1}, {@code head2} and {@code head3} bones at their own targets, the same
 *       way the vanilla Wither rotates its three heads.</li>
 * </ul>
 */
public class WitherStormRenderer extends GeoEntityRenderer<WitherStormEntity, LivingEntityRenderState> {
    private static final String[] HEAD_BONES = {"head1", "head2", "head3"};

    public WitherStormRenderer(EntityRendererProvider.Context context) {
        super(context, new WitherStormGeoModel());
        this.withScale(StormPhase.MODEL_SCALE);
        // Vanilla wither: the energy armour shell crawls over the body once it is powered (<= half health).
        this.withRenderLayer(new StormArmorLayer(this));
    }

    @Override
    public void extractRenderState(WitherStormEntity entity, LivingEntityRenderState renderState, float partialTick) {
        super.extractRenderState(entity, renderState, partialTick);
        float scale = entity.getStormScale();
        // Vanilla Wither grows from 75% to full size while materialising.
        int invulnerable = entity.getInvulnerableTicks();
        if (invulnerable > 0) {
            scale *= 1.0F - Math.min(1.0F, invulnerable / 220.0F) * 0.25F;
        }
        renderState.scale = scale;
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void preRenderPass(RenderPassInfo renderPassInfo, SubmitNodeCollector renderTasks) {
        renderPassInfo.addBoneUpdater((info, snapshots) -> applyHeadAim(info, snapshots));
        super.preRenderPass(renderPassInfo, renderTasks);
    }

    /**
     * Rotates the head bones towards the target captured in the render state. Runs on top of whatever
     * the current animation did to those bones, so idle/move motion is preserved.
     */
    private static void applyHeadAim(RenderPassInfo<?> renderPassInfo, BoneSnapshots snapshots) {
        Object raw = renderPassInfo.getGeckolibData(WitherStormGeoModel.HEAD_ROTATIONS);
        if (!(raw instanceof float[] data) || data.length < HEAD_BONES.length * 4) {
            return;
        }
        float partialTick = ((EntityRenderState) renderPassInfo.renderState()).partialTick;
        for (int i = 0; i < HEAD_BONES.length; i++) {
            float yaw = Mth.lerp(partialTick, data[i], data[i + 3]);
            float pitch = Mth.lerp(partialTick, data[i + 6], data[i + 9]);
            snapshots.get(HEAD_BONES[i]).ifPresent(snapshot -> {
                // GeckoLib models are authored Y-up (Bedrock), vanilla's model space is Y-down, so the
                // yaw and pitch signs are inverted relative to ModelPart.
                snapshot.setRotY(snapshot.getRotY() - yaw * Mth.DEG_TO_RAD);
                snapshot.setRotX(snapshot.getRotX() - pitch * Mth.DEG_TO_RAD);
            });
        }
    }
}
