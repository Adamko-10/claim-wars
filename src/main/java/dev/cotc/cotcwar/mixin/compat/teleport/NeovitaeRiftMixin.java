package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Neo Vitae's Spatial Rift sends whoever steps into it to the Dungeon dimension: not during a war fight. */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.blockentity.SpatialRiftBlockEntity")
public abstract class NeovitaeRiftMixin {
    @Inject(method = "handlePlayerEntry", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && WarEvents.teleportLockedQuiet(sp)) {
            ci.cancel();
        }
    }
}
