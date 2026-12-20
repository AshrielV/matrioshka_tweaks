package matrioshka.tweaks.attributes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import matrioshka.tweaks.MatrioshkaTweaks;
import matrioshka.tweaks.TweaksConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Some mod in the pack keeps giving pigs and Alex's Mobs blue jays a new copy of the same attribute
 * modifier and never takes the old ones off, so their saved data grows without end. Vanilla reads a
 * modifier list in time that grows with the square of its length, so one such mob can stall a chunk
 * load for a second or more (a Dec 19 spark report put 70% of the slow ticks there).
 *
 * <p>Before vanilla reads a mob's saved attributes, this looks at each attribute's modifier list. One
 * longer than {@code attributeTrim.threshold} keeps only the first copy of each modifier that is the
 * same in name, operation and amount (only the UUID differs), and the log names the mob, where it is
 * and the most repeated modifier names, which points to the mod that adds them. Lists at or under the
 * threshold, and distinct modifiers, are left exactly as they were.
 */
public final class AttributeTrim {
    private static final int MAX_WARNINGS = 100;
    private static int warnings;

    private AttributeTrim() {}

    /** Called from the head of LivingEntity.readAdditionalSaveData; edits the tag in place. */
    public static void trim(LivingEntity entity, CompoundTag tag) {
        if (!enabled() || !tag.contains("Attributes", Tag.TAG_LIST)) {
            return;
        }
        int threshold = threshold();
        ListTag attributes = tag.getList("Attributes", Tag.TAG_COMPOUND);
        for (int i = 0; i < attributes.size(); i++) {
            CompoundTag attribute = attributes.getCompound(i);
            if (!attribute.contains("Modifiers", Tag.TAG_LIST)) {
                continue;
            }
            ListTag modifiers = attribute.getList("Modifiers", Tag.TAG_COMPOUND);
            if (modifiers.size() <= threshold) {
                continue;
            }
            Set<String> seen = new HashSet<>();
            Map<String, Integer> nameCounts = new HashMap<>();
            ListTag kept = new ListTag();
            for (int j = 0; j < modifiers.size(); j++) {
                CompoundTag modifier = modifiers.getCompound(j);
                String name = modifier.getString("Name");
                nameCounts.merge(name, 1, Integer::sum);
                String key = name + '\u0000' + modifier.getInt("Operation") + '\u0000' + modifier.getDouble("Amount");
                if (seen.add(key)) {
                    kept.add(modifier);
                }
            }
            int before = modifiers.size();
            if (kept.size() < before) {
                attribute.put("Modifiers", kept);
            }
            warn(entity, attribute.getString("Name"), before, kept.size(), nameCounts);
        }
    }

    private static void warn(LivingEntity entity, String attribute, int before, int after, Map<String, Integer> nameCounts) {
        if (warnings > MAX_WARNINGS) {
            return;
        }
        if (warnings++ == MAX_WARNINGS) {
            MatrioshkaTweaks.LOGGER.warn("Attribute trim: more than {} mobs with long modifier lists this run; not logging the rest", MAX_WARNINGS);
            return;
        }
        List<Map.Entry<String, Integer>> top = nameCounts.entrySet().stream()
            .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
            .limit(3)
            .collect(Collectors.toList());
        String names = top.stream()
            .map(e -> "\"" + e.getKey() + "\" x" + e.getValue())
            .collect(Collectors.joining(", "));
        String dimension = entity.level() == null ? "?" : entity.level().dimension().location().toString();
        MatrioshkaTweaks.LOGGER.warn(
            "Attribute trim: {} {} at {} {} {} in {} had {} {} modifiers, kept {}; most repeated names: {}",
            EntityType.getKey(entity.getType()), entity.getStringUUID(),
            (int) Math.floor(entity.getX()), (int) Math.floor(entity.getY()), (int) Math.floor(entity.getZ()),
            dimension, before, attribute, after, names);
    }

    private static boolean enabled() {
        try {
            return TweaksConfig.ATTRIBUTE_TRIM_ENABLED.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    private static int threshold() {
        try {
            return TweaksConfig.ATTRIBUTE_TRIM_THRESHOLD.get();
        } catch (IllegalStateException e) {
            return 100;
        }
    }
}
