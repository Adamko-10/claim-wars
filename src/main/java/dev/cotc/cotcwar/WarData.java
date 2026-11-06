package dev.cotc.cotcwar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Everything the war system remembers, saved with the overworld ({@code data/cotcwar.dat}): each team's status, the
 * wars (declared and running), and truces. Times are real-world epoch milliseconds, so a war keeps counting while the
 * server is off.
 */
public final class WarData extends SavedData {
    public enum Status { PEACEFUL, OPEN }

    public static final class TeamState {
        public Status status = Status.PEACEFUL;
        public long openSince;
        public long lastWarEnded;
    }

    public static final class War {
        public UUID id = UUID.randomUUID();
        public UUID attacker;
        public UUID defender;
        public String attackerName = "";
        public String defenderName = "";
        public long declaredAt;
        public long startsAt;
        public long endsAt;
        @Nullable
        public UUID peaceOfferFrom;
        public int nukesUsed;
        public List<UUID> nukes = new ArrayList<>();
        public boolean startAnnounced;
        /** Everyone who was in each team at any point of the war: leaving the team (or disbanding it) doesn't get you out. */
        public final java.util.Set<UUID> attackerMembers = new java.util.HashSet<>();
        public final java.util.Set<UUID> defenderMembers = new java.util.HashSet<>();
        /** Pairs of players ('lower|higher' UUIDs, see pairKey) who agreed to stop fighting each other for the rest of this war. */
        public final java.util.Set<String> personalTruces = new java.util.HashSet<>();

        /** Is this player on the attacking side (in the team now, or was during this war)? */
        public boolean onAttackerSide(UUID player, @Nullable UUID team) {
            return attacker.equals(team) || attackerMembers.contains(player);
        }

        public boolean onDefenderSide(UUID player, @Nullable UUID team) {
            return defender.equals(team) || defenderMembers.contains(player);
        }

        public boolean involvesPlayer(UUID player, @Nullable UUID team) {
            return onAttackerSide(player, team) || onDefenderSide(player, team);
        }

        public boolean involves(UUID team) {
            return attacker.equals(team) || defender.equals(team);
        }

        public UUID other(UUID team) {
            return attacker.equals(team) ? defender : attacker;
        }

        public boolean active(long now) {
            return now >= startsAt && now < endsAt;
        }

        public String nameOf(UUID team) {
            return attacker.equals(team) ? attackerName : defenderName;
        }
    }

    public final Map<UUID, TeamState> teams = new HashMap<>();
    public final List<War> wars = new ArrayList<>();
    /** "lowerUUID|higherUUID" -> truce end. */
    public final Map<String, Long> truces = new HashMap<>();
    /** Aeronautics ship (Sable sub-level id) -> the team whose claim it was assembled in. See {@link MachineRules}. */
    public final Map<UUID, UUID> shipHomes = new HashMap<>();

