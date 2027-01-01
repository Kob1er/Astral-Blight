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

/**
 * The seven ability keys of both paths + Alpha Mimicry key, and the power HUD.
 * Uses free non-vanilla keys (R, G, V, B, Z, H, J, K) AND physical edge-detection
 * so even if rebound onto a key shared with vanilla (like X/C), abilities still fire!
 */
public final class CarrierKeys {
    private static final String CATEGORY = "key.categories.astralblight";
    private static final String[] NAMES = {"shockwave", "summon", "grab", "acid", "dash", "spikes", "siphon"};
    private static final String[] KEY_IDS = {"shockwave", "summon", "grab", "acid", "dash", "ability6", "ability7"};
    private static final String[] CLEANER_NAMES = {"pulse", "scan", "inject", "grenade", "grapple", "beam", "shield"};
    private static final Identifier[] PACKETS = {
            ModPackets.SHOCKWAVE, ModPackets.SUMMON, ModPackets.GRAB, ModPackets.ACID, ModPackets.DASH,
            ModPackets.SPIKES, ModPackets.SIPHON};
    private static final int[] DEFAULTS = {
            GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_Z,
            GLFW.GLFW_KEY_H, GLFW.GLFW_KEY_J};
    private static final KeyBinding[] KEYS = new KeyBinding[NAMES.length];
    private static final boolean[] WAS_DOWN = new boolean[NAMES.length];
    private static final int[] COOLDOWNS = new int[NAMES.length];
    private static KeyBinding mimicryKey;
    private static boolean mimicryDown;
    private static int points;

    private CarrierKeys() {
    }

    public static void register() {
        for (int i = 0; i < NAMES.length; i++) {
            KEYS[i] = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                    "key.astralblight." + KEY_IDS[i], InputUtil.Type.KEYSYM, DEFAULTS[i], CATEGORY));
        }
        mimicryKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.astralblight.mimicry", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY));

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
            long window = client.getWindow().getHandle();
            boolean inGame = client.player != null && client.currentScreen == null;
            for (int i = 0; i < KEYS.length; i++) {
                if (COOLDOWNS[i] > 0 && !client.isPaused()) {
                    COOLDOWNS[i]--;
                }
                boolean pressed = false;
                while (KEYS[i].wasPressed()) {
                    pressed = true;
                }
                // Conflict-proof physical key edge check (handles vanilla X/C or mod key overlaps)
                InputUtil.Key bound = KeyBindingHelper.getBoundKeyOf(KEYS[i]);
                boolean downNow = inGame && bound.getCategory() == InputUtil.Type.KEYSYM
                        && bound.getCode() != InputUtil.UNKNOWN_KEY.getCode()
                        && InputUtil.isKeyPressed(window, bound.getCode());
                if (downNow && !WAS_DOWN[i]) {
                    pressed = true;
                }
                WAS_DOWN[i] = downNow;
                if (pressed && inGame) {
                    ClientPlayNetworking.send(PACKETS[i], PacketByteBufs.empty());
                }
            }
            boolean mPressed = false;
            while (mimicryKey.wasPressed()) {
                mPressed = true;
            }
            InputUtil.Key mBound = KeyBindingHelper.getBoundKeyOf(mimicryKey);
            boolean mDown = inGame && mBound.getCategory() == InputUtil.Type.KEYSYM
                    && mBound.getCode() != InputUtil.UNKNOWN_KEY.getCode()
                    && InputUtil.isKeyPressed(window, mBound.getCode());
            if (mDown && !mimicryDown) {
                mPressed = true;
            }
            mimicryDown = mDown;
            if (mPressed && inGame) {
                ClientPlayNetworking.send(ModPackets.MIMICRY, PacketByteBufs.empty());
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
        if (ClientCarriers.isAlpha(client.player.getUuid())) {
            int y = top + KEYS.length * 10 + 2;
            Text line = Text.literal("[")
                    .append(mimicryKey.getBoundKeyLocalizedText())
                    .append("] ")
                    .append(Text.translatable("hud.astralblight.mimicry"));
            context.drawTextWithShadow(client.textRenderer, line, 6, y,
                    ClientCarriers.isDisguised(client.player.getUuid()) ? 0xA8F2FF : 0xFF77CC);
        }
    }
}
