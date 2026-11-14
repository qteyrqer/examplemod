package com.example.witherstorm.summon;

import com.example.witherstorm.WitherStormMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Watches skull placement so that completing the Command Block ritual summons the storm.
 *
 * <p>NeoForge 26.3 no longer fires {@link BlockEvent.EntityPlaceEvent} for players, so the player path
 * listens to {@link PlayerInteractEvent.RightClickBlock} with a wither skeleton skull in hand and
 * verifies the structure on the next server tick, once the block actually exists.</p>
 */
@EventBusSubscriber(modid = WitherStormMod.MOD_ID)
public final class StormSummonHandler {
    private StormSummonHandler() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!event.getItemStack().is(Items.WITHER_SKELETON_SKULL)) {
            return;
        }
        Direction face = event.getFace();
        if (face == null) {
            return;
        }

        BlockPos clicked = event.getPos();
        BlockPos placed = clicked.relative(face);
        level.getServer().execute(() -> tryAll(level, placed, clicked));
    }

    /** Endermen and other entities still go through the placement event. */
    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockState placed = event.getPlacedBlock();
        if (!placed.is(Blocks.WITHER_SKELETON_SKULL) && !placed.is(Blocks.WITHER_SKELETON_WALL_SKULL)) {
            return;
        }
        BlockPos pos = event.getPos();
        level.getServer().execute(() -> tryAll(level, pos));
    }

    /**
     * Tries the likely skull positions around a placement. Cheap (the pattern search only runs when the
     * candidate actually holds a wither skeleton skull) and tolerant of how the client reports the spot.
     */
    private static void tryAll(ServerLevel level, BlockPos... candidates) {
        for (BlockPos candidate : candidates) {
            if (candidate == null) {
                continue;
            }
            BlockState state = level.getBlockState(candidate);
            if (!state.is(Blocks.WITHER_SKELETON_SKULL) && !state.is(Blocks.WITHER_SKELETON_WALL_SKULL)) {
                continue;
            }
            if (StormSummoner.trySpawn(level, candidate)) {
                WitherStormMod.LOGGER.debug("[summon] Wither Storm ritual completed at {}", candidate);
                return;
            }
        }
    }
}
