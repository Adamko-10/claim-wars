package dev.cotc.cotcwar.mixin.compat;

import dev.cotc.cotcwar.compat.CannonShots;
import net.minecraft.core.BlockPos;
import rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidBlobBurst;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create Big Cannons' lava fluid shells don't set claims on fire (outside a war raid). */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.DefaultFluidCompat")
public abstract class DefaultFluidCompatMixin {
    @Inject(method = "spawnFire", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$claims(BlockPos pos, FluidBlobBurst burst, Level level, CallbackInfo ci) {
        if (CannonShots.protectedFromShots(level, pos)) {
            ci.cancel();
        }
    }
}
