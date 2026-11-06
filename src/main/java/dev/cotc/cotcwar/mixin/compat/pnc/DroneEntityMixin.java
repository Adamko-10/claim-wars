package dev.cotc.cotcwar.mixin.compat.pnc;

import java.util.UUID;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.cotc.cotcwar.MachineRules;
import dev.cotc.cotcwar.compat.PncCompat;
import me.desht.pneumaticcraft.api.drone.IDrone;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * While a drone ticks, whatever container, tank or battery it reaches into (logistics, import / export, crafting...)
 * is reached for its owner: {@link MachineRules#mayReach} then follows FTB Chunks' rules for that player.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.entity.drone.DroneEntity")
public abstract class DroneEntityMixin {
    @WrapMethod(method = "tick")
    private void cotcwar$ownerContext(Operation<Void> original) {
        Level level = ((Entity) (Object) this).level();
        if (level.isClientSide) {
            original.call();
            return;
        }
        boolean prevOn = MachineRules.ownerContext;
        Level prevLevel = MachineRules.ownerLevel;
        UUID prevOwner = MachineRules.tickingOwner;
        PncCompat.enter((IDrone) this);
        try {
            original.call();
        } finally {
            MachineRules.ownerContext = prevOn;
            MachineRules.ownerLevel = prevLevel;
            MachineRules.tickingOwner = prevOwner;
        }
    }
}
