package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import io.github.kob1er.astralblight.effect.InfectionStatusEffect;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;

public final class ModEffects {
    public static final StatusEffect INFECTION = Registry.register(Registries.STATUS_EFFECT,
            AstralBlight.id("infection"), new InfectionStatusEffect());

    private ModEffects() {
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering effects");
    }
}
