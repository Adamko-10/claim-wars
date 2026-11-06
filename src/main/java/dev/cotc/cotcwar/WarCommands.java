package dev.cotc.cotcwar;

import java.util.UUID;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.ftb.mods.ftbteams.api.Team;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /war}: status, list, open, peaceful, declare, surrender, peace, and {@code /war admin ...} for ops.
 * Team commands need an officer or the owner of the team (a one-person team's player is its owner).
 */
public final class WarCommands {
    private WarCommands() {
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("war")
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("list").executes(c -> list(c.getSource())))
                .then(Commands.literal("help").executes(c -> help(c.getSource())))
                .then(Commands.literal("open").executes(c -> open(c.getSource())))
                .then(Commands.literal("peaceful").executes(c -> peaceful(c.getSource())))
                .then(Commands.literal("declare").then(team("team").executes(c -> declare(c.getSource(), arg(c, "team")))))
                .then(Commands.literal("surrender").then(team("team").executes(c -> surrender(c.getSource(), arg(c, "team")))))
                .then(Commands.literal("peace").then(team("team").executes(c -> peace(c.getSource(), arg(c, "team")))))
                .then(Commands.literal("truce")
                        .then(Commands.literal("accept").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> truceAccept(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                        .then(Commands.literal("decline").then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> truceDecline(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                        .then(Commands.literal("list").executes(c -> truceList(c.getSource())))
                        .then(Commands.argument("player", EntityArgument.player())
                                .executes(c -> truceOffer(c.getSource(), EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("truces").then(Commands.literal("clear")
                                .then(Commands.argument("a", EntityArgument.player())
                                        .then(Commands.argument("b", EntityArgument.player())
                                                .executes(c -> adminTruceClear(c.getSource(), EntityArgument.getPlayer(c, "a"),
                                                        EntityArgument.getPlayer(c, "b")))))))
                        .then(Commands.literal("end").then(team("a").then(team("b").executes(c -> adminEnd(c.getSource(), arg(c, "a"), arg(c, "b"))))))
                        .then(Commands.literal("start").then(team("a").then(team("b").executes(c -> adminStart(c.getSource(), arg(c, "a"), arg(c, "b"))))))
                        .then(Commands.literal("open").then(team("team").executes(c -> adminSet(c.getSource(), arg(c, "team"), WarData.Status.OPEN))))
                        .then(Commands.literal("peaceful").then(team("team").executes(c -> adminSet(c.getSource(), arg(c, "team"), WarData.Status.PEACEFUL))))
                        .then(Commands.literal("clear").executes(c -> adminClear(c.getSource())))));
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, String> team(String name) {
        return Commands.argument(name, StringArgumentType.string())
                .suggests((c, b) -> SharedSuggestionProvider.suggest(Teams.names(), b));
    }

    private static String arg(CommandContext<CommandSourceStack> c, String name) {
        return StringArgumentType.getString(c, name);
    }

    private static CommandSyntaxException fail(String key, String fallback, Object... args) {
        return new SimpleCommandExceptionType(WarEvents.msg(key, fallback, args)).create();
    }

    private static Team myTeam(ServerPlayer p) throws CommandSyntaxException {
        Team t = Teams.ofPlayer(p.getUUID());
        if (t == null) {
            throw fail("cotcwar.err.no_team", "FTB Teams isn't ready.");
        }
        return t;
    }

    private static Team leaderTeam(ServerPlayer p) throws CommandSyntaxException {
        Team t = myTeam(p);
        if (!Teams.canLead(t, p.getUUID())) {
            throw fail("cotcwar.err.rank", "Only your team's owner or officers can do that.");
        }
        return t;
    }

    private static Team named(String name) throws CommandSyntaxException {
        return Teams.byName(name).orElseThrow(() -> fail("cotcwar.err.unknown_team", "No team called %s.", name));
    }

    public static String duration(long ms) {
        if (ms <= 0) {
            return "now";
        }
        long min = (ms + 59_999) / 60_000;
        long d = min / 1440;
        long h = (min % 1440) / 60;
        long m = min % 60;
        StringBuilder sb = new StringBuilder();
        if (d > 0) {
            sb.append(d).append(" d ");
        }
        if (h > 0) {
            sb.append(h).append(" h ");
        }
        if (d == 0 && (m > 0 || sb.length() == 0)) {
            sb.append(m).append(" min ");
        }
        return sb.toString().trim();
    }

    private static void ok(CommandSourceStack s, Component c) {
        s.sendSuccess(() -> c, false);
    }

    // ---- player commands ----

    static int status(CommandSourceStack s) throws CommandSyntaxException {
        ServerPlayer p = s.getPlayerOrException();
        Team t = myTeam(p);
        WarData data = WarData.get(s.getServer());
        long now = WarRules.now();
        WarData.TeamState st = data.state(t.getId());
        MutableComponent out = Component.empty().append(t.getColoredName()).append(": ");
        out.append(st.status == WarData.Status.OPEN
                ? WarEvents.msg("cotcwar.status.open", "Open (can declare and be declared on)").copy().withStyle(ChatFormatting.RED)
                : WarEvents.msg("cotcwar.status.peaceful", "Peaceful (no PvP, claims safe)").copy().withStyle(ChatFormatting.GREEN));
        ok(s, out);
        for (WarData.War w : data.warsOf(t.getId())) {
            UUID enemy = w.other(t.getId());
            ok(s, w.active(now)
                    ? WarEvents.msg("cotcwar.status.war", "  ⚔ at war with %s, ends in %s", Teams.name(enemy, w.nameOf(enemy)), duration(w.endsAt - now))
                    : WarEvents.msg("cotcwar.status.prep", "  ⚔ war with %s starts in %s", Teams.name(enemy, w.nameOf(enemy)), duration(w.startsAt - now)));
        }
        if (st.status == WarData.Status.OPEN && data.warsOf(t.getId()).isEmpty()) {
            long at = Math.max(st.openSince, st.lastWarEnded) + WarConfig.peacefulAfterMillis();
            ok(s, at <= now
                    ? WarEvents.msg("cotcwar.status.can_peace", "  You can go back to Peaceful: /war peaceful")
                    : WarEvents.msg("cotcwar.status.peace_in", "  Back to Peaceful possible in %s", duration(at - now)));
        }
        return 1;
    }

    static int list(CommandSourceStack s) {
        WarData data = WarData.get(s.getServer());
        long now = WarRules.now();
        if (data.wars.isEmpty()) {
            ok(s, WarEvents.msg("cotcwar.list.none", "No wars."));
        }
        for (WarData.War w : data.wars) {
            ok(s, w.active(now)
                    ? WarEvents.msg("cotcwar.list.war", "⚔ %s vs %s: ends in %s", Teams.name(w.attacker, w.attackerName),
                    Teams.name(w.defender, w.defenderName), duration(w.endsAt - now))
                    : WarEvents.msg("cotcwar.list.prep", "⚔ %s vs %s: starts in %s", Teams.name(w.attacker, w.attackerName),
                    Teams.name(w.defender, w.defenderName), duration(w.startsAt - now)));
        }
        StringBuilder open = new StringBuilder();
        data.teams.forEach((id, st) -> {
            if (st.status == WarData.Status.OPEN && Teams.byId(id) != null) {
                open.append(open.length() == 0 ? "" : ", ").append(Teams.plainName(id, "?"));
            }
        });
        ok(s, WarEvents.msg("cotcwar.list.open", "Open teams: %s", open.length() == 0 ? "none" : open.toString()));
        data.truces.forEach((key, until) -> {
            if (until > now) {
                String[] ids = key.split("\\|");
                ok(s, WarEvents.msg("cotcwar.list.truce", "Truce: %s and %s, %s left", Teams.name(UUID.fromString(ids[0]), "?"),
                        Teams.name(UUID.fromString(ids[1]), "?"), duration(until - now)));
            }
        });
        return 1;
    }

    static int help(CommandSourceStack s) {
        for (String line : new String[] {
                "Every team starts Peaceful: no PvP against it, its claims are safe.",
                "/war open - your team can declare war and have war declared on it.",
                "/war declare <team> - both teams must be Open. Fighting starts after " + WarConfig.PREP_MINUTES.get() + " min.",
                "In a war the two teams can hurt each other (pets and dragons too) anywhere but server zones,",
                "and explosions can break into the enemy's claims while one of them is online. No hand-breaking or chests.",
                "/war surrender <team>, /war peace <team> (both sides) - end it. Max " + WarEvents.trim(WarConfig.WAR_DAYS.get())
                        + " days, then a " + WarEvents.trim(WarConfig.TRUCE_DAYS.get()) + "-day truce.",
                "/war peaceful - back to Peaceful, " + WarEvents.trim(WarConfig.PEACEFUL_AFTER_HOURS.get()) + " h after going Open or your last war.",
                "/war truce <player> - offer one enemy a truce; if they accept you two can't hurt each other for the rest of the war.",
                "After you respawn in a war you are protected for " + WarConfig.RESPAWN_PROTECTION_SECONDS.get() + " s (it ends if you attack).",
                "Logging out within " + WarConfig.COMBAT_LOG_SECONDS.get() + " s of an enemy hit kills you.",
                "/war, /war list - status."}) {
            ok(s, Component.literal(line));
        }
        return 1;
    }

    static int open(CommandSourceStack s) throws CommandSyntaxException {
        Team t = leaderTeam(s.getPlayerOrException());
        WarData data = WarData.get(s.getServer());
        WarData.TeamState st = data.state(t.getId());
        if (st.status == WarData.Status.OPEN) {
            throw fail("cotcwar.err.already_open", "Your team is already Open.");
        }
        st.status = WarData.Status.OPEN;
        st.openSince = WarRules.now();
        data.setDirty();
        WarEvents.broadcast(s.getServer(), WarEvents.msg("cotcwar.opened", "%s is now Open for war.", t.getColoredName())
                .copy().withStyle(ChatFormatting.YELLOW));
        return 1;
    }

    static int peaceful(CommandSourceStack s) throws CommandSyntaxException {
        Team t = leaderTeam(s.getPlayerOrException());
        WarData data = WarData.get(s.getServer());
        WarData.TeamState st = data.state(t.getId());
        if (st.status == WarData.Status.PEACEFUL) {
            throw fail("cotcwar.err.already_peaceful", "Your team is already Peaceful.");
        }
        if (!data.warsOf(t.getId()).isEmpty()) {
            throw fail("cotcwar.err.in_war", "Not while your team is in a war.");
        }
        long at = Math.max(st.openSince, st.lastWarEnded) + WarConfig.peacefulAfterMillis();
        long now = WarRules.now();
        if (now < at) {
            throw fail("cotcwar.err.too_soon", "Too soon: you can go Peaceful in %s.", duration(at - now));
        }
        st.status = WarData.Status.PEACEFUL;
        data.setDirty();
        WarEvents.broadcast(s.getServer(), WarEvents.msg("cotcwar.peacefulled", "%s is Peaceful again.", t.getColoredName())
                .copy().withStyle(ChatFormatting.GREEN));
        return 1;
    }

    static int declare(CommandSourceStack s, String targetName) throws CommandSyntaxException {
        Team mine = leaderTeam(s.getPlayerOrException());
        Team target = named(targetName);
        return declare(s.getServer(), mine, target, false);
    }

    /** Shared by /war declare and the tests. Throws with the reason when the war can't be declared. */
    static int declare(MinecraftServer server, Team mine, Team target, boolean skipPrep) throws CommandSyntaxException {
        WarData data = WarData.get(server);
        long now = WarRules.now();
        if (mine.getId().equals(target.getId())) {
            throw fail("cotcwar.err.self", "That's your own team.");
        }
        if (target.isServerTeam()) {
            throw fail("cotcwar.err.server_team", "You can't declare war on a server team.");
        }
        if (data.status(mine.getId()) != WarData.Status.OPEN) {
            throw fail("cotcwar.err.not_open", "Your team has to be Open first: /war open");
        }
        if (data.status(target.getId()) != WarData.Status.OPEN) {
            throw fail("cotcwar.err.target_peaceful", "%s is Peaceful: they can't be attacked.", target.getName().getString());
        }
        if (data.between(mine.getId(), target.getId()) != null) {
            throw fail("cotcwar.err.already", "You're already at war with %s.", target.getName().getString());
        }
        long truce = data.truceUntil(mine.getId(), target.getId());
        if (truce > now) {
            throw fail("cotcwar.err.truce", "Truce with %s for another %s.", target.getName().getString(), duration(truce - now));
        }
        WarData.War w = new WarData.War();
        w.attacker = mine.getId();
        w.defender = target.getId();
        w.attackerName = mine.getName().getString();
        w.defenderName = target.getName().getString();
        w.declaredAt = now;
        w.startsAt = skipPrep ? now : now + WarConfig.prepMillis();
        w.endsAt = w.startsAt + WarConfig.warMillis();
        data.wars.add(w);
        data.setDirty();
        WarEvents.broadcast(server, (w.startsAt <= now
                ? WarEvents.msg("cotcwar.declared_now", "⚔ %s declared war on %s! The fighting starts now.",
                        mine.getColoredName(), target.getColoredName())
                : WarEvents.msg("cotcwar.declared", "⚔ %s declared war on %s! The fighting starts in %s.",
                        mine.getColoredName(), target.getColoredName(), duration(w.startsAt - now))).copy().withStyle(ChatFormatting.RED));
        return 1;
    }

    static int surrender(CommandSourceStack s, String enemyName) throws CommandSyntaxException {
        Team mine = leaderTeam(s.getPlayerOrException());
        Team enemy = named(enemyName);
        WarData data = WarData.get(s.getServer());
        WarData.War w = data.between(mine.getId(), enemy.getId());
        if (w == null) {
            throw fail("cotcwar.err.no_war", "You're not at war with %s.", enemy.getName().getString());
        }
        WarEvents.endWar(s.getServer(), data, w, WarEvents.msg("cotcwar.end.surrender", "%s surrendered to %s. Truce for %s days.",
                mine.getColoredName(), enemy.getColoredName(), WarEvents.trim(WarConfig.TRUCE_DAYS.get())));
        return 1;
    }

    static int peace(CommandSourceStack s, String enemyName) throws CommandSyntaxException {
        Team mine = leaderTeam(s.getPlayerOrException());
        Team enemy = named(enemyName);
        WarData data = WarData.get(s.getServer());
        WarData.War w = data.between(mine.getId(), enemy.getId());
        if (w == null) {
            throw fail("cotcwar.err.no_war", "You're not at war with %s.", enemy.getName().getString());
        }
        if (w.peaceOfferFrom != null && w.peaceOfferFrom.equals(enemy.getId())) {
            WarEvents.endWar(s.getServer(), data, w, WarEvents.msg("cotcwar.end.peace", "%s and %s made peace. Truce for %s days.",
                    mine.getColoredName(), enemy.getColoredName(), WarEvents.trim(WarConfig.TRUCE_DAYS.get())));
            return 1;
        }
        w.peaceOfferFrom = mine.getId();
        data.setDirty();
        ok(s, WarEvents.msg("cotcwar.peace_offered", "Peace offered to %s. It ends the war when they answer /war peace %s.",
                enemy.getColoredName(), Teams.arg(mine)));
        for (ServerPlayer p : enemy.getOnlineMembers()) {
            p.sendSystemMessage(WarEvents.msg("cotcwar.peace_offer", "%s offers peace: /war peace %s to accept.",
                    mine.getColoredName(), Teams.arg(mine)).copy().withStyle(ChatFormatting.AQUA));
        }
        return 1;
    }

    // ---- personal truces ----

    public static int truceOffer(CommandSourceStack s, ServerPlayer target) throws CommandSyntaxException {
        ServerPlayer me = s.getPlayerOrException();
        MinecraftServer server = s.getServer();
        String name = target.getGameProfile().getName();
        if (!WarConfig.PERSONAL_TRUCES.get()) {
            throw fail("cotcwar.truce.err.off", "Personal truces are switched off on this server.");
        }
        if (me.getUUID().equals(target.getUUID())) {
            throw fail("cotcwar.truce.err.self", "That's you.");
        }
        if (Truces.truced(server, me.getUUID(), target.getUUID())) {
            throw fail("cotcwar.truce.err.already", "You already have a truce with %s.", name);
        }
        if (Truces.enemyWars(server, me.getUUID(), target.getUUID()).isEmpty()) {
            throw fail("cotcwar.truce.err.not_enemy", "%s isn't your enemy in a running war.", name);
        }
        // they already offered us one: this is an acceptance
        Truces.Offer theirs = Truces.offerFrom(target.getUUID());
        if (theirs != null && theirs.to().equals(me.getUUID())) {
            return truceAccept(s, target);
        }
        if (Truces.offerFrom(me.getUUID()) != null) {
            throw fail("cotcwar.truce.err.pending", "You already have an offer open. Wait for the answer or for it to run out.");
        }
        Truces.offer(me.getUUID(), target.getUUID());
        ok(s, WarEvents.msg("cotcwar.truce.sent", "Truce offered to %s. It stays open for %s s.", name, WarConfig.TRUCE_OFFER_SECONDS.get()));
        target.sendSystemMessage(Truces.offerLine(me.getGameProfile().getName()));
        return 1;
    }

    public static int truceAccept(CommandSourceStack s, ServerPlayer from) throws CommandSyntaxException {
        ServerPlayer me = s.getPlayerOrException();
        String name = from.getGameProfile().getName();
        Truces.Offer o = Truces.offerFrom(from.getUUID());
        if (o == null || !o.to().equals(me.getUUID())) {
            throw fail("cotcwar.truce.err.no_offer", "%s hasn't offered you a truce (or it ran out).", name);
        }
        if (Truces.make(s.getServer(), me.getUUID(), from.getUUID()) == 0) {
            throw fail("cotcwar.truce.err.not_enemy", "%s isn't your enemy in a running war.", name);
        }
        ok(s, WarEvents.msg("cotcwar.truce.made", "Truce with %s: you can't hurt each other for the rest of this war.", name)
                .copy().withStyle(ChatFormatting.GREEN));
        from.sendSystemMessage(WarEvents.msg("cotcwar.truce.accepted", "%s accepted your truce: no PvP between you two for the rest of this war.",
                me.getGameProfile().getName()).copy().withStyle(ChatFormatting.GREEN));
        return 1;
    }

    public static int truceDecline(CommandSourceStack s, ServerPlayer from) throws CommandSyntaxException {
        ServerPlayer me = s.getPlayerOrException();
        Truces.Offer o = Truces.offerFrom(from.getUUID());
        if (o == null || !o.to().equals(me.getUUID())) {
            throw fail("cotcwar.truce.err.no_offer", "%s hasn't offered you a truce (or it ran out).", from.getGameProfile().getName());
        }
        Truces.cancel(from.getUUID());
        ok(s, WarEvents.msg("cotcwar.truce.declined_you", "You declined the truce."));
        from.sendSystemMessage(WarEvents.msg("cotcwar.truce.declined", "%s declined your truce offer.", me.getGameProfile().getName())
                .copy().withStyle(ChatFormatting.RED));
        return 1;
    }

    public static int truceList(CommandSourceStack s) throws CommandSyntaxException {
        ServerPlayer me = s.getPlayerOrException();
        MinecraftServer server = s.getServer();
        java.util.Set<UUID> truced = new java.util.LinkedHashSet<>();
        String mine = me.getUUID().toString();
        for (WarData.War w : WarData.get(server).wars) {
            for (String key : w.personalTruces) {
                String[] ids = key.split("\\|");
                if (ids[0].equals(mine)) {
                    truced.add(UUID.fromString(ids[1]));
                } else if (ids[1].equals(mine)) {
                    truced.add(UUID.fromString(ids[0]));
                }
            }
        }
        if (truced.isEmpty()) {
            ok(s, WarEvents.msg("cotcwar.truce.list.none", "You have no personal truces."));
        }
        for (UUID u : truced) {
            ok(s, WarEvents.msg("cotcwar.truce.list.entry", "Truce with %s", WarEvents.nameOf(server, u)));
        }
        Truces.Offer out = Truces.offerFrom(me.getUUID());
        if (out != null) {
            ok(s, WarEvents.msg("cotcwar.truce.list.out", "Your offer to %s is open.", WarEvents.nameOf(server, out.to())));
        }
        for (Truces.Offer in : Truces.offersTo(me.getUUID())) {
            me.sendSystemMessage(Truces.offerLine(WarEvents.nameOf(server, in.from())));
        }
        return 1;
    }

    static int adminTruceClear(CommandSourceStack s, ServerPlayer a, ServerPlayer b) {
        boolean any = Truces.remove(s.getServer(), a.getUUID(), b.getUUID());
        Truces.cancel(a.getUUID());
        Truces.cancel(b.getUUID());
        String an = a.getGameProfile().getName();
        String bn = b.getGameProfile().getName();
        ok(s, any ? WarEvents.msg("cotcwar.truce.admin_cleared", "Truce between %s and %s removed.", an, bn)
                : WarEvents.msg("cotcwar.truce.admin_none", "%s and %s have no truce.", an, bn));
        return 1;
    }

    // ---- ops ----

    static int adminEnd(CommandSourceStack s, String a, String b) throws CommandSyntaxException {
        Team ta = named(a);
        Team tb = named(b);
        WarData data = WarData.get(s.getServer());
        WarData.War w = data.between(ta.getId(), tb.getId());
        if (w == null) {
            throw fail("cotcwar.err.no_war_admin", "%s and %s aren't at war.", a, b);
        }
        WarEvents.endWar(s.getServer(), data, w, WarEvents.msg("cotcwar.end.admin", "An admin ended the war between %s and %s.",
                ta.getColoredName(), tb.getColoredName()));
        return 1;
    }

    static int adminStart(CommandSourceStack s, String a, String b) throws CommandSyntaxException {
        Team ta = named(a);
        Team tb = named(b);
        WarData data = WarData.get(s.getServer());
        data.state(ta.getId()).status = WarData.Status.OPEN;
        data.state(tb.getId()).status = WarData.Status.OPEN;
        data.truces.remove(WarData.pairKey(ta.getId(), tb.getId()));
        WarData.War existing = data.between(ta.getId(), tb.getId());
        if (existing != null) {
            existing.startsAt = WarRules.now();
            data.setDirty();
            return 1;
        }
        return declare(s.getServer(), ta, tb, true);
    }

    static int adminSet(CommandSourceStack s, String team, WarData.Status status) throws CommandSyntaxException {
        Team t = named(team);
        WarData data = WarData.get(s.getServer());
        WarData.TeamState st = data.state(t.getId());
        st.status = status;
        if (status == WarData.Status.OPEN) {
            st.openSince = WarRules.now();
        }
        data.setDirty();
        ok(s, WarEvents.msg("cotcwar.admin.set", "%s is now %s.", t.getColoredName(), status.name()));
        return 1;
    }

    static int adminClear(CommandSourceStack s) {
        WarData data = WarData.get(s.getServer());
        data.wars.clear();
        data.truces.clear();
        data.teams.clear();
        data.setDirty();
        ok(s, WarEvents.msg("cotcwar.admin.clear", "All wars, truces and team statuses cleared (everyone Peaceful)."));
        return 1;
    }
}
