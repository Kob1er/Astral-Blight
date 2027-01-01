package io.github.kob1er.astralblight.item;

import io.github.kob1er.astralblight.entity.BlightCreature;
import io.github.kob1er.astralblight.entity.InfectedAnimal;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.player.CleanerAbilities;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Burns the blight off the ground and does double damage to the swarm. */
public class PlasmaThrowerItem extends Item {
    private static final int RANGE = 9;

    public PlasmaThrowerItem(Settings settings) {
        super(settings);
    }

    @Override
    public int getMaxUseTime(ItemStack stack) {
        return 72000;
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        if (isEmpty(stack) && !world.isClient && !reload(user, stack)) {
            user.sendMessage(Text.translatable("message.astralblight.need_fuel"), true);
            return TypedActionResult.fail(stack);
        }
        user.setCurrentHand(hand);
        return TypedActionResult.consume(stack);
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!(world instanceof ServerWorld serverWorld) || !(user instanceof PlayerEntity player)
                || remainingUseTicks % 2 != 0) {
            return;
        }
        if (isEmpty(stack) && !reload(player, stack)) {
            player.sendMessage(Text.translatable("message.astralblight.need_fuel"), true);
            player.stopUsingItem();
            return;
        }
        if (!player.getAbilities().creativeMode && remainingUseTicks % 4 == 0) {
            stack.setDamage(stack.getDamage() + 1);
        }
        Vec3d eye = player.getEyePos();
        Vec3d aim = player.getRotationVec(1.0F);
        spray(serverWorld, eye, aim);
        int cleansed = scorch(serverWorld, eye, aim);
        if (player instanceof ServerPlayerEntity cleaner) {
            CleanerAbilities.addPoints(cleaner, cleansed);
        }
        burn(serverWorld, player, eye, aim);
        if (remainingUseTicks % 10 == 0) {
            world.playSound(null, player.getBlockPos(), ModSounds.FLAME, SoundCategory.PLAYERS, 1.0F,
                    0.9F + world.getRandom().nextFloat() * 0.2F);
        }
    }

    private static void spray(ServerWorld world, Vec3d eye, Vec3d aim) {
        for (int i = 2; i <= RANGE * 2; i++) {
            Vec3d point = eye.add(aim.multiply(i * 0.5));
            double spread = i * 0.02;
            world.spawnParticles(ParticleTypes.FLAME, point.x, point.y - 0.25, point.z, 2,
                    spread, spread, spread, 0.01);
        }
    }

    /** Cleanses a few blocks around the path of the flame each time. */
    private static int scorch(ServerWorld world, Vec3d eye, Vec3d aim) {
        int budget = 8;
        for (int step = 2; step <= RANGE && budget > 0; step++) {
            BlockPos center = BlockPos.ofFloored(eye.add(aim.multiply(step)));
            for (BlockPos pos : BlockPos.iterate(center.add(-1, -1, -1), center.add(1, 1, 1))) {
                if (budget > 0 && InfectionManager.cleanse(world, pos.toImmutable())) {
                    budget--;
                }
            }
            if (world.getBlockState(center).isOpaqueFullCube(world, center)) {
                break;
            }
        }
        return 8 - budget;
    }

    private static void burn(ServerWorld world, PlayerEntity player, Vec3d eye, Vec3d aim) {
        for (LivingEntity victim : world.getEntitiesByClass(LivingEntity.class,
                player.getBoundingBox().expand(RANGE), entity -> entity != player && entity.isAlive())) {
            Vec3d to = victim.getBoundingBox().getCenter().subtract(eye);
            if (to.length() > RANGE || to.normalize().dotProduct(aim) < 0.84 || !player.canSee(victim)
                    || victim instanceof TameableEntity pet && pet.isTamed()) {
                continue;
            }
            boolean blighted = victim instanceof BlightCreature || victim instanceof InfectedAnimal;
            victim.setOnFireFor(5);
            victim.damage(world.getDamageSources().playerAttack(player), blighted ? 10.0F : 6.5F);
            Vec3d push = aim.multiply(0.32);
            victim.addVelocity(push.x, 0.08, push.z);
            victim.velocityModified = true;
        }
    }

    private static boolean isEmpty(ItemStack stack) {
        return stack.getDamage() >= stack.getMaxDamage() - 1;
    }

    /** One astral crystal is a full tank. */
    private static boolean reload(PlayerEntity player, ItemStack stack) {
        if (!player.getAbilities().creativeMode && Inventories.remove(player.getInventory(),
                candidate -> candidate.isOf(ModItems.ASTRAL_CRYSTAL), 1, false) == 0) {
            return false;
        }
        stack.setDamage(0);
        return true;
    }

    /** Fabric: keeps the item from bobbing every time fuel is used. */
    @Override
    public boolean allowNbtUpdateAnimation(PlayerEntity player, Hand hand, ItemStack oldStack, ItemStack newStack) {
        return false;
    }
}
