package com.resurgence.client.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

/**
 * Signs in to Minecraft the official way. The password is only ever typed on the page of Microsoft, in the browser:
 * this class shows a code, and Microsoft tells it when the code was entered there. Everything here blocks, so it
 * runs away from the render thread. Nothing it receives is written to the log.
 */
final class MicrosoftLogin {
    /** Something the player can act on. */
    static final class LoginException extends IOException {
        /** The sign-in itself is over: it has to be done again in the browser. */
        final boolean expired;

        LoginException(String message, boolean expired) {
            super(message);
            this.expired = expired;
        }
    }

    record Code(String device, String user, String page, int interval, long until) {}

    record Result(String name, UUID id, String accessToken, String refreshToken, String userHash) {}

    /** The addresses; the tests put a server of their own here. */
    record Hosts(String microsoft, String xbox, String xsts, String minecraft) {
        static final Hosts REAL = new Hosts("https://login.microsoftonline.com/consumers/oauth2/v2.0", "https://user.auth.xboxlive.com",
                "https://xsts.auth.xboxlive.com", "https://api.minecraftservices.com");
    }

    private static final String SCOPE = "XboxLive.signin offline_access";
    private static final Duration PATIENCE = Duration.ofSeconds(20);

    private final Hosts hosts;
    private final String clientId;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(PATIENCE).followRedirects(HttpClient.Redirect.NEVER).build();

    MicrosoftLogin(Hosts hosts, String clientId) {
        this.hosts = hosts;
        this.clientId = clientId;
    }

    Code begin() throws IOException, InterruptedException {
        Answer a = form(hosts.microsoft + "/devicecode", Map.of("client_id", clientId, "scope", SCOPE));
        if (a.status != 200) {
            throw microsoft(a);
        }
        return new Code(a.text("device_code"), a.text("user_code"), a.text("verification_uri"),
                Math.max(1, a.number("interval", 5)), System.currentTimeMillis() + a.number("expires_in", 900) * 1000L);
    }

    /** Waits until the code was entered in the browser. Null when it was cancelled. */
    Result finish(Code code, BooleanSupplier cancelled) throws IOException, InterruptedException {
        int wait = code.interval;
        while (System.currentTimeMillis() < code.until) {
            for (int i = 0; i < wait * 10; i++) {
                if (cancelled.getAsBoolean()) {
                    return null;
                }
                Thread.sleep(100);
            }
            Answer a = form(hosts.microsoft + "/token", Map.of("client_id", clientId, "device_code", code.device,
                    "grant_type", "urn:ietf:params:oauth:grant-type:device_code"));
            if (a.status == 200) {
                return minecraft(a);
            }
            switch (a.text("error")) {
                case "authorization_pending" -> { }
                case "slow_down" -> wait += 5;
                default -> throw microsoft(a);
            }
        }
        throw new LoginException("The code has expired. Try again", false);
    }

    /** Signs in again with what was kept from the last time. */
    Result refresh(String refreshToken) throws IOException, InterruptedException {
        Answer a = form(hosts.microsoft + "/token", Map.of("client_id", clientId, "refresh_token", refreshToken,
                "grant_type", "refresh_token", "scope", SCOPE));
        if (a.status != 200) {
            throw microsoft(a);
        }
        return minecraft(a);
    }

    private static LoginException microsoft(Answer a) {
        return switch (a.text("error")) {
            case "authorization_declined", "access_denied" -> new LoginException("You said no in the browser", false);
            case "expired_token" -> new LoginException("The code has expired. Try again", false);
            case "invalid_grant" -> new LoginException("Microsoft wants you to sign in again", true);
            case "unauthorized_client", "invalid_client" -> new LoginException(
                    "Microsoft does not accept the app of Resurgence at the moment", false);
            default -> new LoginException("Microsoft answered with an error (" + a.status + ")", false);
        };
    }

