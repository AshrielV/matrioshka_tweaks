package matrioshka.tweaks.collapse;

import java.util.Collection;
import java.util.HashMap;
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

    public static final class Record {
        public final ResourceLocation dimension;
        public long firstEntry = NEVER;
        public long lastPaid = NEVER;
        public boolean collapsed;
        public GlobalPos anchor;
        /** Whether an anchor was paying at the last check; not saved. */
        boolean wasAnchored;
        /** Whether the 30-second warning went out for the current deadline; not saved. */
        boolean crumbleSent;

        Record(ResourceLocation dimension) {
            this.dimension = dimension;
        }

        public boolean started() {
            return firstEntry != NEVER;
        }

        /** Game time at which the world collapses unless it is paid for again. */
        public long deadline(long delayTicks, long graceTicks) {
            long deadline = firstEntry + delayTicks;
            if (lastPaid != NEVER) {
                deadline = Math.max(deadline, lastPaid + graceTicks);
            }
            return deadline;
        }

        void reset() {
            firstEntry = NEVER;
            lastPaid = NEVER;
            collapsed = false;
            anchor = null;
            wasAnchored = false;
            crumbleSent = false;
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
            if (r.anchor != null) {
                e.putString("anchorDim", r.anchor.dimension().location().toString());
                e.putLong("anchorPos", r.anchor.pos().asLong());
            }
            list.add(e);
        }
        tag.put("records", list);
        return tag;
    }

    public static CollapseData load(CompoundTag tag) {
        CollapseData data = new CollapseData();
        for (Record r : readRecords(tag)) {
            data.records.put(r.dimension, r);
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
