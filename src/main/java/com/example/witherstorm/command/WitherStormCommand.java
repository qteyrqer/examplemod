package com.example.witherstorm.command;

import com.example.witherstorm.WitherStormMod;
import com.example.witherstorm.entity.WitherStormEntity;
import com.example.witherstorm.storm.StormPhase;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;

/**
 * {@code /witherstorm} administration command. Used by operators, the guide and later by the automated
 * self tests.
 */
@EventBusSubscriber(modid = WitherStormMod.MOD_ID)
public final class WitherStormCommand {
    private WitherStormCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(
            Commands.literal("witherstorm")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("summon")
                    .executes(ctx -> summon(ctx, BlockPos.containing(ctx.getSource().getPosition())))
                    .then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(ctx -> summon(ctx, BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                .then(Commands.literal("kill")
                    .executes(WitherStormCommand::killAll))
                .then(Commands.literal("phase")
                    .then(Commands.argument("phase", IntegerArgumentType.integer(0, StormPhase.MAX_PHASE))
                        .executes(ctx -> setPhase(ctx, IntegerArgumentType.getInteger(ctx, "phase")))))
                .then(Commands.literal("info")
                    .executes(WitherStormCommand::info))
                .then(Commands.literal("selftest")
                    .executes(ctx -> {
                        boolean ok = com.example.witherstorm.storm.StormSelftest.run(
                            ctx.getSource().getLevel(),
                            line -> ctx.getSource().sendSuccess(() -> Component.literal(line), false));
                        return ok ? 1 : 0;
                    }))
        );
    }

    private static int summon(CommandContext<CommandSourceStack> ctx, BlockPos pos) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        WitherStormEntity storm = com.example.witherstorm.registry.ModEntities.WITHER_STORM.get()
            .create(level, EntitySpawnReason.COMMAND);
        if (storm == null) {
            source.sendFailure(Component.literal("Unable to create the Wither Storm entity"));
            return 0;
        }
        storm.snapTo(pos.getX() + 0.5D, pos.getY() + 4.0D, pos.getZ() + 0.5D, 0.0F, 0.0F);
        storm.setHealth(storm.getMaxHealth());
        level.addFreshEntity(storm);
        source.sendSuccess(() -> Component.translatable("commands.witherstorm.summon.success",
            StormPhase.display(storm.getPhaseCode())), true);
        return 1;
    }

    private static int killAll(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        List<WitherStormEntity> storms = level.getEntitiesOfClass(WitherStormEntity.class, AABB.ofSize(
            source.getPosition(), 512.0D, 512.0D, 512.0D));
        storms.forEach(storm -> storm.discard());
        int count = storms.size();
        source.sendSuccess(() -> Component.translatable("commands.witherstorm.kill.success", count), true);
        return count;
    }

    private static int setPhase(CommandContext<CommandSourceStack> ctx, int phase) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        List<WitherStormEntity> storms = level.getEntitiesOfClass(WitherStormEntity.class, AABB.ofSize(
            source.getPosition(), 512.0D, 512.0D, 512.0D));
        storms.forEach(storm -> storm.setPhaseCode(phase));
        int count = storms.size();
        source.sendSuccess(() -> Component.translatable("commands.witherstorm.phase.success",
            StormPhase.display(phase), count), true);
        return count;
    }

    private static int info(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        List<WitherStormEntity> storms = source.getLevel().getEntitiesOfClass(WitherStormEntity.class, AABB.ofSize(
            source.getPosition(), 512.0D, 512.0D, 512.0D));
        if (storms.isEmpty()) {
            source.sendFailure(Component.translatable("commands.witherstorm.info.none"));
            return 0;
        }
        for (WitherStormEntity storm : storms) {
            source.sendSuccess(() -> Component.translatable("commands.witherstorm.info.line",
                storm.getUUID().toString(),
                StormPhase.display(storm.getPhaseCode()),
                storm.getMass(),
                storm.getHealth(),
                storm.getMaxHealth()), false);
        }
        return storms.size();
    }
}
