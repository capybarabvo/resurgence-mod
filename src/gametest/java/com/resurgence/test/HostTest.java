package com.resurgence.test;

import com.mojang.authlib.GameProfile;
import com.resurgence.client.Config;
import com.resurgence.client.hosting.Hosting;
import com.resurgence.client.modules.StreamerMode;
import com.resurgence.client.ui.MenuScreen;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.ShareToLanScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.GameType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/** A world for others: the door, the rules, and a guest who is not real but whom the server takes for one. Needs a world. */
final class HostTest {
    private HostTest() {}

    private static final Logger LOG = LoggerFactory.getLogger("host-test");
    private static final NameAndId GUEST = new NameAndId(UUID.fromString("00000000-0000-4000-8000-00000000abcd"), "Guest_1");
    private static final InetSocketAddress HOME = new InetSocketAddress("192.168.1.20", 5000);
    private static final InetSocketAddress AWAY = new InetSocketAddress("203.0.113.9", 5000);
    private static int problems;
    private static TestSingleplayerContext world;

    static void run(ClientGameTestContext context, TestSingleplayerContext w) {
        problems = 0;
        world = w;
        context.runOnClient(mc -> Config.resetModule("host"));
        boolean before = server(context, s -> s.getProfilePermissions(owner(s)) == LevelBasedPermissionSet.OWNER);
        open(context, "HOST");
        context.takeScreenshot("host-closed");
        check("closed", !context.computeOnClient(mc -> Hosting.active()));

        // The home network, as it comes.
        click(context, "Your world is closed");
        context.waitTicks(20);
        int port = server(context, IntegratedServer::getPort);
        check("open on port " + port, port > 0 && listens(port));
        context.takeScreenshot("host-open");
        check("no relay without being asked", link.e4mc.E4mcClient.session == null);
        check("from home", login(context, HOME) == null);
        check("not from outside: " + login(context, AWAY), login(context, AWAY) != null);
        check("eight, as in the game", server(context, IntegratedServer::getMaxPlayers) == 8);
        check("no commands for guests", server(context, s -> s.getProfilePermissions(GUEST)) == LevelBasedPermissionSet.ALL);
        check("you as before", server(context, s -> s.getProfilePermissions(owner(s)) == LevelBasedPermissionSet.OWNER) == before);

        // Rules, changed while it is open.
        rules(context, c -> {
            c.hostMode = 2;
            c.hostCheats = 1;
            c.hostMost = 3;
            c.hostPvp = false;
        });
        check("three", server(context, IntegratedServer::getMaxPlayers) == 3);
        check("no PvP", !server(context, s -> s.overworld().isPvpAllowed()));
        check("only you", server(context, s -> s.getProfilePermissions(owner(s))) == LevelBasedPermissionSet.OWNER
                && server(context, s -> s.getProfilePermissions(GUEST)) == LevelBasedPermissionSet.ALL);
        join(context);
        check("in creative", mode(context) == GameType.CREATIVE);
        check("you are not", server(context, s -> s.getPlayerList().getPlayer(owner(s).id()).gameMode()) != null);
        List<Hosting.Guest> guests = context.computeOnClient(mc -> Hosting.guests());
        check("in the menu: " + guests, guests.size() == 1 && guests.getFirst().name().equals("Guest_1"));
        open(context, "HOST");
        int[] at = context.computeOnClient(mc -> ((MenuScreen) mc.screen).spot("option", "Operator", 0));
        check("with buttons of their own", at != null);
        context.waitTicks(3);
        context.takeScreenshot("host-guest");
        context.runOnClient(mc -> {
            Hosting.setMode(GUEST.id(), 2);
            Hosting.setOperator(GUEST.id(), true);
        });
        context.waitTicks(5);
        check("adventure", mode(context) == GameType.ADVENTURE);
        check("an operator", server(context, s -> s.getProfilePermissions(GUEST)) == LevelBasedPermissionSet.OWNER);
        context.runOnClient(mc -> Hosting.kick(GUEST.id()));
        context.waitTicks(10);
        check("gone", server(context, s -> s.getPlayerList().getPlayer(GUEST.id()) == null));

        rules(context, c -> {
            c.hostCheats = 2;
            c.hostListOnly = true;
        });
        check("not on the list", login(context, HOME) != null);
        rules(context, c -> c.hostList.add("guest_1"));
        check("on the list", login(context, HOME) == null);

        // Closed again: the world goes on, and nothing listens any more.
        join(context);
        context.runOnClient(mc -> Hosting.stop());
        context.waitTicks(20);
        check("nobody listens", !listens(port) && !server(context, IntegratedServer::isPublished));
        check("the guest had to go", server(context, s -> s.getPlayerList().getPlayers().size()) == 1);
        check("you are still there", context.computeOnClient(mc -> mc.player != null && mc.getConnection() != null && mc.getConnection().getConnection().isConnected()));
        check("the rules are gone", server(context, s -> s.overworld().isPvpAllowed() && s.getMaxPlayers() == 8
                && (s.getProfilePermissions(owner(s)) == LevelBasedPermissionSet.OWNER) == before && !s.getPlayerList().isOp(GUEST)));

        // And once more, on a port of its own.
        int own = context.computeOnClient(mc -> Config.get().hostPort = net.minecraft.util.HttpUtil.getAvailablePort());
        check("again", context.computeOnClient(mc -> Hosting.start()) && server(context, IntegratedServer::getPort) == own && listens(own));
        context.runOnClient(mc -> Hosting.stop());
        context.waitTicks(20);
        try (java.net.ServerSocket busy = new java.net.ServerSocket(own)) {
            check("a port in use is not taken", busy.isBound() && !context.computeOnClient(mc -> Hosting.start()) && !context.computeOnClient(mc -> Hosting.active()));
        } catch (java.io.IOException e) {
            check("the port is free again: " + e, false);
        }
        check("the name of the world is hidden on stream, also where e4mc wrote it before", context.computeOnClient(mc -> {
            link.e4mc.QuiclimeSession relay = new link.e4mc.QuiclimeSession(null, null); // connects to nothing
            relay.state = link.e4mc.QuiclimeSession.State.STARTED;
            link.e4mc.E4mcClient.session = relay;
            Hosting.named("warm-fox.de.e4mc.link");
            String line = "Local game hosted on domain [warm-fox.de.e4mc.link]";
            boolean before = StreamerMode.replace(line).equals(line);
            Config.get().streamerEnabled = true;
            StreamerMode.refresh();
            boolean hidden = !StreamerMode.replace(line).contains("warm-fox");
            Config.get().streamerEnabled = false;
            StreamerMode.refresh();
            link.e4mc.E4mcClient.session = null;
            return before && hidden;
        }));
        context.setScreen(() -> new ShareToLanScreen(null));
        context.waitTicks(3);
        context.takeScreenshot("host-lan-screen");
        context.runOnClient(mc -> {
            Config.resetModule("host");
            mc.setScreen(null);
        });
        LOG.info("HOSTING CHECKED, {} problems", problems);
        if (problems > 0) {
            throw new AssertionError(problems + " problems with hosting, see host-test in the log");
        }
    }

