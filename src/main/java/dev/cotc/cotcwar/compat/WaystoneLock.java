package dev.cotc.cotcwar.compat;

import dev.cotc.cotcwar.WarEvents;
import net.blay09.mods.balm.api.Balm;
import net.blay09.mods.waystones.api.event.WaystoneTeleportEvent;
import net.minecraft.server.level.ServerPlayer;

/** Waystones: no warping out of a war fight either (see the no_teleport_seconds setting). Loaded only with Waystones. */
public final class WaystoneLock {
    private WaystoneLock() {
    }

    public static void install() {
        Balm.getEvents().onEvent(WaystoneTeleportEvent.Pre.class, event -> {
            if (event.getContext().getEntity() instanceof ServerPlayer player && WarEvents.teleportLocked(player)) {
                event.setCanceled(true);
            }
        });
    }
}
