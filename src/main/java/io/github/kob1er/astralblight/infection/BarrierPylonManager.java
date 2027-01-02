package io.github.kob1er.astralblight.infection;

import io.github.kob1er.astralblight.block.BarrierPylonBlock;
import io.github.kob1er.astralblight.entity.AcidBlobEntity;
import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModSounds;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import org.joml.Vector3f;

import java.util.List;

/**
 * Tracks active Barrier Pylons per dimension, burns fuel while loaded, prevents spawning/teleporting
 * inside the dome, repels infected monsters & untamed infected animals, and destroys hostile acid blobs.
 */
public final class BarrierPylonManager {
    private static final String STATE_ID = "astralblight_barriers";
    private static final int COAL_RADIUS = 12;
    private static final int CRYSTAL_RADIUS = 24;
    private static final int COAL_TICKS = 6000;      // 5 minutes
    private static final int CRYSTAL_TICKS = 18000;  // 15 minutes
    private static final int MAX_FUEL_TICKS = 72000; // 60 minutes cap

    private static final DustParticleEffect GOLD_BARRIER =
            new DustParticleEffect(new Vector3f(1.0F, 0.78F, 0.18F), 1.35F);
    private static final DustParticleEffect CYAN_SPARK =
            new DustParticleEffect(new Vector3f(0.35F, 0.92F, 1.0F), 1.15F);

    private BarrierPylonManager() {
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(BarrierPylonManager::tick);
    }

    private static final class Entry {
        int coal;
        int crystal;

        int radius() {
            if (crystal > 0) {
                return CRYSTAL_RADIUS;
            }
            return coal > 0 ? COAL_RADIUS : 0;
        }
    }

    private static final class BarrierState extends PersistentState {
        final Long2ObjectLinkedOpenHashMap<Entry> pylons = new Long2ObjectLinkedOpenHashMap<>();

        static BarrierState get(ServerWorld world) {
            return world.getPersistentStateManager().getOrCreate(BarrierState::fromNbt, BarrierState::new, STATE_ID);
        }

        @Override
        public NbtCompound writeNbt(NbtCompound nbt) {
            NbtList list = new NbtList();
            for (var e : pylons.long2ObjectEntrySet()) {
                NbtCompound tag = new NbtCompound();
                tag.putLong("pos", e.getLongKey());
                tag.putInt("coal", e.getValue().coal);
                tag.putInt("crystal", e.getValue().crystal);
                list.add(tag);
            }
            nbt.put("barriers", list);
            return nbt;
        }

        private static BarrierState fromNbt(NbtCompound nbt) {
            BarrierState state = new BarrierState();
            NbtList list = nbt.getList("barriers", NbtElement.COMPOUND_TYPE);
            for (int i = 0; i < list.size(); i++) {
                NbtCompound tag = list.getCompound(i);
                Entry entry = new Entry();
                entry.coal = tag.getInt("coal");
                entry.crystal = tag.getInt("crystal");
                state.pylons.put(tag.getLong("pos"), entry);
            }
            return state;
        }
    }

    public static boolean fuel(ServerWorld world, BlockPos pos, boolean crystal) {
        BarrierState state = BarrierState.get(world);
        Entry entry = state.pylons.computeIfAbsent(pos.asLong(), k -> new Entry());
        if ((crystal ? entry.crystal : entry.coal) >= MAX_FUEL_TICKS) {
            return false;
        }
        if (crystal) {
            entry.crystal = Math.min(MAX_FUEL_TICKS, entry.crystal + CRYSTAL_TICKS);
        } else {
            entry.coal = Math.min(MAX_FUEL_TICKS, entry.coal + COAL_TICKS);
        }
        state.markDirty();
        return true;
    }

    public static int radius(ServerWorld world, BlockPos pos) {
        Entry entry = BarrierState.get(world).pylons.get(pos.asLong());
        return entry == null ? 0 : entry.radius();
    }

