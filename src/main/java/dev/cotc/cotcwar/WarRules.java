package dev.cotc.cotcwar;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.cotc.cotcwar.compat.Claims;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** The rules, in one place: who may hurt whom, which claims an explosion may break into, nukes. */
public final class WarRules {
    private WarRules() {
    }

    public static long now() {
        return System.currentTimeMillis();
    }

    /** The team that claimed this block, or null (wilderness). FTB Chunks is a required dependency. */
    @Nullable
    public static UUID claimTeam(Level level, BlockPos pos) {
        return Claims.claimTeam(level, pos);
    }

    /** Server-team claims (spawn, events): no PvP, war or not. */
    public static boolean protectedZone(Level level, BlockPos pos) {
        UUID t = claimTeam(level, pos);
        return t != null && Teams.isServerTeam(t);
    }

    public enum Verdict { ALLOWED, SAME_TEAM, NOT_AT_WAR, PROTECTED_ZONE, PERSONAL_TRUCE, RESPAWN_SHIELD }

    /**
     * May the player {@code attacker} (or something of theirs) hurt the player {@code victim} (or something of theirs)?
     * The positions are where each stands (a pet's position for a pet).
     */
    public static Verdict pvp(MinecraftServer server, Level level, UUID attacker, BlockPos attackerPos, UUID victim, BlockPos victimPos) {
        return pvp(server, level, attacker, attackerPos, victim, victimPos, false);
    }

    /**
     * {@code applyShield}: also honour the victim's respawn shield. Only for a real hit on a player (not a pet of theirs); the
     * 6-argument form leaves it out because {@code canHarmPlayer} is asked in both directions (a shielded player's own
     * attack goes through {@code victim.canHarmPlayer(attacker)} too), so the damage gate does the shield.
     */
    public static Verdict pvp(MinecraftServer server, Level level, UUID attacker, BlockPos attackerPos, UUID victim, BlockPos victimPos,
                              boolean applyShield) {
        if (attacker.equals(victim) || !WarConfig.PVP_ONLY_IN_WAR.get()) {
            return Verdict.ALLOWED;
        }
        UUID a = Teams.idOfPlayer(attacker);
        UUID v = Teams.idOfPlayer(victim);
        if (a == null || v == null) {
            return Verdict.ALLOWED; // FTB Teams not ready: don't get in the way
        }
        if (a.equals(v)) {
            return WarConfig.FRIENDLY_FIRE.get() ? Verdict.ALLOWED : Verdict.SAME_TEAM;
        }
        if (protectedZone(level, victimPos) || protectedZone(level, attackerPos)) {
            return Verdict.PROTECTED_ZONE;
        }
        long now = now();
        java.util.List<WarData.War> wars = WarData.get(server).activeWarsBetween(attacker, a, victim, v, now);
        if (wars.isEmpty()) {
            return Verdict.NOT_AT_WAR;
        }
        String key = WarData.pairKey(attacker, victim);
        boolean truced = true;
        for (WarData.War w : wars) {
            truced &= w.personalTruces.contains(key);
        }
        if (truced) {
            return Verdict.PERSONAL_TRUCE;
        }
        if (applyShield && RespawnShield.active(victim)) {
            return Verdict.RESPAWN_SHIELD;
        }
        return Verdict.ALLOWED;
    }

    private static final UUID MACHINE = new UUID(0L, 0L);

    /**
     * May a machine standing in {@code machineTeam}'s claim (a sentry turret, a deployer: it hits through a fake player
     * while its block ticks) hurt the player {@code victim} (or their pet)? Only while that team is at war with the
     * victim's side, never its own team (unless friendly fire), never in or from a server-team zone.
     */
    public static boolean machineMayHurt(MinecraftServer server, Level level, UUID machineTeam, UUID victim, BlockPos victimPos) {
        UUID v = Teams.idOfPlayer(victim);
        if (v == null) {
            return true; // FTB Teams not ready
        }
        if (machineTeam.equals(v)) {
            return WarConfig.FRIENDLY_FIRE.get();
        }
        if (Teams.isServerTeam(machineTeam) || protectedZone(level, victimPos)) {
            return false;
        }
        return WarData.get(server).playersAtWar(MACHINE, machineTeam, victim, v, now());
    }

