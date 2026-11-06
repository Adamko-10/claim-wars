package dev.cotc.cotcwar;

import net.neoforged.neoforge.common.ModConfigSpec;

/** {@code cotcwar-common.toml}. The server's copy is the one that counts. */
public final class WarConfig {
    public static final ModConfigSpec SPEC;
    static final ModConfigSpec.BooleanValue PVP_ONLY_IN_WAR;
    static final ModConfigSpec.BooleanValue FRIENDLY_FIRE;
    static final ModConfigSpec.BooleanValue PROTECT_FROM_OWNERLESS;
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> OWNERLESS_DAMAGE;
    static final ModConfigSpec.IntValue PREP_MINUTES;
    static final ModConfigSpec.DoubleValue WAR_DAYS;
    static final ModConfigSpec.DoubleValue TRUCE_DAYS;
    static final ModConfigSpec.DoubleValue PEACEFUL_AFTER_HOURS;
    static final ModConfigSpec.BooleanValue RAIDS;
    static final ModConfigSpec.BooleanValue RAIDS_NEED_DEFENDER_ONLINE;
    static final ModConfigSpec.BooleanValue UNKNOWN_EXPLOSIONS_RAID;
    static final ModConfigSpec.IntValue NUKES_PER_WAR;
    static final ModConfigSpec.IntValue COMBAT_LOG_SECONDS;
    static final ModConfigSpec.IntValue NO_TELEPORT_SECONDS;
    static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> TELEPORT_COMMANDS;
    static final ModConfigSpec.BooleanValue SHOW_COMBAT_TIMER;
    static final ModConfigSpec.IntValue SHORT_TELEPORT_BLOCKS;
    static final ModConfigSpec.BooleanValue MACHINES_RESPECT_CLAIMS;
    static final ModConfigSpec.BooleanValue AUTOMATION_RESPECTS_CLAIMS;
    static final ModConfigSpec.BooleanValue CANNON_SHOTS_RESPECT_CLAIMS;
    public static final ModConfigSpec.BooleanValue DRONES_RESPECT_CLAIMS;
    public static final ModConfigSpec.BooleanValue DRONES_CARRY_PLAYERS;
    public static final ModConfigSpec.BooleanValue HACKING_RESPECTS_CLAIMS;
    static final ModConfigSpec.BooleanValue PERSONAL_TRUCES;
    static final ModConfigSpec.IntValue TRUCE_OFFER_SECONDS;
    static final ModConfigSpec.IntValue RESPAWN_PROTECTION_SECONDS;
    public static final ModConfigSpec.BooleanValue VORTEX_RESPECTS_CLAIMS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("pvp");
        PVP_ONLY_IN_WAR = b.comment(
                        "true = players (and their pets, tamed mobs, dragons, arrows, TNT...) can only hurt players of a team",
                        "they are at war with. false = this mod leaves PvP alone (wars still run, raids still work).")
                .define("only_in_war", true);
        FRIENDLY_FIRE = b.comment("Can members of the same team hurt each other?")
                .define("friendly_fire", false);
        PROTECT_FROM_OWNERLESS = b.comment(
                        "Explosions and projectiles that don't say who fired them (Create Big Cannons shells, dispensers...)",
                        "can't hurt a player whose team isn't at war. Mobs (creepers, skeletons...) still can.")
                .define("protect_from_ownerless_hits", true);
        OWNERLESS_DAMAGE = b.comment(
                        "Besides explosions, projectiles and lightning: damage types (\"mod:type\", or \"mod:*\" for all of a mod) that are",
                        "a player's machine or weapon. When they can't be traced to a player they can't hurt players (or their pets)",
                        "who aren't at war. Create's saws, drills, crushers, trains; Big Cannons; Create: Defensive's bullets, gas,",
                        "bleeding and radiation; Create: Propulsion.")
                .defineListAllowEmpty("ownerless_damage_types", java.util.List.of("create:*", "createbigcannons:*", "createdefensive:*",
                        "createpropulsion:*", "create_militarized:*"), () -> "create:*", o -> o instanceof String);
        b.pop();

