package dev.cotc.cotcwar.compat;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.ftb.mods.ftbchunks.api.ClaimedChunk;
import dev.ftb.mods.ftbchunks.api.FTBChunksAPI;
import dev.ftb.mods.ftblibrary.math.ChunkDimPos;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The only class that touches FTB Chunks (loaded only when it is installed): who claimed this block's chunk. */
public final class Claims {
    private Claims() {
    }

    /** The FTB team that claimed the chunk at {@code pos}, or null for wilderness. */
    @Nullable
    public static UUID claimTeam(Level level, BlockPos pos) {
        FTBChunksAPI.API api = FTBChunksAPI.api();
        if (!api.isManagerLoaded()) {
            return null;
        }
        ClaimedChunk chunk = api.getManager().getChunk(new ChunkDimPos(level, pos));
        return chunk == null ? null : chunk.getTeamData().getTeam().getId();
    }
}
