package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.List;

/** Shoots the nearest swarm monster it can see. Needs no fuel. */
public class AcidTurretBlock extends Block {
    private static final int RELOAD_TICKS = 30;
    private static final double RANGE = 12.0;

    public AcidTurretBlock(Settings settings) {
        super(settings);
    }

    @Override
    public void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
        world.scheduleBlockTick(pos, this, RELOAD_TICKS);
    }

    /** A scheduled tick, not a random one. */
    @Override
    public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
        world.scheduleBlockTick(pos, this, RELOAD_TICKS);
        Vec3d muzzle = Vec3d.ofCenter(pos).add(0.0, 0.7, 0.0);
        List<HostileEntity> targets = world.getEntitiesByClass(HostileEntity.class, new Box(pos).expand(RANGE),
                mob -> mob instanceof BlightCreature && mob.isAlive()
                        && !(mob instanceof SporeScoutEntity scout && scout.isAllied()));
        targets.sort(Comparator.comparingDouble(mob -> mob.squaredDistanceTo(muzzle)));
        for (HostileEntity target : targets) {
            Vec3d aim = target.getBoundingBox().getCenter();
            if (world.raycast(new RaycastContext(muzzle, aim, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, target)).getType() != HitResult.Type.MISS) {
                continue;
            }
            target.damage(world.getDamageSources().generic(), 6.0F);
            for (int i = 1; i <= 12; i++) {
                Vec3d point = muzzle.lerp(aim, i / 12.0);
                world.spawnParticles(ParticleTypes.ITEM_SLIME, point.x, point.y, point.z, 2,
                        0.05, 0.05, 0.05, 0.0);
            }
            world.playSound(null, pos, ModSounds.TURRET, SoundCategory.BLOCKS, 1.0F, 1.0F);
            return;
        }
    }
}
