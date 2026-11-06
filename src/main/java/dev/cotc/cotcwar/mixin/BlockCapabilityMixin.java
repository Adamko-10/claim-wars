package dev.cotc.cotcwar.mixin;

import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every block item / fluid / energy handler lookup goes through here (pipes, funnels, hoppers, arms, buses, caches).
 * A machine that doesn't stand in the claim's team's claim gets nothing back ({@link MachineRules#mayReach}).
 */
@Mixin(BlockCapability.class)
public abstract class BlockCapabilityMixin {
    @Inject(method = "getCapability(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Ljava/lang/Object;)Ljava/lang/Object;",
            at = @At("HEAD"), cancellable = true)
    private void cotcwar$claims(Level level, BlockPos pos, BlockState state, BlockEntity be, Object context, CallbackInfoReturnable<Object> cir) {
        Object self = this;
        if ((self == Capabilities.ItemHandler.BLOCK || self == Capabilities.FluidHandler.BLOCK || self == Capabilities.EnergyStorage.BLOCK)
                && !MachineRules.mayReach(level, pos, context)) {
            cir.setReturnValue(null);
        }
    }
}
