package dev.cotc.cotcwar.mixin.compat;

import com.simibubi.create.content.contraptions.AssemblyException;
import dev.cotc.cotcwar.MachineRules;
import dev.ryanhcode.sable.companion.math.BoundingBox3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * An Aeronautics ship can't be turned back into blocks over someone else's claim (that would build into it). The ship
 * counts as its home team's machine, like everywhere else.
 */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity")
public abstract class PhysicsAssemblerBlockEntityMixin {
    @Inject(method = "throwDisassemblyExceptions", at = @At("HEAD"))
    private void cotcwar$claims(ServerSubLevel ship, CallbackInfo ci) throws AssemblyException {
        Level level = ship.getLevel();
        BoundingBox3dc box = ship.boundingBox();
        BlockPos plotPos = ((net.minecraft.world.level.block.entity.BlockEntity) (Object) this).getBlockPos();
        int x0 = ((int) Math.floor(box.minX())) >> 4;
        int x1 = ((int) Math.floor(box.maxX())) >> 4;
        int z0 = ((int) Math.floor(box.minZ())) >> 4;
        int z1 = ((int) Math.floor(box.maxZ())) >> 4;
        if ((long) (x1 - x0 + 1) * (z1 - z0 + 1) > 1024) {
            return; // nonsense bounds: leave it to Aeronautics
        }
        int y = (int) Math.floor((box.minY() + box.maxY()) / 2);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                if (!MachineRules.mayEdit(level, plotPos, new BlockPos(cx * 16 + 8, y, cz * 16 + 8))) {
                    throw new AssemblyException(Component.translatableWithFallback("cotcwar.ship_in_claim",
                            "This ship is over someone else's claim: fly it out before placing it."));
                }
            }
        }
    }
}
