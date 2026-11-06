package dev.cotc.cotcwar;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.network.chat.Component;

/** FTB Teams: a player's team (their party, or their own one-person team), names, ranks, who is online. */
public final class Teams {
    private Teams() {
    }

    static boolean ready() {
        return FTBTeamsAPI.api().isManagerLoaded();
    }

    @Nullable
    public static Team ofPlayer(@Nullable UUID player) {
        if (player == null || !ready()) {
            return null;
        }
        return FTBTeamsAPI.api().getManager().getTeamForPlayerID(player).orElse(null);
    }

    @Nullable
    public static UUID idOfPlayer(@Nullable UUID player) {
        Team t = ofPlayer(player);
        return t == null ? null : t.getId();
    }

    @Nullable
    public static Team byId(@Nullable UUID id) {
        if (id == null || !ready()) {
            return null;
        }
        return FTBTeamsAPI.api().getManager().getTeamByID(id).orElse(null);
    }

    public static Optional<Team> byName(String name) {
        if (!ready()) {
            return Optional.empty();
        }
        Optional<Team> t = FTBTeamsAPI.api().getManager().getTeamByName(name);
        if (t.isPresent()) {
            return t;
        }
        Team prefix = null;
        for (Team team : FTBTeamsAPI.api().getManager().getTeams()) {
            if (!team.isValid()) {
                continue;
            }
            String shortName = team.getShortName();
            if (shortName.equalsIgnoreCase(name) || team.getName().getString().equalsIgnoreCase(name)) {
                return Optional.of(team);
            }
            int hash = shortName.indexOf('#');
            if (hash > 0 && shortName.substring(0, hash).equalsIgnoreCase(name)) {
                prefix = team;
            }
        }
        return Optional.ofNullable(prefix);
    }

    /** Names to suggest for a team argument: display names (quoted when they need it), no server teams. */
    public static List<String> names() {
        List<String> out = new ArrayList<>();
        if (ready()) {
            for (Team t : FTBTeamsAPI.api().getManager().getTeams()) {
                if (!t.isServerTeam() && t.isValid()) {
                    out.add(arg(t));
                }
            }
        }
        return out;
    }

    /** How to type this team in a command: its display name, quoted if it has spaces or symbols. */
    public static String arg(Team t) {
        String n = t.getName().getString();
        return n.chars().allMatch(c -> com.mojang.brigadier.StringReader.isAllowedInUnquotedString((char) c)) ? n : "\"" + n + "\"";
    }

    public static Component name(@Nullable UUID team, String fallback) {
        Team t = byId(team);
        return t == null ? Component.literal(fallback) : t.getColoredName();
    }

    public static String plainName(@Nullable UUID team, String fallback) {
        Team t = byId(team);
        return t == null ? fallback : t.getName().getString();
    }

    public static boolean isServerTeam(@Nullable UUID team) {
        Team t = byId(team);
        return t != null && t.isServerTeam();
    }

    public static boolean anyoneOnline(@Nullable UUID team) {
        Team t = byId(team);
        return t != null && !t.getOnlineMembers().isEmpty();
    }

    /** Officers and the owner of a party; the player themself for a one-person team. */
    public static boolean canLead(Team team, UUID player) {
        return team.getRankForPlayer(player).isOfficerOrBetter();
    }
}
