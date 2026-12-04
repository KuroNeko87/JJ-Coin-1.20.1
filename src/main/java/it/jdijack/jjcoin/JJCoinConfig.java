package it.jdijack.jjcoin;

import java.util.function.Supplier;
import net.minecraftforge.common.ForgeConfigSpec;

/**
 * Server config (world/serverconfig/jjcoin-server.toml, synced to clients). Raiding is off by default, so coffers
 * stay fully protected unless a server opts in. Mob coin drops are data-driven instead (see the README).
 */
public final class JJCoinConfig {
    public static final ForgeConfigSpec SPEC;

    private static final ForgeConfigSpec.BooleanValue RAIDING;
    private static final ForgeConfigSpec.DoubleValue BREAK_TIME_MULTIPLIER;
    private static final ForgeConfigSpec.IntValue LOOT_PERCENT;
    private static final ForgeConfigSpec.BooleanValue RAIDERS_CAN_OPEN;
    private static final ForgeConfigSpec.BooleanValue EXPLOSIONS;
    private static final ForgeConfigSpec.BooleanValue NOTIFY_OWNER;
    private static final ForgeConfigSpec.IntValue PURSE_LOCK_SECONDS;

    private static final ForgeConfigSpec.BooleanValue AUTOMATION_INSERT;

    private static final ForgeConfigSpec.BooleanValue PURSE_ENABLED;
    private static final ForgeConfigSpec.BooleanValue PURSE_CROSS_DIMENSION;
    private static final ForgeConfigSpec.IntValue PURSE_MAX_DISTANCE;
    private static final ForgeConfigSpec.IntValue PURSE_COOLDOWN_SECONDS;

    private static final ForgeConfigSpec.BooleanValue TEAMS;
    private static final ForgeConfigSpec.BooleanValue FTB_TEAMS;
    private static final ForgeConfigSpec.BooleanValue OPEN_PAC;
    private static final ForgeConfigSpec.BooleanValue VANILLA_TEAMS;

    private static final ForgeConfigSpec.IntValue BALANCE_OTHERS_PERMISSION;
    private static final ForgeConfigSpec.IntValue REMOVE_PERMISSION;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();

        builder.push("coffer");
        AUTOMATION_INSERT = builder
                .comment("Let hoppers, pipes and other automation put coins into coffers (never take them out).")
                .define("automation_insert", true);
        builder.pop();

        builder.comment("The coin purse opens your own coffer from a distance.").push("coin_purse");
        PURSE_ENABLED = builder
                .comment("Allow the coin purse at all. Off: it does nothing (the item and its recipe stay).")
                .define("enabled", true);
        PURSE_CROSS_DIMENSION = builder
                .comment("Allow opening a coffer that is in another dimension.")
                .define("cross_dimension", true);
        PURSE_MAX_DISTANCE = builder
                .comment("Maximum distance in blocks to the coffer (same dimension). 0 = unlimited.",
                        "An open purse screen closes when you go farther.")
                .defineInRange("max_distance", 0, 0, 1_000_000);
        PURSE_COOLDOWN_SECONDS = builder
                .comment("Cooldown between uses, in seconds. 0 = none.")
                .defineInRange("cooldown_seconds", 0, 0, 3600);
        builder.pop();

        builder.comment("Teammates of a coffer's owner can open it (not break it), are never treated as raiders,",
                "and get raid alerts. Team mods are optional; each is used only if installed.").push("teams");
        TEAMS = builder
                .comment("Let teammates use each other's coffers.")
                .define("enabled", true);
        FTB_TEAMS = builder.comment("Use FTB Teams teams.").define("ftb_teams", true);
        OPEN_PAC = builder.comment("Use Open Parties and Claims parties.").define("open_parties_and_claims", true);
        VANILLA_TEAMS = builder
                .comment("Use vanilla scoreboard teams (/team). Off by default: many servers use them for other things.")
                .define("vanilla_teams", false);
        builder.pop();

