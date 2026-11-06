package dev.cotc.cotcwar.mixin.compat.tombstone;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The Tombstone items that take their user somewhere (Tablet of Home, Recall and Cupidity, Lost Tablet, Grave Key):
 * {@code ItemCastableMagic.finishUsingItem} calls {@code doEffects} when the casting ends and uses the item up only if
 * it answers true. During a war fight it answers false at once (with the "no teleporting for N more seconds" message),
 * so the item is kept and goes on a 10 tick cooldown. Tablet of Assistance only sends a request; whoever it teleports
 * is stopped by {@link TombstoneHelperMixin}.
 */
@Pseudo
@Mixin(targets = {
        "ovh.corail.tombstone.item.ItemTabletOfHome",
        "ovh.corail.tombstone.item.ItemTabletOfRecall",
        "ovh.corail.tombstone.item.ItemTabletOfCupidity",
        "ovh.corail.tombstone.item.ItemLostTablet",
        "ovh.corail.tombstone.item.ItemGraveKey"
})
public abstract class TombstoneItemsMixin {
    @Inject(method = "doEffects", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(ServerLevel level, ServerPlayer player, ItemStack stack, LivingEntity target,
            CallbackInfoReturnable<Boolean> cir) {
        if (WarEvents.teleportLocked(player)) {
            cir.setReturnValue(false);
        }
    }
}
