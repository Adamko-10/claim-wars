package dev.cotc.cotcwar.mixin.compat.pnc;

import dev.cotc.cotcwar.compat.PncCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A Vortex Cannon shot breaks leaves, crops, torches, redstone and webs with no questions asked: now it asks. */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.entity.projectile.VortexEntity")
public abstract class VortexEntityMixin {
    @Inject(method = "handleVortexCollision", at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(BlockPos pos, CallbackInfo ci) {
        if (!PncCompat.vortexMayBreak((Projectile) (Object) this, pos)) {
            ci.cancel();
        }
    }
}
