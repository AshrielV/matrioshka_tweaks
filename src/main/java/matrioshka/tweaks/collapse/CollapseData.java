package matrioshka.tweaks.collapse;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Per-world collapse records, kept on the overworld so the timer runs while the world itself
 * has no players or loaded chunks. Times are overworld game time.
 */
public final class CollapseData extends SavedData {
    public static final String NAME = "matrioshka_tweaks_collapse";
    public static final long NEVER = -1L;

    private final Map<ResourceLocation, Record> records = new HashMap<>();
    /**
     * Stabilizer blocks (Ultimate Stone) seen next to portals, each with the worlds of the portals
     * in its range when last checked. Checked every second while loaded; a stone in an unloaded
     * chunk keeps what it had.
     */
    private final Map<GlobalPos, Set<ResourceLocation>> stabilizers = new LinkedHashMap<>();

    public static final class Record {
        public final ResourceLocation dimension;
        public long firstEntry = NEVER;
        /** Game time of the last second an anchor paid for in full. */
        public long lastPaid = NEVER;
        public boolean collapsed;
        public GlobalPos anchor;
        /** Ticks left before collapse, as of {@link #leftAt}. */
        long left;
        /** Game time {@link #left} was last brought up to date; NEVER for a record saved before 1.0.3. */
        long leftAt = NEVER;
        /** Whether an anchor was paying at the last check; not saved. */
        boolean wasAnchored;
        /** Whether the 30-second warning went out and the time left hasn't climbed back above it; not saved. */
        boolean crumbleSent;
        /** Game time of the last "unstable" message sent because the anchor stopped; not saved. */
        long lastUnstableMessage = NEVER;

        Record(ResourceLocation dimension) {
            this.dimension = dimension;
        }

        public boolean started() {
            return firstEntry != NEVER;
        }

        /**
         * Ticks left before collapse at {@code now}: the saved time left, counted down since it was
         * last updated, or counted up to {@code maxTicks} if the world is anchored.
         */
        public long timeLeft(long now, boolean anchored, long maxTicks) {
            long elapsed = Math.max(0, now - leftAt);
            return anchored ? Math.min(maxTicks, left + elapsed) : left - elapsed;
        }

        void advance(long now, boolean anchored, long maxTicks) {
            left = timeLeft(now, anchored, maxTicks);
            leftAt = now;
        }

        void reset() {
            firstEntry = NEVER;
            lastPaid = NEVER;
            collapsed = false;
            anchor = null;
            left = 0;
            leftAt = NEVER;
            wasAnchored = false;
            crumbleSent = false;
            lastUnstableMessage = NEVER;
        }
    }

    public static CollapseData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(CollapseData::load, CollapseData::new, NAME);
    }

    public static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    public Record get(ResourceLocation dimension) {
        return records.get(dimension);
    }

    public Record getOrCreate(ResourceLocation dimension) {
        return records.computeIfAbsent(dimension, Record::new);
    }

    public Collection<Record> all() {
        return records.values();
    }

    public void remove(ResourceLocation dimension) {
        if (records.remove(dimension) != null) {
            setDirty();
        }
    }

    public void resetRecord(Record record) {
        record.reset();
        setDirty();
    }

    public void recordPayment(ResourceLocation dimension, long now) {
        getOrCreate(dimension).lastPaid = now;
        setDirty();
    }

    public Map<GlobalPos, Set<ResourceLocation>> stabilizers() {
        return stabilizers;
    }

    /** Records a stone and the worlds of the portals now in its range. */
    public void setStabilizer(GlobalPos pos, Set<ResourceLocation> worlds) {
        Set<ResourceLocation> old = stabilizers.put(pos, new HashSet<>(worlds));
        if (!worlds.equals(old)) {
            setDirty();
        }
    }

    /** True while a stabilizer block that is still there has a portal to this world in range. */
    public boolean isStable(ResourceLocation dimension) {
        for (Set<ResourceLocation> worlds : stabilizers.values()) {
            if (worlds.contains(dimension)) {
                return true;
            }
        }
        return false;
    }

    public void setAnchor(Record record, GlobalPos anchor) {
        record.anchor = anchor;
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Record r : records.values()) {
            CompoundTag e = new CompoundTag();
            e.putString("dim", r.dimension.toString());
            e.putLong("first", r.firstEntry);
            e.putLong("paid", r.lastPaid);
            e.putBoolean("collapsed", r.collapsed);
            e.putLong("left", r.left);
            e.putLong("leftAt", r.leftAt);
            if (r.anchor != null) {
                e.putString("anchorDim", r.anchor.dimension().location().toString());
                e.putLong("anchorPos", r.anchor.pos().asLong());
            }
            list.add(e);
        }
        tag.put("records", list);
        ListTag stones = new ListTag();
        for (Map.Entry<GlobalPos, Set<ResourceLocation>> s : stabilizers.entrySet()) {
            CompoundTag e = new CompoundTag();
            e.putString("dim", s.getKey().dimension().location().toString());
            e.putLong("pos", s.getKey().pos().asLong());
            ListTag worlds = new ListTag();
            for (ResourceLocation w : s.getValue()) {
                worlds.add(net.minecraft.nbt.StringTag.valueOf(w.toString()));
            }
            e.put("worlds", worlds);
            stones.add(e);
        }
        tag.put("stabilizers", stones);
        return tag;
    }

    public static CollapseData load(CompoundTag tag) {
        CollapseData data = new CollapseData();
        for (Record r : readRecords(tag)) {
            data.records.put(r.dimension, r);
        }
        ListTag stones = tag.getList("stabilizers", Tag.TAG_COMPOUND);
        for (int i = 0; i < stones.size(); i++) {
            CompoundTag e = stones.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(e.getString("dim"));
            if (dim == null) {
                continue;
            }
            Set<ResourceLocation> worlds = new HashSet<>();
            ListTag list = e.getList("worlds", Tag.TAG_STRING);
            for (int j = 0; j < list.size(); j++) {
                ResourceLocation w = ResourceLocation.tryParse(list.getString(j));
                if (w != null) {
                    worlds.add(w);
                }
            }
            data.stabilizers.put(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(e.getLong("pos"))), worlds);
        }
        return data;
    }

    /** Reads records from a saved tag; also used before worlds load, for region-file deletion. */
    static Collection<Record> readRecords(CompoundTag tag) {
        Map<ResourceLocation, Record> out = new HashMap<>();
        ListTag list = tag.getList("records", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            ResourceLocation dim = ResourceLocation.tryParse(e.getString("dim"));
            if (dim == null) {
                continue;
            }
            Record r = new Record(dim);
            r.firstEntry = e.getLong("first");
            r.lastPaid = e.contains("paid") ? e.getLong("paid") : NEVER;
            r.collapsed = e.getBoolean("collapsed");
            if (e.contains("leftAt")) {
                r.left = e.getLong("left");
                r.leftAt = e.getLong("leftAt");
            }
            // After a restart, an anchor that doesn't come back counts as lost, so players are told.
            r.wasAnchored = r.lastPaid != NEVER;
            if (e.contains("anchorDim")) {
                ResourceLocation anchorDim = ResourceLocation.tryParse(e.getString("anchorDim"));
                if (anchorDim != null) {
                    r.anchor = GlobalPos.of(ResourceKey.create(Registries.DIMENSION, anchorDim),
                        BlockPos.of(e.getLong("anchorPos")));
                }
            }
            out.put(dim, r);
        }
        return out.values();
    }
}
