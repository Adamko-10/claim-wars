package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.bunten.enderscape.item.MirrorContext;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Enderscape's linked Mirror teleports its user to the place it is linked to (any distance): not during a war fight. Two
 * doors lead to {@code MirrorItem.teleport}: the right click ({@code use}) and a dispenser holding a linked mirror, which
 * teleports whoever stands in front of it. {@code use} is refused first, with the message; {@code teleport} is the net
 * under the dispenser.
 */
@Pseudo
@Mixin(targets = "net.bunten.enderscape.item.MirrorItem")
public abstract class EnderscapeMirrorMixin {
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(Level level, Player player, InteractionHand hand,
            CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && WarEvents.teleportLocked(sp)) {
            cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
        }
    }

    @Inject(method = "teleport", at = @At("HEAD"), cancellable = true)
    private static void cotcwar$combatLockDispenser(MirrorContext context, boolean fuel, CallbackInfoReturnable<Boolean> cir) {
        if (context.user() instanceof ServerPlayer sp && WarEvents.teleportLocked(sp)) {
            cir.setReturnValue(false);
        }
    }
}
