package dev.cotc.cotcwar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Explosion;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** The war system's event handlers: PvP gate, raids, combat logging, the war clock, login reminders. */
@EventBusSubscriber(modid = CotcWar.MODID)
public final class WarEvents {
    /** player -> last time they hit or were hit by an enemy in a war (ms). Not saved: a restart clears it. */
    static final Map<UUID, Long> LAST_COMBAT = new HashMap<>();
    private static final Map<UUID, Long> LAST_NOTICE = new HashMap<>();
    /** Players whose action bar currently counts the combat tag down (so the "out of combat" line is sent once). */
    private static final Set<UUID> TIMER_SHOWN = new HashSet<>();
    /** When a player was last told "no teleporting" by a block that asks every tick (teleporter pads). */
    private static final Map<UUID, Long> LAST_LOCK_NOTICE = new HashMap<>();
    /** Blocks each explosion wanted to break, before FTB Chunks took the claimed ones out. */
    private static final Map<Explosion, List<BlockPos>> BEFORE_CLAIMS = new WeakHashMap<>();
    private static int tick;

    private WarEvents() {
    }

    static Component msg(String key, String fallback, Object... args) {
        return Component.translatableWithFallback(key, fallback, args);
    }

    public static void broadcast(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }

    // ---- PvP ------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        DamageSource src = event.getSource();
        Entity cause = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
        if (blocked(level, victim, cause, WarRules.ownerlessKind(src))) {
            event.setCanceled(true);
        }
    }

    /** Harmful effects (poison arrows, splash and lingering potions, mod weapons' debuffs) follow the same rules as hits. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onEffectApplicable(MobEffectEvent.Applicable event) {
        LivingEntity victim = event.getEntity();
        MobEffectInstance effect = event.getEffectInstance();
        Entity source = event.getEffectSource();
        if (source == null || effect == null || !(victim.level() instanceof ServerLevel level)
                || effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL) {
            return;
        }
        if (blocked(level, victim, source, true)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Lightning (Channeling tridents, mod staffs): blamed on whoever called it; the hit itself carries no name. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLightning(EntityStruckByLightningEvent event) {
        if (event.getEntity() instanceof LivingEntity victim && victim.level() instanceof ServerLevel level
                && blocked(level, victim, event.getLightning(), true)) {
            event.setCanceled(true);
        }
    }

    /** Explosions: whoever they can't hurt isn't knocked back either (a TNT launcher, cannon shells into a crowd). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDetonateEntities(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Explosion ex = event.getExplosion();
        Entity source = ex.getIndirectSourceEntity() != null ? ex.getIndirectSourceEntity() : ex.getDirectSourceEntity();
        event.getAffectedEntities().removeIf(e -> e instanceof LivingEntity victim && blocked(level, victim, source, true));
    }

    /**
     * The one rule for everything that can hurt a player or a player's pet. {@code source} is whoever or whatever did it
     * (followed to its owner by {@link Owners#classify}); {@code ownerlessKind}: the hit is the kind a player's weapon or
     * machine makes (explosion, projectile, lightning, Create...), so an untraced one counts as "someone's".
     * True = stop it.
     */
    static boolean blocked(ServerLevel level, LivingEntity victim, @Nullable Entity source, boolean ownerlessKind) {
        UUID victimSide;
        if (victim instanceof Player p) {
            victimSide = p.isFakePlayer() ? null : p.getUUID();
        } else {
            victimSide = Owners.ownerOf(victim);
        }
        if (victimSide == null) {
            return false; // a wild mob, or a machine's fake player: not PvP
        }
        MinecraftServer server = level.getServer();
        Owners.Source s = Owners.classify(source);
        switch (s.kind()) {
            case MOB:
                return false;
            case FAKE_PLAYER: {
                // a machine standing in a claim (a sentry turret, a deployer) fights for that claim's team
                UUID machineTeam = MachineRules.machineTeam(level);
                if (machineTeam != null && WarConfig.PVP_ONLY_IN_WAR.get()) {
                    boolean ok = WarRules.machineMayHurt(server, level, machineTeam, victimSide, victim.blockPosition());
                    if (ok && victim instanceof Player && RespawnShield.active(victimSide)) {
                        return true;
                    }
                    if (ok) {
                        LAST_COMBAT.put(victimSide, WarRules.now());
                    }
                    return !ok;
                }
                // otherwise nobody to blame, so only people in a war can be hurt by it
                return WarRules.shieldedFromOwnerless(server, victimSide) || (victim instanceof Player && RespawnShield.active(victimSide));
            }
            case UNKNOWN:
            case NONE:
                return ownerlessKind && (WarRules.shieldedFromOwnerless(server, victimSide)
                        || (victim instanceof Player && RespawnShield.active(victimSide)));
            default:
                break;
        }
        UUID attackerSide = s.player();
        if (attackerSide == null || attackerSide.equals(victimSide)) {
            return false;
        }
        BlockPos attackerPos = source != null ? source.blockPosition() : victim.blockPosition();
        ServerPlayer attackerPlayer = server.getPlayerList().getPlayer(attackerSide);
        if (attackerPlayer != null && source == attackerPlayer) {
            attackerPos = attackerPlayer.blockPosition();
        }
        WarRules.Verdict v = WarRules.pvp(server, level, attackerSide, attackerPos, victimSide, victim.blockPosition(), victim instanceof Player);
        if (v != WarRules.Verdict.ALLOWED) {
            if (attackerPlayer != null) {
                notice(attackerPlayer, v, victimSide);
            }
            return true;
        }
        RespawnShield.endByAttack(server, attackerSide);
        if (WarConfig.PVP_ONLY_IN_WAR.get()) {
            long now = WarRules.now();
            LAST_COMBAT.put(attackerSide, now);
            LAST_COMBAT.put(victimSide, now);
        }
        return false;
    }

    static String nameOf(MinecraftServer server, UUID player) {
        ServerPlayer p = server.getPlayerList().getPlayer(player);
        if (p != null) {
            return p.getGameProfile().getName();
        }
        return server.getProfileCache().get(player).map(com.mojang.authlib.GameProfile::getName).orElse("that player");
    }

    private static void notice(ServerPlayer player, WarRules.Verdict v, UUID victim) {
        long now = WarRules.now();
        Long last = LAST_NOTICE.get(player.getUUID());
        if (last != null && now - last < 3000) {
            return;
        }
        LAST_NOTICE.put(player.getUUID(), now);
        Component c = switch (v) {
            case SAME_TEAM -> msg("cotcwar.no_pvp.team", "You can't hurt your own team.");
            case PROTECTED_ZONE -> msg("cotcwar.no_pvp.zone", "No fighting here (protected zone).");
            case PERSONAL_TRUCE -> msg("cotcwar.no_pvp.truce", "You have a truce with %s for this war.", nameOf(player.server, victim));
            case RESPAWN_SHIELD -> msg("cotcwar.no_pvp.shield", "%s just respawned: protected for a few seconds.", nameOf(player.server, victim));
            default -> msg("cotcwar.no_pvp.peace", "You're not at war with %s's team.",
                    Teams.name(Teams.idOfPlayer(victim), "them"));
        };
        player.displayClientMessage(c.copy().withStyle(ChatFormatting.GOLD), true);
    }

    // ---- raids: explosions into enemy claims ------------------------------------------------------------------

    /** Before FTB Chunks (Architectury, HIGH) removes claimed blocks: remember the full list. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeClaims(ExplosionEvent.Detonate event) {
        if (!event.getLevel().isClientSide() && WarConfig.RAIDS.get()) {
            BEFORE_CLAIMS.put(event.getExplosion(), new ArrayList<>(event.getAffectedBlocks()));
        }
    }

    /** After every other handler: put back the blocks of enemy claims this explosion may break. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void afterClaims(ExplosionEvent.Detonate event) {
        List<BlockPos> before = BEFORE_CLAIMS.remove(event.getExplosion());
        if (before == null || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<BlockPos> now = event.getAffectedBlocks();
        if (now.size() >= before.size()) {
            return;
        }
        Set<BlockPos> kept = new HashSet<>(now);
        Explosion ex = event.getExplosion();
        UUID source = Owners.playerBehind(ex.getIndirectSourceEntity() != null ? ex.getIndirectSourceEntity() : ex.getDirectSourceEntity());
        Map<ChunkPos, Boolean> verdicts = new HashMap<>();
        for (BlockPos pos : before) {
            if (kept.contains(pos)) {
                continue;
            }
            boolean ok = verdicts.computeIfAbsent(new ChunkPos(pos), c -> {
                UUID team = WarRules.claimTeam(level, pos);
                return team != null && WarRules.raidAllowed(level.getServer(), team, source);
            });
            if (ok) {
                now.add(pos);
            }
        }
    }

    // ---- combat logging ---------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            combatLogCheck(player);
        }
    }

    /** Kills {@code player} if they leave within the combat-log window of a war hit. True if it did. */
    public static boolean combatLogCheck(ServerPlayer player) {
        int seconds = WarConfig.COMBAT_LOG_SECONDS.get();
        Long last = LAST_COMBAT.remove(player.getUUID());
        if (seconds <= 0 || last == null || WarRules.now() - last > seconds * 1000L || !player.isAlive()
                || player.isCreative() || player.isSpectator()) {
            return false;
        }
        UUID team = Teams.idOfPlayer(player.getUUID());
        if (!WarData.get(player.server).playerInActiveWar(player.getUUID(), team, WarRules.now())) {
            return false;
        }
        broadcast(player.server, msg("cotcwar.combat_log", "%s logged out in the middle of a fight and died.",
                player.getDisplayName()).copy().withStyle(ChatFormatting.RED));
        player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
        return true;
    }

    // ---- no teleporting out of a fight --------------------------------------------------------------------------

    /** Whole seconds left of a window of {@code window} seconds that began at the player's last war hit, 0 if over. */
    private static int secondsLeft(UUID player, int window) {
        Long last = LAST_COMBAT.get(player);
        if (window <= 0 || last == null) {
            return 0;
        }
        long left = window * 1000L - (WarRules.now() - last);
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }

    /** Seconds left before {@code player} may teleport again after a war hit, 0 if they may now. */
    public static int teleportLockSeconds(UUID player) {
        return secondsLeft(player, WarConfig.NO_TELEPORT_SECONDS.get());
    }

    /** Seconds left of {@code player}'s combat tag (the longer of the log-out and no-teleport windows), 0 = out of combat. */
    public static int combatSecondsLeft(UUID player) {
        return Math.max(secondsLeft(player, WarConfig.COMBAT_LOG_SECONDS.get()), secondsLeft(player, WarConfig.NO_TELEPORT_SECONDS.get()));
    }

    /** Tells {@code player} they can't teleport yet, if so. True if they can't. */
    public static boolean teleportLocked(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        int left = teleportLockSeconds(player.getUUID());
        if (left <= 0) {
            return false;
        }
        tellNoTeleport(player, left);
        return true;
    }

    /**
     * Like {@link #teleportLocked} for teleporter blocks that ask every tick while you stand on them: the "no
     * teleporting" message comes at most every 2 seconds.
     */
    public static boolean teleportLockedQuiet(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        int left = teleportLockSeconds(player.getUUID());
        if (left <= 0) {
            return false;
        }
        long now = WarRules.now();
        Long last = LAST_LOCK_NOTICE.get(player.getUUID());
        if (last == null || now - last >= 2000) {
            LAST_LOCK_NOTICE.put(player.getUUID(), now);
            tellNoTeleport(player, left);
        }
        return true;
    }

    private static void tellNoTeleport(ServerPlayer player, int left) {
        player.sendSystemMessage(noTeleportMessage(left));
    }

    /** "You're in a fight: no teleporting for N more seconds." */
    public static Component noTeleportMessage(int left) {
        return msg("cotcwar.no_teleport", "You're in a fight: no teleporting for %s more seconds.", left)
                .copy().withStyle(ChatFormatting.RED);
    }

    /**
     * A mod's teleport helper (Corail Tombstone's {@code Helper.teleport}) is about to move {@code entity} to x/y/z in
     * {@code to}. True = refuse (and tell them): a player in a fight, unless it is a short hop inside one dimension (config
     * {@code short_teleport_blocks}: Tombstone's Dust of Frost dodges 8 blocks back, like an ender pearl).
     */
    public static boolean teleportRefused(Entity entity, double x, double y, double z, ServerLevel to) {
        if (!(entity instanceof ServerPlayer player) || teleportLockSeconds(player.getUUID()) <= 0) {
            return false;
        }
        int hop = WarConfig.SHORT_TELEPORT_BLOCKS.get();
        if (hop > 0 && to.dimension().equals(player.level().dimension()) && player.distanceToSqr(x, y, z) < (double) hop * hop) {
            return false;
        }
        return teleportLocked(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onCommand(net.neoforged.neoforge.event.CommandEvent event) {
        com.mojang.brigadier.context.CommandContextBuilder<net.minecraft.commands.CommandSourceStack> ctx =
                event.getParseResults().getContext();
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null || teleportLockSeconds(player.getUUID()) <= 0) {
            return;
        }
        java.util.List<? extends String> blocked = WarConfig.TELEPORT_COMMANDS.get();
        for (com.mojang.brigadier.context.CommandContextBuilder<net.minecraft.commands.CommandSourceStack> c = ctx; c != null; c = c.getChild()) {
            if (!c.getNodes().isEmpty() && blocked.contains(c.getNodes().get(0).getNode().getName()) && teleportLocked(player)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    // ---- the clock --------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (++tick % 20 == 0) {
            secondTick(event.getServer());
        }
    }

    /** Once a second: wars starting and ending, who is on each side. */
    public static void secondTick(MinecraftServer server) {
        WarData data = WarData.get(server);
        long now = WarRules.now();
        for (WarData.War w : new ArrayList<>(data.wars)) {
            dev.ftb.mods.ftbteams.api.Team attacker = Teams.byId(w.attacker);
            dev.ftb.mods.ftbteams.api.Team defender = Teams.byId(w.defender);
            if (Teams.ready() && attacker == null && defender == null) {
                endWar(server, data, w, msg("cotcwar.end.gone", "The war between %s and %s is over: neither team exists any more.",
                        w.attackerName, w.defenderName));
                continue;
            }
            // Everyone in a team while its war runs stays in that war until it ends: leaving the team, or disbanding
            // it, doesn't get you out (and a disbanded team's war goes on against its former members).
            if (w.active(now) && ((attacker != null && w.attackerMembers.addAll(attacker.getMembers()))
                    | (defender != null && w.defenderMembers.addAll(defender.getMembers())))) {
                data.setDirty();
            }
            if (!w.startAnnounced && now >= w.startsAt) {
                w.startAnnounced = true;
                data.setDirty();
                broadcast(server, msg("cotcwar.started", "⚔ The war between %s and %s has begun! It ends in %s at the latest.",
                        Teams.name(w.attacker, w.attackerName), Teams.name(w.defender, w.defenderName),
                        WarCommands.duration(w.endsAt - now)).copy().withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
            if (now >= w.endsAt) {
                endWar(server, data, w, msg("cotcwar.end.timeout", "The war between %s and %s has ended: time's up (%s days). Truce for %s days.",
                        Teams.name(w.attacker, w.attackerName), Teams.name(w.defender, w.defenderName),
                        trim(WarConfig.WAR_DAYS.get()), trim(WarConfig.TRUCE_DAYS.get())));
            }
        }
        data.truces.values().removeIf(until -> until < now);
        Truces.prune(server);
        RespawnShield.tick(server);
        combatTimers(server);
        if (tick % 1200 == 0) {
            LAST_COMBAT.values().removeIf(t -> now - t > 600_000L);
            LAST_LOCK_NOTICE.values().removeIf(t -> now - t > 600_000L);
        }
    }

    // ---- the combat timer --------------------------------------------------------------------------------------

    /**
     * The action-bar line for a tagged player, or null when they are out of combat. The tag lasts for the longer of
     * {@code [combat_log] seconds} and {@code no_teleport_seconds}; the bracket says what is still forbidden.
     */
    @Nullable
    public static Component combatLine(UUID player) {
        int logLeft = secondsLeft(player, WarConfig.COMBAT_LOG_SECONDS.get());
        int tpLeft = secondsLeft(player, WarConfig.NO_TELEPORT_SECONDS.get());
        int left = Math.max(logLeft, tpLeft);
        if (left <= 0) {
            return null;
        }
        Component c;
        if (logLeft > 0 && tpLeft > 0) {
            c = msg("cotcwar.in_combat", "⚔ In combat — %s s (no teleporting or logging out)", left);
        } else if (tpLeft > 0) {
            c = msg("cotcwar.in_combat.teleport", "⚔ In combat — %s s (no teleporting)", left);
        } else {
            c = msg("cotcwar.in_combat.logout", "⚔ In combat — %s s (no logging out)", left);
        }
        return c.copy().withStyle(left > 10 ? ChatFormatting.RED : ChatFormatting.GOLD);
    }

    /** The action-bar line that follows the last second of the tag. */
    public static Component outOfCombatLine() {
        return msg("cotcwar.out_of_combat", "✔ You're out of combat.").copy().withStyle(ChatFormatting.GREEN);
    }

    /**
     * Once a second: the combat countdown on the action bar of every tagged player (only those are looked at), then one
     * "out of combat" line when it runs out. Creative and spectator players can't be punished for logging out or
     * teleporting, so they see nothing.
     */
    public static void combatTimers(MinecraftServer server) {
        if (!WarConfig.SHOW_COMBAT_TIMER.get()) {
            TIMER_SHOWN.clear();
            return;
        }
        if (LAST_COMBAT.isEmpty() && TIMER_SHOWN.isEmpty()) {
            return;
        }
        PlayerList list = server.getPlayerList();
        Set<UUID> ids = new HashSet<>(LAST_COMBAT.keySet());
        ids.addAll(TIMER_SHOWN);
        for (UUID id : ids) {
            ServerPlayer player = list.getPlayer(id);
            if (player == null) {
                TIMER_SHOWN.remove(id);
                continue;
            }
            Component line = player.isAlive() && !player.isCreative() && !player.isSpectator() ? combatLine(id) : null;
            if (line != null) {
                player.displayClientMessage(line, true);
                TIMER_SHOWN.add(id);
            } else if (TIMER_SHOWN.remove(id) && player.isAlive()) {
                player.displayClientMessage(outOfCombatLine(), true);
            }
        }
    }

    /** Dying ends your fight: the respawned player isn't "in combat", and can't be killed again for logging out. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST_COMBAT.remove(player.getUUID());
            TIMER_SHOWN.remove(player.getUUID());
        }
    }

    static String trim(double d) {
        return d == Math.floor(d) ? String.valueOf((long) d) : String.valueOf(d);
    }

    /** Ends {@code w}: truce between the two teams, both teams' "last war" clocks reset, everyone told. */
    static void endWar(MinecraftServer server, WarData data, WarData.War w, Component announcement) {
        data.wars.remove(w);
        long now = WarRules.now();
        data.truces.put(WarData.pairKey(w.attacker, w.defender), now + WarConfig.truceMillis());
        data.state(w.attacker).lastWarEnded = now;
        data.state(w.defender).lastWarEnded = now;
        data.setDirty();
        broadcast(server, announcement.copy().withStyle(ChatFormatting.GOLD));
    }

    // ---- reminders --------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        UUID team = Teams.idOfPlayer(player.getUUID());
        if (team == null) {
            return;
        }
        WarData data = WarData.get(player.server);
        long now = WarRules.now();
        for (WarData.War w : data.warsOf(team)) {
            UUID enemy = w.other(team);
            Component c = w.active(now)
                    ? msg("cotcwar.login.war", "⚔ Your team is at war with %s (ends in %s).", Teams.name(enemy, w.nameOf(enemy)),
                    WarCommands.duration(w.endsAt - now))
                    : msg("cotcwar.login.prep", "⚔ War with %s starts in %s.", Teams.name(enemy, w.nameOf(enemy)),
                    WarCommands.duration(w.startsAt - now));
            player.sendSystemMessage(c.copy().withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        WarCommands.register(event.getDispatcher());
    }

    /** Test hook: forget combat tags. */
    static void clearCombat(@Nullable UUID player) {
        if (player == null) {
            LAST_COMBAT.clear();
        } else {
            LAST_COMBAT.remove(player);
        }
    }
}
