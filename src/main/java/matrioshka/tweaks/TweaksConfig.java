package matrioshka.tweaks;

import java.util.List;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

/** Server config: world/serverconfig/matrioshka_tweaks-server.toml. */
public final class TweaksConfig {
    public static final ForgeConfigSpec SPEC;

    public static final ForgeConfigSpec.BooleanValue COLLAPSE_ENABLED;
    public static final ForgeConfigSpec.IntValue COLLAPSE_DELAY_TICKS;
    public static final ForgeConfigSpec.IntValue CRUMBLE_WARNING_SECONDS;
    public static final ForgeConfigSpec.ConfigValue<String> DIMENSION_PATTERN;
    public static final ForgeConfigSpec.BooleanValue DELETE_REGION_FILES;
    public static final ForgeConfigSpec.BooleanValue RAMP_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue PERMANENT_COLLAPSE;

    public static final ForgeConfigSpec.BooleanValue KEY_ON_EVERY_OPEN;

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> STABILIZER_BLOCKS;
    public static final ForgeConfigSpec.IntValue STABILIZER_RADIUS;

    public static final ForgeConfigSpec.IntValue ANCHOR_COST_PER_TICK;
    public static final ForgeConfigSpec.IntValue BIND_RADIUS;
    public static final ForgeConfigSpec.IntValue CHUNK_RADIUS;

    public static final ForgeConfigSpec.DoubleValue FUSION_FUEL_MULTIPLIER;

    public static final ForgeConfigSpec.BooleanValue SPILL_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> SPILL_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue SPILL_ITEMS_PER_SPEED;
    public static final ForgeConfigSpec.DoubleValue SPILL_MAX_PER_SECOND;
    public static final ForgeConfigSpec.ConfigValue<String> SPILL_SPEED_REFERENCE;
    public static final ForgeConfigSpec.DoubleValue SPILL_DRILL_SPEED_PER_RPM;
    public static final ForgeConfigSpec.IntValue SPILL_ITEM_LIFESPAN_SECONDS;
    public static final ForgeConfigSpec.DoubleValue SPILL_LAUNCH_SPEED;

    public static final ForgeConfigSpec.BooleanValue PIPE_GAS_ENABLED;
    public static final ForgeConfigSpec.IntValue PIPE_GAS_MB_PER_BLOCK;
    public static final ForgeConfigSpec.DoubleValue PIPE_GAS_MAX_BLOCKS_PER_SECOND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PIPE_GAS_FLUIDS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> PIPE_GAS_SPLIT_FLUIDS;
    public static final ForgeConfigSpec.DoubleValue PIPE_GAS_SPLIT_RATE;

    public static final ForgeConfigSpec.BooleanValue GAS_JARS_ENABLED;
    public static final ForgeConfigSpec.IntValue GAS_JARS_UNITS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> GAS_JARS;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> GAS_JAR_ENTITIES;

    public static final ForgeConfigSpec.BooleanValue FAUCET_GAS_ENABLED;
    public static final ForgeConfigSpec.IntValue FAUCET_GAS_UNITS_PER_BUCKET;

    public static final ForgeConfigSpec.BooleanValue SPOUT_AIR_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> SPOUT_AIR_FLUID;
    public static final ForgeConfigSpec.IntValue SPOUT_AIR_MB;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> SPOUT_AIR_ITEMS;

    public static final ForgeConfigSpec.BooleanValue ATTRIBUTE_TRIM_ENABLED;
    public static final ForgeConfigSpec.IntValue ATTRIBUTE_TRIM_THRESHOLD;

    /** Ticks in one payment window: the anchor's buffer holds this many ticks of FE and empties every window. */
    public static final int ANCHOR_WINDOW_TICKS = 20;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();