    public static int minutes(ServerWorld world, BlockPos pos) {
        Entry entry = BarrierState.get(world).pylons.get(pos.asLong());
        return entry == null ? 0 : (entry.coal + entry.crystal + 1199) / 1200;
    }

    public static void remove(ServerWorld world, BlockPos pos) {
        BarrierState state = BarrierState.get(world);
        if (state.pylons.remove(pos.asLong()) != null) {
            state.markDirty();
        }
    }

    /** True if the given coordinates lie inside any active Barrier Pylon dome in this world. */
    public static boolean isProtected(ServerWorld world, double x, double y, double z) {
        BarrierState state = BarrierState.get(world);
        if (state.pylons.isEmpty()) {
            return false;
        }
        for (var e : state.pylons.long2ObjectEntrySet()) {
            int r = e.getValue().radius();
            if (r <= 0) {
                continue;
            }
            BlockPos pos = BlockPos.fromLong(e.getLongKey());
            double dx = x - (pos.getX() + 0.5);
            double dy = y - (pos.getY() + 0.5);
            double dz = z - (pos.getZ() + 0.5);
            if (dx * dx + dy * dy + dz * dz <= (double) r * r) {
                return true;
            }
        }
        return false;
    }

    /** Returns true for infected monsters and untamed infected animals; spares allied scouts and tamed pets. */
    private static boolean isBlockedMob(Entity entity) {
        if (!entity.isAlive()) {
            return false;
        }
        if (entity instanceof BlightCreature) {
            return !(entity instanceof SporeScoutEntity scout && scout.isAllied());
        }
        if (entity instanceof InfectedAnimal) {
            return !(entity instanceof TameableEntity pet && pet.isTamed());
        }
        return false;
    }

