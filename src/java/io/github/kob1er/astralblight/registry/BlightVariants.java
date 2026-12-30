package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.block.BlightedChestBlock;
import io.github.kob1er.astralblight.block.BlightedCraftingTableBlock;
import io.github.kob1er.astralblight.block.BlightedFurnaceBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.AbstractFurnaceBlock;
import net.minecraft.block.AbstractGlassBlock;
import net.minecraft.block.AbstractPressurePlateBlock;
import net.minecraft.block.BarrelBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockSetType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.block.CarpetBlock;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.GlassBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.PressurePlateBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.WoodType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.intprovider.UniformIntProvider;
import net.minecraft.world.BlockView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Infected forms of building blocks and ores, and the rule for picking one. */
public final class BlightVariants {
    public static final List<Block> ALL = new ArrayList<>();
    private static final Set<Block> LOOKUP = new HashSet<>();

    public static final Block MASS = add("blighted_mass", new Block(base()));
    public static final Block STAIRS = add("blighted_stairs",
            new StairsBlock(Blocks.STONE.getDefaultState(), base()) { });
    public static final Block SLAB = add("blighted_slab", new SlabBlock(base()) { });
    public static final Block WALL = add("blighted_wall", new WallBlock(base()) { });
    public static final Block FENCE = add("blighted_fence", new FenceBlock(base()) { });
    public static final Block FENCE_GATE = add("blighted_fence_gate", new FenceGateBlock(base(), WoodType.OAK) { });
    public static final Block DOOR = add("blighted_door",
            new DoorBlock(base().nonOpaque(), BlockSetType.OAK) { });
    public static final Block TRAPDOOR = add("blighted_trapdoor",
            new TrapdoorBlock(base().nonOpaque(), BlockSetType.OAK) { });
    public static final Block PANE = add("blighted_pane", new PaneBlock(glass()) { });
    public static final Block GLASS = add("blighted_glass", new GlassBlock(glass()) { });
    public static final Block BUTTON = add("blighted_button",
            new ButtonBlock(base().noCollision(), BlockSetType.STONE, 20, false) { });
    public static final Block PLATE = add("blighted_pressure_plate",
            new PressurePlateBlock(PressurePlateBlock.ActivationRule.MOBS, base().noCollision(),
                    BlockSetType.STONE) { });
    public static final Block CARPET = add("blighted_carpet", new CarpetBlock(base()) { });
    public static final Block CRAFTING_TABLE = add("blighted_crafting_table",
            new BlightedCraftingTableBlock(base()));
    public static final Block CHEST = add("blighted_chest", new BlightedChestBlock(base()));
    public static final Block FURNACE = add("blighted_furnace",
            new BlightedFurnaceBlock(base().luminance(state -> state.get(AbstractFurnaceBlock.LIT) ? 13 : 0)));

    public static final Block COAL_ORE = ore("blighted_coal_ore", 0, 2);
    public static final Block IRON_ORE = ore("blighted_iron_ore", 0, 0);
    public static final Block COPPER_ORE = ore("blighted_copper_ore", 0, 0);
    public static final Block GOLD_ORE = ore("blighted_gold_ore", 0, 0);
    public static final Block REDSTONE_ORE = ore("blighted_redstone_ore", 1, 5);
    public static final Block LAPIS_ORE = ore("blighted_lapis_ore", 2, 5);
    public static final Block DIAMOND_ORE = ore("blighted_diamond_ore", 3, 7);
    public static final Block EMERALD_ORE = ore("blighted_emerald_ore", 3, 7);

    private BlightVariants() {
    }

    private static AbstractBlock.Settings base() {
        return AbstractBlock.Settings.create().strength(1.5F, 3.0F).sounds(BlockSoundGroup.SCULK);
    }

