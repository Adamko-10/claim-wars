package dev.cotc.cotcwar.mixin.compat.pnc;

import dev.cotc.cotcwar.compat.PncCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Pneumatic Helmet hacking (doors, levers, buttons, TNT, spawners, dispensers, tamed animals, horses, villagers...)
 * never asked FTB Chunks. On the server a block or mob the hacker may not touch has nothing to hack, so the hack never
 * completes; someone else's pet can't be hacked at all.
 */
@Pseudo
@Mixin(targets = "me.desht.pneumaticcraft.common.hacking.HackManager")
public abstract class HackManagerMixin {
    @Inject(method = "getHackableForBlock", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$blockClaims(Level level, BlockPos pos, Player player, CallbackInfoReturnable<Object> cir) {
        if (!level.isClientSide && !PncCompat.mayHackBlock(player, pos)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getHackableForEntity", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$entityClaims(Entity entity, Player player, CallbackInfoReturnable<Object> cir) {
        if (!player.level().isClientSide && !PncCompat.mayHackEntity(player, entity)) {
            cir.setReturnValue(null);
        }
    }
}
