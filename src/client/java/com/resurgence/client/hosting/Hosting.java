package com.resurgence.client.hosting;

import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.mixin.IntegratedServerAccessor;
import com.resurgence.client.mixin.ServerConnectionListenerAccessor;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.ui.MenuScreen;
import io.netty.channel.ChannelFuture;
import io.netty.channel.local.LocalServerChannel;
import link.e4mc.E4mcClient;
import link.e4mc.QuiclimeSession;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.HttpUtil;
import net.minecraft.world.level.GameType;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketAddress;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;

/**
 * Opens your world to others, with rules of its own: for the network at home as the game does it, or from everywhere,
 * through the relay of e4mc. That gives the world a name, and the guests never get to see the IP address of the host.
 */
public final class Hosting {
    private Hosting() {}

    public static final String[] REACH = {"This network", "Everywhere"};
    public static final String[] MODES = {"As in the world", "Survival", "Creative", "Adventure", "Spectator"};
    public static final String[] CHEATS = {"As in the world", "Only you", "Everyone"};
    public static final String[] GUEST_MODES = {"Survival", "Creative", "Adventure", "Spectator"};
    private static final GameType[] TYPES = {GameType.SURVIVAL, GameType.CREATIVE, GameType.ADVENTURE, GameType.SPECTATOR};

    private static volatile IntegratedServer server;
    private static volatile int port;
    private static volatile String line = "";
    private static volatile String outside = "";
    private static volatile int version;
    /** Guests who may, or may not, use commands, whatever the rule says. */
    private static final Map<UUID, Boolean> operators = new ConcurrentHashMap<>();

