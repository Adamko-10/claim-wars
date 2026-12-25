package dev.cotc.cotcwar;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * FTB Essentials' teleports with the real mod. Its classes are only looked up by name here, so that the same tests run with a
 * version from before 2101.1.10 and with a newer one. Joining alone was enough to crash 0.3.1.
 */
@GameTestHolder(CotcWar.MODID)
@PrefixGameTestTemplate(false)
public final class EssentialsTests {
    private static final String UTIL = "dev.ftb.mods.ftbessentials.util.";
    private static final BlockPos START = new BlockPos(1, 2, 1);
    private static final BlockPos GOAL = new BlockPos(7, 2, 7);

    @GameTest(template = "empty")
    public static void teleportsWithoutAFight(GameTestHelper helper) throws Exception {
        ServerPlayer player = join(helper);
        helper.assertTrue(teleport(helper, player, 0), "FTB Essentials refused a teleport without a fight");
        helper.assertTrue(isAt(helper, player, GOAL), "The player did not arrive");
        leave(helper, player);
    }

    @GameTest(template = "empty")
    public static void noTeleportInAFight(GameTestHelper helper) throws Exception {
        ServerPlayer player = join(helper);
        WarEvents.LAST_COMBAT.put(player.getUUID(), WarRules.now());
        helper.assertFalse(teleport(helper, player, 0), "The teleport went through during a fight");
        helper.assertTrue(isAt(helper, player, START), "The player was moved during a fight");
        leave(helper, player);
    }

    @GameTest(template = "empty", timeoutTicks = 1_000_000)
    public static void aFightStopsAWaitingTeleport(GameTestHelper helper) throws Exception {
        ServerPlayer player = join(helper);
        helper.assertTrue(teleport(helper, player, 1), "The waiting time did not begin");
        WarEvents.LAST_COMBAT.put(player.getUUID(), WarRules.now());
        afterRealSeconds(helper, 3, () -> {
            helper.assertTrue(isAt(helper, player, START), "The waiting teleport went through during a fight");
            leave(helper, player);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 1_000_000)
    public static void aWaitingTeleportArrivesWithoutAFight(GameTestHelper helper) throws Exception {
        ServerPlayer player = join(helper);
        helper.assertTrue(teleport(helper, player, 1), "The waiting time did not begin");
        afterRealSeconds(helper, 3, () -> {
            helper.assertTrue(isAt(helper, player, GOAL), "The waiting teleport never arrived, the player is at "
                    + helper.relativeVec(player.position()));
            leave(helper, player);
        });
    }

    /** Asks FTB Essentials itself, as /home does. True if it says yes. */
    private static boolean teleport(GameTestHelper helper, ServerPlayer player, int waitSeconds) throws Exception {
        Class<?> dataType = Class.forName(UTIL + "FTBEPlayerData");
        Class<?> posType = Class.forName(UTIL + "TeleportPos");
        Class<?> type = Class.forName(UTIL + "WarmupCooldownTeleporter");
        Object data = ((Optional<?>) dataType.getMethod("getOrCreate", Player.class).invoke(null, player)).orElseThrow();
        Object goal = posType.getConstructor(ResourceKey.class, BlockPos.class)
                .newInstance(helper.getLevel().dimension(), helper.absolutePos(GOAL));
        ToIntFunction<ServerPlayer> none = p -> 0;
        ToIntFunction<ServerPlayer> wait = p -> waitSeconds;
        Object teleporter = type.getConstructor(dataType, ToIntFunction.class, ToIntFunction.class).newInstance(data, none, wait);
        var method = type.getMethod("teleport", ServerPlayer.class, Function.class);
        Function<ServerPlayer, Object> where = p -> goal;
        Object answer = method.invoke(teleporter, player, where);
        return (boolean) method.getReturnType().getMethod("isSuccess").invoke(answer);
    }

    /** FTB Essentials waits in real time, and the test server's ticks run faster than that. */
    private static void afterRealSeconds(GameTestHelper helper, int seconds, Runnable then) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        boolean[] ran = {false};
        helper.onEachTick(() -> {
            if (!ran[0] && System.currentTimeMillis() >= end) {
                ran[0] = true;
                then.run();
            }
        });
    }

    private static boolean isAt(GameTestHelper helper, ServerPlayer player, BlockPos feet) {
        return player.position().distanceTo(Vec3.atBottomCenterOf(helper.absolutePos(feet))) < 2;
    }

    /** A real player who logged in like anybody else. */
    private static ServerPlayer join(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        GameProfile profile = new GameProfile(id, "cw" + id.toString().substring(0, 8));
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(START));
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0, 0);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        WarEvents.LAST_COMBAT.remove(player.getUUID()); // or leaving would kill them for combat logging
        player.server.getPlayerList().remove(player);
        helper.succeed();
    }
}
