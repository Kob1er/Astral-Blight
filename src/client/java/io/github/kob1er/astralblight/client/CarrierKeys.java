package io.github.kob1er.astralblight.client;

import io.github.kob1er.astralblight.network.ModPackets;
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

/** Keys for the powers of an ascended Carrier, and the list of them on screen. */
public final class CarrierKeys {
    private static final String CATEGORY = "key.categories.astralblight";
    /** The order matches the cooldown index sent by the server. */
    private static final String[] NAMES = {"shockwave", "summon", "grab", "acid", "dash"};
    private static final Identifier[] PACKETS = {
            ModPackets.SHOCKWAVE, ModPackets.SUMMON, ModPackets.GRAB, ModPackets.ACID, ModPackets.DASH};
    private static final int[] DEFAULTS = {
            GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_B, GLFW.GLFW_KEY_Z};
    private static final KeyBinding[] KEYS = new KeyBinding[NAMES.length];
    private static final int[] COOLDOWNS = new int[NAMES.length];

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
            client.execute(() -> COOLDOWNS[ability] = ticks);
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
        if (client.player == null || !ClientCarriers.contains(client.player.getUuid())) {
            return;
        }
        for (int i = 0; i < KEYS.length; i++) {
            Text line = Text.literal("[")
                    .append(KEYS[i].getBoundKeyLocalizedText())
                    .append("] ")
                    .append(Text.translatable("hud.astralblight." + NAMES[i]))
                    .append(COOLDOWNS[i] > 0 ? " " + (COOLDOWNS[i] + 19) / 20 : "");
            context.drawTextWithShadow(client.textRenderer, line, 6, 40 + i * 10,
                    COOLDOWNS[i] > 0 ? 0x776680 : 0xE9C4FF);
        }
    }
}
