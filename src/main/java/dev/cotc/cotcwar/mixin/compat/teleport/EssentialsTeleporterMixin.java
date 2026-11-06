package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import dev.ftb.mods.ftbessentials.util.TeleportPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FTB Essentials' /home /warp /back /spawn /rtp /tpa all end in {@code WarmupCooldownTeleporter.teleportNow}, after the
 * warm-up. The command list in the config stops a tagged player typing them; this also stops a warm-up that started
 * before the hit, and a {@code /tpaccept} typed by the other player (it teleports whoever sent the request).
 */
@Pseudo
@Mixin(targets = "dev.ftb.mods.ftbessentials.util.WarmupCooldownTeleporter")
public abstract class EssentialsTeleporterMixin {
    @Inject(method = "teleportNow", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(ServerPlayer player, TeleportPos pos, CallbackInfoReturnable<TeleportPos.TeleportResult> cir) {
        if (!player.isCreative() && !player.isSpectator()) {
            int left = WarEvents.teleportLockSeconds(player.getUUID());
            if (left > 0) {
                cir.setReturnValue(TeleportPos.TeleportResult.failed(WarEvents.noTeleportMessage(left)));
            }
        }
    }
}
