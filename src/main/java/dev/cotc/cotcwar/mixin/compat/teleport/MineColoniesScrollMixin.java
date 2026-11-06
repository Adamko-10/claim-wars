package dev.cotc.cotcwar.mixin.compat.teleport;

import dev.cotc.cotcwar.WarEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** MineColonies' Scroll of Town Portal and Scroll of Area Teleport: in a war fight the scroll is read but not used up. */
@Pseudo
@Mixin(targets = {
        "com.minecolonies.core.items.ItemScrollColonyTP",
        "com.minecolonies.core.items.ItemScrollColonyAreaTP"
})
public abstract class MineColoniesScrollMixin {
    @Inject(method = "onItemUseSuccess", at = @At("HEAD"), cancellable = true)
    private void cotcwar$combatLock(ItemStack stack, Level level, ServerPlayer player, CallbackInfoReturnable<ItemStack> cir) {
        if (WarEvents.teleportLocked(player)) {
            cir.setReturnValue(stack);
        }
    }
}
