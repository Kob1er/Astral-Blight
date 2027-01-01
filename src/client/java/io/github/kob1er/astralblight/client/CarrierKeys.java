package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.network.ModPackets;
import io.github.kob1er.astralblight.player.CleanerAbilities;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** The seven ability keys of both paths, and the list of powers on screen. */
public final class CarrierKeys {
    private static final String CATEGORY = "key.categories.astralblight";
    /** The order matches the cooldown index sent by the server. */
    private static final String[] NAMES = {"shockwave", "summon", "grab", "acid", "dash", "spikes", "siphon"};
    private static final String[] CLEANER_NAMES = {"pulse", "scan", "inject", "grenade", "grapple", "beam", "shield"};
    private static final Identifier[] PACKETS = {
            ModPackets.SHOCKWAVE, ModPackets.SUMMON, ModPackets.GRAB, ModPackets.ACID, ModPackets.DASH,
            ModPackets.SPIKES, ModPackets.SIPHON};
    private static final int[] DEFAULTS = {
            GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_Z,
            GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_C};
    private static final KeyBinding[] KEYS = new KeyBinding[NAMES.length];
    private static final int[] COOLDOWNS = new int[NAMES.length];
    private static int points;

    private CarrierKeys() {
    }

    public static void register() {
        for (int i = 0; i < NAMES.length; i++) {
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.astralblight." + NAMES[i], InputUtil.Type.KEYSYM, DEFAULTS[i], CATEGORY));
        }
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.COOLDOWN, (client, handler, buf, responseSender) -> {
            int ability = buf.readVarInt();
            int ticks = buf.readVarInt();
            client.execute(() -> {
                if (ability >= 0 && ability < COOLDOWNS.length) {
                    COOLDOWNS[ability] = ticks;
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(ModPackets.CLEANER_STATE,
                (client, handler, buf, responseSender) -> {
                    int value = buf.readVarInt();
                    client.execute(() -> points = value);
                });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            for (int i = 0; i < KEYS.length; i++) {
                if (COOLDOWNS[i] > 0 && !client.isPaused()) {
                    COOLDOWNS[i]--;
                }
                while (KEYS[i].wasPressed()) {
                    if (client.player != null) {
                        ClientPlayNetworking.send(PACKETS[i], PacketByteBufs.empty());
                    }
                }
            }
        });
    }

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            return;
        }
        boolean carrier = ClientCarriers.contains(client.player.getUuid());
        boolean cleaner = ClientCarriers.isCleaner(client.player.getUuid());
        if (!carrier && !cleaner) {
            return;
        }
        int top = 40;
        int rank = CleanerAbilities.rankOf(points);
        if (cleaner) {
            Text progress = rank < CleanerAbilities.RANKS.length
                    ? Text.literal(" " + points + "/" + CleanerAbilities.RANKS[rank])
                    : Text.literal(" " + points);
            context.drawTextWithShadow(client.textRenderer,
                    Text.translatable("rank.astralblight." + rank).append(progress), 6, 38, 0x9CF2F8);
            top = 52;
        }
        for (int i = 0; i < KEYS.length; i++) {
            boolean locked = cleaner && rank < CleanerAbilities.UNLOCK[i];
            Text line = Text.literal("[")
                    .append(KEYS[i].getBoundKeyLocalizedText())
                    .append("] ")
                    .append(Text.translatable("hud.astralblight." + (cleaner ? CLEANER_NAMES[i] : NAMES[i])))
                    .append(locked
                            ? Text.translatable("hud.astralblight.locked", CleanerAbilities.UNLOCK[i])
                            : Text.literal(COOLDOWNS[i] > 0 ? " " + (COOLDOWNS[i] + 19) / 20 : ""));
            int ready = cleaner ? 0xC4F8FF : 0xE9C4FF;
            context.drawTextWithShadow(client.textRenderer, line, 6, top + i * 10,
                    locked || COOLDOWNS[i] > 0 ? 0x776680 : ready);
        }
    }
}
