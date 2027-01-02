package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.block.AcidTurretBlock;
import io.github.kob1er.astralblight.block.AnalyzerBlock;
import io.github.kob1er.astralblight.block.BarrierPylonBlock;
import io.github.kob1er.astralblight.block.BioGridBlock;
import io.github.kob1er.astralblight.block.BlightPlantBlock;
import io.github.kob1er.astralblight.block.BlightSurfaceBlock;
import io.github.kob1er.astralblight.block.IchorFluidBlock;
import io.github.kob1er.astralblight.block.MotherCoreBlock;
import io.github.kob1er.astralblight.block.OrbitalBeaconBlock;
import io.github.kob1er.astralblight.block.PylonBlock;
import io.github.kob1er.astralblight.block.SpireCoreBlock;
import io.github.kob1er.astralblight.block.SporeGrowthBlock;
import net.fabricmc.fabric.api.registry.FlammableBlockRegistry;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.ExperienceDroppingBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.PillarBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.math.intprovider.UniformIntProvider;

public final class ModBlocks {
    public static final Block BLIGHTED_SOIL = registerBlock("blighted_soil",
            new BlightSurfaceBlock(30, AbstractBlock.Settings.copy(Blocks.DIRT)));
    public static final Block BLIGHTED_SLATE = registerBlock("blighted_slate",
            new BlightSurfaceBlock(45, AbstractBlock.Settings.copy(Blocks.STONE)));

    public static final Block STAR_SHARD_ORE = registerBlock("star_shard_ore",
            new ExperienceDroppingBlock(AbstractBlock.Settings.copy(Blocks.IRON_ORE),
                    UniformIntProvider.create(3, 7)));
    /** Cannot be mined; later stages decide how it is destroyed. */
    public static final Block BLIGHT_CORE = registerBlock("blight_core",
            new Block(AbstractBlock.Settings.copy(Blocks.OBSIDIAN)
                    .strength(-1.0F, 3600000.0F)
                    .dropsNothing()
                    .luminance(state -> 12)));

    public static final Block SPORE_GROWTH = registerBlock("spore_growth",
            new SporeGrowthBlock(AbstractBlock.Settings.create()
                    .noCollision()
                    .breakInstantly()
                    .nonOpaque()
                    .sounds(BlockSoundGroup.FUNGUS)
                    .luminance(state -> 4)));

    public static final Block BLIGHTED_LOG = registerBlock("blighted_log",
            new PillarBlock(AbstractBlock.Settings.create()
                    .strength(2.0F)
                    .sounds(BlockSoundGroup.WOOD)
                    .luminance(state -> 3)));
    public static final Block BLIGHTED_LEAVES = registerBlock("blighted_leaves",
            new Block(AbstractBlock.Settings.create()
                    .strength(0.2F)
                    .sounds(BlockSoundGroup.GRASS)
                    .nonOpaque()
                    .suffocates((state, world, pos) -> false)
                    .blockVision((state, world, pos) -> false)));
    public static final Block ASTRAL_CRYSTAL_CLUSTER = registerBlock("astral_crystal_cluster",
            new BlightPlantBlock(AbstractBlock.Settings.create()
                    .noCollision()
                    .strength(0.5F)
                    .nonOpaque()
                    .sounds(BlockSoundGroup.AMETHYST_CLUSTER)
                    .luminance(state -> 10)));