    public static WarData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(WarData::new, WarData::load, null), "cotcwar");
    }

    public TeamState state(UUID team) {
        return teams.computeIfAbsent(team, t -> new TeamState());
    }

    public Status status(UUID team) {
        TeamState s = teams.get(team);
        return s == null ? Status.PEACEFUL : s.status;
    }

    @Nullable
    public War between(UUID a, UUID b) {
        for (War w : wars) {
            if (w.involves(a) && w.involves(b)) {
                return w;
            }
        }
        return null;
    }

    public boolean atWar(UUID a, UUID b, long now) {
        War w = between(a, b);
        return w != null && w.active(now);
    }

    public List<War> warsOf(UUID team) {
        List<War> out = new ArrayList<>();
        for (War w : wars) {
            if (w.involves(team)) {
                out.add(w);
            }
        }
        return out;
    }

    public boolean activeWarFor(UUID team, long now) {
        for (War w : wars) {
            if (w.involves(team) && w.active(now)) {
                return true;
            }
        }
        return false;
    }

    /** Are these two players (in these teams) on opposite sides of a running war? */
    public boolean playersAtWar(UUID a, @Nullable UUID teamA, UUID b, @Nullable UUID teamB, long now) {
        for (War w : wars) {
            if (w.active(now) && ((w.onAttackerSide(a, teamA) && w.onDefenderSide(b, teamB))
                    || (w.onDefenderSide(a, teamA) && w.onAttackerSide(b, teamB)))) {
                return true;
            }
        }
        return false;
    }

    /** Is this player (in this team) in a running war? */
    public boolean playerInActiveWar(UUID player, @Nullable UUID team, long now) {
        for (War w : wars) {
            if (w.active(now) && w.involvesPlayer(player, team)) {
                return true;
            }
        }
        return false;
    }

    /** Running wars in which these two players are on opposite sides. */
    public List<War> activeWarsBetween(UUID a, @Nullable UUID teamA, UUID b, @Nullable UUID teamB, long now) {
        List<War> out = new ArrayList<>();
        for (War w : wars) {
            if (w.active(now) && ((w.onAttackerSide(a, teamA) && w.onDefenderSide(b, teamB))
                    || (w.onDefenderSide(a, teamA) && w.onAttackerSide(b, teamB)))) {
                out.add(w);
            }
        }
        return out;
    }

    public static String pairKey(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    public long truceUntil(UUID a, UUID b) {
        Long t = truces.get(pairKey(a, b));
        return t == null ? 0L : t;
    }

    // ---- saving ----

    public static WarData load(CompoundTag tag, HolderLookup.Provider registries) {
        WarData d = new WarData();
        CompoundTag teams = tag.getCompound("teams");
        for (String key : teams.getAllKeys()) {
            CompoundTag t = teams.getCompound(key);
            TeamState s = new TeamState();
            try {
                s.status = Status.valueOf(t.getString("status"));
            } catch (IllegalArgumentException e) {
                s.status = Status.PEACEFUL;
            }
            s.openSince = t.getLong("open_since");
            s.lastWarEnded = t.getLong("last_war_ended");
            d.teams.put(UUID.fromString(key), s);
        }
        for (Tag raw : tag.getList("wars", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            War w = new War();
            w.id = t.getUUID("id");
            w.attacker = t.getUUID("attacker");
            w.defender = t.getUUID("defender");
            w.attackerName = t.getString("attacker_name");
            w.defenderName = t.getString("defender_name");
            w.declaredAt = t.getLong("declared_at");
            w.startsAt = t.getLong("starts_at");
            w.endsAt = t.getLong("ends_at");
            w.peaceOfferFrom = t.hasUUID("peace_offer_from") ? t.getUUID("peace_offer_from") : null;
            w.nukesUsed = t.getInt("nukes_used");
            for (Tag n : t.getList("nukes", Tag.TAG_INT_ARRAY)) {
                w.nukes.add(net.minecraft.nbt.NbtUtils.loadUUID(n));
            }
            w.startAnnounced = t.getBoolean("start_announced");
            for (Tag n : t.getList("attacker_members", Tag.TAG_INT_ARRAY)) {
                w.attackerMembers.add(net.minecraft.nbt.NbtUtils.loadUUID(n));
            }
            for (Tag n : t.getList("defender_members", Tag.TAG_INT_ARRAY)) {
                w.defenderMembers.add(net.minecraft.nbt.NbtUtils.loadUUID(n));
            }
            for (Tag n : t.getList("personal_truces", Tag.TAG_STRING)) {
                w.personalTruces.add(n.getAsString());
            }
            d.wars.add(w);
        }
        CompoundTag truces = tag.getCompound("truces");
        for (String key : truces.getAllKeys()) {
            d.truces.put(key, truces.getLong(key));
        }
        CompoundTag ships = tag.getCompound("ship_homes");
        for (String key : ships.getAllKeys()) {
            try {
                d.shipHomes.put(UUID.fromString(key), ships.getUUID(key));
            } catch (IllegalArgumentException e) {
                // skip a broken entry
            }
        }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag teamsTag = new CompoundTag();
        teams.forEach((id, s) -> {
            CompoundTag t = new CompoundTag();
            t.putString("status", s.status.name());
            t.putLong("open_since", s.openSince);
            t.putLong("last_war_ended", s.lastWarEnded);
            teamsTag.put(id.toString(), t);
        });
        tag.put("teams", teamsTag);
        ListTag list = new ListTag();
        for (War w : wars) {
            CompoundTag t = new CompoundTag();
            t.putUUID("id", w.id);
            t.putUUID("attacker", w.attacker);
            t.putUUID("defender", w.defender);
            t.putString("attacker_name", w.attackerName);
            t.putString("defender_name", w.defenderName);
            t.putLong("declared_at", w.declaredAt);
            t.putLong("starts_at", w.startsAt);
            t.putLong("ends_at", w.endsAt);
            if (w.peaceOfferFrom != null) {
                t.putUUID("peace_offer_from", w.peaceOfferFrom);
            }
            t.putInt("nukes_used", w.nukesUsed);
            ListTag nukes = new ListTag();
            for (UUID n : w.nukes) {
                nukes.add(net.minecraft.nbt.NbtUtils.createUUID(n));
            }
            t.put("nukes", nukes);
            t.putBoolean("start_announced", w.startAnnounced);
            ListTag am = new ListTag();
            w.attackerMembers.forEach(u -> am.add(net.minecraft.nbt.NbtUtils.createUUID(u)));
            t.put("attacker_members", am);
            ListTag dm = new ListTag();
            w.defenderMembers.forEach(u -> dm.add(net.minecraft.nbt.NbtUtils.createUUID(u)));
            t.put("defender_members", dm);
            ListTag pt = new ListTag();
            w.personalTruces.forEach(k -> pt.add(net.minecraft.nbt.StringTag.valueOf(k)));
            t.put("personal_truces", pt);
            list.add(t);
        }
        tag.put("wars", list);
        CompoundTag trucesTag = new CompoundTag();
        truces.forEach(trucesTag::putLong);
        tag.put("truces", trucesTag);
        CompoundTag ships = new CompoundTag();
        shipHomes.forEach((ship, team) -> ships.putUUID(ship.toString(), team));
        tag.put("ship_homes", ships);
        return tag;
    }
}
