package dev.cotc.cotcwar.mixin.compat.pnc;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.cotc.cotcwar.compat.PncCompat;
import me.desht.pneumaticcraft.api.drone.IDrone;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIBlockInteraction;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Every drone program that works blocks in an area (dig, place, harvest, right-click, import / export, signs, liquids)
 * finds and works its blocks here. Harvesting and sign editing change the world without asking FTB Chunks, and
 * import / export reach straight into containers, so a claim the drone's owner can't use is skipped like a blocked spot.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.drone.ai.DroneAIBlockInteraction")
public abstract class DroneAIBlockInteractionMixin {
    @Shadow
    @Final
    protected IDrone drone;

    @WrapOperation(method = "canContinueToUse", at = @At(value = "INVOKE",
            target = "Lme/desht/pneumaticcraft/common/drone/ai/DroneAIBlockInteraction;isValidPosition(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean cotcwar$searchClaims(DroneAIBlockInteraction<?> self, BlockPos pos, Operation<Boolean> original) {
        return PncCompat.blockWorkAllowed(drone, pos, self) && original.call(self, pos);
    }

    @WrapOperation(method = "canContinueToUse", at = @At(value = "INVOKE",
            target = "Lme/desht/pneumaticcraft/common/drone/ai/DroneAIBlockInteraction;doBlockInteraction(Lnet/minecraft/core/BlockPos;D)Z"))
    private boolean cotcwar$workClaims(DroneAIBlockInteraction<?> self, BlockPos pos, double distSq, Operation<Boolean> original) {
        return PncCompat.blockWorkAllowed(drone, pos, self) && original.call(self, pos, distSq);
    }
}
