package dev.cotc.cotcwar.compat;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.ftb.mods.ftbchunks.api.ChunkTeamData;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftbchunks.api.FTBChunksProperties;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import dev.ftb.mods.ftbteams.api.Team;
import dev.ftb.mods.ftbteams.api.property.PrivacyMode;
import dev.ftb.mods.ftbteams.api.property.PrivacyProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** FTB Chunks' side of {@link dev.cotc.cotcwar.MachineRules} (loaded only when FTB Chunks is installed). */
public final class ClaimGuard {
    private ClaimGuard() {
    }

    /**
     * May a machine belonging to {@code home} (the team whose claim it stands in, null for wilderness) change
     * ({@code edit}) or reach into ({@code !edit}) the block at {@code target}? Yes outside claims, in its own team's
     * claims, in claims whose team set "edit blocks" / "interact with blocks" to public, and, with that set to allies,
     * in claims of a team that made the machine team's owner an ally.
     */
    public static boolean allowed(Level level, @Nullable UUID home, BlockPos target, boolean edit) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        if (!api.isManagerLoaded()) {
            return true;
        }
        ClaimedChunk chunk = api.getManager().getChunk(new ChunkDimPos(level, target));
        if (chunk == null) {
            return true;
        }
        ChunkTeamData data = chunk.getTeamData();
        Team team = data.getTeam();
        if (team.getId().equals(home)) {
            return true;
        }
        PrivacyMode mode = team.getProperty(edit ? FTBChunksProperties.BLOCK_EDIT_MODE : FTBChunksProperties.BLOCK_INTERACT_MODE);
        if (mode == PrivacyMode.PUBLIC) {
            return true;
        }
        if (home != null && mode == PrivacyMode.ALLIES) {
            Team machineTeam = FTBTeamsAPI.api().getManager().getTeamByID(home).orElse(null);
            return machineTeam != null && !machineTeam.isServerTeam() && data.isAlly(machineTeam.getOwner());
        }
        return false;
    }

    /**
     * May something working for the player {@code player} (a drone's owner; null = nobody) do this to the block (or the
     * entity standing) at {@code target}? FTB Chunks' own rule for that player: yes outside claims, when the claim's
     * setting for it is public, as an ally when it's "allies", as a team member when it's private. {@code kind}:
     * {@link dev.cotc.cotcwar.MachineRules#EDIT}, {@code INTERACT} or {@code ENTITY}.
     */
    public static boolean playerMay(Level level, @Nullable UUID player, BlockPos target, int kind) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        if (!api.isManagerLoaded()) {
            return true;
        }
        ClaimedChunk chunk = api.getManager().getChunk(new ChunkDimPos(level, target));
        if (chunk == null) {
            return true;
        }
        ChunkTeamData data = chunk.getTeamData();
        PrivacyProperty prop = switch (kind) {
            case dev.cotc.cotcwar.MachineRules.INTERACT -> FTBChunksProperties.BLOCK_INTERACT_MODE;
            case dev.cotc.cotcwar.MachineRules.ENTITY -> FTBChunksProperties.ENTITY_INTERACT_MODE;
            default -> FTBChunksProperties.BLOCK_EDIT_MODE;
        };
        PrivacyMode mode = data.getTeam().getProperty(prop);
        if (mode == PrivacyMode.PUBLIC) {
            return true;
        }
        if (player == null) {
            return false;
        }
        if (data.isTeamMember(player) || data.getTeam().getRankForPlayer(player).isMemberOrBetter()) {
            return true;
        }
        return mode == PrivacyMode.ALLIES && data.isAlly(player);
    }

    /** FTB Chunks' own check for a real player (bypass mode, whitelists and the "action prevented" notice included). */
    public static boolean playerMay(net.minecraft.server.level.ServerPlayer player, BlockPos target, int kind,
            @Nullable net.minecraft.world.entity.Entity entity) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        if (!api.isManagerLoaded()) {
            return true;
        }
        dev.ftb.mods.ftbchunks.api.Protection prot = switch (kind) {
            case dev.cotc.cotcwar.MachineRules.INTERACT -> dev.ftb.mods.ftbchunks.api.Protection.INTERACT_BLOCK;
            case dev.cotc.cotcwar.MachineRules.ENTITY -> dev.ftb.mods.ftbchunks.api.Protection.INTERACT_ENTITY;
            default -> dev.ftb.mods.ftbchunks.api.Protection.EDIT_BLOCK;
        };
        return !api.getManager().shouldPreventInteraction(player, net.minecraft.world.InteractionHand.MAIN_HAND, target, prot, entity);
    }
}
