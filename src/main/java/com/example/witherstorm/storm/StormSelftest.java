package com.example.witherstorm.storm;

import com.example.witherstorm.entity.WitherStormEntity;
import com.example.witherstorm.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Headless runtime assertions for the Wither Storm.
 *
 * <p>Used by {@code /witherstorm selftest} and by the {@code -Dwitherstorm.selftest=true} startup hook so
 * the entity, phase table and damage routing can be verified without a client. Each check appends a
 * human readable line to the supplied log sink.</p>
 */
public final class StormSelftest {
    private StormSelftest() {
    }

    public static boolean run(ServerLevel level, Consumer<String> log) {
        List<String> failures = new ArrayList<>();

        WitherStormEntity storm = ModEntities.WITHER_STORM.get().create(level, EntitySpawnReason.COMMAND);
        if (storm == null) {
            log.accept("FAIL: entity could not be created");
            return false;
        }

        BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
        Vec3 spawn = new Vec3(surface.getX() + 0.5D, surface.getY() + 6.0D, surface.getZ() + 0.5D);
        storm.snapTo(spawn.x, spawn.y, spawn.z, 0.0F, 0.0F);
        level.addFreshEntity(storm);

        check(failures, "entity is alive after spawning", storm.isAlive());
        check(failures, "phase 0 hitbox is 0.9 x 3.5",
            Math.abs(storm.getBoundingBox().getXsize() - 0.9D) < 1.0E-3D
                && Math.abs(storm.getBoundingBox().getYsize() - 3.5D) < 1.0E-3D);
        check(failures, "starts at phase 0", storm.getPhaseCode() == StormPhase.PHASE_0);
        check(failures, "starts with no absorbed mass", storm.getMass() == 0L);
        check(failures, "phase 0 max health is the vanilla wither's 300", storm.getMaxHealth() == 300.0F);
        check(failures, "phase 0 reports scale 1.0", storm.getStormScale() == 1.0F);

        storm.setPhaseCode(StormPhase.PHASE_4);
        check(failures, "phase 4 raises max health to 1024", storm.getMaxHealth() == 1024.0F);
        check(failures, "phase 4 has three tractor beams", StormPhase.tractorBeams(storm.getPhaseCode()) == 3);
        check(failures, "phase 4 refreshes the hitbox", storm.getDimensions(storm.getPose()).height() > 3.5F);

        storm.setMass(200L);
        check(failures, "mass 200 evolves past phase 0", storm.getPhaseCode() >= StormPhase.PHASE_1_1);
        check(failures, "phase table maps a huge mass to 7.5",
            StormPhase.fromMass(1_000_000L) == StormPhase.PHASE_7_5);

        float beforeInvulnerable = storm.getHealth();
        storm.hurtServer(level, level.damageSources().generic(), 32.0F);
        check(failures, "spawn invulnerability blocks damage", storm.getHealth() == beforeInvulnerable);

        storm.setHeadTarget(1, 42);
        check(failures, "per head targets round trip", storm.getHeadTarget(1) == 42);
        check(failures, "unknown heads report no target", storm.getHeadTarget(7) == 0);

        // Absorption: surround the storm with stone and eat it.
        BlockPos base = storm.blockPosition();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    level.setBlockAndUpdate(base.offset(dx, dy, dz),
                        net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                }
            }
        }
        long massBefore = storm.getMass();
        storm.absorbSurroundings(level);
        check(failures, "absorbing blocks increases mass", storm.getMass() > massBefore);
        check(failures, "absorbing throws the blocks into the air",
            !level.getEntitiesOfClass(com.example.witherstorm.entity.StormDebrisEntity.class,
                new net.minecraft.world.phys.AABB(base).inflate(24.0D)).isEmpty());

        // Vanilla Wither: it cannot attack while materialising.
        var bait = net.minecraft.world.entity.EntityTypes.PIG.create(level, EntitySpawnReason.COMMAND);
        if (bait != null) {
            bait.snapTo(base.getX(), base.getY(), base.getZ() + 3.0D, 0.0F, 0.0F);
            level.addFreshEntity(bait);
            storm.setInvulnerableTicks(220);
            storm.performRangedAttack(bait, 1.0F);
            check(failures, "no skulls while materialising",
                level.getEntitiesOfClass(net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull.class,
                    new net.minecraft.world.phys.AABB(base).inflate(24.0D)).isEmpty());
            storm.setInvulnerableTicks(0);

            // Once materialised it fires the mod's own skull projectiles, at the vanilla wither skull size.
            storm.performRangedAttack(bait, 1.0F);
            List<com.example.witherstorm.entity.StormSkullEntity> skulls = level.getEntitiesOfClass(
                com.example.witherstorm.entity.StormSkullEntity.class,
                new net.minecraft.world.phys.AABB(base).inflate(24.0D));
            check(failures, "the storm fires its own skull projectiles", !skulls.isEmpty());
            check(failures, "fired skulls use the vanilla wither skull size",
                !skulls.isEmpty()
                    && Math.abs(skulls.getFirst().getBoundingBox().getXsize()
                        - com.example.witherstorm.entity.StormSkullEntity.SIZE) < 1.0E-3D
                    && Math.abs(skulls.getFirst().getBoundingBox().getYsize()
                        - com.example.witherstorm.entity.StormSkullEntity.SIZE) < 1.0E-3D);
            skulls.forEach(net.minecraft.world.entity.Entity::discard);
            bait.discard();
        }

        // Command block ritual: soul sand T with a command block in the middle.
        BlockPos ritual = new BlockPos(0, 200, 0);
        level.setBlockAndUpdate(ritual.below(), net.minecraft.world.level.block.Blocks.SOUL_SAND.defaultBlockState());
        level.setBlockAndUpdate(ritual, net.minecraft.world.level.block.Blocks.COMMAND_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(ritual.west(), net.minecraft.world.level.block.Blocks.SOUL_SAND.defaultBlockState());
        level.setBlockAndUpdate(ritual.east(), net.minecraft.world.level.block.Blocks.SOUL_SAND.defaultBlockState());
        level.setBlockAndUpdate(ritual.above().west(), net.minecraft.world.level.block.Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
        level.setBlockAndUpdate(ritual.above(), net.minecraft.world.level.block.Blocks.WITHER_SKELETON_SKULL.defaultBlockState());
        level.setBlockAndUpdate(ritual.above().east(), net.minecraft.world.level.block.Blocks.WITHER_SKELETON_SKULL.defaultBlockState());

        boolean summoned = com.example.witherstorm.summon.StormSummoner.trySpawn(level, ritual.above());
        check(failures, "command block ritual summons the storm", summoned);
        level.getEntitiesOfClass(WitherStormEntity.class,
            new net.minecraft.world.phys.AABB(ritual).inflate(16.0D)).forEach(net.minecraft.world.entity.Entity::discard);

        storm.setInvulnerableTicks(0);
        float before = storm.getHealth();
        storm.hurtServer(level, level.damageSources().generic(), 32.0F);
        check(failures, "generic damage reduces health", storm.getHealth() < before);

        storm.discard();
        check(failures, "discarded storm is removed", !storm.isAlive());

        if (failures.isEmpty()) {
            log.accept("PASS: all Wither Storm self tests succeeded");
            return true;
        }
        failures.forEach(failure -> log.accept("FAIL: " + failure));
        return false;
    }

    private static void check(List<String> failures, String name, boolean condition) {
        if (!condition) {
            failures.add(name);
        }
    }
}
