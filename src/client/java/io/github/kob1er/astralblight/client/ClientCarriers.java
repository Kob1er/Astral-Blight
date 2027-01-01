package io.github.kob1er.astralblight.client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Synced player paths, Alpha status, Human Mimicry and visual infection levels. */
public final class ClientCarriers {
    private static final Set<UUID> CARRIERS = new HashSet<>();
    private static final Set<UUID> CLEANERS = new HashSet<>();
    private static final Set<UUID> ALPHAS = new HashSet<>();
    private static final Set<UUID> DISGUISED = new HashSet<>();
    private static final Map<UUID, Integer> INFECTIONS = new HashMap<>();

    private ClientCarriers() {
    }

    public static void set(Set<UUID> carriers, Set<UUID> cleaners, Set<UUID> alphas,
                           Set<UUID> disguised, Map<UUID, Integer> infections) {
        CARRIERS.clear();
        CARRIERS.addAll(carriers);
        CLEANERS.clear();
        CLEANERS.addAll(cleaners);
        ALPHAS.clear();
        ALPHAS.addAll(alphas);
        DISGUISED.clear();
        DISGUISED.addAll(disguised);
        INFECTIONS.clear();
        INFECTIONS.putAll(infections);
    }

    public static void clear() {
        CARRIERS.clear();
        CLEANERS.clear();
        ALPHAS.clear();
        DISGUISED.clear();
        INFECTIONS.clear();
    }

    public static boolean contains(UUID player) {
        return CARRIERS.contains(player);
    }

    /** True if the player should be drawn in monstrous Carrier form (not disguised as human). */
    public static boolean showsCarrierForm(UUID player) {
        return CARRIERS.contains(player) && !DISGUISED.contains(player);
    }

    public static boolean isCleaner(UUID player) {
        return CLEANERS.contains(player);
    }

    public static boolean isAlpha(UUID player) {
        return CARRIERS.contains(player) && ALPHAS.contains(player);
    }

    public static boolean isDisguised(UUID player) {
        return isAlpha(player) && DISGUISED.contains(player);
    }

    public static int infectionOf(UUID player) {
        return INFECTIONS.getOrDefault(player, 0);
    }
}
