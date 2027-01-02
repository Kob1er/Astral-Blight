package io.github.kob1er.astralblight;

import io.github.kob1er.astralblight.command.BlightCommand;
import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.entity.InfectedAnimals;
import io.github.kob1er.astralblight.entity.SwarmLoyalty;
import io.github.kob1er.astralblight.infection.AtmosphereManager;
import io.github.kob1er.astralblight.infection.BarrierPylonManager;
import io.github.kob1er.astralblight.infection.HiveManager;
import io.github.kob1er.astralblight.infection.MeteorShower;
import io.github.kob1er.astralblight.infection.InfectedVillageManager;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.MeteorManager;
import io.github.kob1er.astralblight.infection.OrbitalSiegeManager;
import io.github.kob1er.astralblight.player.CarrierAbilities;
import io.github.kob1er.astralblight.player.CarrierPowers;
import io.github.kob1er.astralblight.player.CleanerAbilities;
import io.github.kob1er.astralblight.registry.BlightBlockEntities;
import io.github.kob1er.astralblight.registry.BlightVariants;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModBlocks;
import io.github.kob1er.astralblight.registry.ModEffects;
import io.github.kob1er.astralblight.registry.ModEntities;
import io.github.kob1er.astralblight.registry.ModFluids;
import io.github.kob1er.astralblight.registry.ModItemGroups;
import io.github.kob1er.astralblight.registry.ModItems;
import io.github.kob1er.astralblight.registry.ModSounds;
import io.github.kob1er.astralblight.story.Story;
import net.fabricmc.api.ModInitializer;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AstralBlight implements ModInitializer {
    public static final String MOD_ID = "astralblight";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static Identifier id(String path) {
        return new Identifier(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModFluids.register();
        ModBlocks.register();
        BlightVariants.register();
        BlightBlockEntities.register();
        ModEntities.register();
        ModItems.register();
        ModEffects.register();
        ModSounds.register();
        AtmosphereManager.register();
        BlightSpawner.register();
        InfectedAnimals.register();
        HiveManager.register();
        MeteorShower.register();
        SwarmLoyalty.register();
        Story.register();
        CarrierPowers.register();
        CarrierAbilities.register();
        CleanerAbilities.register();
        PlayerInfection.register();
        ModItemGroups.register();
        InfectionManager.register();
        BarrierPylonManager.register();
        InfectedVillageManager.register();
        MeteorManager.register();
        OrbitalSiegeManager.register();
        BlightCommand.register();
        LOGGER.info("Astral Blight initialized");
    }
}
