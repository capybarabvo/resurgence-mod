package com.resurgence.client.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.realmsclient.client.RealmsClient;
import com.mojang.realmsclient.gui.RealmsDataFetcher;
import com.resurgence.ResurgenceClient;
import com.resurgence.client.Config;
import com.resurgence.client.mixin.MinecraftAccessor;
import com.resurgence.client.mixin.RealmsAvailabilityAccessor;
import com.resurgence.client.mixin.RealmsClientAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Several accounts and a way to change between them without leaving the game. Only accounts that own Minecraft: every
 * one signs in at Microsoft. The one the launcher started the game with is always there and is not kept in the file.
 */
public final class Accounts {
    private Accounts() {}

    /** An account in the file. The token is sealed, see Secrets. */
    private static final class Saved {
        String id = "";
        String name = "";
        String token = "";
    }

    private static final class Stored {
        List<Saved> accounts = new ArrayList<>();
    }

    /** What the menu shows. */
    public record Account(UUID id, String name, boolean launcher, boolean active) {}

    /** The code to type in the browser. */
    public record Waiting(String code, String page) {}

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Stored stored;
    private static User launcher;

    private static volatile String status = "";
    private static volatile boolean busy;
    private static volatile Waiting waiting;
    private static volatile boolean cancelled;
    private static volatile int version;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("resurgence").resolve("accounts.json");
    }

    // ------------------------------------------------------------------ the list

    private static Stored stored() {
        if (stored == null) {
            stored = new Stored();
            try {
                if (Files.exists(file())) {
                    Stored s = GSON.fromJson(Files.readString(file()), Stored.class);
                    if (s != null && s.accounts != null) {
                        s.accounts.removeIf(a -> a == null || a.name == null || a.token == null || id(a) == null);
                        stored = s;
                    }
                }
            } catch (IOException | RuntimeException e) {
                ResurgenceClient.LOGGER.warn("Could not read the accounts: {}", e.getClass().getSimpleName()); // not the text: it may quote the file
            }
        }
        return stored;
    }

    private static UUID id(Saved a) {
        try {
            return UUID.fromString(a.id);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static User launcher() {
        if (launcher == null) {
            launcher = Minecraft.getInstance().getUser();
        }
        return launcher;
    }

    public static List<Account> all() {
        UUID now = Minecraft.getInstance().getUser().getProfileId();
        User first = launcher();
        List<Account> l = new ArrayList<>();
        l.add(new Account(first.getProfileId(), first.getName(), true, now.equals(first.getProfileId())));
        for (Saved a : stored().accounts) {
            if (!id(a).equals(first.getProfileId())) {
                l.add(new Account(id(a), a.name, false, id(a).equals(now)));
            }
        }
        return l;
    }

    /** Names of the accounts that are not in use, for Streamer Mode. */
    public static List<String> names() {
        return all().stream().filter(a -> !a.active()).map(Account::name).toList();
    }

    public static String status() {
        return status;
    }

    public static boolean busy() {
        return busy;
    }

    public static Waiting waiting() {
        return waiting;
    }

    /** Changes with everything the menu shows. */
    public static int version() {
        return version;
    }

    /** The app of Resurgence in Azure. Not a secret: it only says which app asks. */
    static final String OWN_APP = "cf805a8d-3dfa-461d-a35c-a1c55f8ca078";

    private static void say(String s) {
        status = s;
        version++;
    }

    // ------------------------------------------------------------------ signing in

    private interface Work {
        void run(MicrosoftLogin login) throws IOException, InterruptedException;
    }

    static MicrosoftLogin.Hosts hosts = MicrosoftLogin.Hosts.REAL;

    private static void work(Work w) {
        if (busy) {
            return;
        }
        busy = true;
        cancelled = false;
        MicrosoftLogin login = new MicrosoftLogin(hosts, OWN_APP);
        Thread t = new Thread(() -> {
            try {
                w.run(login);
            } catch (MicrosoftLogin.LoginException e) {
                say(e.getMessage());
            } catch (IOException | InterruptedException | RuntimeException e) {
                ResurgenceClient.LOGGER.warn("The sign-in failed: {}", e.getClass().getSimpleName());
                say("The sign-in did not work");
            } finally {
                waiting = null;
                busy = false;
                version++;
            }
        }, "resurgence-sign-in");
        t.setDaemon(true);
        t.start();
    }

    /** Opens the page of Microsoft in the browser and waits for the player there. */
    public static void add() {
        say("Asking Microsoft for a code...");
        work(login -> {
            MicrosoftLogin.Code code = login.begin();
            waiting = new Waiting(code.user(), code.page());
            say("Type this code in the browser");
            Minecraft.getInstance().execute(Accounts::openPage);
            MicrosoftLogin.Result r = login.finish(code, () -> cancelled);
            if (r == null) {
                say("Cancelled");
                return;
            }
            onGame(() -> {
                keep(r);
                say(r.name() + " was added");
            });
        });
    }

    /** The browser again, with the code in the clipboard. */
    public static void openPage() {
        Waiting w = waiting;
        if (w != null && w.page().startsWith("https://")) {
            Minecraft.getInstance().keyboardHandler.setClipboard(w.code());
            Util.getPlatform().openUri(w.page());
        }
    }

    public static void cancel() {
        cancelled = true;
    }

    private static void onGame(Runnable r) {
        CompletableFuture.runAsync(r, Minecraft.getInstance()).join();
    }

    private static void keep(MicrosoftLogin.Result r) {
        List<Saved> l = stored().accounts;
        Saved a = l.stream().filter(s -> r.id().equals(id(s))).findFirst().orElse(null);
        if (a == null) {
            a = new Saved();
            l.add(a);
        }
        a.id = r.id().toString();
        a.name = r.name();
        if (!r.refreshToken().isEmpty()) {
            a.token = Secrets.seal(r.refreshToken());
        }
        write();
    }

    private static void write() {
        try {
            Secrets.write(file(), GSON.toJson(stored()));
        } catch (IOException e) {
            ResurgenceClient.LOGGER.warn("Could not write the accounts: {}", e.getClass().getSimpleName());
        }
    }

    /** Forgets it on this computer. */
    public static void remove(UUID id) {
        if (stored().accounts.removeIf(a -> id.equals(id(a)))) {
            write();
            say("Removed from this computer");
        }
    }

    // ------------------------------------------------------------------ changing

    /** Only between two games: a server knows who is playing. */
    public static boolean canSwitch() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null && mc.getConnection() == null;
    }

    public static void use(UUID id) {
        if (busy || id.equals(Minecraft.getInstance().getUser().getProfileId())) {
            return;
        }
        if (!canSwitch()) {
            say("Leave the world first");
            return;
        }
        if (id.equals(launcher().getProfileId())) {
            apply(launcher());
            say("You are " + launcher().getName());
            return;
        }
        Saved a = stored().accounts.stream().filter(s -> id.equals(id(s))).findFirst().orElse(null);
        String token = a == null ? null : Secrets.open(a.token);
        if (token == null) {
            say("This sign-in cannot be read here. Add the account again");
            return;
        }
        say("Signing in...");
        work(login -> {
            MicrosoftLogin.Result r = login.refresh(token);
            onGame(() -> {
                keep(r); // Microsoft gives a new token every time
                if (canSwitch()) {
                    apply(new User(r.name(), r.id(), r.accessToken(), Optional.empty(), Optional.empty()));
                    say("You are " + r.name());
                } else {
                    say("Leave the world first");
                }
            });
        });
    }

    /** Makes again whatever the game made for the player at the start, in the same order. */
    static void apply(User user) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftAccessor a = (MinecraftAccessor) mc;
        launcher();
        a.resurgence$user(user);
        boolean offline = mc.isOfflineDeveloperMode();
        a.resurgence$profile(offline ? CompletableFuture.completedFuture(null)
                : CompletableFuture.supplyAsync(() -> a.resurgence$services().sessionService().fetchProfile(user.getProfileId(), true), Util.nonCriticalIoPool()));
        UserApiService api = offline ? UserApiService.OFFLINE : new YggdrasilAuthenticationService(mc.getProxy()).createUserApiService(user.getAccessToken());
        a.resurgence$api(api);
        a.resurgence$properties(CompletableFuture.supplyAsync(() -> {
            try {
                return api.fetchProperties();
            } catch (Exception e) {
                ResurgenceClient.LOGGER.warn("Could not read what this account may do: {}", e.getClass().getSimpleName());
                return UserApiService.OFFLINE_PROPERTIES;
            }
        }, Util.nonCriticalIoPool()));
        a.resurgence$social(new PlayerSocialManager(mc, api));
        a.resurgence$telemetry().close();
        a.resurgence$telemetry(new ClientTelemetryManager(mc, api, user));
        a.resurgence$keys(offline ? ProfileKeyPairManager.EMPTY_KEY_MANAGER : ProfileKeyPairManager.create(api, user, mc.gameDirectory.toPath()));
        a.resurgence$reporting(ReportingContext.create(ReportEnvironment.local(), api));
        RealmsClientAccessor.resurgence$instance(null);
        RealmsAvailabilityAccessor.resurgence$future(null);
        a.resurgence$realms(new RealmsDataFetcher(RealmsClient.getOrCreate(mc)));
        version++;
    }

    // ------------------------------------------------------------------ faces

    private static final Map<UUID, Supplier<PlayerSkin>> skins = new HashMap<>();

    /** The skin of an account; the default one until Mojang has answered. */
    public static PlayerSkin skin(UUID id, String name) {
        Supplier<PlayerSkin> s = skins.get(id);
        if (s == null) {
            PlayerSkin standard = DefaultPlayerSkin.get(id);
            skins.put(id, () -> standard);
            Minecraft mc = Minecraft.getInstance();
            if (!mc.isOfflineDeveloperMode() && id.version() == 4) { // others have no skin at Mojang
                CompletableFuture.supplyAsync(() -> ((MinecraftAccessor) mc).resurgence$services().sessionService().fetchProfile(id, true), Util.nonCriticalIoPool())
                        .thenAcceptAsync(r -> {
                            if (r != null) {
                                skins.put(id, mc.getSkinManager().createLookup(r.profile(), false));
                            }
                        }, mc);
            }
            return standard;
        }
        return s.get();
    }
}
