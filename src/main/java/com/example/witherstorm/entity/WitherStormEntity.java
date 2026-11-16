package com.example.witherstorm.entity;

import com.example.witherstorm.registry.ModAttributes;
import com.example.witherstorm.config.CommonConfig;
import com.example.witherstorm.config.ServerConfig;
import com.example.witherstorm.storm.StormPhase;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.geckolib.animation.state.AnimationTest;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.event.EventHooks;

import java.util.EnumSet;
import java.util.List;

/**
 * The Wither Storm.
 *
 * <p>Milestone M1 implements the entity skeleton: synced phase/mass state, a phase driven hitbox and
 * attribute set, wither style flying movement, explosive skull attacks, the boss bar, and save/load.
 * Rendering and animation are driven by the GeckoLib phase 0 model
 * ({@code geckolib/models/entity/wither_storm.geo.json}).</p>
 */
public class WitherStormEntity extends Monster implements RangedAttackMob, GeoEntity {
    public static final int HEAD_COUNT = 3;

    /** Animation names as authored in {@code wither_storm.animation.json}. */
    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.idle");
    private static final RawAnimation ANIM_MOVE = RawAnimation.begin().thenLoop("animation.move");
    private static final RawAnimation ANIM_ATTACK = RawAnimation.begin().thenPlay("animation.attack");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlay("animation.roar");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlay("animation.death");

    private static final String CONTROLLER_MOVEMENT = "movement";
    private static final String CONTROLLER_ACTION = "action";

