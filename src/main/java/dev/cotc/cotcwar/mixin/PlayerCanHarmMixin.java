package dev.cotc.cotcwar.mixin;

import dev.cotc.cotcwar.WarRules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * {@code Player.canHarmPlayer} is what tamed wolves, cats and other mods' pets (Pet Skills, Tameable Circuit) ask
 * before going after a player. Answering with the war rules keeps them from even starting a fight the damage gate
 * would cancel anyway.
 */
@Mixin(Player.class)
public abstract class PlayerCanHarmMixin {
    @Inject(method = "canHarmPlayer", at = @At("HEAD"), cancellable = true)
    private void cotcwar$warRules(Player other, CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (other != null && self.level() instanceof ServerLevel level
                && WarRules.pvp(level.getServer(), level, self.getUUID(), self.blockPosition(), other.getUUID(), other.blockPosition())
                != WarRules.Verdict.ALLOWED) {
            cir.setReturnValue(false);
        }
    }
}
