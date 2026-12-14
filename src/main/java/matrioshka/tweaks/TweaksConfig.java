package matrioshka.tweaks;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

/** Server config: world/serverconfig/matrioshka_tweaks-server.toml. */
public final class TweaksConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue COLLAPSE_ENABLED;
    public static final ForgeConfigSpec.IntValue COLLAPSE_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue ANCHOR_GRACE_TICKS;
    public static final ForgeConfigSpec.IntValue CRUMBLE_WARNING_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<String> DIMENSION_PATTERN;
    public static final ForgeConfigSpec.BooleanValue DELETE_REGION_FILES;
    public static final ForgeConfigSpec.BooleanValue RAMP_DAMAGE;

    public static final ForgeConfigSpec.IntValue ANCHOR_COST_PER_TICK;
    public static final ForgeConfigSpec.IntValue ANCHOR_BUFFER;
    public static final ForgeConfigSpec.IntValue BIND_RADIUS;
    public static final ForgeConfigSpec.IntValue CHUNK_RADIUS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("collapse");
        COLLAPSE_ENABLED = b.comment("Turns the collapse timer on or off.")
            .define("enabled", true);
        COLLAPSE_DELAY_TICKS = b.comment("Server ticks after a world's first entry before it collapses (6000 = 5 minutes). The clock is the overworld's game time, so it pauses while the server is off.")
            .defineInRange("collapseDelayTicks", 6000, 20, Integer.MAX_VALUE);
        ANCHOR_GRACE_TICKS = b.comment("Ticks a world survives after its anchor stops paying. The world becomes unstable then, and players inside are told when it collapses (6000 = 5 minutes).")
            .defineInRange("anchorGraceTicks", 6000, 1, Integer.MAX_VALUE);
        CRUMBLE_WARNING_SECONDS = b.comment("Seconds before collapse at which players inside get the second warning.")
            .defineInRange("crumbleWarningSeconds", 30, 1, 3600);
        DIMENSION_PATTERN = b.comment("Regex over the full dimension id. Only matching worlds collapse.")
            .define("dimensionPattern", "infinity:generated_.*", o -> o instanceof String s && isValidRegex(s));
        DELETE_REGION_FILES = b.comment("Also delete a collapsed world's region folder on the next start, before worlds load. Off keeps the Reset Charge's behaviour: a portal to the same id brings the old chunks back.")
            .define("deleteRegionFiles", false);
        RAMP_DAMAGE = b.comment("Make the Reset Charge's damage double with every hit that lands, from 10 seconds after it starts (20 seconds after the erase), so armor can't outlast it. Applies to every Reset Charge, not only timed collapses.")
            .define("rampDamage", true);
        b.pop();

        b.push("anchor");
        ANCHOR_COST_PER_TICK = b.comment("FE the anchor must pay each tick to hold its world.")
            .defineInRange("costPerTick", 1_000_000, 1, Integer.MAX_VALUE);
        ANCHOR_BUFFER = b.comment("FE the anchor core can store. Keep it above costPerTick.")
            .defineInRange("bufferFE", 2_000_000, 1, Integer.MAX_VALUE);
        BIND_RADIUS = b.comment("How far from the core, in blocks, it looks for a portal to bind to.")
            .defineInRange("bindRadius", 5, 1, 16);
        CHUNK_RADIUS = b.comment("Chunks force-loaded around a bound core (1 = 3x3). Generators feeding it must sit inside this area.")
            .defineInRange("chunkRadius", 1, 0, 4);
        b.pop();

        SPEC = b.build();
    }

    private static String cachedSource;
    private static Pattern cachedPattern;

    private TweaksConfig() {}

    private static boolean isValidRegex(String s) {
        try {
            Pattern.compile(s);
            return true;
        } catch (PatternSyntaxException e) {
            return false;
        }
    }

    /** True if this dimension id is one the timer applies to. */
    public static boolean isCollapsible(ResourceLocation id) {
        String source = DIMENSION_PATTERN.get();
        if (!source.equals(cachedSource)) {
            cachedPattern = Pattern.compile(source);
            cachedSource = source;
        }
        return cachedPattern.matcher(id.toString()).matches();
    }
}
