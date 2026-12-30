package io.github.kob1er.astralblight.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Still works as a crafting table. */
public class BlightedCraftingTableBlock extends Block {
    public BlightedCraftingTableBlock(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand,
                              BlockHitResult hit) {
        if (world.isClient) {
            return ActionResult.SUCCESS;
        }
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory((syncId, inventory, user) ->
                new CraftingScreenHandler(syncId, inventory, ScreenHandlerContext.create(world, pos)) {
                    @Override
                    public boolean canUse(PlayerEntity crafter) {
                        // The vanilla check only accepts the vanilla table.
                        return crafter.squaredDistanceTo(Vec3d.ofCenter(pos)) <= 64.0;
                    }
                }, Text.translatable("container.crafting")));
        return ActionResult.CONSUME;
    }
}
