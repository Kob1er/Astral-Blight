package io.github.kob1er.astralblight.infection;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InfectionState extends PersistentState {
    private static final String ID = "astralblight_infection";

    public enum Mode { PAUSED, SPREADING, RESTORING }

    public static final class Focus {
        final int x;
        final int z;
        int cursor;
        final int radius;

        Focus(int x, int z, int cursor, int radius) {
            this.x = x;
            this.z = z;
            this.cursor = cursor;
            this.radius = radius;
        }
    }

    public static final class Pylon {
        int coal;
        int crystal;
        /** Columns the pylon kept clean; they are retried when it shuts down. */
        final LongArrayList skipped = new LongArrayList();
    }

    Mode mode = Mode.PAUSED;
    boolean hive;
    boolean motherBuilt;
    boolean showerDone;
    /** True after world cleansing (Orbital Beacon finale), suppresses and purges mod monsters. */
    boolean purified;
    /** True if the Orbital Beacon fired while the Mother Core chunk was unloaded. */
    boolean pendingCoreRemoval;
    /** Empty until the first player finishes a path: "cleaner" or "carrier". */
    String finale = "";
    String finaleWinner = "";
    int shower;
    /** Ticks left of a fast spread after sleeping. */
    int surge;
    double front;
    long origin;
    long impactTime = -1;
    long lastWaveDay;
    int journalCount;
    /** Chunks already converted by the world-wide spread. */
    final LongOpenHashSet done = new LongOpenHashSet();
    final LongOpenHashSet journalRegions = new LongOpenHashSet();
    final LongArrayList spires = new LongArrayList();
    /** Bio-Grid positions blocking local blight spread. */
    final LongOpenHashSet bioGrids = new LongOpenHashSet();
    /** Centers of infected villages (for inhabitant conversion and tracking). */
    final LongOpenHashSet infectedVillages = new LongOpenHashSet();
    /** Quantized keys of villages already evaluated for natural infection. */
    final LongOpenHashSet checkedVillages = new LongOpenHashSet();
    int speed = 10;
    int maxRadius = 96;
    /** Time of day when the calm phase began, or -1 if it has not started. */
    long calmStart = -1;
    boolean meteorFallen;
    /** Core of the last crater, or Long.MIN_VALUE if there is none. */
    long crater = Long.MIN_VALUE;
    final List<Focus> foci = new ArrayList<>();
    /** Fuelled pylons by block position. */
    final Long2ObjectLinkedOpenHashMap<Pylon> pylons = new Long2ObjectLinkedOpenHashMap<>();
    /** Columns skipped because their chunk was not loaded, grouped by chunk. */
    final Long2ObjectLinkedOpenHashMap<LongArrayList> waiting = new Long2ObjectLinkedOpenHashMap<>();
    /** Original block states, grouped by chunk, then by block position. */
    final Long2ObjectLinkedOpenHashMap<Long2ObjectLinkedOpenHashMap<BlockState>> journal = new Long2ObjectLinkedOpenHashMap<>();

    public static InfectionState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(InfectionState::fromNbt, InfectionState::new, ID);
    }

    public Mode mode() {
        return mode;
    }

    public boolean meteorFallen() {
        return meteorFallen;
    }

    public long calmStart() {
        return calmStart;
    }

    public boolean showerDone() {
        return showerDone;
    }

    public boolean hive() {
        return hive;
    }

    public boolean purified() {
        return purified;
    }

    public String finale() {
        return finale;
    }

    public String finaleWinner() {
        return finaleWinner;
    }

    public boolean recordFinale(String path, String winner) {
        if (!finale.isEmpty()) {
            return false;
        }
        finale = path;
        finaleWinner = winner;
        markDirty();
        return true;
    }

    public int front() {
        return (int) front;
    }

    public int speed() {
        return speed;
    }

    public int fociCount() {
        return foci.size();
    }

    public int journalSize() {
        int size = journalCount;
        for (Long2ObjectLinkedOpenHashMap<BlockState> chunk : journal.values()) {
            size += chunk.size();
        }
        return size;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt) {
        nbt.putString("mode", mode.name());
        nbt.putInt("speed", speed);
        nbt.putInt("maxRadius", maxRadius);
        nbt.putLong("calmStart", calmStart);
        nbt.putBoolean("meteorFallen", meteorFallen);
        nbt.putLong("crater", crater);
        nbt.putBoolean("hive", hive);
        nbt.putBoolean("ichor1", true);
        nbt.putBoolean("motherBuilt", motherBuilt);
        nbt.putBoolean("showerDone", showerDone);
        nbt.putBoolean("purified", purified);
        nbt.putBoolean("pendingCoreRemoval", pendingCoreRemoval);
        nbt.putString("finale", finale);
        nbt.putString("finaleWinner", finaleWinner);
        nbt.putInt("shower", shower);
        nbt.putInt("surge", surge);
        nbt.putDouble("front", front);
        nbt.putLong("origin", origin);
        nbt.putLong("impactTime", impactTime);
        nbt.putLong("lastWaveDay", lastWaveDay);
        nbt.putInt("journalCount", journalCount);
        nbt.putLongArray("done", done.toLongArray());
        nbt.putLongArray("journalRegions", journalRegions.toLongArray());
        nbt.putLongArray("spires", spires.toLongArray());
        nbt.putLongArray("bioGrids", bioGrids.toLongArray());
        nbt.putLongArray("infectedVillages", infectedVillages.toLongArray());
        nbt.putLongArray("checkedVillages", checkedVillages.toLongArray());

        NbtList fociList = new NbtList();
        for (Focus focus : foci) {
            NbtCompound tag = new NbtCompound();
            tag.putInt("x", focus.x);
            tag.putInt("z", focus.z);
            tag.putInt("cursor", focus.cursor);
            tag.putInt("radius", focus.radius);
            fociList.add(tag);
        }
        nbt.put("foci", fociList);

        NbtList waitingList = new NbtList();
        for (var entry : waiting.long2ObjectEntrySet()) {
            NbtCompound tag = new NbtCompound();
            tag.putLong("chunk", entry.getLongKey());
            tag.putLongArray("columns", entry.getValue().toLongArray());
            waitingList.add(tag);
        }
        nbt.put("waiting", waitingList);

        Map<BlockState, Integer> palette = new LinkedHashMap<>();
        NbtList chunks = new NbtList();
        for (var chunkEntry : journal.long2ObjectEntrySet()) {
            long[] positions = new long[chunkEntry.getValue().size()];
            int[] states = new int[positions.length];
            int i = 0;
            for (var entry : chunkEntry.getValue().long2ObjectEntrySet()) {
                positions[i] = entry.getLongKey();
                states[i] = palette.computeIfAbsent(entry.getValue(), state -> palette.size());
                i++;
            }
            NbtCompound tag = new NbtCompound();
            tag.putLong("chunk", chunkEntry.getLongKey());
            tag.putLongArray("positions", positions);
            tag.putIntArray("states", states);
            chunks.add(tag);
        }
        NbtList paletteList = new NbtList();
        for (BlockState state : palette.keySet()) {
            paletteList.add(NbtHelper.fromBlockState(state));
        }
        nbt.put("palette", paletteList);
        nbt.put("journal", chunks);
        NbtList pylonList = new NbtList();
        for (var entry : pylons.long2ObjectEntrySet()) {
            NbtCompound tag = new NbtCompound();
            tag.putLong("pos", entry.getLongKey());
            tag.putInt("coal", entry.getValue().coal);
            tag.putInt("crystal", entry.getValue().crystal);
            tag.putLongArray("skipped", entry.getValue().skipped.toLongArray());
            pylonList.add(tag);
        }
        nbt.put("pylons", pylonList);
        return nbt;
    }

    private static InfectionState fromNbt(NbtCompound nbt) {
        InfectionState state = new InfectionState();
        state.mode = Mode.valueOf(nbt.getString("mode"));
        state.speed = nbt.getInt("speed");
        state.maxRadius = nbt.getInt("maxRadius");
        // Saves made before version 0.3.0 have no calm timer.
        state.calmStart = nbt.contains("calmStart") ? nbt.getLong("calmStart") : -1;
        state.meteorFallen = nbt.getBoolean("meteorFallen");
        state.crater = nbt.contains("crater") ? nbt.getLong("crater") : Long.MIN_VALUE;

        state.hive = nbt.getBoolean("hive");
        state.motherBuilt = nbt.getBoolean("motherBuilt");
        state.showerDone = nbt.getBoolean("showerDone");
        state.purified = nbt.getBoolean("purified");
        state.pendingCoreRemoval = nbt.getBoolean("pendingCoreRemoval");
        state.finale = nbt.getString("finale");
        state.finaleWinner = nbt.getString("finaleWinner");
        state.shower = nbt.getInt("shower");
        state.surge = nbt.getInt("surge");
        state.front = nbt.getDouble("front");
        state.origin = nbt.getLong("origin");
        state.impactTime = nbt.contains("impactTime") ? nbt.getLong("impactTime") : -1;
        state.lastWaveDay = nbt.getLong("lastWaveDay");
        state.journalCount = nbt.getInt("journalCount");
        // Chunks finished before every block could be infected are walked once more.
        if (nbt.getBoolean("ichor1")) {
            for (long chunk : nbt.getLongArray("done")) {
                state.done.add(chunk);
            }
        }
        for (long region : nbt.getLongArray("journalRegions")) {
            state.journalRegions.add(region);
        }
        for (long spire : nbt.getLongArray("spires")) {
            state.spires.add(spire);
        }
        for (long grid : nbt.getLongArray("bioGrids")) {
            state.bioGrids.add(grid);
        }
        for (long vPos : nbt.getLongArray("infectedVillages")) {
            state.infectedVillages.add(vPos);
        }
        for (long vKey : nbt.getLongArray("checkedVillages")) {
            state.checkedVillages.add(vKey);
        }

        NbtList fociList = nbt.getList("foci", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < fociList.size(); i++) {
            NbtCompound tag = fociList.getCompound(i);
            state.foci.add(new Focus(tag.getInt("x"), tag.getInt("z"), tag.getInt("cursor"),
                    tag.contains("radius") ? tag.getInt("radius") : state.maxRadius));
        }

        NbtList waitingList = nbt.getList("waiting", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < waitingList.size(); i++) {
            NbtCompound tag = waitingList.getCompound(i);
            state.waiting.put(tag.getLong("chunk"), new LongArrayList(tag.getLongArray("columns")));
        }

        List<BlockState> palette = new ArrayList<>();
        NbtList paletteList = nbt.getList("palette", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < paletteList.size(); i++) {
            palette.add(NbtHelper.toBlockState(Registries.BLOCK.getReadOnlyWrapper(), paletteList.getCompound(i)));
        }

        NbtList chunks = nbt.getList("journal", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < chunks.size(); i++) {
            NbtCompound tag = chunks.getCompound(i);
            long[] positions = tag.getLongArray("positions");
            int[] states = tag.getIntArray("states");
            Long2ObjectLinkedOpenHashMap<BlockState> chunk = new Long2ObjectLinkedOpenHashMap<>();
            for (int j = 0; j < positions.length; j++) {
                chunk.put(positions[j], palette.get(states[j]));
            }
            state.journal.put(tag.getLong("chunk"), chunk);
        }
        NbtList pylonList = nbt.getList("pylons", NbtElement.COMPOUND_TYPE);
        for (int i = 0; i < pylonList.size(); i++) {
            NbtCompound tag = pylonList.getCompound(i);
            Pylon pylon = new Pylon();
            pylon.coal = tag.getInt("coal");
            pylon.crystal = tag.getInt("crystal");
            for (long column : tag.getLongArray("skipped")) {
                pylon.skipped.add(column);
            }
            state.pylons.put(tag.getLong("pos"), pylon);
        }
        return state;
    }
}
