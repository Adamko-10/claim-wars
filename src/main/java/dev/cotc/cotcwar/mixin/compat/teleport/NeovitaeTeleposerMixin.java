package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Neo Vitae's Teleposer swaps what stands on it (and what rides it) with the block its focus points at. A player in a war
 * fight, or a vehicle carrying one, is left out of the swap.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.blockentity.TeleposerBlockEntity")
public abstract class NeovitaeTeleposerMixin {
    @Inject(method = "teleportEntities", at = @At("HEAD"))
    private static void cotcwar$combatLock(List<Entity> entities, ServerLevel level, BlockPos from, BlockPos to,
            CallbackInfoReturnable<Integer> cir) {
        try {
            entities.removeIf(e -> e.getSelfAndPassengers().anyMatch(x -> x instanceof ServerPlayer p && WarEvents.teleportLockedQuiet(p)));
        } catch (UnsupportedOperationException ignored) {
            // an immutable list: nothing to take out
        }
    }
}
