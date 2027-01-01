package io.github.kob1er.astralblight.network;

import io.github.kob1er.astralblight.AstralBlight;
import net.minecraft.util.Identifier;

public final class ModPackets {
    /** Server to client: float strength (0..1) of the meteor impact. */
    public static final Identifier IMPACT = AstralBlight.id("impact");

    /** Server to client: varint infection percent of the receiving player. */
    public static final Identifier INFECTION = AstralBlight.id("infection");

    /** Server to client: float blight intensity (0..1) around the receiving player. */
    public static final Identifier ATMOSPHERE = AstralBlight.id("atmosphere");

    /** Client to server, no data: the 7 path abilities + Alpha mimicry toggle. */
    public static final Identifier SHOCKWAVE = AstralBlight.id("shockwave");
    public static final Identifier SUMMON = AstralBlight.id("summon");
    public static final Identifier GRAB = AstralBlight.id("grab");
    public static final Identifier ACID = AstralBlight.id("acid");
    public static final Identifier DASH = AstralBlight.id("dash");
    public static final Identifier SPIKES = AstralBlight.id("spikes");
    public static final Identifier SIPHON = AstralBlight.id("siphon");
    public static final Identifier MIMICRY = AstralBlight.id("mimicry");

    /** Server to client: carriers, cleaners, alphas, disguised sets + per-player infection %. */
    public static final Identifier CARRIERS = AstralBlight.id("carriers");

    /** Server to client: varint ability index, varint cooldown in ticks. */
    public static final Identifier COOLDOWN = AstralBlight.id("cooldown");

    /** Server to client: carrier entity id, target entity id, duration in ticks (all varints). */
    public static final Identifier GRAB_VISUAL = AstralBlight.id("grab_visual");

    /** Server to client: rich 3D ability visual effects (all abilities except Grab). */
    public static final Identifier ABILITY_VFX = AstralBlight.id("ability_vfx");

    /** Server to client: varint Cleaner points of the receiving player. */
    public static final Identifier CLEANER_STATE = AstralBlight.id("cleaner_state");

    private ModPackets() {
    }
}