    private static AbstractBlock.Settings glass() {
        return AbstractBlock.Settings.create()
                .strength(0.4F)
                .sounds(BlockSoundGroup.GLASS)
                .nonOpaque()
                .suffocates((state, world, pos) -> false)
                .blockVision((state, world, pos) -> false);
    }

    private static Block ore(String name, int minXp, int maxXp) {
        return add(name, new ExperienceDroppingBlock(AbstractBlock.Settings.create()
                .strength(3.0F)
                .requiresTool()
                .sounds(BlockSoundGroup.STONE), UniformIntProvider.create(minXp, maxXp)) { });
    }

    private static Block add(String name, Block block) {
        Registry.register(Registries.ITEM, AstralBlight.id(name), new BlockItem(block, new Item.Settings()));
        ALL.add(block);
        LOOKUP.add(block);
        return Registry.register(Registries.BLOCK, AstralBlight.id(name), block);
    }

    public static boolean isVariant(BlockState state) {
        return LOOKUP.contains(state.getBlock());
    }

    /** The infected form of a block, or null if the blight leaves it alone. */
    public static BlockState of(BlockView world, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (state.isAir() || block instanceof FluidBlock
                || AstralBlight.MOD_ID.equals(Registries.BLOCK.getId(block).getNamespace())
                || state.getHardness(world, pos) < 0.0F
                || state.isIn(ModBlockTags.UNBLIGHTABLE)) {
            return null;
        }
        if (block instanceof ChestBlock || block instanceof BarrelBlock) {
            BlockState chest = CHEST.getDefaultState();
            return state.contains(Properties.HORIZONTAL_FACING)
                    ? chest.with(Properties.HORIZONTAL_FACING, state.get(Properties.HORIZONTAL_FACING))
                    : chest;
        }
        if (block instanceof AbstractFurnaceBlock) {
            return FURNACE.getStateWithProperties(state);
        }
        // Other blocks with contents of their own are left as they are.
        if (state.hasBlockEntity()) {
            return null;
        }
        Block ore = oreFor(state);
        if (ore != null) {
            return ore.getDefaultState();
        }
        Block shaped = block == Blocks.CRAFTING_TABLE ? CRAFTING_TABLE
                : block instanceof StairsBlock ? STAIRS
                : block instanceof SlabBlock ? SLAB
                : block instanceof WallBlock ? WALL
                : block instanceof FenceBlock ? FENCE
                : block instanceof FenceGateBlock ? FENCE_GATE
                : block instanceof DoorBlock ? DOOR
                : block instanceof TrapdoorBlock ? TRAPDOOR
                : block instanceof PaneBlock ? PANE
                : block instanceof AbstractGlassBlock ? GLASS
                : block instanceof ButtonBlock ? BUTTON
                : block instanceof AbstractPressurePlateBlock ? PLATE
                : block instanceof CarpetBlock ? CARPET
                : null;
        if (shaped != null) {
            // Keeps the facing, the half, the open state and so on.
            return shaped.getStateWithProperties(state);
        }
        return state.isSolidBlock(world, pos) ? MASS.getDefaultState() : null;
    }

    private static Block oreFor(BlockState state) {
        if (state.isIn(BlockTags.COAL_ORES)) {
            return COAL_ORE;
        }
        if (state.isIn(BlockTags.IRON_ORES)) {
            return IRON_ORE;
        }
        if (state.isIn(BlockTags.COPPER_ORES)) {
            return COPPER_ORE;
        }
        if (state.isIn(BlockTags.GOLD_ORES)) {
            return GOLD_ORE;
        }
        if (state.isIn(BlockTags.REDSTONE_ORES)) {
            return REDSTONE_ORE;
        }
        if (state.isIn(BlockTags.LAPIS_ORES)) {
            return LAPIS_ORE;
        }
        if (state.isIn(BlockTags.DIAMOND_ORES)) {
            return DIAMOND_ORE;
        }
        return state.isIn(BlockTags.EMERALD_ORES) ? EMERALD_ORE : null;
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering infected blocks");
    }
}
