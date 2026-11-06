package dev.cotc.cotcwar.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.UUID;
import dev.cotc.cotcwar.WarRules;
import net.minecraft.world.entity.Entity;

/**
 * Optional integration with the companion mod "CoTC Tweaks" (mod id {@code cotctweaks}), which keeps Create: Defensive's
 * nuke out of every FTB Chunks claim and exposes {@code NukeGuard.claimOverride}. This lets the first nuke of a war into
 * the claims of a team at war (see {@code raids.nukes_per_war}). Done by reflection so this mod compiles and runs without
 * that mod; it is only called when it is installed.
 */
public final class NukeHook {
    private NukeHook() {
    }

    public static void install() throws ReflectiveOperationException {
        Field field = Class.forName("dev.cotc.cotctweaks.NukeGuard").getField("claimOverride");
        Class<?> type = field.getType();
        Object override = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (!method.getName().equals("nukeMayHit")) {
                return method.getDefaultValue();
            }
            net.minecraft.server.level.ServerLevel level = (net.minecraft.server.level.ServerLevel) args[0];
            net.minecraft.core.BlockPos pos = (net.minecraft.core.BlockPos) args[1];
            Entity nuke = (Entity) args[2];
            UUID team = WarRules.claimTeam(level, pos);
            return team != null && WarRules.nukeAllowed(level.getServer(), team, nuke == null ? null : nuke.getUUID());
        });
        field.set(null, override);
    }
}
