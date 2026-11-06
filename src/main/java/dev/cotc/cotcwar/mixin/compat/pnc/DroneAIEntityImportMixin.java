package dev.cotc.cotcwar.mixin.compat.pnc;

import dev.cotc.cotcwar.compat.PncCompat;
import me.desht.pneumaticcraft.api.drone.IDrone;
import me.desht.pneumaticcraft.common.drone.ai.DroneEntityBase;
import me.desht.pneumaticcraft.common.drone.progwidgets.IEntityProvider;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Drones picking up entities: no players (no drone taxis), no one else's pets, no animals out of someone's claim. */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.drone.ai.DroneAIEntityImport")
public abstract class DroneAIEntityImportMixin extends DroneEntityBase<IEntityProvider, Entity> {
    private DroneAIEntityImportMixin(IDrone drone, IEntityProvider widget) {
        super(drone, widget);
    }

    @Inject(method = "isEntityValid", at = @At("HEAD"), cancellable = true)
    private void cotcwar$carryRules(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (drone != null && !PncCompat.mayCarry(drone, entity)) {
            cir.setReturnValue(false);
        }
    }
}