    private static void tick(ServerWorld world) {
        long time = world.getTime();
        if (time % 2 != 0) {
            return;
        }
        BarrierState state = BarrierState.get(world);
        if (state.pylons.isEmpty()) {
            return;
        }
        boolean burnFuel = (time % 20 == 0);
        boolean drawRing = (time % 10 == 0);

        var it = state.pylons.long2ObjectEntrySet().iterator();
        while (it.hasNext()) {
            var mapEntry = it.next();
            BlockPos pos = BlockPos.fromLong(mapEntry.getLongKey());
            if (!world.isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4)) {
                continue;
            }
            BlockState blockState = world.getBlockState(pos);
            if (!blockState.isOf(ModBlocks.BARRIER_PYLON)) {
                it.remove();
                state.markDirty();
                continue;
            }
            Entry entry = mapEntry.getValue();
            if (burnFuel) {
                if (entry.crystal > 0) {
                    entry.crystal = Math.max(0, entry.crystal - 20);
                } else {
                    entry.coal = Math.max(0, entry.coal - 20);
                }
                state.markDirty();
            }
            int r = entry.radius();
            if (r <= 0) {
                if (blockState.get(BarrierPylonBlock.LIT)) {
                    world.setBlockState(pos, blockState.with(BarrierPylonBlock.LIT, false));
                }
                it.remove();
                state.markDirty();
                continue;
            }
            if (!blockState.get(BarrierPylonBlock.LIT)) {
                world.setBlockState(pos, blockState.with(BarrierPylonBlock.LIT, true));
            }
            enforceBarrier(world, pos, r);
            if (drawRing) {
                spawnPerimeterParticles(world, pos, r, time);
            }
        }
    }

    /** Physically repels blocked infected mobs and intercepts hostile acid blobs at the barrier dome. */
    private static void enforceBarrier(ServerWorld world, BlockPos centerPos, int radius) {
        double cx = centerPos.getX() + 0.5;
        double cy = centerPos.getY() + 0.5;
        double cz = centerPos.getZ() + 0.5;
        double rSq = (double) radius * radius;
        Box box = new Box(cx - radius - 1.5, cy - radius - 1.5, cz - radius - 1.5,
                cx + radius + 1.5, cy + radius + 1.5, cz + radius + 1.5);

        List<Entity> entities = world.getOtherEntities(null, box,
                e -> isBlockedMob(e) || (e instanceof AcidBlobEntity blob && !(blob.getOwner() instanceof ServerPlayerEntity)));

        for (Entity entity : entities) {
            double dx = entity.getX() - cx;
            double dy = (entity.getY() + entity.getHeight() * 0.5) - cy;
            double dz = entity.getZ() - cz;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq >= rSq) {
                continue;
            }

            if (entity instanceof AcidBlobEntity blob) {
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, blob.getX(), blob.getY(), blob.getZ(),
                        8, 0.2, 0.2, 0.2, 0.08);
                world.spawnParticles(GOLD_BARRIER, blob.getX(), blob.getY(), blob.getZ(),
                        6, 0.15, 0.15, 0.15, 0.02);
                world.playSound(null, blob.getBlockPos(), ModSounds.TURRET, SoundCategory.BLOCKS, 0.5F, 1.9F);
                blob.discard();
                continue;
            }

            double dist = Math.sqrt(distSq);
            double horizDist = Math.hypot(dx, dz);
            double nx;
            double nz;
            if (horizDist > 0.05) {
                nx = dx / horizDist;
                nz = dz / horizDist;
            } else {
                double angle = world.getRandom().nextDouble() * Math.PI * 2.0;
                nx = Math.cos(angle);
                nz = Math.sin(angle);
            }

            boolean deepInside = dist < radius - 1.5;
            double strength = deepInside ? 1.35 : 0.92;
            double vy = entity.hasNoGravity()
                    ? (dist > 0.05 ? (dy / dist) * 0.95 : 0.35)
                    : 0.34;
            entity.setVelocity(nx * strength, vy, nz * strength);
            entity.velocityModified = true;
            if (entity instanceof MobEntity mob) {
                mob.getNavigation().stop();
            }
            if (entity instanceof LivingEntity living && living.age % 20 == 0) {
                living.damage(world.getDamageSources().magic(), 1.0F);
            }
            if (entity.age % 6 == 0) {
                world.spawnParticles(GOLD_BARRIER, entity.getX(), entity.getBodyY(0.5), entity.getZ(),
                        8, 0.35, 0.45, 0.35, 0.04);
                world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getBodyY(0.5), entity.getZ(),
                        6, 0.3, 0.4, 0.3, 0.08);
            }
            if (entity.age % 12 == 0) {
                world.playSound(null, entity.getBlockPos(), ModSounds.TURRET, SoundCategory.BLOCKS, 0.7F, 1.65F);
            }
        }
    }

    /** Subtle golden-amber perimeter particles so players can see where the barrier dome stands. */
    private static void spawnPerimeterParticles(ServerWorld world, BlockPos pos, int radius, long time) {
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.5;
        double cz = pos.getZ() + 0.5;

        world.spawnParticles(GOLD_BARRIER, cx, cy + 0.65, cz, 2, 0.25, 0.35, 0.25, 0.01);
        if (time % 20 == 0) {
            world.spawnParticles(ParticleTypes.END_ROD, cx, cy + 0.85, cz, 1, 0.12, 0.25, 0.12, 0.02);
        }

        int count = radius >= CRYSTAL_RADIUS ? 24 : 16;
        double offset = (time * 0.03) % (Math.PI * 2.0);
        for (int i = 0; i < count; i++) {
            double angle = offset + i * (Math.PI * 2.0 / count);
            double px = cx + Math.cos(angle) * radius;
            double pz = cz + Math.sin(angle) * radius;
            world.spawnParticles(i % 4 == 0 ? CYAN_SPARK : GOLD_BARRIER,
                    px, cy + 0.25, pz, 1, 0.08, 0.18, 0.08, 0.0);
        }
    }
}
