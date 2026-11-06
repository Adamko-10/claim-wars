package dev.cotc.cotcwar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Personal truces: one player offers another (an enemy in a running war) to stop fighting for the rest of that war. The
 * agreement is stored in the war ({@link WarData.War#personalTruces}); open offers are only kept in memory.
 */
@EventBusSubscriber(modid = CotcWar.MODID)
public final class Truces {
    public record Offer(UUID from, UUID to, long expires) {
    }

    /** sender -> their one open offer. */
    private static final Map<UUID, Offer> OFFERS = new HashMap<>();

    private Truces() {
    }

    /** The wars in which these two are enemies right now. */
    static List<WarData.War> enemyWars(MinecraftServer server, UUID a, UUID b) {
        return WarData.get(server).activeWarsBetween(a, Teams.idOfPlayer(a), b, Teams.idOfPlayer(b), WarRules.now());
    }

    public static boolean truced(MinecraftServer server, UUID a, UUID b) {
        List<WarData.War> wars = enemyWars(server, a, b);
        String key = WarData.pairKey(a, b);
        for (WarData.War w : wars) {
            if (!w.personalTruces.contains(key)) {
                return false;
            }
        }
        return !wars.isEmpty();
    }

    @Nullable
    public static Offer offerFrom(UUID from) {
        Offer o = OFFERS.get(from);
        if (o != null && o.expires() <= WarRules.now()) {
            OFFERS.remove(from);
            return null;
        }
        return o;
    }

    /** Offers made to {@code to} that are still open. */
    public static List<Offer> offersTo(UUID to) {
        List<Offer> out = new ArrayList<>();
        for (UUID from : new ArrayList<>(OFFERS.keySet())) {
            Offer o = offerFrom(from);
            if (o != null && o.to().equals(to)) {
                out.add(o);
            }
        }
        return out;
    }

    public static Offer offer(UUID from, UUID to) {
        Offer o = new Offer(from, to, WarRules.now() + WarConfig.TRUCE_OFFER_SECONDS.get() * 1000L);
        OFFERS.put(from, o);
        return o;
    }

    public static void cancel(UUID from) {
        OFFERS.remove(from);
    }

    /** Writes the truce into every war the two are enemies in and drops any offers between them. Returns how many wars. */
    public static int make(MinecraftServer server, UUID a, UUID b) {
        WarData data = WarData.get(server);
        String key = WarData.pairKey(a, b);
        int n = 0;
        for (WarData.War w : enemyWars(server, a, b)) {
            if (w.personalTruces.add(key)) {
                n++;
            }
        }
        OFFERS.remove(a);
        OFFERS.remove(b);
        data.setDirty();
        return n;
    }

    /** Removes the truce between two players from every war. */
    public static boolean remove(MinecraftServer server, UUID a, UUID b) {
        WarData data = WarData.get(server);
        String key = WarData.pairKey(a, b);
        boolean any = false;
        for (WarData.War w : data.wars) {
            any |= w.personalTruces.remove(key);
        }
        if (any) {
            data.setDirty();
        }
        return any;
    }

    /** The chat line with clickable [Accept] / [Decline] that the receiver gets. */
    public static Component offerLine(String senderName) {
        MutableComponent accept = WarEvents.msg("cotcwar.truce.accept_btn", "[Accept]").copy().withStyle(s -> s
                .withColor(ChatFormatting.GREEN).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/war truce accept " + senderName)));
        MutableComponent decline = WarEvents.msg("cotcwar.truce.decline_btn", "[Decline]").copy().withStyle(s -> s
                .withColor(ChatFormatting.RED).withBold(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/war truce decline " + senderName)));
        return WarEvents.msg("cotcwar.truce.offer", "%s offers you a truce: no PvP between you two for the rest of this war. ", senderName)
                .copy().withStyle(ChatFormatting.AQUA).append(accept).append(Component.literal(" ")).append(decline);
    }

    /** Once a second: expired offers go, and the sender is told. */
    public static void prune(MinecraftServer server) {
        if (OFFERS.isEmpty()) {
            return;
        }
        long now = WarRules.now();
        for (Offer o : new ArrayList<>(OFFERS.values())) {
            if (o.expires() <= now) {
                OFFERS.remove(o.from());
                ServerPlayer p = server.getPlayerList().getPlayer(o.from());
                if (p != null) {
                    p.sendSystemMessage(WarEvents.msg("cotcwar.truce.expired", "Your truce offer to %s ran out.",
                            WarEvents.nameOf(server, o.to())).copy().withStyle(ChatFormatting.GRAY));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        OFFERS.remove(id);
        OFFERS.values().removeIf(o -> o.to().equals(id));
    }

    /** Test hook. */
    public static void clear() {
        OFFERS.clear();
    }
}
