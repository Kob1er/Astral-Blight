package io.github.kob1er.astralblight.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.kob1er.astralblight.entity.BlightSpawner;
import io.github.kob1er.astralblight.infection.HiveManager;
import io.github.kob1er.astralblight.infection.InfectionManager;
import io.github.kob1er.astralblight.infection.InfectionState;
import io.github.kob1er.astralblight.infection.MeteorManager;
import io.github.kob1er.astralblight.infection.MeteorShower;
import io.github.kob1er.astralblight.infection.InfectedVillageManager;
import io.github.kob1er.astralblight.infection.OrbitalSiegeManager;
import io.github.kob1er.astralblight.player.CoreHint;
import io.github.kob1er.astralblight.block.MotherCoreBlock;
import io.github.kob1er.astralblight.player.CleanerAbilities;
import io.github.kob1er.astralblight.player.PlayerInfection;
import io.github.kob1er.astralblight.registry.ModItems;
import net.minecraft.item.ItemStack;
import io.github.kob1er.astralblight.registry.ModEntities;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.Collection;
import java.util.List;

public final class BlightCommand {
    private static final int DEFAULT_RADIUS = 96;

    private BlightCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("blight")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("start")
                                .executes(context -> start(context.getSource(), DEFAULT_RADIUS))
                                .then(CommandManager.argument("radius", IntegerArgumentType.integer(1, InfectionManager.RADIUS_LIMIT))
                                        .executes(context -> start(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "radius")))))
                        .then(CommandManager.literal("stop")
                                .executes(context -> mode(context.getSource(), InfectionState.Mode.PAUSED)))
                        .then(CommandManager.literal("resume")
                                .executes(context -> mode(context.getSource(), InfectionState.Mode.SPREADING)))
                        .then(CommandManager.literal("restore")
                                .executes(context -> mode(context.getSource(), InfectionState.Mode.RESTORING)))
                        .then(CommandManager.literal("speed")
                                .then(CommandManager.argument("columns", IntegerArgumentType.integer(1, 100))
                                        .executes(context -> speed(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "columns")))))
                        .then(CommandManager.literal("impact")
                                .executes(context -> impact(context.getSource(), MeteorManager.MIN_DISTANCE))
                                .then(CommandManager.argument("distance",
                                                IntegerArgumentType.integer(20, MeteorManager.MAX_DISTANCE))
                                        .executes(context -> impact(context.getSource(),
                                                IntegerArgumentType.getInteger(context, "distance")))))
                        .then(CommandManager.literal("infection")
                                .then(CommandManager.argument("percent",
                                                IntegerArgumentType.integer(0, PlayerInfection.MAX))
                                        .executes(context -> infection(context.getSource(),
                                                List.of(context.getSource().getPlayerOrThrow()),
                                                IntegerArgumentType.getInteger(context, "percent")))
                                        .then(CommandManager.argument("targets", EntityArgumentType.players())
                                                .executes(context -> infection(context.getSource(),
                                                        EntityArgumentType.getPlayers(context, "targets"),
                                                        IntegerArgumentType.getInteger(context, "percent"))))))
                        .then(CommandManager.literal("hive")
                                .executes(context -> {
                                    HiveManager.awaken(overworld(context.getSource()),
                                            BlockPos.ofFloored(context.getSource().getPosition()));
                                    return status(context.getSource());
                                }))
                        .then(CommandManager.literal("surge")
                                .executes(context -> {
                                    InfectionManager.surge(overworld(context.getSource()));
                                    return status(context.getSource());
                                }))
                        .then(CommandManager.literal("shower")
                                .executes(context -> {
                                    MeteorShower.start(overworld(context.getSource()));
                                    return 1;
                                }))
                        .then(CommandManager.literal("core")
                                .executes(context -> {
                                    CoreHint.send(context.getSource().getPlayerOrThrow());
                                    return 1;
                                }))
                        .then(CommandManager.literal("mobs")
                                .executes(context -> mobs(context.getSource())))
                        .then(CommandManager.literal("boss")
                                .executes(context -> {
                                    var boss = MotherCoreBlock.summonLeviathan(context.getSource().getWorld(),
                                            BlockPos.ofFloored(context.getSource().getPosition()).up(4));
                                    if (boss != null) {
                                        boss.addCommandTag(BlightSpawner.MANUAL_TAG);
                                    }
                                    return 1;
                                }))
                        .then(CommandManager.literal("alpha")
                                .executes(context -> {
                                    ServerPlayerEntity p = context.getSource().getPlayerOrThrow();
                                    PlayerInfection.makeAlpha(p);
                                    p.getInventory().offerOrDrop(new ItemStack(ModItems.SWARM_COMMAND));
                                    return 1;
                                }))
                        .then(CommandManager.literal("rank")
                                .then(CommandManager.argument("level", IntegerArgumentType.integer(1, 4))
                                        .executes(context -> {
                                            ServerPlayerEntity p = context.getSource().getPlayerOrThrow();
                                            int lvl = IntegerArgumentType.getInteger(context, "level");
                                            PlayerInfection.makeCleaner(p);
                                            PlayerInfection.setPoints(p, CleanerAbilities.RANKS[lvl - 1]);
                                            return 1;
                                        })))
                        .then(CommandManager.literal("siege_skip")
                                .executes(context -> {
                                    if (OrbitalSiegeManager.skipToFinale()) {
                                        context.getSource().sendFeedback(() -> Text.translatable("command.astralblight.siege_skip"), false);
                                        return 1;
                                    }
                                    context.getSource().sendError(Text.translatable("command.astralblight.no_siege"));
                                    return 0;
                                }))
                        .then(CommandManager.literal("village")
                                .executes(context -> {
                                    ServerWorld overworld = overworld(context.getSource());
                                    if (overworld == null) {
                                        return 0;
                                    }
                                    BlockPos pos = InfectedVillageManager.infectNearest(overworld,
                                            BlockPos.ofFloored(context.getSource().getPosition()));
                                    if (pos == null) {
                                        context.getSource().sendError(Text.translatable("command.astralblight.no_village"));
                                        return 0;
                                    }
                                    context.getSource().sendFeedback(() -> Text.translatable(
                                            "command.astralblight.village_infected",
                                            pos.getX(), pos.getY(), pos.getZ()), false);
                                    return 1;
                                }))
                        .then(CommandManager.literal("status")
                                .executes(context -> status(context.getSource())))));
    }

    private static ServerWorld overworld(ServerCommandSource source) {
        return source.getServer().getWorld(World.OVERWORLD);
    }

    private static int start(ServerCommandSource source, int radius) {
        if (source.getWorld().getRegistryKey() != World.OVERWORLD) {
            source.sendError(Text.translatable("command.astralblight.overworld_only"));
            return 0;
        }
        InfectionManager.start(source.getWorld(), BlockPos.ofFloored(source.getPosition()), radius);
        return status(source);
    }

    private static int infection(ServerCommandSource source, Collection<ServerPlayerEntity> players, int percent) {
        for (ServerPlayerEntity player : players) {
            PlayerInfection.set(player, percent);
        }
        source.sendFeedback(() -> Text.translatable("command.astralblight.infection", percent, players.size()), true);
        return players.size();
    }

    /** Spawns a few scouts and says why if nothing appeared. */
    private static int mobs(ServerCommandSource source) {
        ServerWorld world = source.getWorld();
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            source.sendError(Text.translatable("command.astralblight.mobs.peaceful"));
            return 0;
        }
        if (!world.getGameRules().getBoolean(GameRules.DO_MOB_SPAWNING)) {
            source.sendFeedback(() -> Text.translatable("command.astralblight.mobs.gamerule"), false);
        }
        int spawned = BlightSpawner.spawnNear(world, ModEntities.SPORE_SCOUT,
                BlockPos.ofFloored(source.getPosition()), 8, 16, 3);
        source.sendFeedback(() -> Text.translatable("command.astralblight.mobs.spawned", spawned), false);
        return spawned;
    }

    private static int impact(ServerCommandSource source, int distance) {
        if (source.getWorld().getRegistryKey() != World.OVERWORLD) {
            source.sendError(Text.translatable("command.astralblight.overworld_only"));
            return 0;
        }
        if (!MeteorManager.launch(source.getWorld(), BlockPos.ofFloored(source.getPosition()), distance)) {
            source.sendError(Text.translatable("command.astralblight.meteor.flying"));
            return 0;
        }
        source.sendFeedback(() -> Text.translatable("command.astralblight.meteor.launched"), false);
        return 1;
    }

    private static int mode(ServerCommandSource source, InfectionState.Mode mode) {
        InfectionManager.setMode(overworld(source), mode);
        return status(source);
    }

    private static int speed(ServerCommandSource source, int speed) {
        InfectionManager.setSpeed(overworld(source), speed);
        return status(source);
    }

    private static int status(ServerCommandSource source) {
        InfectionState state = InfectionState.get(overworld(source));
        source.sendFeedback(() -> Text.translatable("command.astralblight.status",
                Text.translatable("command.astralblight.mode." + state.mode().name().toLowerCase(java.util.Locale.ROOT)),
                state.fociCount(), state.journalSize(), state.speed()), false);
        source.sendFeedback(() -> meteorStatus(overworld(source), state), false);
        if (state.hive()) {
            source.sendFeedback(() -> Text.translatable("command.astralblight.hive", state.front()), false);
        }
        return 1;
    }

    private static Text meteorStatus(ServerWorld world, InfectionState state) {
        if (state.meteorFallen()) {
            return Text.translatable("command.astralblight.meteor.fallen");
        }
        long elapsed = state.calmStart() < 0 ? 0 : world.getTimeOfDay() - state.calmStart();
        long minutes = Math.max(0, MeteorManager.CALM_TICKS - elapsed + 1199) / 1200;
        return Text.translatable("command.astralblight.meteor.waiting", minutes);
    }
}
