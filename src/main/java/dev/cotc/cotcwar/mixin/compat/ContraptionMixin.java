package dev.cotc.cotcwar.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cotc.cotcwar.MachineRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Where a contraption's assembly starts, for assemblies that don't happen in a block entity tick (minecart assemblers,
 * train stations): see {@link MachineRules#mayMove}.
 */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.contraptions.Contraption")
public abstract class ContraptionMixin {
    @WrapMethod(method = "searchMovedStructure")
    private boolean cotcwar$assemblyStart(Level level, BlockPos pos, Direction forced, Operation<Boolean> original) {
        if (MachineRules.assemblyPos != null || level == null || level.isClientSide) {
            return original.call(level, pos, forced);
        }
        MachineRules.assemblyLevel = level;
        MachineRules.assemblyPos = pos;
        try {
            return original.call(level, pos, forced);
        } finally {
            MachineRules.assemblyLevel = null;
            MachineRules.assemblyPos = null;
        }
    }
}
