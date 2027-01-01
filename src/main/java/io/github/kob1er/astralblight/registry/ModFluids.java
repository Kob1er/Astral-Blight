package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.fluid.IchorFluid;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.fluid.FlowableFluid;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

public final class ModFluids {
    public static final FlowableFluid STILL_ICHOR = Registry.register(Registries.FLUID,
            AstralBlight.id("ichor"), new IchorFluid.Still());
    public static final FlowableFluid FLOWING_ICHOR = Registry.register(Registries.FLUID,
            AstralBlight.id("flowing_ichor"), new IchorFluid.Flowing());

    private ModFluids() {
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering fluids");
        // Ichor is in the water tag for swimming physics, so intercept glass bottles before vanilla gives water.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(Items.GLASS_BOTTLE)) {
                return TypedActionResult.pass(stack);
            }
            Vec3d eye = player.getEyePos();
            Vec3d end = eye.add(player.getRotationVec(1.0F).multiply(5.0));
            BlockHitResult hit = world.raycast(new RaycastContext(
                    eye, end, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, player));
            if (hit.getType() != HitResult.Type.BLOCK) {
                return TypedActionResult.pass(stack);
            }
            BlockPos pos = hit.getBlockPos();
            if (!world.canPlayerModifyAt(player, pos) || !world.getFluidState(pos).isIn(ModFluidTags.ICHOR)) {
                return TypedActionResult.pass(stack);
            }
            world.playSound(player, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ITEM_BOTTLE_FILL, SoundCategory.NEUTRAL, 1.0F, 0.85F);
            player.incrementStat(Stats.USED.getOrCreateStat(Items.GLASS_BOTTLE));
            ItemStack result = ItemUsage.exchangeStack(stack, player, new ItemStack(ModItems.ICHOR_CONCENTRATE));
            return TypedActionResult.success(result, world.isClient);
        });
    }
}
