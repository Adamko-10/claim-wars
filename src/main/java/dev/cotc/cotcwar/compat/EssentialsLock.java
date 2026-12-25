package dev.cotc.cotcwar.compat;

import com.mojang.logging.LogUtils;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;

/**
 * Makes FTB Essentials' own "this teleport failed" answer without naming its class: FTB Essentials 2101.1.10 moved that class,
 * and a hook that named the old place stopped every player from joining.
 */
public final class EssentialsLock {
    /** Where the class is: since 2101.1.10, and before. */
    private static final String[] PLACES = {
            "dev.ftb.mods.ftbessentials.api.TeleportResult",
            "dev.ftb.mods.ftbessentials.util.TeleportPos$TeleportResult"
    };
    @Nullable
    private static final MethodHandle FAILED = find();

    private EssentialsLock() {
    }

    /** The answer "failed, because of {@code why}", or null if this FTB Essentials has no such answer: then nothing is stopped. */
    @Nullable
    public static Object failed(Component why) {
        if (FAILED == null) {
            return null;
        }
        try {
            return FAILED.invoke(why);
        } catch (Throwable t) {
            LogUtils.getLogger().warn("cotcwar: could not stop an FTB Essentials teleport", t);
            return null;
        }
    }

    @Nullable
    private static MethodHandle find() {
        for (String place : PLACES) {
            try {
                Class<?> result = Class.forName(place, true, EssentialsLock.class.getClassLoader());
                return MethodHandles.publicLookup().findStatic(result, "failed", MethodType.methodType(result, Component.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                // Not there: the next place.
            }
        }
        LogUtils.getLogger().warn("cotcwar: this FTB Essentials version isn't supported: a teleport whose waiting time began before "
                + "a fight still goes through. Typing the command during a fight stays blocked.");
        return null;
    }
}
