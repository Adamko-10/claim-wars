package dev.cotc.cotcwar.mixin.compat;

import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A schematicannon skips (doesn't place or replace) blocks in someone else's claim. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity")
public abstract class SchematicannonBlockEntityMixin {
    @Inject(method = "shouldPlace", at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(BlockPos pos, BlockState state, BlockEntity be, BlockState toReplace, BlockState toReplaceOther,
            boolean isNormalCube, CallbackInfoReturnable<Boolean> cir) {
        BlockEntity self = (BlockEntity) (Object) this;
        if (self.getLevel() != null && !MachineRules.mayEdit(self.getLevel(), self.getBlockPos(), pos)) {
            cir.setReturnValue(false);
        }
    }
}
