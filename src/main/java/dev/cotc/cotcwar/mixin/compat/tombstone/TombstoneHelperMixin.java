package dev.cotc.cotcwar.mixin.compat.tombstone;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Corail Tombstone moves a player (tablets of Home / Recall / Cupidity / Assistance, Lost Tablet, Grave Key, the
 * {@code /tbteleportdeath} and {@code /tbacceptteleport} commands) through one helper. A player in a war fight isn't
 * moved: the helper hands the entity back where it stands and tells them. Hops shorter than
 * {@code [combat_log] short_teleport_blocks} (Dust of Frost) still work. The tablets and the key also refuse before they
 * are used up, see {@link TombstoneItemsMixin}; this is the net under everything else.
 */
@Pseudo
@Mixin(targets = "ovh.corail.tombstone.helper.Helper")
public abstract class TombstoneHelperMixin {
    @Inject(method = "teleport(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/server/level/ServerLevel;)Lnet/minecraft/world/entity/Entity;",
            at = @At("HEAD"), cancellable = true)
    private static void cotcwar$combatLock(Entity entity, double x, double y, double z, ServerLevel level,
            CallbackInfoReturnable<Entity> cir) {
        if (WarEvents.teleportRefused(entity, x, y, z, level)) {
            cir.setReturnValue(entity);
        }
    }
}
