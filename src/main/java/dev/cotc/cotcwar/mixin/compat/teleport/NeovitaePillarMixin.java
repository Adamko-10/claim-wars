package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Neo Vitae's Inversion Pillar (the way in and out of the Dungeon dimension) teleports its user to the paired pillar. */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.common.blockentity.InversionPillarBlockEntity")
public abstract class NeovitaePillarMixin {
    @Inject(method = "handlePlayerInteraction", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer sp && WarEvents.teleportLocked(sp)) {
            ci.cancel();
        }
    }
}
