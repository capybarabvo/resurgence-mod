package com.resurgence.client.account;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/** The whole way of signing in, against a server on this computer that answers like the real ones. */
class MicrosoftLoginTest {
    private static final String ID = "01234567-89ab-cdef-0123-456789abcdef";

    private HttpServer server;
    private final List<String> seen = new ArrayList<>();
    /** Path to answers, one after the other; the last one stays. */
    private final Map<String, List<String>> answers = new ConcurrentHashMap<>();
    private MicrosoftLogin login;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", this::answer);
        server.start();
        String at = "http://127.0.0.1:" + server.getAddress().getPort();
        login = new MicrosoftLogin(new MicrosoftLogin.Hosts(at + "/ms", at + "/xbl", at + "/xsts", at + "/mc"), ID);
        put("/ms/devicecode", "200 {\"device_code\":\"DEV\",\"user_code\":\"ABCD1234\",\"verification_uri\":\"https://www.microsoft.com/link\",\"interval\":1,\"expires_in\":60}");
        put("/ms/token", "400 {\"error\":\"authorization_pending\"}", "200 {\"access_token\":\"MSA\",\"refresh_token\":\"KEEP\"}");
        put("/xbl/user/authenticate", "200 {\"Token\":\"XBL\"}");
        put("/xsts/xsts/authorize", "200 {\"Token\":\"XSTS\",\"DisplayClaims\":{\"xui\":[{\"uhs\":\"HASH\"}]}}");
        put("/mc/authentication/login_with_xbox", "200 {\"access_token\":\"GAME\"}");
        put("/mc/minecraft/profile", "200 {\"id\":\"069a79f444e94726a5befca90e38aaf5\",\"name\":\"Someone\"}");
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void put(String path, String... a) {
        answers.put(path, new ArrayList<>(List.of(a)));
    }

    private synchronized void answer(HttpExchange x) throws IOException {
        String body = new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String auth = x.getRequestHeaders().getFirst("Authorization");
        seen.add(x.getRequestMethod() + " " + x.getRequestURI().getPath() + " " + body + (auth == null ? "" : auth));
        List<String> l = answers.get(x.getRequestURI().getPath());
        String a = l == null ? "404 {}" : l.size() > 1 ? l.removeFirst() : l.getFirst();
        byte[] b = a.substring(4).getBytes(StandardCharsets.UTF_8);
        x.sendResponseHeaders(Integer.parseInt(a.substring(0, 3)), b.length);
        x.getResponseBody().write(b);
        x.close();
    }

    private String request(String path) {
        return seen.stream().filter(s -> s.contains(" " + path + " ")).reduce((a, b) -> b).orElseThrow();
    }

    @Test
    void theWholeWay() throws Exception {
        MicrosoftLogin.Code code = login.begin();
        assertEquals("ABCD1234", code.user());
        MicrosoftLogin.Result r = login.finish(code, () -> false);
        assertEquals("Someone", r.name());
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", r.id().toString());
        assertEquals("GAME", r.accessToken());
        assertEquals("KEEP", r.refreshToken());
        assertTrue(request("/ms/token").contains("device_code=DEV"));
        assertTrue(request("/ms/token").contains("client_id=" + ID));
        assertTrue(request("/xbl/user/authenticate").contains("\"d=MSA\""));
        assertTrue(request("/xsts/xsts/authorize").contains("\"UserTokens\":[\"XBL\"]"));
        assertTrue(request("/mc/authentication/login_with_xbox").contains("XBL3.0 x=HASH;XSTS"));
        assertTrue(request("/mc/minecraft/profile").endsWith("Bearer GAME"));
    }

    @Test
    void again() throws Exception {
        put("/ms/token", "200 {\"access_token\":\"MSA2\",\"refresh_token\":\"NEXT\"}");
        assertEquals("NEXT", login.refresh("OLD").refreshToken());
        assertTrue(request("/ms/token").contains("refresh_token=OLD"));
    }

    @Test
    void cancelled() throws Exception {
        assertNull(login.finish(login.begin(), () -> true));
    }

    private String why(boolean expired) {
        MicrosoftLogin.LoginException e = assertThrows(MicrosoftLogin.LoginException.class, () -> login.refresh("OLD"));
        assertEquals(expired, e.expired);
        return e.getMessage();
    }

    @Test
    void saysWhatIsWrong() {
        put("/ms/token", "400 {\"error\":\"invalid_grant\"}");
        assertTrue(why(true).contains("sign in again"));
        put("/ms/token", "200 {\"access_token\":\"MSA\"}");
        put("/mc/minecraft/profile", "404 {}");
        assertTrue(why(false).contains("does not own"));
        put("/mc/authentication/login_with_xbox", "403 {}");
        assertTrue(why(false).contains("not approved"));
        put("/xsts/xsts/authorize", "401 {\"XErr\":2148916233}");
        assertTrue(why(false).contains("no Xbox profile"));
        put("/xbl/user/authenticate", "502 <html>bad gateway</html>");
        assertTrue(why(false).contains("502"));
        server.stop(0);
        assertTrue(why(false).contains("No connection"));
    }

    @Test
    void secretsAreSealed(@TempDir Path dir) throws IOException {
        String sealed = Secrets.seal("a token");
        assertFalse(sealed.contains("a token"));
        assertEquals("a token", Secrets.open(sealed));
        assertNull(Secrets.open("dpapi:AAAA"));
        assertNull(Secrets.open("something else"));
        Path f = dir.resolve("sub").resolve("accounts.json");
        Secrets.write(f, "one");
        Secrets.write(f, "two");
        assertEquals("two", Files.readString(f));
        assertFalse(Files.exists(dir.resolve("sub").resolve("accounts.json.tmp")));
    }
}
