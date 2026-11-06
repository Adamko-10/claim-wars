package dev.cotc.cotcwar.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Drills, saws, rollers and bores on a moving contraption: no breaking into someone else's claim. The contraption
 * "stands" at its anchor (where it was assembled; for one on an Aeronautics ship, the ship's home).
 * {@code destroyBlock} is checked too because Sable calls it straight for ship / world crossings.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour")
public abstract class BlockBreakingMovementBehaviourMixin {
    @Inject(method = {"visitNewPosition", "destroyBlock"}, at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(MovementContext context, BlockPos pos, CallbackInfo ci) {
        if (context.world != null && context.contraption != null && !MachineRules.mayEdit(context.world, context.contraption.anchor, pos)) {
            ci.cancel();
        }
    }
}
