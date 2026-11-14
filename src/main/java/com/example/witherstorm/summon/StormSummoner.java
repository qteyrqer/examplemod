package com.example.witherstorm.summon;

import com.example.witherstorm.entity.WitherStormEntity;
import com.example.witherstorm.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import net.minecraft.world.level.block.state.pattern.BlockPatternBuilder;
import net.minecraft.world.level.block.state.predicate.BlockStatePredicate;

/**
 * Summons the Wither Storm from the ritual structure.
 *
 * <p>Same T shape as the vanilla Wither, except the middle block of the base row is a Command Block:</p>
 *
 * <pre>
 *   ^ ^ ^     wither skeleton skulls
 *   # C #     soul sand / soul soil, Command Block in the middle
 *     #       soul sand / soul soil
 * </pre>
 *
 * <p>Placing the last skull consumes the structure and spawns the storm.</p>
 */
public final class StormSummoner {
    private static BlockPattern pattern;

    private StormSummoner() {
    }

    /**
     * Checks for a complete ritual structure around {@code skullPos} and spawns the storm if it matches.
     *
     * @return true when a storm was spawned
     */
    public static boolean trySpawn(ServerLevel level, BlockPos skullPos) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }

        BlockPattern.BlockPatternMatch match = getPattern().find(level, skullPos);
        if (match == null) {
            return false;
        }

        WitherStormEntity storm = ModEntities.WITHER_STORM.get().create(level, EntitySpawnReason.TRIGGERED);
        if (storm == null) {
            return false;
        }

        // y = 1 is the base row, so the Command Block sits at the centre of the structure.
        BlockPos anchor = match.getBlock(1, 1, 0).getPos();
        CarvedPumpkinBlock.clearPatternBlocks(level, match);

        float yaw = match.getForwards().getAxis() == Direction.Axis.X ? 0.0F : 90.0F;
        storm.snapTo(anchor.getX() + 0.5D, anchor.getY() + 0.5D, anchor.getZ() + 0.5D, yaw, 0.0F);
        storm.yBodyRot = yaw;
        level.addFreshEntity(storm);

        CarvedPumpkinBlock.updatePatternBlocks(level, match);

        level.levelEvent(null, 1023, anchor, 0);
        level.sendParticles(
            ParticleTypes.EXPLOSION_EMITTER,
            anchor.getX() + 0.5D, anchor.getY() + 1.0D, anchor.getZ() + 0.5D,
            1, 0.0D, 0.0D, 0.0D, 0.0D
        );
        return true;
    }

    private static BlockPattern getPattern() {
        if (pattern == null) {
            pattern = BlockPatternBuilder.start()
                .aisle("^^^", "#C#", "~#~")
                .where('#', block -> block.getState().is(BlockTags.WITHER_SUMMON_BASE_BLOCKS))
                .where('C', block -> block.getState().is(Blocks.COMMAND_BLOCK)
                    || block.getState().is(Blocks.CHAIN_COMMAND_BLOCK)
                    || block.getState().is(Blocks.REPEATING_COMMAND_BLOCK))
                .where('^', BlockInWorld.hasState(
                    BlockStatePredicate.forBlock(Blocks.WITHER_SKELETON_SKULL)
                        .or(BlockStatePredicate.forBlock(Blocks.WITHER_SKELETON_WALL_SKULL))))
                .where('~', block -> block.getState().isAir())
                .build();
        }
        return pattern;
    }
}