        b.push("collapse");
        COLLAPSE_ENABLED = b.comment("Turns the collapse timer on or off.")
            .define("enabled", true);
        COLLAPSE_DELAY_TICKS = b.comment("Server ticks a world has left when it is first entered (6000 = 5 minutes), and the most it can have. The timer counts down while no anchor holds the world and back up, to this cap, while one does. The clock is the overworld's game time, so it pauses while the server is off.")
            .defineInRange("collapseDelayTicks", 6000, 20, Integer.MAX_VALUE);
        CRUMBLE_WARNING_SECONDS = b.comment("Seconds before collapse at which players inside get the second warning.")
            .defineInRange("crumbleWarningSeconds", 30, 1, 3600);
        DIMENSION_PATTERN = b.comment("Regex over the full dimension id. Only matching worlds collapse.")
            .define("dimensionPattern", "infinity:generated_.*", o -> o instanceof String s && isValidRegex(s));
        DELETE_REGION_FILES = b.comment("Also delete a collapsed world's region folder on the next start, before worlds load. Off keeps the Reset Charge's behaviour: a portal to the same id brings the old chunks back.")
            .define("deleteRegionFiles", false);
        RAMP_DAMAGE = b.comment("Make the Reset Charge's damage double with every hit that lands, from 10 seconds after it starts (20 seconds after the erase), so armor can't outlast it. Applies to every Reset Charge, not only timed collapses.")
            .define("rampDamage", true);
        PERMANENT_COLLAPSE = b.comment("A collapsed world can never be opened again: not by an anchor, not by throwing the same book (or any book, key or page that names the same world) into a portal, and not by a portal key. Its record is kept for good, and a collapsed world that comes back anyway (for example through /warp) is erased again as soon as it loads or a player enters it. A Reset Charge used by hand on a world that has been entered counts as a collapse too. Off restores the old behaviour, where the same book brings a fresh copy of the world back after a restart.")
            .define("permanent", true);
        b.pop();

        b.push("portal");
        KEY_ON_EVERY_OPEN = b.comment("Every time an Infinite Dimensions portal to a collapsible world is given a book, or is closed and opened again, it needs a new portal key (Infinite Dimensions' portalKey, the pack's Unleashed Dimensional Pearl) to open. Without this, a book naming a world that already exists opens the portal at once, and a closed portal to a world that exists opens by itself when something walks in or a key touches it, without using the key.")
            .define("keyOnEveryOpen", true);
        b.pop();

