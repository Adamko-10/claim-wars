package dev.cotc.cotcwar;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Who is behind an entity that hurt something. Follows projectiles to their shooter, TNT / evoker fangs / potion clouds
 * to whoever started them, mob parts to the mob, boss attack entities to the boss (Pet Skills' resolver, when
 * installed), pets to their owner (vanilla tamed animals, Saint's Dragons, Pet Skills' subdued mobs and tamed bosses,
 * Tombstone servants, Circuits, PneumaticCraft drones), mounts to their rider, lightning to the player who called it,
 * a drone's fake player (its attacks, its minigun) to the drone's owner.
 */
public final class Owners {
    private static final MethodHandle PET_SKILLS_OWNER = petSkills("PetSkills", "ownerOf", UUID.class);
    private static final MethodHandle PET_SKILLS_CONTROLLER = petSkills("TamedBosses", "controllerOf", Entity.class);
    private static final boolean PNC = ModList.get().isLoaded("pneumaticcraft");

    private Owners() {
    }

    private static MethodHandle petSkills(String cls, String method, Class<?> ret) {
        if (!ModList.get().isLoaded("petskills")) {
            return null;
        }
        try {
            Class<?> c = Class.forName("dev.cotc.petskills." + cls);
            return MethodHandles.publicLookup().findStatic(c, method, MethodType.methodType(ret, Entity.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    public enum Kind {
        /** A player, or something of a player's. */
        PLAYER,
        /** A machine standing in for a player (Create deployers and the like): no team. */
        FAKE_PLAYER,
        /** A mob (wild, or not traceable to a player). */
        MOB,
        /** An entity nobody can be traced from (a cannon shell, a TNT minecart, a falling anvil). */
        UNKNOWN,
        /** No entity at all (fall, lava, a dispenser-free fire...). */
        NONE
    }

    public record Source(Kind kind, @Nullable UUID player) {
        static final Source NONE = new Source(Kind.NONE, null);
        static final Source MOB = new Source(Kind.MOB, null);
        static final Source UNKNOWN = new Source(Kind.UNKNOWN, null);
        static final Source FAKE = new Source(Kind.FAKE_PLAYER, null);
    }

    public static Source classify(@Nullable Entity e) {
        if (e == null) {
            return Source.NONE;
        }
        for (int depth = 0; e != null && depth < 8; depth++) {
            if (e instanceof Player p) {
                if (!p.isFakePlayer()) {
                    return new Source(Kind.PLAYER, p.getUUID());
                }
                // machines (Create deployers...) stand in for players with a fake one; a drone's is its owner's
                UUID behind = droneOwner(p);
                return behind != null ? new Source(Kind.PLAYER, behind) : Source.FAKE;
            }
            if (e instanceof PartEntity<?> part) {
                e = part.getParent();
                continue;
            }
            if (e instanceof LightningBolt bolt) {
                if (bolt.getCause() == null) {
                    return Source.UNKNOWN;
                }
                e = bolt.getCause();
                continue;
            }
            if (e instanceof Projectile proj) {
                Entity shooter = proj.getOwner();
                if (shooter == null) {
                    return Source.UNKNOWN;
                }
                e = shooter;
                continue;
            }
            UUID owner = ownerOf(e);
            if (owner != null) {
                return new Source(Kind.PLAYER, owner);
            }
            if (e instanceof TraceableEntity traceable && traceable.getOwner() != null) {
                e = traceable.getOwner();
                continue;
            }
            if (e.getControllingPassenger() instanceof Player rider && !rider.isFakePlayer()) {
                return new Source(Kind.PLAYER, rider.getUUID());
            }
            if (e instanceof LivingEntity) {
                return Source.MOB;
            }
            Entity controller = controllerOf(e);
            if (controller != null && controller != e) {
                e = controller;
                continue;
            }
            return Source.UNKNOWN;
        }
        return Source.UNKNOWN;
    }

    /** The player behind an entity (see {@link #classify}), or null. */
    @Nullable
    public static UUID playerBehind(@Nullable Entity e) {
        Source s = classify(e);
        return s.kind() == Kind.PLAYER ? s.player() : null;
    }

    @Nullable
    private static UUID droneOwner(Player fake) {
        if (!PNC) {
            return null;
        }
        try {
            return dev.cotc.cotcwar.compat.PncCompat.fakePlayerOwner(fake);
        } catch (LinkageError | RuntimeException ex) {
            return null;
        }
    }

    @Nullable
    private static Entity controllerOf(Entity e) {
        if (PET_SKILLS_CONTROLLER == null) {
            return null;
        }
        try {
            return (Entity) PET_SKILLS_CONTROLLER.invokeExact(e);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The owner of a pet or tamed mob (a player UUID, online or not), or null. */
    @Nullable
    public static UUID ownerOf(@Nullable Entity e) {
        if (e == null || e instanceof Player) {
            return null;
        }
        if (PET_SKILLS_OWNER != null) {
            try {
                UUID u = (UUID) PET_SKILLS_OWNER.invokeExact(e);
                if (u != null) {
                    return u;
                }
            } catch (Throwable ignored) {
                // fall through
            }
        }
        if (e instanceof OwnableEntity ownable) {
            return ownable.getOwnerUUID();
        }
        if (PNC) {
            try {
                return dev.cotc.cotcwar.compat.PncCompat.ownerOfEntity(e); // a PneumaticCraft drone
            } catch (LinkageError | RuntimeException ex) {
                return null;
            }
        }
        return null;
    }
}
