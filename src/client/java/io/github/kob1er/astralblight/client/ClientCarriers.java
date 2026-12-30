package io.github.kob1er.astralblight.client;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Which players chose which path, as told by the server. */
public final class ClientCarriers {
    private static final Set<UUID> CARRIERS = new HashSet<>();
    private static final Set<UUID> CLEANERS = new HashSet<>();

    private ClientCarriers() {
    }

    public static void set(Set<UUID> carriers, Set<UUID> cleaners) {
        CARRIERS.clear();
        CARRIERS.addAll(carriers);
        CLEANERS.clear();
        CLEANERS.addAll(cleaners);
    }

    public static boolean contains(UUID player) {
        return CARRIERS.contains(player);
    }

    public static boolean isCleaner(UUID player) {
        return CLEANERS.contains(player);
    }
}