    private static NameAndId owner(IntegratedServer s) {
        return s.getPlayerList().getPlayers().stream().map(ServerPlayer::nameAndId).filter(s::isSingleplayerOwner).findFirst().orElseThrow();
    }

    private static <T> T server(ClientGameTestContext context, Function<IntegratedServer, T> f) {
        return world.getServer().computeOnServer(s -> f.apply((IntegratedServer) s));
    }

    private static String login(ClientGameTestContext context, InetSocketAddress from) {
        var no = server(context, s -> java.util.Optional.ofNullable(s.getPlayerList().canPlayerLogin(from, GUEST)));
        return no.map(net.minecraft.network.chat.Component::getString).orElse(null);
    }

    private static void rules(ClientGameTestContext context, Consumer<Config> change) {
        context.runOnClient(mc -> {
            change.accept(Config.get());
            Hosting.changed();
        });
        context.waitTicks(5);
    }

    private static void join(ClientGameTestContext context) {
        server(context, s -> {
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(GUEST.id(), GUEST.name()), false);
            ServerPlayer p = new ServerPlayer(s, s.overworld(), cookie.gameProfile(), cookie.clientInformation());
            Connection c = new Connection(PacketFlow.SERVERBOUND) { // nobody is at the other end, and the test framework counts what is sent
                @Override
                public void send(Packet<?> packet, ChannelFutureListener then, boolean flush) {
                    if (packet instanceof ClientboundDisconnectPacket bye) {
                        disconnect(bye.reason());
                    }
                }
            };
            new EmbeddedChannel(c);
            s.getPlayerList().placeNewPlayer(c, p, cookie);
            return true;
        });
        context.waitTicks(10);
    }

    private static GameType mode(ClientGameTestContext context) {
        return server(context, s -> s.getPlayerList().getPlayer(GUEST.id()).gameMode());
    }

    private static boolean listens(int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 1000);
            return true;
        } catch (java.io.IOException e) {
            return false;
        }
    }

    private static void open(ClientGameTestContext context, String page) {
        context.runOnClient(mc -> {
            if (!(mc.screen instanceof MenuScreen)) {
                mc.setScreen(new MenuScreen());
            }
            ((MenuScreen) mc.screen).open(page);
        });
        context.waitTicks(3);
    }

    private static void click(ClientGameTestContext context, String option) {
        int[] at = context.computeOnClient(mc -> ((MenuScreen) mc.screen).spot("option", option, 0));
        check("there is " + option, at != null);
        if (at == null) {
            return;
        }
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
        context.getInput().setCursorPos((at[0] + 0.5) * scale, (at[1] + 0.5) * scale);
        context.waitTick();
        context.getInput().pressMouse(0);
        context.waitTicks(2);
    }

    private static void check(String what, boolean good) {
        if (!good) {
            problems++;
            LOG.warn("PROBLEM {}", what);
        }
    }
}
