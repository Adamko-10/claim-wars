package dev.cotc.cotcwar.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Remembers which block entity is ticking on the server right now, so the claim rules know where a machine stands when
 * it breaks a block, moves a contraption or reaches into a container ({@link MachineRules}).
 */
@Mixin(targets = "net.minecraft.world.level.chunk.LevelChunk$BoundTickingBlockEntity")
public abstract class BlockEntityTickMixin {
    @Shadow
    @Final
    private BlockEntity blockEntity;

    @WrapMethod(method = "tick")
    private void cotcwar$machineContext(Operation<Void> original) {
        Level level = blockEntity.getLevel();
        if (level == null || level.isClientSide) {
            original.call();
            return;
        }
        Level prevLevel = MachineRules.tickingLevel;
        BlockPos prevPos = MachineRules.tickingPos;
        MachineRules.tickingLevel = level;
        MachineRules.tickingPos = blockEntity.getBlockPos();
        try {
            original.call();
        } finally {
            MachineRules.tickingLevel = prevLevel;
            MachineRules.tickingPos = prevPos;
        }
    }
}