    /** Microsoft, Xbox Live, its security service, Minecraft: each one wants what the one before gave. */
    private Result minecraft(Answer token) throws IOException, InterruptedException {
        JsonObject p = new JsonObject();
        p.addProperty("AuthMethod", "RPS");
        p.addProperty("SiteName", "user.auth.xboxlive.com");
        p.addProperty("RpsTicket", "d=" + token.text("access_token"));
        Answer xbox = json(hosts.xbox + "/user/authenticate", ticket(p, "http://auth.xboxlive.com"));
        if (xbox.status != 200) {
            throw new LoginException("Xbox Live answered with an error (" + xbox.status + ")", false);
        }

        p = new JsonObject();
        p.addProperty("SandboxId", "RETAIL");
        JsonArray users = new JsonArray();
        users.add(xbox.text("Token"));
        p.add("UserTokens", users);
        Answer xsts = json(hosts.xsts + "/xsts/authorize", ticket(p, "rp://api.minecraftservices.com/"));
        if (xsts.status != 200) {
            throw new LoginException(switch (xsts.text("XErr")) {
                case "2148916233" -> "This Microsoft account has no Xbox profile yet: make one at xbox.com";
                case "2148916235" -> "Xbox Live is not available in the country of this account";
                case "2148916236", "2148916237" -> "This account has to confirm its age at xbox.com";
                case "2148916238" -> "The account of a child: an adult has to add it to a family first";
                default -> "Xbox Live answered with an error (" + xsts.status + ")";
            }, false);
        }
        String hash;
        try {
            hash = xsts.body.getAsJsonObject("DisplayClaims").getAsJsonArray("xui").get(0).getAsJsonObject().get("uhs").getAsString();
        } catch (RuntimeException e) {
            throw new LoginException("Xbox Live gave an answer without a user", false);
        }

        JsonObject o = new JsonObject();
        o.addProperty("identityToken", "XBL3.0 x=" + hash + ";" + xsts.text("Token"));
        Answer game = json(hosts.minecraft + "/authentication/login_with_xbox", o);
        if (game.status == 401 || game.status == 403) {
            throw new LoginException("Mojang has not approved this client ID for Minecraft yet", false);
        }
        if (game.status != 200) {
            throw new LoginException("Minecraft answered with an error (" + game.status + ")", false);
        }
        String access = game.text("access_token");
        Answer profile = send(HttpRequest.newBuilder(URI.create(hosts.minecraft + "/minecraft/profile"))
                .header("Authorization", "Bearer " + access).GET());
        if (profile.status == 404) {
            throw new LoginException("This account does not own Minecraft: Java Edition", false);
        }
        if (profile.status != 200) {
            throw new LoginException("Minecraft answered with an error (" + profile.status + ")", false);
        }
        String kept = token.text("refresh_token");
        return new Result(profile.text("name"), uuid(profile.text("id")), access, kept, hash);
    }

    /** With or without dashes. */
    static UUID uuid(String s) throws LoginException {
        String t = s.replace("-", "");
        if (!t.matches("[0-9a-fA-F]{32}")) {
            throw new LoginException("Minecraft gave a profile without an id", false);
        }
        return new UUID(Long.parseUnsignedLong(t.substring(0, 16), 16), Long.parseUnsignedLong(t.substring(16), 16));
    }

    private static JsonObject ticket(JsonObject properties, String party) {
        JsonObject o = new JsonObject();
        o.add("Properties", properties);
        o.addProperty("RelyingParty", party);
        o.addProperty("TokenType", "JWT");
        return o;
    }

    // ------------------------------------------------------------------ http

    private record Answer(int status, JsonObject body) {
        String text(String key) {
            return body.has(key) && body.get(key).isJsonPrimitive() ? body.get(key).getAsString() : "";
        }

        int number(String key, int otherwise) {
            return body.has(key) && body.get(key).isJsonPrimitive() ? body.get(key).getAsInt() : otherwise;
        }
    }

    private Answer form(String url, Map<String, String> fields) throws IOException, InterruptedException {
        String body = fields.entrySet().stream().map(e -> e.getKey() + "=" + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
        return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private Answer json(String url, JsonObject body) throws IOException, InterruptedException {
        return send(HttpRequest.newBuilder(URI.create(url)).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())));
    }

    private Answer send(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> r;
        try {
            r = http.send(request.header("Accept", "application/json").timeout(PATIENCE).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new LoginException("No connection to the sign-in servers", false);
        }
        JsonObject body;
        try {
            body = JsonParser.parseString(r.body()).getAsJsonObject();
        } catch (RuntimeException e) {
            body = new JsonObject(); // an error page
        }
        return new Answer(r.statusCode(), body);
    }
}