    public static final Block BLIGHTED_GRASS = registerBlock("blighted_grass",
            new BlightPlantBlock(AbstractBlock.Settings.create()
                    .noCollision()
                    .breakInstantly()
                    .nonOpaque()
                    .replaceable()
                    .offset(AbstractBlock.OffsetType.XZ)
                    .sounds(BlockSoundGroup.GRASS)));
    public static final Block ANALYZER = registerBlock("spore_analyzer",
            new AnalyzerBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).nonOpaque()));
    public static final Block PYLON = registerBlock("cleansing_pylon",
            new PylonBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
                    .nonOpaque()
                    .luminance(state -> state.get(PylonBlock.LIT) ? 14 : 0)));
    public static final Block BARRIER_PYLON = registerBlock("barrier_pylon",
            new BarrierPylonBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
                    .strength(6.0F, 1200.0F)
                    .nonOpaque()
                    .luminance(state -> state.get(BarrierPylonBlock.LIT) ? 14 : 0)));

    public static final Block BLIGHT_FLESH = registerBlock("blight_flesh",
            new BlightSurfaceBlock(10, AbstractBlock.Settings.create()
                    .strength(1.5F)
                    .sounds(BlockSoundGroup.SCULK)
                    .luminance(state -> 2)));
    public static final Block BLIGHT_EYE = registerBlock("blight_eye",
            new Block(AbstractBlock.Settings.create()
                    .strength(1.5F)
                    .sounds(BlockSoundGroup.SCULK)
                    .luminance(state -> 7)));

    public static final Block MOTHER_CORE = registerBlock("mother_core",
            new MotherCoreBlock(AbstractBlock.Settings.create()
                    .strength(-1.0F, 3600000.0F)
                    .dropsNothing()
                    .sounds(BlockSoundGroup.SCULK)
                    .luminance(state -> 15)));
    public static final Block SPIRE_CORE = registerBlock("spire_core",
            new SpireCoreBlock(AbstractBlock.Settings.create()
                    .strength(8.0F, 12.0F)
                    .requiresTool()
                    .sounds(BlockSoundGroup.SCULK)
                    .luminance(state -> 12)));
    public static final Block FRUIT_SAC = registerBlock("fruit_sac",
            new BlightPlantBlock(AbstractBlock.Settings.create()
                    .noCollision()
                    .breakInstantly()
                    .nonOpaque()
                    .sounds(BlockSoundGroup.FUNGUS)
                    .luminance(state -> 3)));

    public static final Block ACID_TURRET = registerBlock("acid_turret",
            new AcidTurretBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK).nonOpaque()));
    public static final Block REINFORCED_CHITIN = registerBlock("reinforced_chitin",
            new Block(AbstractBlock.Settings.create()
                    .strength(6.0F, 1200.0F)
                    .requiresTool()
                    .sounds(BlockSoundGroup.NETHERITE)));
    public static final Block ORBITAL_BEACON = registerBlock("orbital_beacon",
            new OrbitalBeaconBlock(AbstractBlock.Settings.copy(Blocks.IRON_BLOCK)
                    .strength(8.0F, 1200.0F)
                    .nonOpaque()
                    .luminance(state -> state.get(OrbitalBeaconBlock.LIT) ? 15 : 6)));
    public static final Block BIO_GRID = registerBlock("bio_grid",
            new BioGridBlock(AbstractBlock.Settings.create()
                    .strength(4.5F, 120.0F)
                    .requiresTool()
                    .nonOpaque()
                    .sounds(BlockSoundGroup.METAL)
                    .luminance(state -> 4)));

    public static final Block ICHOR = Registry.register(Registries.BLOCK, AstralBlight.id("ichor"),
            new IchorFluidBlock(ModFluids.STILL_ICHOR, AbstractBlock.Settings.copy(Blocks.WATER)
                    .mapColor(MapColor.PURPLE)
                    .luminance(state -> 4)));

    private ModBlocks() {
    }

    private static Block registerBlock(String name, Block block) {
        Registry.register(Registries.ITEM, AstralBlight.id(name), new BlockItem(block, new Item.Settings()));
        return Registry.register(Registries.BLOCK, AstralBlight.id(name), block);
    }

    public static void register() {
        FlammableBlockRegistry.getDefaultInstance().add(SPORE_GROWTH, 60, 100);
        FlammableBlockRegistry.getDefaultInstance().add(BLIGHTED_LOG, 5, 5);
        FlammableBlockRegistry.getDefaultInstance().add(BLIGHTED_LEAVES, 30, 60);
    }
}
