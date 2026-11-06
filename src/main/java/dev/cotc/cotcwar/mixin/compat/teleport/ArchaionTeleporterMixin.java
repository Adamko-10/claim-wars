package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Archaion's Teleporter pads warp whoever stands in the beam to the nearest pad of the same colour: not during a war fight. */
@Pseudo
@Mixin(targets = "com.ratrod.archaion.block.TeleporterBlockEntity")
public abstract class ArchaionTeleporterMixin {
    @Inject(method = "attemptTeleport", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(ServerLevel level, Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof ServerPlayer player && WarEvents.teleportLockedQuiet(player)) {
            cir.setReturnValue(false);
        }
    }
}
