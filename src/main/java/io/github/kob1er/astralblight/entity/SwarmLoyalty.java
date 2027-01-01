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
 * How the world treats a Carrier: the swarm sees one of its own,
 * villagers and peaceful creatures run, pre-ascension pets stay tamed but are uneasy,
 * iron golems attack.
 */
public final class SwarmLoyalty {
    private SwarmLoyalty() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(SwarmLoyalty::tick);
    }

    /** False for Carriers, whom the swarm never attacks. */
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
            if (carrier) {
                frighten(world, player);
            }
            if (!player.getAbilities().creativeMode && (carrier || PlayerInfection.get(player) >= 50)) {
                anger(world, player);
            }
        }
    }

    private static void frighten(ServerWorld world, ServerPlayerEntity carrier) {
        Box area = carrier.getBoundingBox().expand(10.0);
        for (PathAwareEntity creature : world.getEntitiesByClass(PathAwareEntity.class, area,
                mob -> mob instanceof PassiveEntity && !(mob instanceof InfectedAnimal)
                        || mob instanceof GrazerEntity)) {
            if (creature instanceof TameableEntity pet && pet.isTamed()) {
                // Ordinary cats and dogs tamed before ascension remain loyal, but shy away nervously.
                if ((pet instanceof WolfEntity || pet instanceof CatEntity) && !pet.isSitting()
                        && pet.squaredDistanceTo(carrier) < 49.0) {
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
                // Grazers only trot, so that a Carrier can still hunt them.
                double speed = creature instanceof GrazerEntity ? 1.1 : 0.8;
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
