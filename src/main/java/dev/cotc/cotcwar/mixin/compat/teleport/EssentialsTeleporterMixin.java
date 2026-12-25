package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import dev.cotc.cotcwar.compat.EssentialsLock;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FTB Essentials' /home /warp /back /spawn /rtp /tpa all end in {@code WarmupCooldownTeleporter.teleportNow}, after the
 * warm-up. The command list in the config stops a tagged player typing them; this also stops a warm-up that started
 * before the hit, and a {@code /tpaccept} typed by the other player (it teleports whoever sent the request).
 *
 * <p>No class of FTB Essentials may be named in here, only written as text: when one of them moves, the hook would fail while
 * a player joins, and nobody could join any more (that was 0.3.1 with FTB Essentials 2101.1.10).
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.util.WarmupCooldownTeleporter")
public abstract class EssentialsTeleporterMixin {
    @Inject(method = "teleportNow", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(ServerPlayer player, @Coerce Object destination, CallbackInfoReturnable<Object> cir) {
        if (!player.isCreative() && !player.isSpectator()) {
            int left = WarEvents.teleportLockSeconds(player.getUUID());
            Object failed = left > 0 ? EssentialsLock.failed(WarEvents.noTeleportMessage(left)) : null;
            if (failed != null) {
                cir.setReturnValue(failed);
            }
        }
    }
}
