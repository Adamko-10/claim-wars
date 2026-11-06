package dev.cotc.cotcwar.mixin.compat;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create: Dreams &amp; Desires' Gatling Breaker breaks blocks up to 15 blocks away without telling anyone, so it shot
 * straight through FTB Chunks claims. Now each shot asks like a pickaxe would (a block break event).
 */
@Pseudo
@Mixin(targets = "dev.lopyluna.dndesires.content.items.gatling_breaker.GatlingBreakerItem")
public abstract class GatlingBreakerItemMixin {
    @Inject(method = "breakBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;Z)Z"), cancellable = true)
    private void cotcwar$askFirst(Level level, ServerPlayer player, ItemStack stack, InteractionHand hand, boolean flag, CallbackInfo ci,
            @Local BlockPos pos, @Local BlockState state) {
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) {
            ci.cancel();
        }
    }
}