    public static void init() {
        // As it comes, e4mc opens every LAN world to everybody, and its direct connections show the players' addresses to each other.
        relay("hostEnabled", false);
        relay("dialtoneHostEnabled", false);
        relay("dialtonePlayerEnabled", false);
        relay("restoreDedicatedCommands", false);
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            if (s == server) {
                ended();
            }
        });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (screen instanceof ShareToLanScreen) {
                Screens.getButtons(screen).add(Button.builder(Component.literal("More options (Resurgence)"), b -> mc.setScreen(MenuScreen.hosting(screen)))
                        .bounds(w / 2 - 155, h - 54, 310, 20).build());
            }
        });
    }

    public static boolean active() {
        return server != null;
    }

    public static int version() {
        return version;
    }

    /** Your own world, which can be opened. */
    public static boolean possible() {
        Minecraft mc = Minecraft.getInstance();
        return mc.getSingleplayerServer() != null && mc.player != null;
    }

    // ------------------------------------------------------------------ opening and closing

    public static void toggle() {
        if (active()) {
            stop();
        } else {
            start();
        }
    }

    public static boolean start() {
        Minecraft mc = Minecraft.getInstance();
        IntegratedServer s = mc.getSingleplayerServer();
        Config c = Config.get();
        if (s == null || mc.player == null || active()) {
            return false;
        }
        operators.clear();
        line = "";
        if (s.isPublished()) { // by the button of the game: only the rules are added
            port = s.getPort();
            server = s;
        } else {
            int wanted = c.hostPort >= 1024 ? c.hostPort : HttpUtil.getAvailablePort();
            if (!HttpUtil.isPortAvailable(wanted)) {
                line = "Port " + wanted + " is in use: choose another one";
                version++;
                return false;
            }
            port = wanted;
            server = s; // the rules count from the first moment
            relay("hostEnabled", c.hostReach == 1);
            relay("hideDomainInChat", StreamerMode.hideAddress());
            if (!s.publishServer(mode(), c.hostCheats == 2, wanted)) {
                server = null;
                relay("hostEnabled", false);
                line = "The world could not be opened on port " + wanted;
                version++;
                return false;
            }
        }
        version++;
        changed();
        mc.updateTitle();
        return true;
    }

    /** Everybody else has to leave; you stay in your world. */
    public static void stop() {
        IntegratedServer s = server;
        if (s == null) {
            return;
        }
        s.executeIfPossible(() -> {
            for (ServerPlayer p : new ArrayList<>(s.getPlayerList().getPlayers())) {
                if (!s.isSingleplayerOwner(p.nameAndId())) {
                    p.connection.disconnect(Component.literal("The world was closed"));
                }
            }
            closeDoor(s);
            ended();
            refresh(s);
        });
    }

    /** The part of the server that listens to the network; the one for yourself stays. */
    private static void closeDoor(IntegratedServer s) {
        leaveRelay();
        List<ChannelFuture> channels = ((ServerConnectionListenerAccessor) s.getConnection()).resurgence$channels();
        synchronized (channels) {
            for (Iterator<ChannelFuture> i = channels.iterator(); i.hasNext(); ) {
                ChannelFuture f = i.next();
                if (!(f.channel() instanceof LocalServerChannel)) {
                    f.channel().close().syncUninterruptibly();
                    i.remove();
                }
            }
        }
        IntegratedServerAccessor a = (IntegratedServerAccessor) s;
        if (a.resurgence$pinger() != null) {
            a.resurgence$pinger().interrupt();
            a.resurgence$setPinger(null);
        }
        a.resurgence$setPort(-1);
        s.getPlayerList().setAllowCommandsForAllPlayers(false);
        Minecraft.getInstance().execute(Minecraft.getInstance()::updateTitle);
    }

    private static void ended() {
        server = null;
        leaveRelay();
        line = "";
        operators.clear();
        version++;
    }

    /** After a change in the menu: it counts at once for those who are there too. */
    public static void changed() {
        IntegratedServer s = server;
        if (s == null) {
            return;
        }
        s.executeIfPossible(() -> {
            ((IntegratedServerAccessor) s).resurgence$setMode(mode());
            s.getPlayerList().setAllowCommandsForAllPlayers(Config.get().hostCheats == 2);
            if (Config.get().hostReach == 0) { // whoever came from outside
                for (ServerPlayer p : new ArrayList<>(s.getPlayerList().getPlayers())) {
                    if (!s.isSingleplayerOwner(p.nameAndId()) && !near(p.connection.getRemoteAddress())) {
                        p.connection.disconnect(Component.literal("This world is only open to its own network now"));
                    }
                }
            }
            refresh(s);
            if (Config.get().hostReach == 0) {
                leaveRelay();
            } else if (E4mcClient.session == null) { // e4mc only joins in while the world is being opened
                closeDoor(s);
                Minecraft.getInstance().execute(() -> {
                    if (server != s || s.isPublished()) { // closed meanwhile, or opened by the change before this one
                        return;
                    }
                    relay("hostEnabled", Config.get().hostReach == 1);
                    relay("hideDomainInChat", StreamerMode.hideAddress());
                    if (!s.publishServer(mode(), Config.get().hostCheats == 2, port)) {
                        ended();
                        line = "The world could not be opened again on port " + port;
                    }
                });
            }
        });
        version++;
    }

    private static void refresh(IntegratedServer s) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            s.getPlayerList().sendPlayerPermissionLevel(p);
        }
    }

    private static GameType mode() {
        int m = Config.get().hostMode;
        return m == 0 ? null : TYPES[m - 1];
    }

    // ------------------------------------------------------------------ the relay

    /** For this session only, never written into the file of e4mc. By reflection: its settings library is inside its jar. */
    private static void relay(String setting, boolean on) {
        try {
            Class<?> config = Class.forName("link.e4mc.Config");
            Class.forName("folk.sisby.kaleido.lib.quiltconfig.api.values.TrackedValue").getMethod("setOverride", Object.class)
                    .invoke(config.getField(setting).get(config.getField("INSTANCE").get(null)), on);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("e4mc has changed: worlds could be open to everybody", e);
        }
    }

    private static void leaveRelay() {
        relay("hostEnabled", false);
        outside = "";
        QuiclimeSession r = E4mcClient.session;
        E4mcClient.session = null;
        if (r == null) {
            return;
        }
        Thread.ofVirtual().start(() -> { // one that is still connecting cannot be stopped yet, and would stay open
            for (int i = 0; i < 300 && r.state == QuiclimeSession.State.STARTING; i++) {
                LockSupport.parkNanos(100_000_000L);
            }
            r.stop();
        });
    }

    /** From e4mc: the address the relay gave to this world. */
    public static void named(String address) {
        QuiclimeSession r = E4mcClient.session;
        if (r != null && r.state == QuiclimeSession.State.STARTED) { // else it is late, from one that was already given up
            outside = address;
            version++;
        }
    }

    // ------------------------------------------------------------------ rules, asked by the server

    private static boolean here(Object s) {
        return s != null && s == server;
    }

    /** Null: as the game decides. */
    public static Boolean operator(Object s, NameAndId who) {
        if (!here(s)) {
            return null;
        }
        int cheats = Config.get().hostCheats;
        if (server.isSingleplayerOwner(who)) {
            return cheats == 0 ? null : Boolean.TRUE;
        }
        return operators.getOrDefault(who.id(), cheats == 2);
    }

    /** Why this player may not come in, or null. */
    public static Component refuse(Object s, SocketAddress from, NameAndId who) {
        if (!here(s) || server.isSingleplayerOwner(who)) {
            return null;
        }
        Config c = Config.get();
        if (c.hostReach == 0 && !near(from)) {
            return Component.literal("This world is only open to its own network");
        }
        return c.hostListOnly && c.hostList.stream().noneMatch(n -> n.equalsIgnoreCase(who.name()))
                ? Component.literal("You are not on the list of this world") : null;
    }

    public static int most(Object s, int otherwise) {
        return here(s) ? Config.get().hostMost : otherwise;
    }

    public static boolean pvp(Object s, boolean otherwise) {
        return here(s) ? otherwise && Config.get().hostPvp : otherwise;
    }

    /** In the same network. What came through a tunnel on this computer has no address at all. */
    static boolean near(SocketAddress from) {
        if (!(from instanceof InetSocketAddress i) || i.getAddress() == null) {
            return false;
        }
        InetAddress a = i.getAddress();
        return a.isLoopbackAddress() || a.isSiteLocalAddress() || a.isLinkLocalAddress() || a instanceof Inet6Address && (a.getAddress()[0] & 0xFE) == 0xFC;
    }

    // ------------------------------------------------------------------ guests, for the menu

    public record Guest(UUID id, String name, GameType mode) {}

    public static List<Guest> guests() {
        Minecraft mc = Minecraft.getInstance();
        List<Guest> l = new ArrayList<>();
        if (active() && mc.getConnection() != null) {
            for (PlayerInfo p : mc.getConnection().getOnlinePlayers()) {
                if (!mc.isLocalPlayer(p.getProfile().id())) {
                    l.add(new Guest(p.getProfile().id(), p.getProfile().name(), p.getGameMode()));
                }
            }
        }
        l.sort(java.util.Comparator.comparing(Guest::name, String.CASE_INSENSITIVE_ORDER));
        return l;
    }

    private static void with(UUID guest, java.util.function.Consumer<ServerPlayer> what) {
        IntegratedServer s = server;
        if (s != null) {
            s.executeIfPossible(() -> {
                ServerPlayer p = s.getPlayerList().getPlayer(guest);
                if (p != null) {
                    what.accept(p);
                }
            });
        }
    }

    public static void setMode(UUID guest, int mode) {
        with(guest, p -> p.setGameMode(TYPES[mode]));
    }

    public static boolean isOperator(UUID guest) {
        return operators.getOrDefault(guest, Config.get().hostCheats == 2);
    }

    public static void setOperator(UUID guest, boolean yes) {
        operators.put(guest, yes);
        with(guest, p -> p.level().getServer().getPlayerList().sendPlayerPermissionLevel(p));
    }

    public static void kick(UUID guest) {
        with(guest, p -> p.connection.disconnect(Component.translatable("multiplayer.disconnect.kicked")));
    }

    // ------------------------------------------------------------------ for the menu

    public static String status() {
        if (!possible()) {
            return "Open one of your own worlds first";
        }
        if (!active()) {
            return !line.isEmpty() ? line : Minecraft.getInstance().getSingleplayerServer().isPublished() ? "Open to this network, without the rules below" : "Only you are in it";
        }
        int n = guests().size();
        return "Open, port " + port + (n == 0 ? ", nobody else yet" : n == 1 ? ", one guest" : ", " + n + " guests");
    }

    /** The addresses of this computer in the networks it is in. */
    private static List<Inet4Address> own() {
        List<Inet4Address> l = new ArrayList<>();
        try {
            for (NetworkInterface n : NetworkInterface.networkInterfaces().toList()) {
                if (n.isUp() && !n.isLoopback() && !n.isPointToPoint()) {
                    n.inetAddresses().filter(a -> a instanceof Inet4Address && a.isSiteLocalAddress()).forEach(a -> l.add((Inet4Address) a));
                }
            }
        } catch (IOException e) {
            // then there are none
        }
        return l;
    }

    public static String near() {
        List<Inet4Address> l = own();
        return !active() || l.isEmpty() ? "" : l.getFirst().getHostAddress() + ":" + port;
    }

    public static String outside() {
        QuiclimeSession r = E4mcClient.session; // it can also be stopped from the chat
        return r != null && r.state == QuiclimeSession.State.STARTED ? outside : "";
    }

    /** What to say about the way from outside. */
    public static String outsideLine() {
        if (!outside().isEmpty()) {
            return StreamerMode.hideAddress() ? "Ready (hidden while you stream)" : outside();
        }
        QuiclimeSession r = E4mcClient.session;
        return r == null || r.state == QuiclimeSession.State.STARTING ? "Asking the relay for an address"
                : "The relay does not answer. Close the world, then open it again";
    }

}