        builder.comment("Permission levels: 0 = everyone, 2 = operators (cheats), 4 = server owner.").push("commands");
        BALANCE_OTHERS_PERMISSION = builder
                .comment("Level needed for /coin balance <player> (another player's balance). 1.12.2 allowed everyone (0).",
                        "Changes apply to players when they next log in.")
                .defineInRange("balance_others_permission", 2, 0, 4);
        REMOVE_PERMISSION = builder
                .comment("Level needed for /coin coffer remove <player>.")
                .defineInRange("coffer_remove_permission", 2, 0, 4);
        builder.pop();

        builder.comment("Raiding: lets other players break into coffers (for PvP servers). Off by default.").push("raiding");
        RAIDING = builder
                .comment("Allow other players to break coffers they do not own. The coffer drops its coins.")
                .define("enabled", false);
        BREAK_TIME_MULTIPLIER = builder
                .comment("How many times longer a raider takes to break a coffer than its owner does.")
                .defineInRange("break_time_multiplier", 5.0, 1.0, 100.0);
        LOOT_PERCENT = builder
                .comment("Percentage of the coffer's value that drops when it is raided (broken by another player or blown up).",
                        "The rest is lost. Coins drop as the fewest coins worth that amount.")
                .defineInRange("loot_percent", 100, 0, 100);
        RAIDERS_CAN_OPEN = builder
                .comment("Also let other players open coffers and take coins directly, without breaking them.")
                .define("raiders_can_open", false);
        EXPLOSIONS = builder
                .comment("Let explosions (TNT, creepers...) destroy coffers. Mobs like the Wither still can't.",
                        "Off: coffers stay explosion-proof.")
                .define("explosions", false);
        NOTIFY_OWNER = builder
                .comment("Tell the owner (if online) when someone breaks into, opens or blows up their coffer.")
                .define("notify_owner", true);
        PURSE_LOCK_SECONDS = builder
                .comment("While someone is breaking into or looting a coffer, and for this many seconds after, its owner",
                        "cannot use a coin purse on it (an open purse screen closes), so they can't empty it from afar.",
                        "0 = no lock.")
                .defineInRange("purse_lock_seconds", 30, 0, 3600);
        builder.pop();
        SPEC = builder.build();
    }

    private JJCoinConfig() {
    }

    public static boolean raiding() {
        return get(RAIDING::get, false);
    }

    public static double breakTimeMultiplier() {
        return get(BREAK_TIME_MULTIPLIER::get, 5.0);
    }

    public static int lootPercent() {
        return get(LOOT_PERCENT::get, 100);
    }

    public static boolean raidersCanOpen() {
        return raiding() && get(RAIDERS_CAN_OPEN::get, false);
    }

    public static boolean explosions() {
        return raiding() && get(EXPLOSIONS::get, false);
    }

    public static boolean notifyOwner() {
        return get(NOTIFY_OWNER::get, true);
    }

    public static int purseLockSeconds() {
        return raiding() ? get(PURSE_LOCK_SECONDS::get, 30) : 0;
    }

    public static boolean automationInsert() {
        return get(AUTOMATION_INSERT::get, true);
    }

    public static boolean purseEnabled() {
        return get(PURSE_ENABLED::get, true);
    }

    public static boolean purseCrossDimension() {
        return get(PURSE_CROSS_DIMENSION::get, true);
    }

    public static int purseMaxDistance() {
        return get(PURSE_MAX_DISTANCE::get, 0);
    }

    public static int purseCooldownSeconds() {
        return get(PURSE_COOLDOWN_SECONDS::get, 0);
    }

    public static boolean teamsEnabled() {
        return get(TEAMS::get, true);
    }

    public static boolean ftbTeams() {
        return get(FTB_TEAMS::get, true);
    }

    public static boolean openPartiesAndClaims() {
        return get(OPEN_PAC::get, true);
    }

    public static boolean vanillaTeams() {
        return get(VANILLA_TEAMS::get, false);
    }

    public static int balanceOthersPermission() {
        return get(BALANCE_OTHERS_PERMISSION::get, 2);
    }

    public static int removePermission() {
        return get(REMOVE_PERMISSION::get, 2);
    }

    /** Server configs only load with a world; before that (main menu, early client) use the default. */
    private static <T> T get(Supplier<T> value, T fallback) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return fallback;
        }
    }
}