        b.push("stabilizer");
        STABILIZER_BLOCKS = b.comment("Blocks that, placed within stabilizer.radius blocks of an Infinite Dimensions portal, keep that portal's world stable while they stay, with no anchor: its collapse timer counts as anchored. Once the block is gone or the portal is out of range, the world follows the normal anchor rules again, unless another stabilizer or a paying anchor still holds it. Right-clicking one with an empty hand lists the worlds it keeps stable. Empty turns this off.")
            .defineListAllowEmpty("blocks", List.of("matrioshka:ultimate_block"), o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        STABILIZER_RADIUS = b.comment("How far from a stabilizer block, in blocks, it finds portals (a cube, like the anchor's bindRadius).")
            .defineInRange("radius", 5, 1, 16);
        b.pop();

        b.push("anchor");
        ANCHOR_COST_PER_TICK = b.comment("FE per tick the anchor needs to hold its world. Its buffer holds 20 times this and empties every second, so only a steady feed of this rate fills it; a full buffer at the end of a second holds the world for that second.")
            .defineInRange("fePerTick", 100_000, 1, Integer.MAX_VALUE / ANCHOR_WINDOW_TICKS);
        BIND_RADIUS = b.comment("How far from the core, in blocks, it looks for a portal to bind to.")
            .defineInRange("bindRadius", 5, 1, 16);
        CHUNK_RADIUS = b.comment("Chunks force-loaded around a bound core (1 = 3x3). Generators feeding it must sit inside this area.")
            .defineInRange("chunkRadius", 1, 0, 4);
        b.pop();

        b.push("overdrive");
        FUSION_FUEL_MULTIPLIER = b.comment("Share of Create: Overdrive's own fuel use that a Fusion Reactor burns (0.12 = 12%). Its power output doesn't change. Takes effect without a restart.")
            .defineInRange("fusionFuelMultiplier", 0.12, 0.001, 10.0);
        b.pop();

        b.push("spill");
        SPILL_ENABLED = b.comment("Unbreakable spill blocks (Ultimate Stone) fling random items from Randomium's loot pool, with its blacklist, while a player or a Create Mechanical Drill mines them. Off without Randomium.")
            .define("enabled", true);
        SPILL_BLOCKS = b.comment("Block ids that spill. They stay unbreakable.")
            .defineListAllowEmpty("blocks", List.of("matrioshka:ultimate_block"), o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        SPILL_ITEMS_PER_SPEED = b.comment("Items per second for each point of mining speed. Mining speed is a player's dig speed against the speedReferenceBlock (1 by hand, 8 for a plain diamond pickaxe, about 35 for netherite with Efficiency V, more with Haste), or drillSpeedPerRpm times a drill's RPM. 0.5 gives 0.5 items a second by hand, 4 with a diamond pickaxe and about 17 with netherite and Efficiency V.")
            .defineInRange("itemsPerSecondPerSpeed", 0.5, 0.0, 100.0);
        SPILL_MAX_PER_SECOND = b.comment("Most items a second from one player or one drill, to keep item entities in check.")
            .defineInRange("maxItemsPerSecond", 60.0, 0.0, 1000.0);
        SPILL_SPEED_REFERENCE = b.comment("A player's mining speed is measured as if this block were being mined, so pickaxe tier, Efficiency, Haste, Mining Fatigue, water and being off the ground all count (Ultimate Stone itself takes no tool).")
            .define("speedReferenceBlock", "minecraft:deepslate", o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        SPILL_DRILL_SPEED_PER_RPM = b.comment("Mining speed of a Create Mechanical Drill per RPM. 0.03 matches the speed at which the drill breaks ordinary blocks: 256 RPM is about a diamond pickaxe (7.7).")
            .defineInRange("drillSpeedPerRpm", 0.03, 0.0, 10.0);
        SPILL_ITEM_LIFESPAN_SECONDS = b.comment("Seconds a spilled item lies on the ground before it despawns. 0 keeps vanilla's 300.")
            .defineInRange("itemLifespanSeconds", 60, 0, 3600);
        SPILL_LAUNCH_SPEED = b.comment("How hard items are flung out of the face, in blocks per tick (they also get a little spread and lift).")
            .defineInRange("launchSpeed", 0.3, 0.0, 2.0);
        b.pop();

        b.push("pipeGas");
        PIPE_GAS_ENABLED = b.comment("Liquid gas leaving an open Create pipe end becomes the matching gas instead of vanishing. Off, or without Create, open pipes delete it as Create normally does.")
            .define("enabled", true);
        PIPE_GAS_MB_PER_BLOCK = b.comment("mB of liquid gas that make one gas block (16 matches the pack's 1000 mB = 64 gas recipes).")
            .defineInRange("mbPerGasBlock", 16, 1, 1000);
        PIPE_GAS_MAX_BLOCKS_PER_SECOND = b.comment("Most gas blocks one open pipe end releases a second. The open end only takes that much liquid (this times mbPerGasBlock mB a second), so a faster pump backs up instead of deleting the rest. A pump at 256 RPM pushes 2560 mB a second, 160 blocks' worth.")
            .defineInRange("maxGasBlocksPerSecond", 10.0, 0.0, 1000.0);
        PIPE_GAS_FLUIDS = b.comment("fluid=gas block pairs. A fluid not listed spills as Create normally does.")
            .defineListAllowEmpty("fluids", List.of(
                "matrioshka:carbon=adpother:carbon",
                "matrioshka:carbonmonoxide=adpother:carbonmonoxide",
                "matrioshka:hydrogen=adpother:hydrogen",
                "matrioshka:methane=adpother:methane",
                "matrioshka:nitrogen=adpother:nitrogen",
                "matrioshka:oxygen=adpother:oxygen",
                "matrioshka:ozone=adpother:ozone",
                "matrioshka:sulfur=adpother:sulfur"),
                o -> o instanceof String s && s.contains("="));
        PIPE_GAS_SPLIT_FLUIDS = b.comment("fluid=gas+gas pairs for a liquid that is a mix of gases. It comes out of an open pipe end as equal amounts of each gas, mbPerGasBlock mB per gas block as for other fluids (1000 mB of methohydrogen, mixed from 500 mB each of methane and hydrogen, gives 31 or 32 blocks of each). A fluid listed in fluids is released as that one gas instead.")
            .defineListAllowEmpty("splitFluids", List.of(
                "matrioshka:methohydrogen=adpother:methane+adpother:hydrogen"),
                o -> o instanceof String s && s.contains("="));
        PIPE_GAS_SPLIT_RATE = b.comment("A split fluid's open end releases this share of maxGasBlocksPerSecond (0.5: 5 gas blocks a second, 80 mB a second, at the default 10), and takes only that much liquid.")
            .defineInRange("splitRateMultiplier", 0.5, 0.0, 10.0);
        b.pop();

        b.push("gasJars");
        GAS_JARS_ENABLED = b.comment("A filled gas jar thrown like a Supplementaries brick (or fired from a dispenser) bursts where it breaks into a ball of its Adpother gas, packed at the gas's highest density. Gas that finds no open air nearby drops as gas items there.")
            .define("enabled", true);
        GAS_JARS_UNITS = b.comment("Gas in one jar, in gas units (one light gas block, one gas item). 64 matches the pack's jar recipes.")
            .defineInRange("unitsPerJar", 64, 1, 4096);
        GAS_JARS = b.comment("jar item=gas block pairs. A jar listed neither here nor in entityJars breaks like a brick and releases nothing.")
            .defineListAllowEmpty("jars", List.of(
                "matrioshka:carbon_jar=adpother:carbon",
                "matrioshka:carbon_monoxide_jar=adpother:carbonmonoxide",
                "matrioshka:hydrogen_jar=adpother:hydrogen",
                "matrioshka:methane_jar=adpother:methane",
                "matrioshka:nitrogen_jar=adpother:nitrogen",
                "matrioshka:oxygen_jar=adpother:oxygen",
                "matrioshka:ozone_jar=adpother:ozone",
                "matrioshka:soul_ozone_jar=adpother:ozone",
                "matrioshka:sulphur_jar=adpother:sulfur"),
                o -> o instanceof String s && s.contains("="));
        GAS_JAR_ENTITIES = b.comment("jar item=entity pairs: a jar of a gas with no Adpother gas releases one of that entity where it breaks instead.")
            .defineListAllowEmpty("entityJars", List.of(
                "enlightened_end:helium_jar=enlightened_end:disturbed_helium_gas",
                "enlightened_end:xenon_jar=enlightened_end:disturbed_xenon_gas"),
                o -> o instanceof String s && s.contains("="));
        b.pop();

        b.push("faucetGas");
        FAUCET_GAS_ENABLED = b.comment("An open Supplementaries faucet on a tank of a liquid gas listed in pipeGas.fluids releases that gas below itself on every pour, as much gas as the liquid it takes. A tank or other fluid container right below the faucet is filled with the liquid instead, as Supplementaries normally does.")
            .define("enabled", true);
        FAUCET_GAS_UNITS_PER_BUCKET = b.comment("Gas units released per 1000 mB poured. 64 matches the pack's 1000 mB = 64 gas recipes (16 per 250 mB pour).")
            .defineInRange("gasUnitsPerBucket", 64, 1, 4096);
        b.pop();

        b.push("spoutAirFill");
        SPOUT_AIR_ENABLED = b.comment("A Create spout fills a listed jetpack's air to its full capacity (Capacity enchantment included) from one pour of the fluid below.")
            .define("enabled", true);
        SPOUT_AIR_FLUID = b.comment("The fluid that fills the air.")
            .define("fluid", "matrioshka:oxygen");
        SPOUT_AIR_MB = b.comment("mB the spout uses for one fill, however empty the jetpack is.")
            .defineInRange("mb", 1000, 1, 64000);
        SPOUT_AIR_ITEMS = b.comment("Items the spout fills this way. They must keep their air the way Create backtanks do (an Air tag).")
            .defineListAllowEmpty("items", List.of("create_jetpack:jetpack", "create_jetpack:netherite_jetpack"),
                o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        b.pop();

        b.push("attributeTrim");
        ATTRIBUTE_TRIM_ENABLED = b.comment("When a mob loads, an attribute with more modifiers than the threshold keeps only one copy of each modifier with the same name, operation and amount, and the log names the mob, where it is and the most repeated modifier names.")
            .define("enabled", true);
        ATTRIBUTE_TRIM_THRESHOLD = b.comment("Modifiers one attribute may have before it is trimmed and logged. Lists at or under this are left alone.")
            .defineInRange("threshold", 100, 1, 1_000_000);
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