    private static final EntityDataAccessor<Integer> DATA_PHASE =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MASS =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INVULNERABLE_TICKS =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> DATA_FLAGS =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.BYTE);

    /**
     * Per head target entity ids, exactly like the vanilla Wither. Syncing only the ids lets both
     * sides compute the head rotations, which keeps the animation smooth without per-tick packets.
     */
    private static final EntityDataAccessor<Integer> DATA_HEAD_TARGET_1 =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HEAD_TARGET_2 =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HEAD_TARGET_3 =
        SynchedEntityData.defineId(WitherStormEntity.class, EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<Integer>> HEAD_TARGET_DATA =
        List.of(DATA_HEAD_TARGET_1, DATA_HEAD_TARGET_2, DATA_HEAD_TARGET_3);

    public static final byte FLAG_CHASING = 1;
    public static final byte FLAG_PLAYING_DEAD = 1 << 1;
    public static final byte FLAG_FORMIDIBOMBABLE = 1 << 2;
    public static final byte FLAG_BOWELS_OPEN = 1 << 3;
    public static final byte FLAG_DISTRACTED = 1 << 4;

    /** How far the side heads may turn away from the body before they would show their flat backs. */
    private static final float SIDE_HEAD_YAW_LIMIT = 60.0F;
    private static final float SIDE_HEAD_PITCH_LIMIT = 40.0F;

    private static final int SPAWN_INVULNERABLE_TICKS = 220;
    private static final int SKULL_ATTACK_INTERVAL = 40;
    private static final TargetingConditions.Selector STORM_TARGET_SELECTOR = (target, level) ->
        target.isAttackable() && !target.is(EntityTypeTags.WITHER_FRIENDS) && !(target instanceof WitherStormEntity);

    /** Vanilla Wither style per head target search. */
    private static final TargetingConditions HEAD_TARGETING =
        TargetingConditions.forCombat().range(20.0D).selector(STORM_TARGET_SELECTOR);

    private final ServerBossEvent bossEvent;
    private final float[] headYRot = new float[HEAD_COUNT];
    private final float[] headXRot = new float[HEAD_COUNT];
    private final float[] headYRotO = new float[HEAD_COUNT];
    private final float[] headXRotO = new float[HEAD_COUNT];

    private long mass;
    private int attackCooldown = SKULL_ATTACK_INTERVAL;

    /** Per head re-target timers and idle shot counters, mirroring the vanilla Wither. */
    private final int[] nextHeadUpdate = new int[HEAD_COUNT];
    private final int[] idleHeadUpdates = new int[HEAD_COUNT];
    private int destroyBlocksTick;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public WitherStormEntity(EntityType<? extends WitherStormEntity> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl<>(this, 10, false);
        this.noPhysics = true;
        this.xpReward = 500;
        this.bossEvent = new ServerBossEvent(
            Mth.createInsecureUUID(this.random),
            this.getDisplayName(),
            BossEvent.BossBarColor.PURPLE,
            BossEvent.BossBarOverlay.PROGRESS
        );
        this.bossEvent.setDarkenScreen(true);
        // Vanilla Wither spawns at one third health and heals back up while materialising.
        this.setHealth(this.getMaxHealth() / 3.0F);
        this.setPersistenceRequired();
        // Entity caches the EntityType size at construction; rebuild it from our phase dimensions.
        this.refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        // Phase 0 is a vanilla Wither, so it uses the vanilla Wither attribute table.
        return Monster.createMonsterAttributes()
            .add(Attributes.MAX_HEALTH, StormPhase.maxHealth(StormPhase.PHASE_0))
            .add(Attributes.ARMOR, 4.0D)
            .add(Attributes.MOVEMENT_SPEED, 0.6D)
            .add(Attributes.FLYING_SPEED, 0.6D)
            .add(Attributes.FOLLOW_RANGE, 40.0D)
            .add(ModAttributes.EVOLUTION_RATE, 1.0D);
    }

    // ------------------------------------------------------------------
    // GeckoLib animation
    // ------------------------------------------------------------------

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<WitherStormEntity>(CONTROLLER_MOVEMENT, 5, this::movementController));
        controllers.add(new AnimationController<WitherStormEntity>(CONTROLLER_ACTION, 2, state -> PlayState.STOP)
            .triggerableAnim("attack", ANIM_ATTACK)
            .triggerableAnim("roar", ANIM_ROAR)
            .triggerableAnim("death", ANIM_DEATH));
    }

    private PlayState movementController(AnimationTest<WitherStormEntity> state) {
        if (this.isDeadOrDying()) {
            return state.setAndContinue(ANIM_DEATH);
        }
        return state.setAndContinue(state.isMoving() ? ANIM_MOVE : ANIM_IDLE);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }

    // ------------------------------------------------------------------
    // Registration / data
    // ------------------------------------------------------------------

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, StormPhase.PHASE_0);
        builder.define(DATA_MASS, 0);
        builder.define(DATA_INVULNERABLE_TICKS, SPAWN_INVULNERABLE_TICKS);
        builder.define(DATA_FLAGS, (byte) 0);
        for (EntityDataAccessor<Integer> accessor : HEAD_TARGET_DATA) {
            builder.define(accessor, 0);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("Phase", this.getPhaseCode());
        output.putLong("Mass", this.mass);
        output.putInt("Invul", this.getInvulnerableTicks());
        output.putByte("StormFlags", this.getStormFlags());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.mass = input.getLongOr("Mass", 0L);
        this.entityData.set(DATA_MASS, (int) Math.min(this.mass, Integer.MAX_VALUE));
        this.setPhaseCode(input.getIntOr("Phase", StormPhase.PHASE_0));
        this.setInvulnerableTicks(input.getIntOr("Invul", 0));
        this.setStormFlags(input.getByteOr("StormFlags", (byte) 0));
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    protected void registerGoals() {
        // Vanilla Wither: while materialising the boss does nothing at all - it cannot move or attack.
        this.goalSelector.addGoal(0, new StormDoNothingGoal());
        this.goalSelector.addGoal(2, new RangedAttackGoal(this, 1.0D, SKULL_ATTACK_INTERVAL, 20.0F));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, false, false, STORM_TARGET_SELECTOR));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    // ------------------------------------------------------------------
    // Phase / mass state
    // ------------------------------------------------------------------

    public int getPhaseCode() {
        return this.entityData.get(DATA_PHASE);
    }

    public void setPhaseCode(int phaseCode) {
        int clamped = StormPhase.clamp(phaseCode);
        int previous = this.entityData.get(DATA_PHASE);
        if (previous == clamped) {
            return;
        }
        this.entityData.set(DATA_PHASE, clamped);
        this.refreshMaxHealth();
        this.refreshDimensions();
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        if (clamped >= StormPhase.PHASE_4 && previous < StormPhase.PHASE_4) {
            this.triggerAnim(CONTROLLER_ACTION, "roar");
        }
    }

    public long getMass() {
        return this.mass;
    }

    public void setMass(long mass) {
        this.mass = Math.max(0L, mass);
        this.entityData.set(DATA_MASS, (int) Math.min(this.mass, Integer.MAX_VALUE));
        // Evolution only moves forward: eating can never devolve the storm.
        int target = Math.max(this.getPhaseCode(), StormPhase.fromMass(this.mass));
        if (target != this.getPhaseCode()) {
            this.setPhaseCode(target);
        }
    }

    public float getStormScale() {
        return StormPhase.scale(this.getPhaseCode());
    }

    public int getInvulnerableTicks() {
        return this.entityData.get(DATA_INVULNERABLE_TICKS);
    }

    public void setInvulnerableTicks(int ticks) {
        this.entityData.set(DATA_INVULNERABLE_TICKS, Math.max(0, ticks));
    }

    public byte getStormFlags() {
        return this.entityData.get(DATA_FLAGS);
    }

    public void setStormFlags(byte flags) {
        this.entityData.set(DATA_FLAGS, flags);
    }

    public boolean hasStormFlag(byte flag) {
        return (this.getStormFlags() & flag) != 0;
    }

    /** Entity id the given head is currently aiming at, {@code 0} for none. */
    public int getHeadTarget(int head) {
        if (head < 0 || head >= HEAD_COUNT) {
            return 0;
        }
        return this.entityData.get(HEAD_TARGET_DATA.get(head));
    }

    public void setHeadTarget(int head, int entityId) {
        if (head < 0 || head >= HEAD_COUNT) {
            return;
        }
        this.entityData.set(HEAD_TARGET_DATA.get(head), Math.max(0, entityId));
    }

    public void setStormFlag(byte flag, boolean value) {
        byte flags = this.getStormFlags();
        this.setStormFlags(value ? (byte) (flags | flag) : (byte) (flags & ~flag));
    }

    public float getEvolutionRate() {
        AttributeInstance attribute = this.getAttribute(ModAttributes.EVOLUTION_RATE);
        return attribute == null ? 1.0F : (float) attribute.getValue();
    }

    private void refreshMaxHealth() {
        AttributeInstance attribute = this.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            float target = StormPhase.maxHealth(this.getPhaseCode());
            attribute.setBaseValue(target);
            if (this.getHealth() > target) {
                this.setHealth(target);
            }
        }
    }

    // ------------------------------------------------------------------
    // Dimensions
    // ------------------------------------------------------------------

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        float scale = this.getStormScale();
        float width = StormPhase.BASE_WIDTH * scale;
        float height = StormPhase.BASE_HEIGHT * scale;
        return EntityDimensions.scalable(width, height).withEyeHeight(height * 0.85F);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    /** The storm flies: it must never be pulled down by gravity, even without a target. */
    @Override
    public boolean isNoGravity() {
        return true;
    }

    // ------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------

    @Override
    public void aiStep() {
        Vec3 delta = this.getDeltaMovement().multiply(1.0D, 0.6D, 1.0D);
        LivingEntity target = this.getTarget();
        if (!this.level().isClientSide() && target != null && this.getInvulnerableTicks() <= 0) {
            double dy = delta.y;
            if (this.getY() < target.getY() || this.getY() < target.getY() + 5.0D) {
                dy = Math.max(0.0D, dy);
                dy += 0.3D - dy * 0.6F;
            }
            delta = new Vec3(delta.x, dy, delta.z);
            Vec3 toTarget = new Vec3(target.getX() - this.getX(), 0.0D, target.getZ() - this.getZ());
            if (toTarget.horizontalDistanceSqr() > 9.0D) {
                Vec3 direction = toTarget.normalize();
                delta = delta.add(
                    direction.x * 0.3D - delta.x * 0.6D,
                    0.0D,
                    direction.z * 0.3D - delta.z * 0.6D
                );
            }
        }
        this.setDeltaMovement(delta);
        if (delta.horizontalDistanceSqr() > 0.05D) {
            this.setYRot((float) Mth.atan2(delta.z, delta.x) * (180.0F / (float) Math.PI) - 90.0F);
        }

        super.aiStep();

        for (int i = 0; i < HEAD_COUNT; i++) {
            this.headYRotO[i] = this.headYRot[i];
            this.headXRotO[i] = this.headXRot[i];
        }
        // Vanilla Wither: the centre head simply follows the mob's look direction - the AI points that at
        // its target, and LivingEntity clamps it to +-75 degrees from the body - while the two side heads
        // aim at their own synced targets and fall back to the body direction when they have none.
        // The look direction is already smoothed by the look control, so it is copied straight over.
        this.headYRot[0] = this.yHeadRot;
        this.headXRot[0] = this.getXRot();

        for (int i = 1; i < HEAD_COUNT; i++) {
            int headTargetId = this.getHeadTarget(i);
            Entity headTarget = headTargetId > 0 ? this.level().getEntity(headTargetId) : null;
            if (headTarget != null) {
                Vec3 head = this.getHeadPosition(i);
                double dx = headTarget.getX() - head.x;
                double dy = headTarget.getEyeY() - head.y;
                double dz = headTarget.getZ() - head.z;
                double horizontal = Math.sqrt(dx * dx + dz * dz);
                float yRot = (float) (Mth.atan2(dz, dx) * 180.0F / (float) Math.PI) - 90.0F;
                float xRot = (float) (-(Mth.atan2(dy, horizontal) * 180.0F / (float) Math.PI));
                // The side skulls are flat compared to the vanilla wither's cubes, so a full turn shows
                // their back plane as a black slab. Keep them within a believable neck range instead.
                float relativeYaw = Mth.clamp(Mth.wrapDegrees(yRot - this.yBodyRot),
                    -SIDE_HEAD_YAW_LIMIT, SIDE_HEAD_YAW_LIMIT);
                this.headYRot[i] = this.rotlerp(this.headYRot[i], this.yBodyRot + relativeYaw, 10.0F);
                this.headXRot[i] = this.rotlerp(this.headXRot[i],
                    Mth.clamp(xRot, -SIDE_HEAD_PITCH_LIMIT, SIDE_HEAD_PITCH_LIMIT), 40.0F);
            } else {
                // Vanilla only eases the yaw back to the body and leaves the pitch where it was.
                this.headYRot[i] = this.rotlerp(this.headYRot[i], this.yBodyRot, 10.0F);
            }
        }

        if (this.level().isClientSide()) {
            this.spawnAmbientParticles();
        }
    }

    private void spawnAmbientParticles() {
        float scale = this.getStormScale();
        float radius = Math.max(0.4F, 0.6F * scale);
        for (int i = 0; i < HEAD_COUNT; i++) {
            Vec3 head = this.getHeadPosition(i);
            this.level().addParticle(
                ParticleTypes.SMOKE,
                head.x + this.random.nextGaussian() * radius,
                head.y + this.random.nextGaussian() * radius,
                head.z + this.random.nextGaussian() * radius,
                0.0D, 0.0D, 0.0D
            );
        }
    }

    /** Where eaten blocks disappear: the command block in the storm's chest. */
    public Vec3 getChestPosition() {
        return new Vec3(this.getX(), this.getY() + this.getBbHeight() * 0.45D, this.getZ());
    }

    /**
     * Replaces an eaten block with a flying block entity, like the Story Mode storm ripping blocks out
     * of the ground and dragging them into its command block. The terrain block is already gone, so this
     * is presentation only; the mass was awarded when the block was removed. Callers enforce the
     * {@code maxActiveBlockClusters} budget.
     */
    private void spawnAbsorbDebris(ServerLevel level, BlockPos pos, BlockState state) {
        level.addFreshEntity(new StormDebrisEntity(level, this, pos, state));
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        int invulnerable = this.getInvulnerableTicks();
        if (invulnerable > 0) {
            int next = invulnerable - 1;
            this.bossEvent.setProgress(1.0F - next / (float) SPAWN_INVULNERABLE_TICKS);
            this.setInvulnerableTicks(next);
            if (this.tickCount % 10 == 0) {
                this.heal(10.0F);
            }
            if (next <= 0) {
                // Vanilla Wither: the entity detonates when it finishes materialising.
                level.explode(this, this.getX(), this.getEyeY(), this.getZ(), 7.0F, false, Level.ExplosionInteraction.MOB);
                if (!this.isSilent()) {
                    level.globalLevelEvent(1023, this.blockPosition(), 0);
                }
                this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
                this.bossEvent.setName(this.getDisplayName());
            }
            return;
        }

        super.customServerAiStep(level);

        LivingEntity target = this.getTarget();
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        if (this.attackCooldown <= 0 && target != null && this.hasLineOfSight(target)) {
            this.fireSkull(0, target);
            this.attackCooldown = SKULL_ATTACK_INTERVAL;
        }

        // Independent side heads, same cadence as the vanilla Wither.
        for (int i = 1; i < HEAD_COUNT; i++) {
            if (this.tickCount < this.nextHeadUpdate[i]) {
                continue;
            }
            this.nextHeadUpdate[i] = this.tickCount + 10 + this.random.nextInt(10);
            if ((level.getDifficulty() == Difficulty.NORMAL || level.getDifficulty() == Difficulty.HARD)
                && this.idleHeadUpdates[i]++ > 15) {
                double tx = Mth.nextDouble(this.random, this.getX() - 10.0D, this.getX() + 10.0D);
                double ty = Mth.nextDouble(this.random, this.getY() - 5.0D, this.getY() + 5.0D);
                double tz = Mth.nextDouble(this.random, this.getZ() - 10.0D, this.getZ() + 10.0D);
                this.fireSkull(i, tx, ty, tz);
                this.idleHeadUpdates[i] = 0;
            }
            int headTargetId = this.getHeadTarget(i);
            if (headTargetId > 0) {
                LivingEntity current = level.getEntity(headTargetId) instanceof LivingEntity living ? living : null;
                if (current != null && this.canAttack(current) && this.distanceToSqr(current) <= 900.0D
                    && this.hasLineOfSight(current)) {
                    this.fireSkull(i, current);
                    this.nextHeadUpdate[i] = this.tickCount + 40 + this.random.nextInt(20);
                    this.idleHeadUpdates[i] = 0;
                } else {
                    this.setHeadTarget(i, 0);
                }
            } else {
                List<LivingEntity> candidates = level.getNearbyEntities(
                    LivingEntity.class, HEAD_TARGETING, this, this.getBoundingBox().inflate(20.0D, 8.0D, 20.0D));
                if (!candidates.isEmpty()) {
                    this.setHeadTarget(i, candidates.get(this.random.nextInt(candidates.size())).getId());
                }
            }
        }
        this.setHeadTarget(0, target != null ? target.getId() : 0);

        if (this.destroyBlocksTick > 0) {
            this.destroyBlocksTick--;
            if (this.destroyBlocksTick == 0 && EventHooks.canEntityGrief(level, this)) {
                this.destroyBlocksAround(level);
            }
        }

        if (this.tickCount % Math.max(1, CommonConfig.ABSORB_SCAN_INTERVAL.get()) == 0) {
            this.absorbSurroundings(level);
        }

        // Vanilla Wither regeneration: one health point every second.
        if (this.tickCount % 20 == 0) {
            this.heal(1.0F);
        }
        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
    }

    /** Vanilla Wither behaviour: tear up the blocks the storm is embedded in when hurt. */
    private void destroyBlocksAround(ServerLevel level) {
        boolean destroyed = false;
        int width = Mth.floor(this.getBbWidth() / 2.0F + 1.0F);
        int height = Mth.floor(this.getBbHeight());
        for (BlockPos pos : BlockPos.betweenClosed(
            this.getBlockX() - width, this.getBlockY(), this.getBlockZ() - width,
            this.getBlockX() + width, this.getBlockY() + height, this.getBlockZ() + width)) {
            BlockState state = level.getBlockState(pos);
            if (state.canEntityDestroy(level, pos, this) && EventHooks.onEntityDestroyBlock(this, pos, state)) {
                destroyed = level.destroyBlock(pos, true, this) || destroyed;
            }
        }
        if (destroyed) {
            level.levelEvent(null, 1022, this.blockPosition(), 0);
        }
    }

    /**
     * Eats the blocks around the storm and grows from the mass it gains. Budgeted so one scan never
     * costs more than a handful of block updates, and gated by {@code mobGriefing}.
     *
     * <p>Public so the headless self test can exercise it without waiting for the AI loop.</p>
     */
    public int absorbSurroundings(ServerLevel level) {
        if (!ServerConfig.ABSORB_BLOCKS.get() || !EventHooks.canEntityGrief(level, this)) {
            return 0;
        }

        int budget = Math.max(1, CommonConfig.ABSORB_BLOCK_BUDGET.get());
        // The storm reaches further the bigger it gets, up to the configured tractor beam range.
        double radius = Mth.clamp(2.0D + this.getStormScale() * 2.0D, 2.0D, CommonConfig.TRACTOR_BEAM_RANGE.get());
        double radiusSq = radius * radius;
        int r = Mth.ceil(radius);
        BlockPos center = this.blockPosition();
        int absorbed = 0;
        int attempts = budget * 6 + r * 8;
        // Count the flying blocks once per scan instead of once per eaten block.
        int debrisBudget = Math.max(0, CommonConfig.MAX_ACTIVE_CLUSTERS.get());
        if (debrisBudget > 0) {
            debrisBudget -= level.getEntitiesOfClass(
                StormDebrisEntity.class, AABB.ofSize(this.position(), 96.0D, 96.0D, 96.0D)).size();
        }

        for (int attempt = 0; attempt < attempts && absorbed < budget; attempt++) {
            // Terrain is almost always below the storm, so bias the samples downwards to keep the
            // appetite up while it hovers: y spans [-r, r/3] instead of [-r, r].
            BlockPos pos = center.offset(
                this.random.nextInt(r * 2 + 1) - r,
                this.random.nextInt(r + r / 3 + 1) - r,
                this.random.nextInt(r * 2 + 1) - r
            );
            if (pos.distSqr(center) > radiusSq) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.getFluidState().isEmpty()) {
                continue;
            }
            if (!state.canEntityDestroy(level, pos, this) || !EventHooks.onEntityDestroyBlock(this, pos, state)) {
                continue;
            }
            if (level.removeBlock(pos, false)) {
                absorbed++;
                if (debrisBudget > 0) {
                    this.spawnAbsorbDebris(level, pos, state);
                    debrisBudget--;
                }
                if (absorbed % 4 == 0) {
                    level.sendParticles(
                        ParticleTypes.LARGE_SMOKE,
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        2, 0.25D, 0.25D, 0.25D, 0.01D
                    );
                }
            }
        }

        if (absorbed > 0) {
            this.setMass(this.getMass() + absorbed);
            level.playSound(null, this.blockPosition(), SoundEvents.WITHER_AMBIENT, this.getSoundSource(), 1.0F, 0.6F);
        }
        return absorbed;
    }

    @Override
    public void performRangedAttack(LivingEntity target, float distanceFactor) {
        if (this.getInvulnerableTicks() > 0) {
            return;
        }
        this.fireSkull(0, target);
    }

    /** Fire a skull from the given head at a living target. */
    private void fireSkull(int head, LivingEntity target) {
        this.fireSkull(head, target.getX(), target.getY() + target.getEyeHeight() * 0.5D, target.getZ());
    }

    /**
     * Fires a skull from the given head at a point.
     *
     * @return the projectile that was spawned, or {@code null} while materialising or when the storm is
     *         silent - exposed so the headless self test can assert on the projectile without relying on
     *         the level's entity index being live yet
     */
    public @Nullable StormSkullEntity fireSkull(int head, double tx, double ty, double tz) {
        if (this.isSilent() || this.getInvulnerableTicks() > 0) {
            return null;
        }
        this.level().levelEvent(null, 1024, this.blockPosition(), 0);

        Vec3 origin = this.getHeadPosition(head);
        Vec3 direction = new Vec3(tx - origin.x, ty - origin.y, tz - origin.z).normalize();

        StormSkullEntity skull = new StormSkullEntity(this.level(), this, origin, direction);
        // Vanilla: only the main head has a 0.1% chance of firing the blue, block breaking skull.
        if (head == 0 && this.random.nextFloat() < 0.001F) {
            skull.setDangerous(true);
        }
        this.level().addFreshEntity(skull);
        this.triggerAnim(CONTROLLER_ACTION, "attack");
        return skull;
    }

    /** Vanilla Wither behaviour: the boss is inert while it materialises. */
    private class StormDoNothingGoal extends Goal {
        private StormDoNothingGoal() {
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.JUMP, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return WitherStormEntity.this.getInvulnerableTicks() > 0;
        }
    }

    /** Vanilla Wither: below half health the skulls become blue and destroy blocks. */
    public boolean isPowered() {
        return this.getHealth() <= this.getMaxHealth() / 2.0F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        super.dropCustomDeathLoot(level, source, killedByPlayer);
        var star = this.spawnAtLocation(level, net.minecraft.world.item.Items.NETHER_STAR);
        if (star != null) {
            // Vanilla wither stars linger for ten minutes instead of five.
            star.setExtendedLifetime();
        }
    }

    /** The Wither is undead: instant health hurts it, instant damage heals it. */
    @Override
    public boolean isInvertedHealAndHarm() {
        return true;
    }

    /** Vanilla Wither is immune to every status effect. */
    @Override
    public boolean canBeAffected(net.minecraft.world.effect.MobEffectInstance effect) {
        return false;
    }

    /**
     * World position of a head, taken straight from the authored head bones so skulls and head smoke
     * leave the actual skulls: {@code head1} sits at (0, 17.25, 2.75), {@code head2} at (-9, 15, 3.25)
     * and {@code head3} at (9, 17.25, 2.5) model units. The model is authored facing -Z, so its +X is the
     * entity's right and its +Z points behind the storm.
     */
    public Vec3 getHeadPosition(int index) {
        double units = this.getStormScale() * StormPhase.MODEL_SCALE / 16.0D;
        double modelX = switch (index) {
            case 1 -> -9.0D;
            case 2 -> 9.0D;
            default -> 0.0D;
        };
        double modelY = index == 1 ? 15.0D : 17.25D;
        double modelZ = switch (index) {
            case 1 -> 3.25D;
            case 2 -> 2.5D;
            default -> 2.75D;
        };

        float yawRad = this.yBodyRot * Mth.DEG_TO_RAD;
        double forwardX = -Mth.sin(yawRad);
        double forwardZ = Mth.cos(yawRad);
        double rightX = -Mth.cos(yawRad);
        double rightZ = -Mth.sin(yawRad);

        return new Vec3(
            this.getX() + (rightX * modelX - forwardX * modelZ) * units,
            this.getY() + modelY * units,
            this.getZ() + (rightZ * modelX - forwardZ * modelZ) * units
        );
    }

    public float getHeadYRot(float partialTicks, int index) {
        return Mth.lerp(partialTicks, this.headYRotO[index], this.headYRot[index]);
    }

    public float getHeadXRot(float partialTicks, int index) {
        return Mth.lerp(partialTicks, this.headXRotO[index], this.headXRot[index]);
    }

    private float rotlerp(float from, float to, float maxDelta) {
        float diff = Mth.wrapDegrees(to - from);
        if (diff > maxDelta) {
            diff = maxDelta;
        }
        if (diff < -maxDelta) {
            diff = -maxDelta;
        }
        return from + diff;
    }

    // ------------------------------------------------------------------
    // Damage
    // ------------------------------------------------------------------

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (this.isInvulnerableTo(level, source) || source.is(DamageTypeTags.WITHER_IMMUNE_TO)) {
            return false;
        }
        if (this.getInvulnerableTicks() > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        // Vanilla Wither rules: friends are immune, and the powered phase shrugs off arrows.
        if (source.getEntity() != null && source.getEntity().is(EntityTypeTags.WITHER_FRIENDS)) {
            return false;
        }
        if (this.isPowered()) {
            Entity direct = source.getDirectEntity();
            if (direct instanceof AbstractArrow || direct instanceof WindCharge) {
                return false;
            }
        }

        // Vanilla Wither reactions to being hurt: tear up terrain and get more aggressive.
        if (this.destroyBlocksTick <= 0) {
            this.destroyBlocksTick = 20;
        }
        for (int i = 0; i < this.idleHeadUpdates.length; i++) {
            this.idleHeadUpdates[i] += 3;
        }

        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt) {
            this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
        }
        return hurt;
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    // ------------------------------------------------------------------
    // Boss bar / sounds / cleanup
    // ------------------------------------------------------------------

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.WITHER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITHER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WITHER_DEATH;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    /** Exposed for commands and later milestones: distance to the storm centre in blocks. */
    public double distanceToSqr(Vec3 position) {
        return this.position().distanceToSqr(position);
    }

    @SuppressWarnings("unused")
    private boolean isSameStorm(Entity other) {
        return other == this;
    }
}
