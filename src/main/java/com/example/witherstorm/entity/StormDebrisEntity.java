package com.example.witherstorm.entity;

import com.example.witherstorm.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * A block that was torn out of the terrain and is being dragged into the Wither Storm's chest.
 *
 * <p>In Minecraft: Story Mode the storm does not simply delete terrain - it rips blocks out of the
 * ground and pulls them into the command block in its chest. This entity is that flying block: it pops
 * out of the ground, accelerates towards the storm, spins, and is consumed with a puff of smoke when it
 * arrives. The terrain block is already gone by then, so the debris is presentation only and no extra
 * mass is awarded for it.</p>
 *
 * <p>It drives itself: it only needs the storm reference to know where to fly, and discards itself when
 * the storm dies, is unloaded, or the flight takes too long.</p>
 */
public class StormDebrisEntity extends Entity {
    private static final EntityDataAccessor<BlockState> DATA_BLOCK_STATE =
        SynchedEntityData.defineId(StormDebrisEntity.class, EntityDataSerializers.BLOCK_STATE);

    /** Pull per tick, speed cap, how long a block may stay in flight, and the arrival radius. */
    private static final double PULL = 0.055D;
    private static final double MAX_SPEED = 0.85D;
    private static final int MAX_LIFETIME = 100;
    private static final double CONSUME_DISTANCE_SQR = 1.2D;
    private static final float SPIN_PER_TICK = 16.0F;

    /** Server side only: the storm that is eating. Not synced; a reloaded debris just despawns. */
    private @Nullable WitherStormEntity storm;
    private Vec3 velocity = Vec3.ZERO;
    private int age;

    public StormDebrisEntity(EntityType<? extends StormDebrisEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public StormDebrisEntity(Level level, WitherStormEntity storm, BlockPos pos, BlockState state) {
        this(ModEntities.STORM_DEBRIS.get(), level);
        this.storm = storm;
        this.setBlockState(state);
        // Same convention as vanilla falling blocks: the block model is drawn centred on x/z and
        // resting on the entity's y, so the entity sits at the block's bottom centre.
        this.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        // A small pop out of the ground before the pull takes over.
        this.velocity = new Vec3(this.random.nextGaussian() * 0.05D, 0.08D, this.random.nextGaussian() * 0.05D);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // Entity#defineSynchedData is abstract, so there is nothing to delegate to here.
        builder.define(DATA_BLOCK_STATE, Blocks.AIR.defaultBlockState());
    }

    public BlockState getBlockState() {
        return this.entityData.get(DATA_BLOCK_STATE);
    }

    public void setBlockState(BlockState state) {
        this.entityData.set(DATA_BLOCK_STATE, state);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide()) {
            if (this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.SMOKE,
                    this.getX(), this.getY() + 0.5D, this.getZ(), 0.0D, 0.0D, 0.0D);
            }
            return;
        }

        if (++this.age > MAX_LIFETIME || this.storm == null || this.storm.isRemoved() || !this.storm.isAlive()) {
            this.discard();
            return;
        }

        Vec3 centre = this.position().add(0.0D, 0.5D, 0.0D);
        Vec3 chest = this.storm.getChestPosition();
        Vec3 toChest = chest.subtract(centre);
        if (toChest.lengthSqr() < CONSUME_DISTANCE_SQR) {
            if (this.level() instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, chest.x, chest.y, chest.z,
                    4, 0.25D, 0.25D, 0.25D, 0.02D);
            }
            this.discard();
            return;
        }

        Vec3 next = this.velocity.add(toChest.normalize().scale(PULL)).scale(0.86D);
        if (next.length() > MAX_SPEED) {
            next = next.normalize().scale(MAX_SPEED);
        }
        this.velocity = next;
        this.setPos(this.getX() + next.x, this.getY() + next.y, this.getZ() + next.z);
        this.setYRot(this.getYRot() + SPIN_PER_TICK);
    }

    // The debris is transient: the entity type is registered with noSave(), so there is no state to keep.
    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    /** Flying blocks are not a combat target. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }
}