    /**
     * Is this player shielded from things nobody can be blamed for (ownerless cannon shells, machines, TNT minecarts)?
     * Everyone is, except while their side is in a running war.
     */
    public static boolean shieldedFromOwnerless(MinecraftServer server, UUID player) {
        if (!WarConfig.PROTECT_FROM_OWNERLESS.get()) {
            return false;
        }
        UUID team = Teams.idOfPlayer(player);
        return !WarData.get(server).playerInActiveWar(player, team, now());
    }

    /** Damage types that count as "a player's weapon or machine" when nobody can be traced: see the config. */
    public static boolean ownerlessKind(net.minecraft.world.damagesource.DamageSource src) {
        if (src.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION) || src.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)
                || src.is(net.minecraft.tags.DamageTypeTags.IS_LIGHTNING)) {
            return true;
        }
        String id = src.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("");
        int colon = id.indexOf(':');
        String ns = colon > 0 ? id.substring(0, colon) : "";
        for (String entry : WarConfig.OWNERLESS_DAMAGE.get()) {
            String e = entry.trim();
            if (e.equals(id) || (e.endsWith(":*") && e.substring(0, e.length() - 2).equals(ns))) {
                return true;
            }
        }
        return false;
    }

    /**
     * May an explosion break this block of a claim that FTB Chunks keeps explosion-proof? {@code sourcePlayer} is the
     * player behind the explosion, or null if it can't be traced (a cannon shell).
     */
    public static boolean raidAllowed(MinecraftServer server, UUID claimTeam, @Nullable UUID sourcePlayer) {
        if (!WarConfig.RAIDS.get() || Teams.isServerTeam(claimTeam)) {
            return false;
        }
        if (WarConfig.RAIDS_NEED_DEFENDER_ONLINE.get() && !Teams.anyoneOnline(claimTeam)) {
            return false;
        }
        WarData data = WarData.get(server);
        long now = now();
        if (sourcePlayer == null) {
            return WarConfig.UNKNOWN_EXPLOSIONS_RAID.get() && data.activeWarFor(claimTeam, now);
        }
        UUID attackerTeam = Teams.idOfPlayer(sourcePlayer);
        return attackerTeam != null && data.atWar(attackerTeam, claimTeam, now);
    }

    /**
     * A Create: Defensive nuke {@code nuke} wants to change a block in {@code claimTeam}'s claim. One nuke per war (by
     * default) may: the first nuke to touch the claims of a team at war is counted against that war and may finish its
     * crater; any later one is stopped at the claim border like before.
     */
    public static boolean nukeAllowed(MinecraftServer server, UUID claimTeam, @Nullable UUID nuke) {
        int perWar = WarConfig.NUKES_PER_WAR.get();
        if (nuke == null || perWar <= 0 || Teams.isServerTeam(claimTeam)) {
            return false;
        }
        if (WarConfig.RAIDS_NEED_DEFENDER_ONLINE.get() && !Teams.anyoneOnline(claimTeam)) {
            return false;
        }
        WarData data = WarData.get(server);
        long now = now();
        for (WarData.War w : data.warsOf(claimTeam)) {
            if (!w.active(now)) {
                continue;
            }
            if (w.nukes.contains(nuke)) {
                return true;
            }
            if (w.nukesUsed < perWar) {
                w.nukesUsed++;
                w.nukes.add(nuke);
                data.setDirty();
                WarEvents.broadcast(server, net.minecraft.network.chat.Component.translatable("cotcwar.nuke_hit",
                                Teams.name(claimTeam, w.nameOf(claimTeam)), w.nukesUsed, perWar)
                        .withStyle(net.minecraft.ChatFormatting.RED));
                return true;
            }
        }
        return false;
    }
}
