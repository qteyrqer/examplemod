package com.example.witherstorm.client.render;

import com.example.witherstorm.entity.StormDebrisEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.RenderShape;

/**
 * Draws a {@link StormDebrisEntity} as the block it was torn from.
 *
 * <p>Uses the same pipeline as vanilla's {@code FallingBlockRenderer}: a {@link MovingBlockRenderState}
 * is filled per frame and submitted with {@code submitMovingBlock}, which gives the flying block the
 * correct model, tint and lighting without a custom block renderer.</p>
 */
public class StormDebrisRenderer extends EntityRenderer<StormDebrisEntity, StormDebrisRenderer.DebrisRenderState> {
    public StormDebrisRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.4F;
    }

    /** Render state carrying the moving block model data. */
    public static class DebrisRenderState extends EntityRenderState {
        public final MovingBlockRenderState moving = new MovingBlockRenderState();
    }

    @Override
    public DebrisRenderState createRenderState() {
        return new DebrisRenderState();
    }

    @Override
    public void extractRenderState(StormDebrisEntity entity, DebrisRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        BlockPos pos = BlockPos.containing(entity.getX(), entity.getBoundingBox().maxY, entity.getZ());
        state.moving.blockState = entity.getBlockState();
        state.moving.blockPos = pos;
        state.moving.randomSeedPos = entity.blockPosition();
        if (entity.level() instanceof ClientLevel clientLevel) {
            state.moving.biome = clientLevel.getBiome(pos);
            state.moving.cardinalLighting = clientLevel.cardinalLighting();
            state.moving.lightEngine = clientLevel.getLightEngine();
        }
    }

    @Override
    public void submit(DebrisRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                       CameraRenderState camera) {
        if (state.moving.blockState.getRenderShape() == RenderShape.MODEL) {
            poseStack.pushPose();
            poseStack.translate(-0.5D, 0.0D, -0.5D);
            submitNodeCollector.submitMovingBlock(poseStack, state.moving, state.outlineColor);
            poseStack.popPose();
            super.submit(state, poseStack, submitNodeCollector, camera);
        }
    }
}
