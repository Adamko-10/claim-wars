package dev.cotc.cotcwar.mixin.compat;

import dev.cotc.cotcwar.MachineRules;
import dev.ryanhcode.offroad.handlers.server.MultiMiningSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Aeronautics' Offroad borehead bearing (the tunnel bore) doesn't dig into someone else's claim. */
@Pseudo
@Mixin(targets = "dev.ryanhcode.offroad.handlers.server.MultiMiningServerManager")
public abstract class MultiMiningServerManagerMixin {
    @Inject(method = "addOrRefreshPos", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$claims(Level level, BlockPos pos, MultiMiningSupplier supplier, CallbackInfoReturnable<Boolean> cir) {
        if (level != null && supplier != null && !MachineRules.mayEdit(level, supplier.getLocation(), pos)) {
            cir.setReturnValue(false);
        }
    }
}
