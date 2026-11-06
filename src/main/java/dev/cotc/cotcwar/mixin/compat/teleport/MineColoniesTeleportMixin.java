package dev.cotc.cotcwar.mixin.compat.teleport;

import com.minecolonies.api.colony.IColony;
import dev.cotc.cotcwar.WarEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MineColonies sends a player to a colony, to their colony home or up to the surface (Scroll of Town Portal and Area
 * Teleport, Chorus Bread, {@code /mc home}, the town hall's teleport button) through {@code TeleportHelper}. A player in a
 * war fight stays where they are. The scrolls refuse before they are used up ({@link MineColoniesScrollMixin}).
 */
@Pseudo
@Mixin(targets = "com.minecolonies.core.util.TeleportHelper")
public abstract class MineColoniesTeleportMixin {
    @Inject(method = "homeTeleport", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$home(ServerPlayer player, CallbackInfo ci) {
        if (WarEvents.teleportLocked(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "surfaceTeleport", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$surface(ServerPlayer player, CallbackInfo ci) {
        if (WarEvents.teleportLocked(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "colonyTeleportByID", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$byId(ServerPlayer player, int colonyId, ResourceKey<Level> dimension, CallbackInfo ci) {
        if (WarEvents.teleportLocked(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "colonyTeleport(Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;)V",
            at = @At("HEAD"), cancellable = true)
    private static void cotcwar$colony(ServerPlayer player, IColony colony, CallbackInfo ci) {
        if (WarEvents.teleportLocked(player)) {
            ci.cancel();
        }
    }

    @Inject(method = "colonyTeleport(Lnet/minecraft/server/level/ServerPlayer;Lcom/minecolonies/api/colony/IColony;Lnet/minecraft/core/BlockPos;)V",
            at = @At("HEAD"), cancellable = true)
    private static void cotcwar$colonyAt(ServerPlayer player, IColony colony, net.minecraft.core.BlockPos pos, CallbackInfo ci) {
        if (WarEvents.teleportLocked(player)) {
            ci.cancel();
        }
    }
}
