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

/**
 * Create asks this for every block a contraption would pick up (pistons, bearings, gantries, pulleys, minecarts,
 * trains): a block in someone else's claim can't be moved, so nobody can pull a claimed chest out with a sticky
 * piston or swing a claimed wall away on a bearing.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.api.contraption.BlockMovementChecks")
public abstract class BlockMovementChecksMixin {
    @Inject(method = "isMovementAllowed", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$claims(BlockState state, Level level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (level != null && !level.isClientSide && !MachineRules.mayMove(level, pos)) {
            cir.setReturnValue(false);
        }
    }
}
