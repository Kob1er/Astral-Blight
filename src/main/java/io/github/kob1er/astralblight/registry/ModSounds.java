package io.github.kob1er.astralblight.registry;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

public final class ModSounds {
    public static final SoundEvent BLIGHT_HUM = of("ambient.blight_hum");
    public static final SoundEvent BLIGHT_CRUNCH = of("ambient.blight_crunch");
    public static final SoundEvent HEARTBEAT = of("ambient.heartbeat");
    public static final SoundEvent WHISPER = of("ambient.whisper");
    public static final SoundEvent SCREAM = of("ambient.scream");
    public static final SoundEvent SCOUT_AMBIENT = of("entity.scout_ambient");
    public static final SoundEvent SCOUT_HURT = of("entity.scout_hurt");
    public static final SoundEvent SCOUT_DEATH = of("entity.scout_death");
    public static final SoundEvent SCOUT_SPIT = of("entity.scout_spit");
    public static final SoundEvent SCOUT_STEP = of("entity.scout_step");

    public static final SoundEvent REAPER_AMBIENT = of("entity.reaper_ambient");
    public static final SoundEvent REAPER_HURT = of("entity.reaper_hurt");
    public static final SoundEvent REAPER_DEATH = of("entity.reaper_death");
    public static final SoundEvent REAPER_STEP = of("entity.reaper_step");
    public static final SoundEvent SPITTER_AMBIENT = of("entity.spitter_ambient");
    public static final SoundEvent SPITTER_HURT = of("entity.spitter_hurt");
    public static final SoundEvent SPITTER_DEATH = of("entity.spitter_death");
    public static final SoundEvent STRIDER_AMBIENT = of("entity.strider_ambient");
    public static final SoundEvent STRIDER_HURT = of("entity.strider_hurt");
    public static final SoundEvent STRIDER_DEATH = of("entity.strider_death");
    public static final SoundEvent STRIDER_TELEPORT = of("entity.strider_teleport");

    public static final SoundEvent HIVE_AWAKEN = of("hive.awaken");
    public static final SoundEvent HIVE_HORN = of("hive.horn");
    public static final SoundEvent METEOR_BOOM = of("hive.meteor_boom");
    public static final SoundEvent GRAZER_AMBIENT = of("entity.grazer_ambient");
    public static final SoundEvent GRAZER_HURT = of("entity.grazer_hurt");
    public static final SoundEvent GRAZER_DEATH = of("entity.grazer_death");

    public static final SoundEvent FLAME = of("item.flame");
    public static final SoundEvent TURRET = of("item.turret");
    public static final SoundEvent SHOCKWAVE = of("ability.shockwave");
    public static final SoundEvent SUMMON = of("ability.summon");

    public static final SoundEvent OATH = of("ability.oath");

    public static final SoundEvent GRAB = of("ability.grab");
    public static final SoundEvent DASH = of("ability.dash");

    private ModSounds() {
    }

    private static SoundEvent of(String name) {
        Identifier id = AstralBlight.id(name);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void register() {
        AstralBlight.LOGGER.debug("Registering sounds");
    }
}
