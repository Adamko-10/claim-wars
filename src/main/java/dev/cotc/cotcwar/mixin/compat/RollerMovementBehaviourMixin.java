package dev.cotc.cotcwar.mixin.compat;

import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create's roller neither breaks nor paves inside someone else's claim. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.actors.roller.RollerMovementBehaviour")
public abstract class RollerMovementBehaviourMixin {
    @Inject(method = {"visitNewPosition", "triggerPaver"}, at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(MovementContext context, BlockPos pos, CallbackInfo ci) {
        if (context.world != null && context.contraption != null && !MachineRules.mayEdit(context.world, context.contraption.anchor, pos)) {
            ci.cancel();
        }
    }
}
