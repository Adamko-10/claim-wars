package dev.cotc.cotcwar.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.contraptions.TranslatingContraption;
import com.simibubi.create.content.kinetics.base.BlockBreakingMovementBehaviour;
import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * A piston / gantry / pulley contraption with a drill in front treats a block it may break as no obstacle. A block in
 * someone else's claim is an obstacle now, so the contraption stops at the claim instead of grinding into it.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.ContraptionCollider")
public abstract class ContraptionColliderMixin {
    @WrapOperation(method = "isCollidingWithWorld", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/kinetics/base/BlockBreakingMovementBehaviour;canBreak(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean cotcwar$claims(BlockBreakingMovementBehaviour behaviour, Level level, BlockPos pos, BlockState state,
            Operation<Boolean> original, @Local(argsOnly = true) TranslatingContraption contraption) {
        return original.call(behaviour, level, pos, state) && MachineRules.mayEdit(level, contraption.anchor, pos);
    }
}