        b.push("war");
        PREP_MINUTES = b.comment("Minutes between declaring a war and the fighting starting.")
                .defineInRange("prep_minutes", 60, 0, 10080);
        WAR_DAYS = b.comment("Real days a war lasts at most (it can end earlier: surrender or peace).")
                .defineInRange("max_days", 3.0, 0.01, 365.0);
        TRUCE_DAYS = b.comment("Real days after a war during which the same two teams can't declare war on each other.")
                .defineInRange("truce_days", 2.0, 0.0, 365.0);
        PEACEFUL_AFTER_HOURS = b.comment(
                        "An Open team can go back to Peaceful only when it is in no war and this many hours have passed since",
                        "it went Open or since its last war ended.")
                .defineInRange("peaceful_after_hours", 24.0, 0.0, 8760.0);
        PERSONAL_TRUCES = b.comment(
                        "Players on opposite sides of a war can make peace with each other one by one: /war truce <player> sends an",
                        "offer, the other player accepts or declines. A truce means those two players can't hurt each other (pets,",
                        "arrows, TNT... included) for the rest of that war; everyone else on both teams still fights. It is saved with",
                        "the war and gone when the war ends. false = the command is off.")
                .define("personal_truces", true);
        TRUCE_OFFER_SECONDS = b.comment("Seconds a /war truce offer stays open before it runs out. Default 120.")
                .defineInRange("truce_offer_seconds", 120, 30, 3600);
        b.pop();

        b.push("raids");
        RAIDS = b.comment(
                        "During a war, explosions can break blocks in the enemy's FTB Chunks claims (normally explosion-proof).",
                        "Hand-breaking and opening chests in their claims stay blocked.")
                .define("explosions_in_enemy_claims", true);
        RAIDS_NEED_DEFENDER_ONLINE = b.comment("...only while at least one member of the claim's team is online.")
                .define("need_defender_online", true);
        UNKNOWN_EXPLOSIONS_RAID = b.comment(
                        "Explosions that don't say who caused them (cannon shells) count as war explosions in the claims of a",
                        "team that is at war with anyone. false = only explosions traced to an enemy player count.")
                .define("unknown_source_counts", true);
        NUKES_PER_WAR = b.comment(
                        "Create: Defensive nukes: how many may hit the claims of a team at war, per war. Only has an effect when the",
                        "companion mod CoTC Tweaks (cotctweaks, 1.6.1+) is installed to keep nukes out of claims otherwise.",
                        "0 = claims are always safe from nukes.")
                .defineInRange("nukes_per_war", 1, 0, 100);
        b.pop();

        b.push("combat_log");
        RESPAWN_PROTECTION_SECONDS = b.comment(
                        "After you respawn while your team is in a running war, enemies (players, their pets, arrows, explosions,",
                        "effects, lightning, machines) can't hurt you for this many seconds, so you can't be spawn-killed. Mobs still",
                        "can. It ends early when you or your pets hurt an enemy. Logging out or dying ends it. 0 = off. Default 10.")
                .defineInRange("respawn_protection_seconds", 10, 0, 120);
        COMBAT_LOG_SECONDS = b.comment(
                        "Logging out within this many seconds of hitting or being hit by an enemy in a war kills you (your",
                        "things drop where you stood). 0 = off.")
                .defineInRange("seconds", 30, 0, 600);
        NO_TELEPORT_SECONDS = b.comment(
                        "For this many seconds after hitting or being hit by an enemy in a war, the teleport commands below and",
                        "waystones don't work (no /home out of a fight). Fighting mobs doesn't count. 0 = off.")
                .defineInRange("no_teleport_seconds", 30, 0, 600);
        TELEPORT_COMMANDS = b.comment("The commands (first word, no slash) that count as teleporting.")
                .defineListAllowEmpty("teleport_commands", java.util.List.of("home", "back", "spawn", "rtp", "tpa", "tpahere",
                        "tpaccept", "warp", "tpask", "tpaskhere"), () -> "home", o -> o instanceof String);
        SHOW_COMBAT_TIMER = b.comment(
                        "While you are tagged (a war hit within the longer of the two times above) an action-bar line counts the",
                        "seconds down: \"In combat - 23 s (no teleporting or logging out)\", then \"You're out of combat.\"",
                        "Server side only, once a second, only for tagged players.")
                .define("show_combat_timer", true);
        SHORT_TELEPORT_BLOCKS = b.comment(
                        "Teleport items from other mods are refused during the no-teleport time: Tombstone's tablets, grave key and",
                        "tickets, MineColonies scrolls, the Enderscape mirror, Blood Magic sigil and teleposer, Archaion teleporters,",
                        "FTB Essentials. Tombstone sends every teleport through one helper; as a safety net this lets a hop shorter",
                        "than this many blocks inside one dimension through (Dust of Frost throws you 8 blocks back, like an ender",
                        "pearl or chorus fruit would). The tablets, keys, scrolls, mirrors, sigils and pads are always refused.",
                        "0 = refuse every teleport.")
                .defineInRange("short_teleport_blocks", 16, 0, 256);
        b.pop();

