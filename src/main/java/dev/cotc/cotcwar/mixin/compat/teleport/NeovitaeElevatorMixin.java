package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Neo Vitae's Elevator alchemy array (jump or sneak on it) moves a player straight up or down to the next elevator array,
 * up to 64 blocks away, every half second. The array asks every tick, so the message is throttled.
 */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.alchemyarray.AlchemyArrayEffectElevator")
public abstract class NeovitaeElevatorMixin {
    @Inject(method = "teleportPlayer", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(Player player, Level level, BlockPos target, CallbackInfo ci) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && WarEvents.teleportLockedQuiet(sp)) {
            ci.cancel();
        }
    }
}
