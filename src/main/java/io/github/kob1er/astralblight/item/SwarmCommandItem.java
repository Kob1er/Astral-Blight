package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.entity.SporeScoutEntity;
import io.github.kob1er.astralblight.network.AbilityVfx;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.List;

/** Alpha's scepter: right-click designates a swarm attack target/location up to 48 blocks away. */
public class SwarmCommandItem extends Item {
    public SwarmCommandItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (!(world instanceof ServerWorld serverWorld) || !(user instanceof ServerPlayerEntity player)) {
            return TypedActionResult.success(stack);
        }
        if (!PlayerInfection.isAlpha(player)) {
            player.sendMessage(Text.translatable("message.astralblight.not_alpha"), true);
            return TypedActionResult.fail(stack);
        }
        HitResult hit = player.raycast(48.0, 1.0F, false);
        Vec3d targetPos = hit.getPos();
        BlockPos blockPos = BlockPos.ofFloored(targetPos);

        // Find primary non-swarm living target near the aimed point
        LivingEntity prey = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity candidate : serverWorld.getEntitiesByClass(LivingEntity.class,
                new Box(targetPos, targetPos).expand(8.0),
                e -> e != player && e.isAlive() && !(e instanceof BlightCreature)
                        && !(e instanceof TameableEntity pet && pet.isTamed())
                        && !(e instanceof ServerPlayerEntity other && PlayerInfection.isCarrier(other)))) {
            double d = candidate.squaredDistanceTo(targetPos);
            if (d < best) {
                best = d;
                prey = candidate;
            }
        }

        // Rally all nearby swarm monsters to the designated point / target
        List<HostileEntity> swarm = serverWorld.getEntitiesByClass(HostileEntity.class,
                player.getBoundingBox().expand(64.0), m -> m instanceof BlightCreature && m.isAlive());
        int rallied = 0;
        for (HostileEntity mob : swarm) {
            if (prey != null) {
                mob.setTarget(prey);
            } else {
                mob.getNavigation().startMovingTo(targetPos.x, targetPos.y, targetPos.z, 1.25);
            }
            rallied++;
        }
        // If few swarm mobs are around, summon a fresh assault pack
        if (rallied < 3) {
            BlightSpawner.spawnNear(serverWorld, ModEntities.SPORE_SCOUT, blockPos, 2, 6, 3, prey);
            BlightSpawner.spawnNear(serverWorld, ModEntities.REAPER, blockPos, 3, 7, 1, prey);
            rallied += 4;
        }
        AbilityVfx.send(player, AbilityVfx.SUMMON, 34, player.getId(), targetPos, Vec3d.ZERO, 3.6F);
        serverWorld.playSound(null, blockPos, ModSounds.HIVE_HORN, SoundCategory.PLAYERS, 2.2F, 0.9F);
        player.getItemCooldownManager().set(this, 100);
        player.sendMessage(Text.translatable("message.astralblight.swarm_ordered", rallied)
                .formatted(Formatting.DARK_PURPLE), true);
        return TypedActionResult.success(stack);
    }
}
