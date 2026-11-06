package dev.cotc.cotcwar.mixin.compat;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cotc.cotcwar.MachineRules;
import dev.simulated_team.simulated.util.SimAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Aeronautics ship assembly ({@code assembleFromSingleBlock(level, firstBlock, assembler, ...)}): the assembler is the
 * machine for the claim check, and the new ship's home is the claim the assembler stands in.
 */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.util.SimAssemblyHelper")
public abstract class SimAssemblyHelperMixin {
    @WrapMethod(method = "assembleFromSingleBlock")
    private static SimAssemblyHelper.AssemblyResult cotcwar$home(Level level, BlockPos first, BlockPos assembler, boolean a, boolean b,
            Operation<SimAssemblyHelper.AssemblyResult> original) {
        if (level == null || level.isClientSide) {
            return original.call(level, first, assembler, a, b);
        }
        Level prevLevel = MachineRules.assemblyLevel;
        BlockPos prevPos = MachineRules.assemblyPos;
        MachineRules.assemblyLevel = level;
        MachineRules.assemblyPos = assembler;
        try {
            SimAssemblyHelper.AssemblyResult result = original.call(level, first, assembler, a, b);
            if (result != null && result.subLevel() != null) {
                MachineRules.shipAssembled(level, result.subLevel().getUniqueId(), assembler);
            }
            return result;
        } finally {
            MachineRules.assemblyLevel = prevLevel;
            MachineRules.assemblyPos = prevPos;
        }
    }
}
