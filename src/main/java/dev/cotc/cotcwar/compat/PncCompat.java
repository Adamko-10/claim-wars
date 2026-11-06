package dev.cotc.cotcwar.compat;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.cotc.cotcwar.MachineRules;
import dev.cotc.cotcwar.Owners;
import dev.cotc.cotcwar.Teams;
import dev.cotc.cotcwar.WarConfig;
import me.desht.pneumaticcraft.api.drone.IDrone;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIBlockCondition;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIEnergyExport;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIEnergyImport;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIExternalProgram;
import me.desht.pneumaticcraft.common.drone.ai.DroneAIForEachCoordinate;
import me.desht.pneumaticcraft.common.drone.ai.DroneEntityAIInventoryExport;
import me.desht.pneumaticcraft.common.drone.ai.DroneEntityAIInventoryImport;
import me.desht.pneumaticcraft.common.entity.drone.AmadroneEntity;
import me.desht.pneumaticcraft.common.util.fakeplayer.DroneFakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * PneumaticCraft: Repressurized (loaded only when it's installed). Drones work for a player, so FTB Chunks' rules for
 * that player decide what they may do in a claim; their attacks are their owner's. Used by the {@code mixin.compat.pnc}
 * mixins and by {@link Owners}.
 */
public final class PncCompat {
    private PncCompat() {
    }

    static boolean on(ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    /** The player a drone works for: its owner, an Amadron drone's buyer; null if nobody (a drone with no owner). */
    @Nullable
    public static UUID ownerOf(IDrone drone) {
        if (drone instanceof AmadroneEntity amadrone) {
            return playerNamed(amadrone.getServer(), amadrone.getBuyingPlayer());
        }
        UUID owner = drone.getOwnerUUID();
        if (owner == null || (drone instanceof Entity e && owner.equals(e.getUUID()))) {
            return null; // PNC gives an ownerless drone its own UUID
        }
        return owner;
    }

    @Nullable
    private static UUID playerNamed(@Nullable MinecraftServer server, @Nullable String name) {
        if (server == null || name == null || name.isEmpty()) {
            return null;
        }
        ServerPlayer online = server.getPlayerList().getPlayerByName(name);
        if (online != null) {
            return online.getUUID();
        }
        if (server.getProfileCache() == null) {
            return null;
        }
        return server.getProfileCache().get(name).map(p -> p.getId()).orElse(null);
    }

    /** A drone entity's owner, for the war rules (a drone is protected like its owner's pet). */
    @Nullable
    public static UUID ownerOfEntity(Entity e) {
        return e instanceof IDrone drone ? ownerOf(drone) : null;
    }

    /** The player behind a drone's fake player (its attacks, its minigun), or null for any other fake player. */
    @Nullable
    public static UUID fakePlayerOwner(Player p) {
        if (!(p instanceof DroneFakePlayer)) {
            return null;
        }
        UUID id = p.getGameProfile().getId();
        return id != null && Teams.idOfPlayer(id) != null ? id : null; // an ownerless drone's own UUID is nobody
    }

    /**
     * May this drone AI goal search or work the block at {@code pos}? Reading coordinates and block conditions is
     * always fine (containers are protected separately, see {@link MachineRules#mayReach}).
     */
    public static boolean blockWorkAllowed(IDrone drone, BlockPos pos, Object goal) {
        if (!on(WarConfig.DRONES_RESPECT_CLAIMS) || goal instanceof DroneAIForEachCoordinate || goal instanceof DroneAIBlockCondition) {
            return true;
        }
        Level level = drone.getDroneLevel();
        if (level == null || level.isClientSide) {
            return true;
        }
        int kind = goal instanceof DroneEntityAIInventoryImport || goal instanceof DroneEntityAIInventoryExport
                || goal instanceof DroneAIEnergyImport || goal instanceof DroneAIEnergyExport || goal instanceof DroneAIExternalProgram
                ? MachineRules.INTERACT
                : MachineRules.EDIT; // digging, placing, harvesting, right-clicking, signs, fluids (they can move source blocks)
        return MachineRules.mayPlayer(level, ownerOf(drone), pos, kind);
    }

    /** May this drone pick up {@code e} (entity import)? Not players (unless allowed), others' pets, or animals in claims. */
    public static boolean mayCarry(IDrone drone, Entity e) {
        if (e instanceof Player) {
            return on(WarConfig.DRONES_CARRY_PLAYERS);
        }
        if (!on(WarConfig.DRONES_RESPECT_CLAIMS)) {
            return true;
        }
        UUID owner = ownerOf(drone);
        UUID pet = Owners.ownerOf(e);
        if (pet != null && !pet.equals(owner)) {
            return false;
        }
        return MachineRules.mayPlayer(e.level(), owner, e.blockPosition(), MachineRules.ENTITY);
    }

    /** Pneumatic Helmet: may this player hack the block at {@code pos}? FTB Chunks' "interact with blocks" rule. */
    public static boolean mayHackBlock(Player player, BlockPos pos) {
        if (!on(WarConfig.HACKING_RESPECTS_CLAIMS) || !(player instanceof ServerPlayer sp)) {
            return true;
        }
        return claimCheck(() -> ClaimGuard.playerMay(sp, pos, MachineRules.INTERACT, null));
    }

    /** May this player hack {@code entity}? Not someone else's pet; not a mob standing in a claim they can't use. */
    public static boolean mayHackEntity(Player player, Entity entity) {
        if (!on(WarConfig.HACKING_RESPECTS_CLAIMS) || !(player instanceof ServerPlayer sp)) {
            return true;
        }
        UUID pet = Owners.ownerOf(entity);
        if (pet != null && !pet.equals(player.getUUID())) {
            return false;
        }
        return claimCheck(() -> ClaimGuard.playerMay(sp, entity.blockPosition(), MachineRules.ENTITY, entity));
    }

    /** A Vortex Cannon shot wants to break the block at {@code pos}: asks like the shooter's pickaxe would. */
    public static boolean vortexMayBreak(net.minecraft.world.entity.projectile.Projectile vortex, BlockPos pos) {
        Level level = vortex.level();
        if (level.isClientSide || !on(WarConfig.VORTEX_RESPECTS_CLAIMS)) {
            return true;
        }
        if (vortex.getOwner() instanceof ServerPlayer shooter) {
            return !net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                    new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, pos, level.getBlockState(pos), shooter)).isCanceled();
        }
        return MachineRules.mayPlayer(level, null, pos, MachineRules.EDIT);
    }

    private static boolean claimCheck(java.util.function.BooleanSupplier check) {
        return check.getAsBoolean();
    }

    /** One drone's tick starts: whatever it reaches into while ticking, it does for its owner (the mixin restores). */
    public static void enter(IDrone drone) {
        MachineRules.ownerLevel = drone.getDroneLevel();
        MachineRules.tickingOwner = ownerOf(drone);
        MachineRules.ownerContext = on(WarConfig.DRONES_RESPECT_CLAIMS);
    }
}
