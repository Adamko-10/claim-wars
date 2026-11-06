package dev.cotc.cotcwar;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Declare-war PvP on top of FTB Teams and FTB Chunks (both required): you have to declare war to attack, and peaceful
 * teams can't be attacked or raided. Rules in {@link WarRules}, handlers in
 * {@link WarEvents}, commands in {@link WarCommands}, state in {@link WarData}, settings in {@link WarConfig}.
 */
@Mod(CotcWar.MODID)
public final class CotcWar {
    public static final String MODID = "cotcwar";

    public CotcWar(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, WarConfig.SPEC);
        modBus.addListener(FMLCommonSetupEvent.class, e -> {
            if (ModList.get().isLoaded("createbigcannons")) {
                dev.cotc.cotcwar.compat.CannonShots.register();
            }
            if (ModList.get().isLoaded("waystones")) {
                try {
                    dev.cotc.cotcwar.compat.WaystoneLock.install();
                } catch (LinkageError err) {
                    LogUtils.getLogger().warn("cotcwar: this Waystones version isn't supported, waystones work during fights");
                }
            }
            if (ModList.get().isLoaded("cotctweaks")) {
                try {
                    dev.cotc.cotcwar.compat.NukeHook.install();
                } catch (ReflectiveOperationException | RuntimeException | LinkageError err) {
                    LogUtils.getLogger().warn("cotcwar: the cotctweaks nuke hook isn't available in this version: nuke rule not applied");
                }
            }
        });
    }
}
