package com.example.witherstorm.entity;

import com.example.witherstorm.registry.ModEntities;
import com.geckolib.animatable.GeoEntity;
import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The flaming skulls the Wither Storm spits from its three heads.
 *
 * <p>Gameplay is the vanilla {@link WitherSkull} - impact damage, the wither effect, the impact
 * explosion and the 0.1% blue block breaking variant all behave exactly like the vanilla wither - but
 * the projectile is rendered from the authored {@code wither_storm_skull.geo.json} model with its 32
 * frame fire flipbook (see {@code StormSkullGeoModel}).</p>
 *
 * <p>It is deliberately the same size as the vanilla wither skull at every phase: the authored skull
 * cube is 8 x 8 x 8 model units (0.5 blocks, identical to vanilla's {@code SkullModel} head) and the
 * hitbox is the vanilla 0.3125. The flame plume that the model carries behind the skull is decoration
 * and does not change the footprint.</p>
 */
public class StormSkullEntity extends WitherSkull implements GeoEntity {
    /** Vanilla {@code EntityTypes.WITHER_SKULL} size; the rendered skull cube is 0.5 blocks. */
    public static final float SIZE = 0.3125F;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public StormSkullEntity(EntityType<? extends StormSkullEntity> type, Level level) {
        super(type, level);
    }

    /**
     * Fired by a Wither Storm from one of its heads.
     *
     * <p>The vanilla constructors cannot be reused here: {@code WitherSkull(Level, LivingEntity, Vec3)}
     * hard-codes {@code EntityTypes.WITHER_SKULL}, and Java only lets a constructor call its direct
     * superclass, so the projectile setup of {@code AbstractHurtingProjectile} is replicated below.</p>
     */
    public StormSkullEntity(Level level, LivingEntity owner, Vec3 origin, Vec3 direction) {
        super(ModEntities.STORM_SKULL.get(), level);
        this.setOwner(owner);
        this.setPos(origin.x, origin.y, origin.z);
        this.setDeltaMovement(direction.normalize().scale(this.accelerationPower));
        this.setRot(owner.getYRot(), owner.getXRot());
    }

    // ------------------------------------------------------------------
    // Trail
    // ------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() && this.tickCount % 2 == 0) {
            this.spawnSkullTrail();
        }
    }

    /** A short flame trail behind the skull, blue for the vanilla block breaking variant. */
    private void spawnSkullTrail() {
        Vec3 motion = this.getDeltaMovement();
        double spread = 0.16D;
        this.level()
            .addParticle(
                this.isDangerous() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                this.getX() - motion.x * 0.25D + (this.random.nextDouble() - 0.5D) * spread,
                this.getY() + (this.random.nextDouble() - 0.5D) * spread,
                this.getZ() - motion.z * 0.25D + (this.random.nextDouble() - 0.5D) * spread,
                motion.x * 0.05D,
                motion.y * 0.05D,
                motion.z * 0.05D
            );
    }

    // ------------------------------------------------------------------
    // GeckoLib
    // ------------------------------------------------------------------

    /**
     * The skull has no skeletal animation: its flames are the 32 frame texture flipbook that
     * {@code StormSkullGeoModel} walks once per tick, so no controller is needed.
     */
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.geoCache;
    }
}
