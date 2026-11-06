package dev.cotc.cotcwar.mixin.compat;

import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Aeronautics ship assembly can't take blocks from someone else's claim (it has its own movement check). */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.util.assembly.SimAssemblyContraption")
public abstract class SimAssemblyContraptionMixin {
    @Inject(method = "movementAllowed", at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (level != null && !level.isClientSide && !MachineRules.mayMove(level, pos)) {
            cir.setReturnValue(false);
        }
    }
}