        b.push("claims");
        MACHINES_RESPECT_CLAIMS = b.comment(
                        "FTB Chunks only stops players. With this on, machines can't break, harvest or place blocks in a claim",
                        "unless they stand in the same team's claim (or the claim's team made block editing public, or allied the",
                        "machine team's owner): Create drills, saws, rollers, harvesters, schematicannons and borehead bearings,",
                        "standing or moving. Contraptions and Aeronautics ships can't pick up blocks from such a claim, and a ship",
                        "counts as standing where it was assembled (assemble ships in your own claim). Needs FTB Chunks.")
                .define("machines_respect_claims", true);
        AUTOMATION_RESPECTS_CLAIMS = b.comment(
                        "Pipes, funnels, hoppers, arms, buses and other machines can't take from or put into containers in a claim",
                        "unless they stand in the same team's claim (or block interaction there is public / allied, like above).",
                        "So nobody can pipe the items out of your chest through the wall from the next chunk.")
                .define("automation_respects_claims", true);
        CANNON_SHOTS_RESPECT_CLAIMS = b.comment(
                        "Create Big Cannons shots (solid shot, AP, autocannon, shrapnel) and lava fluid shells can't break blocks or",
                        "start fires in a claim, except in a running war's raid (same rules as explosions above).")
                .define("cannon_shots_respect_claims", true);
        b.pop();

        b.push("pneumaticcraft");
        DRONES_RESPECT_CLAIMS = b.comment(
                        "Drones (and Programmable Controllers) work for their owner: in a claim they may only dig, place, harvest,",
                        "right-click, edit signs, drop entities, or take from / put into containers and tanks if their owner could",
                        "(team member, or ally / anyone when the claim's team set that to allies / public). They can't carry off",
                        "someone else's pet or an animal standing in a claim their owner can't use. Amadron drones work for the",
                        "buyer. A drone's attacks count as its owner's (war rules), and a drone is protected like its owner's pet.")
                .define("drones_respect_claims", true);
        DRONES_CARRY_PLAYERS = b.comment(
                        "Can a drone pick up and carry a player? Off: no drone taxis (flying) and no kidnapping.")
                .define("drones_carry_players", false);
        HACKING_RESPECTS_CLAIMS = b.comment(
                        "Pneumatic Helmet hacking follows FTB Chunks' claim rules (doors, levers, buttons, TNT, spawners, dispensers",
                        "... in someone else's claim can't be hacked, nor mobs standing in it), and nobody can hack someone else's pet.")
                .define("hacking_respects_claims", true);
        VORTEX_RESPECTS_CLAIMS = b.comment(
                        "The Vortex Cannon (breaks leaves, crops, torches, redstone, webs, snow) asks like a pickaxe would before",
                        "breaking anything, so it can't clear a claim.")
                .define("vortex_cannon_respects_claims", true);
        b.pop();
        SPEC = b.build();
    }

    private WarConfig() {
    }

    static long prepMillis() {
        return PREP_MINUTES.get() * 60_000L;
    }

    static long warMillis() {
        return (long) (WAR_DAYS.get() * 86_400_000L);
    }

    static long truceMillis() {
        return (long) (TRUCE_DAYS.get() * 86_400_000L);
    }

    static long peacefulAfterMillis() {
        return (long) (PEACEFUL_AFTER_HOURS.get() * 3_600_000L);
    }
}
