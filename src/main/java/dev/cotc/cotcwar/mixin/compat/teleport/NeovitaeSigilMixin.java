package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Neo Vitae's Sigil of Teleposition (use it in the air: you go to the Teleposer it is bound to, any distance, any dimension). */
@Pseudo
@Mixin(targets = "com.breakinblocks.neovitae.api.sigil.effects.TelepositionSigilEffect")
public abstract class NeovitaeSigilMixin {
    @Inject(method = "useOnAir", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(Level level, Player player, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && WarEvents.teleportLocked(sp)) {
            cir.setReturnValue(false);
        }
    }
}
