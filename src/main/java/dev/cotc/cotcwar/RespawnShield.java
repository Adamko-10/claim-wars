package dev.cotc.cotcwar;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * A few seconds without enemy damage after respawning in a war, so nobody can be spawn-killed. The shield is checked in
 * {@link WarEvents#blocked} (every way an enemy can hurt a player goes through it) and ends early when the shielded
 * player, or a pet / arrow / TNT of theirs, hurts an enemy. Not saved: a restart clears it.
 */
@EventBusSubscriber(modid = CotcWar.MODID)
public final class RespawnShield {
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private RespawnShield() {
    }

    public static boolean active(UUID player) {
        Long end = UNTIL.get(player);
        if (end == null) {
            return false;
        }
        if (WarRules.now() >= end) {
            UNTIL.remove(player);
            return false;
        }
        return true;
    }

    /** Starts the shield for {@code player} if they are in a running war and the config allows it. True if started. */
    public static boolean start(ServerPlayer player) {
        int seconds = WarConfig.RESPAWN_PROTECTION_SECONDS.get();
        if (seconds <= 0 || !WarConfig.PVP_ONLY_IN_WAR.get() || player.isCreative() || player.isSpectator()) {
            return false;
        }
        long now = WarRules.now();
        if (!WarData.get(player.server).playerInActiveWar(player.getUUID(), Teams.idOfPlayer(player.getUUID()), now)) {
            return false;
        }
        UNTIL.put(player.getUUID(), now + seconds * 1000L);
        return true;
    }

    /** Ends the shield because its owner attacked. Tells them once. */
    static void endByAttack(MinecraftServer server, UUID player) {
        if (UNTIL.remove(player) != null) {
            ServerPlayer p = server.getPlayerList().getPlayer(player);
            if (p != null) {
                p.displayClientMessage(WarEvents.msg("cotcwar.shield.ended", "Respawn protection ended: you attacked.")
                        .copy().withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    /** Test hook. */
    public static void clear() {
        UNTIL.clear();
    }

    public static int secondsLeft(UUID player) {
        Long end = UNTIL.get(player);
        if (end == null) {
            return 0;
        }
        long left = end - WarRules.now();
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }

    /** Once a second: the countdown on the action bar of every shielded player. */
    public static void tick(MinecraftServer server) {
        if (UNTIL.isEmpty()) {
            return;
        }
        for (UUID id : new java.util.ArrayList<>(UNTIL.keySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || !active(id)) {
                UNTIL.remove(id);
                if (p != null && p.isAlive()) {
                    p.displayClientMessage(WarEvents.msg("cotcwar.shield.over", "Respawn protection is over.")
                            .copy().withStyle(ChatFormatting.GRAY), true);
                }
                continue;
            }
            p.displayClientMessage(WarEvents.msg("cotcwar.shield.bar", "🛡 Respawn protection — %s s", secondsLeft(id))
                    .copy().withStyle(ChatFormatting.AQUA), true);
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!event.isEndConquered() && event.getEntity() instanceof ServerPlayer player) {
            start(player);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UNTIL.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            UNTIL.remove(player.getUUID());
        }
    }
}
