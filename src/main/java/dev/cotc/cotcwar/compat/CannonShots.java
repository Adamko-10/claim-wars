package dev.cotc.cotcwar.compat;

import java.util.UUID;
import dev.cotc.cotcwar.WarRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import rbasamoyai.createbigcannons.events.ProjectileDamageEvent;

/**
 * Create Big Cannons asks before a shot breaks a block (solid shot and AP punching through, autocannon rounds, shrapnel):
 * FTB Chunks doesn't answer, so we do. A claimed block holds like bedrock, except in a war raid (same rule as an
 * untraced explosion: the claim's team is in a running war and a member is online). Loaded only with Big Cannons.
 */
public final class CannonShots {
    private CannonShots() {
    }

    public static void register() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(ProjectileDamageEvent.class, CannonShots::onProjectileDamage);
    }

    public static void onProjectileDamage(ProjectileDamageEvent event) {
        if (!protectedFromShots(event.getLevel(), event.getPos())) {
            return;
        }
        event.setCanceled(true);
    }

    /** May cannon fire not break or burn the block at {@code pos}? */
    public static boolean protectedFromShots(Level level, BlockPos pos) {
        if (level.isClientSide || level.getServer() == null || !dev.cotc.cotcwar.WarConfigAccess.cannonShotsRespectClaims()) {
            return false;
        }
        UUID team = WarRules.claimTeam(level, pos);
        return team != null && !WarRules.raidAllowed(level.getServer(), team, null);
    }
}
