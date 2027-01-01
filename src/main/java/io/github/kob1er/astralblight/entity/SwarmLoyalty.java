package io.github.kob1er.astralblight.entity;

import io.github.kob1er.astralblight.player.PlayerInfection;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.FuzzyTargeting;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.CatEntity;
import net.minecraft.entity.passive.IronGolemEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * How the world treats a Carrier / Alpha:
 * - Swarm mobs always recognize a Carrier/Alpha (even when disguised).
 * - When disguised (Alpha Human Mimicry), villagers & peaceful mobs are not afraid and golems do not attack,
 *   but ordinary cats and dogs STILL sense the evil and flee/keep distance!
 */
public final class SwarmLoyalty {
    private SwarmLoyalty() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(SwarmLoyalty::tick);
    }

    /** False for Carriers and Alphas (even when mimicking a human), whom the swarm never attacks. */
    public static boolean isPrey(LivingEntity target) {
        return !(target instanceof ServerPlayerEntity player && PlayerInfection.isCarrier(player));
    }

    private static void tick(ServerWorld world) {
        if (world.getTime() % 10 != 0) {
            return;
        }
        for (ServerPlayerEntity player : world.getPlayers()) {
            if (player.isSpectator()) {
                continue;
            }
            boolean carrier = PlayerInfection.isCarrier(player);
            boolean disguised = PlayerInfection.isDisguised(player);
            if (carrier) {
                frighten(world, player, disguised);
            }
            if (!disguised && !player.getAbilities().creativeMode
                    && (carrier || PlayerInfection.get(player) >= 50)) {
                anger(world, player);
            }
        }
    }

    private static void frighten(ServerWorld world, ServerPlayerEntity carrier, boolean disguised) {
        Box area = carrier.getBoundingBox().expand(10.0);
        for (PathAwareEntity creature : world.getEntitiesByClass(PathAwareEntity.class, area,
                mob -> mob instanceof PassiveEntity && !(mob instanceof InfectedAnimal)
                        || mob instanceof GrazerEntity)) {
            boolean catOrDog = creature instanceof WolfEntity || creature instanceof CatEntity;
            // Disguised Alpha fools villagers & farm animals, but cats and dogs STILL sense evil!
            if (disguised && !catOrDog) {
                continue;
            }
            if (creature instanceof TameableEntity pet && pet.isTamed()) {
                if (catOrDog && !pet.isSitting() && pet.squaredDistanceTo(carrier) < 49.0) {
                    Vec3d stepBack = FuzzyTargeting.findFrom(pet, 7, 4, carrier.getPos());
                    if (stepBack != null) {
                        pet.getNavigation().startMovingTo(stepBack.x, stepBack.y, stepBack.z, 0.95);
                    }
                    if (world.getRandom().nextInt(5) == 0) {
                        world.spawnParticles(ParticleTypes.SMOKE,
                                pet.getX(), pet.getBodyY(0.9), pet.getZ(), 2, 0.15, 0.1, 0.15, 0.01);
                    }
                }
                continue;
            }
            Vec3d away = FuzzyTargeting.findFrom(creature, 16, 7, carrier.getPos());
            if (away != null) {
                double speed = creature instanceof GrazerEntity ? 1.1 : 0.85;
                creature.getNavigation().startMovingTo(away.x, away.y, away.z, speed);
            }
        }
    }

    private static void anger(ServerWorld world, ServerPlayerEntity carrier) {
        Box area = carrier.getBoundingBox().expand(16.0);
        for (IronGolemEntity golem : world.getEntitiesByClass(IronGolemEntity.class, area,
                golem -> !golem.isPlayerCreated())) {
            golem.setTarget(carrier);
        }
    }
}
