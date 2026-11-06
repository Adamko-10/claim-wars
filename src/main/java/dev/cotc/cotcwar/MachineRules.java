package dev.cotc.cotcwar;

import java.util.UUID;
import javax.annotation.Nullable;
import dev.cotc.cotcwar.compat.ClaimGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * Machines and FTB Chunks claims. FTB Chunks guards claims through player events, so anything that changes blocks or
 * reaches into containers without a player slips past it: Create drills and saws (standing or on contraptions and
 * Aeronautics ships), rollers, harvesters, borehead bearings, contraptions and ships that pick up claimed blocks,
 * schematicannons, pipes and funnels next to a claimed chest. The rule here: a machine may do that in a claim only if
 * it stands in the same team's claim (or the claim's team made its claims public, or allied the machine team's owner).
 * An Aeronautics ship counts as standing where it was assembled.
 * <p>
 * "Where the machine stands" comes from the block entity that is ticking right now (set around every block entity
 * tick, see {@code mixin.BlockEntityTickMixin}) or, for contraptions and ships assembled outside a tick, from where the
 * assembly started.
 * <p>
 * PneumaticCraft drones are entities that work for a player, not machines standing in a claim: while one ticks, its
 * owner is remembered ({@link #tickingOwner}) and FTB Chunks' rule for that player decides what it may reach.
 */
public final class MachineRules {
    static final boolean SABLE = ModList.get().isLoaded("sable");

    @Nullable
    public static Level tickingLevel;
    @Nullable
    public static BlockPos tickingPos;
    @Nullable
    public static Level assemblyLevel;
    @Nullable
    public static BlockPos assemblyPos;

    /** A PneumaticCraft drone is ticking right now in {@link #ownerLevel}: whom it works for (null = nobody). */
    public static boolean ownerContext;
    @Nullable
    public static Level ownerLevel;
    @Nullable
    public static UUID tickingOwner;

    /** What a machine wants to do in a claim: change blocks, use blocks / containers, or handle an entity. */
    public static final int EDIT = 0;
    public static final int INTERACT = 1;
    public static final int ENTITY = 2;

    private MachineRules() {
    }

    private static boolean on(net.neoforged.neoforge.common.ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return false; // config not loaded yet
        }
    }

    /** May a machine at {@code machine} break, harvest or place the block at {@code target}? */
    public static boolean mayEdit(Level level, @Nullable BlockPos machine, BlockPos target) {
        return !on(WarConfig.MACHINES_RESPECT_CLAIMS) || check(level, machine, target, true);
    }

    /**
     * Contraption and ship assembly: may the block at {@code target} be moved? The machine is the block entity ticking
     * right now, or else where the assembly started; with neither, it's allowed.
     */
    public static boolean mayMove(Level level, BlockPos target) {
        if (!on(WarConfig.MACHINES_RESPECT_CLAIMS)) {
            return true;
        }
        BlockPos m = tickingLevel == level ? tickingPos : null;
        if (m == null && assemblyLevel == level) {
            m = assemblyPos;
        }
        return m == null || check(level, m, target, true);
    }

    /**
     * May whatever is asking reach the container (item, fluid, energy handler) at {@code target}? The asker is the block
     * entity ticking right now, or else the block on the {@code context} side of the target.
     */
    public static boolean mayReach(Level level, BlockPos target, @Nullable Object context) {
        if (level.isClientSide || !on(WarConfig.AUTOMATION_RESPECTS_CLAIMS)) {
            return true;
        }
        if (ownerContext && ownerLevel == level) {
            return checkPlayer(level, tickingOwner, target, INTERACT);
        }
        BlockPos m = tickingLevel == level ? tickingPos : null;
        if (m == null && context instanceof Direction d) {
            m = target.relative(d);
        }
        return m == null || check(level, m, target, false);
    }

    private static boolean check(Level level, @Nullable BlockPos machine, BlockPos target, boolean edit) {
        if (level == null || level.isClientSide || machine == null) {
            return true;
        }
        if ((machine.getX() >> 4) == (target.getX() >> 4) && (machine.getZ() >> 4) == (target.getZ() >> 4)) {
            return true; // same chunk, same claim
        }
        return ClaimGuard.allowed(level, homeTeam(level, machine), target, edit);
    }

    /**
     * May something working for {@code owner} (a drone's owner; null = nobody) do {@code kind} ({@link #EDIT},
     * {@link #INTERACT}, {@link #ENTITY}) at {@code target}? FTB Chunks' rule for that player.
     */
    public static boolean mayPlayer(Level level, @Nullable UUID owner, BlockPos target, int kind) {
        return level == null || level.isClientSide || checkPlayer(level, owner, target, kind);
    }

    private static boolean checkPlayer(Level level, @Nullable UUID owner, BlockPos target, int kind) {
        return ClaimGuard.playerMay(level, owner, target, kind);
    }

    /**
     * The team whose claim the block entity ticking right now stands in (a sentry turret, a deployer: whatever is hitting
     * someone through a fake player), or null.
     */
    @Nullable
    public static UUID machineTeam(Level level) {
        if (tickingLevel != level || tickingPos == null) {
            return null;
        }
        return homeTeam(level, tickingPos);
    }

    /** The team whose claim the machine stands in: for a block on an Aeronautics ship, the ship's home. */
    @Nullable
    public static UUID homeTeam(Level level, BlockPos machine) {
        if (SABLE && level.getServer() != null) {
            try {
                UUID ship = dev.cotc.cotcwar.compat.SableShips.shipAt(level, machine);
                if (ship != null) {
                    return WarData.get(level.getServer()).shipHomes.get(ship);
                }
            } catch (LinkageError | RuntimeException e) {
                // Sable changed: fall through to the plain claim
            }
        }
        return WarRules.claimTeam(level, machine);
    }

    /** A ship was just assembled by the block at {@code assembler}: it belongs where that block stands. */
    public static void shipAssembled(Level level, UUID ship, BlockPos assembler) {
        if (level.getServer() == null) {
            return;
        }
        UUID home = homeTeam(level, assembler);
        WarData data = WarData.get(level.getServer());
        if (home == null) {
            data.shipHomes.remove(ship);
        } else {
            data.shipHomes.put(ship, home);
        }
        data.setDirty();
    }
}
