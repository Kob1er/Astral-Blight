package io.github.kob1er.astralblight.block;

import io.github.kob1er.astralblight.entity.AstralLeviathanEntity;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

/**
 * The awakened heart of the Hive.
 * - A Carrier offers an Ichor Concentrate or Astral Crystal to summon the Astral Leviathan and claim Alpha status.
 * - A Cleaner is reminded to build and ignite the Orbital Beacon to burn it from orbit.
 */
public class MotherCoreBlock extends Block {
    public MotherCoreBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (!(world instanceof ServerWorld serverWorld) || !(player instanceof ServerPlayerEntity serverPlayer)) {
            return ActionResult.SUCCESS;
        }
        ItemStack held = player.getStackInHand(hand);
        if (PlayerInfection.isCarrier(serverPlayer)) {
            if (!held.isOf(ModItems.ASTRAL_CRYSTAL) && !held.isOf(ModItems.ICHOR_CONCENTRATE)) {
                serverPlayer.sendMessage(Text.translatable("message.astralblight.core_summon_hint")
                        .formatted(Formatting.DARK_PURPLE), true);
                return ActionResult.CONSUME;
            }
            boolean exists = !serverWorld.getEntitiesByClass(AstralLeviathanEntity.class,
                    new Box(pos).expand(96.0), e -> e.isAlive()).isEmpty();
            if (exists) {
                serverPlayer.sendMessage(Text.translatable("message.astralblight.leviathan_already"), true);
                return ActionResult.CONSUME;
            }
            if (!serverPlayer.getAbilities().creativeMode) {
                held.decrement(1);
            }
            summonLeviathan(serverWorld, pos.up(4));
            return ActionResult.CONSUME;
        }
        serverPlayer.sendMessage(Text.translatable("message.astralblight.core_cleaner_hint")
                .formatted(Formatting.AQUA), true);
        return ActionResult.CONSUME;
    }

    public static AstralLeviathanEntity summonLeviathan(ServerWorld world, BlockPos pos) {
        AstralLeviathanEntity boss = ModEntities.ASTRAL_LEVIATHAN.spawn(world, pos, SpawnReason.EVENT);
        if (boss != null) {
            world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                    4, 2.0, 2.0, 2.0, 0.0);
            world.playSound(null, pos, ModSounds.HIVE_AWAKEN, SoundCategory.HOSTILE, 5.0F, 0.5F);
            world.getServer().getPlayerManager().broadcast(
                    Text.translatable("message.astralblight.leviathan_awoke").formatted(Formatting.DARK_RED), false);
        }
        return boss;
    }
}
