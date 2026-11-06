package dev.cotc.cotcwar.compat;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Sable (Create Aeronautics' physics): a ship's blocks live in a "plot" far from the world and are drawn where the ship
 * flies. Loaded only when Sable is installed.
 */
public final class SableShips {
    private SableShips() {
    }

    /** The ship whose plot holds this block, or null for a block in the world. */
    @Nullable
    public static UUID shipAt(Level level, BlockPos pos) {
        SubLevel ship = Sable.HELPER.getContaining(level, pos);
        return ship == null ? null : ship.getUniqueId();
    }
}
