package com.resurgence.client.cosmetics;

import com.google.gson.JsonParser;
import com.resurgence.client.Config;
import com.resurgence.client.cosmetics.CapeServices.Service;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CapeTest {
    private static final CapeCloth.Feel FEEL = new CapeCloth.Feel(100, 100, 100, 20, true);
    private static final CapeCloth.Feel NO_WIND = new CapeCloth.Feel(0, 100, 100, 20, true);

    private static CapeCloth.Move forward(double blocks) {
        return new CapeCloth.Move(blocks, 0, 0, 0, 0, false);
    }

    private static float[] after(CapeCloth.Feel feel, CapeCloth.Move move, int ticks) {
        CapeCloth c = new CapeCloth();
        for (int i = 0; i < ticks; i++) {
            c.tick(move, feel);
        }
        return c.shape(1f);
    }

    private static float tip(float[] shape, int axis) {
        return shape[CapeCloth.ROWS * 3 + axis];
    }

    /** Never torn, never in the back, whatever happens. */
    private static void whole(float[] p) {
        for (int i = 1; i <= CapeCloth.ROWS; i++) {
            double l = Math.sqrt(Math.pow(p[i * 3] - p[i * 3 - 3], 2) + Math.pow(p[i * 3 + 1] - p[i * 3 - 2], 2) + Math.pow(p[i * 3 + 2] - p[i * 3 - 1], 2));
            assertEquals(1, l, 0.01, "part " + i);
            assertTrue(p[i * 3 + 2] > -0.6, "part " + i + " is in the back: " + p[i * 3 + 2]);
        }
    }

    @Test
    void hangsWhenYouStand() {
        float[] p = after(NO_WIND, forward(0), 200);
        whole(p);
        assertTrue(tip(p, 1) > 15.5 && tip(p, 2) < 3, "down " + tip(p, 1) + ", out " + tip(p, 2));
        assertEquals(0, tip(p, 0), 0.01);
    }

    @Test
    void fliesTheFurtherTheFasterYouAre() {
        float walk = tip(after(NO_WIND, forward(0.216), 60), 2);
        float sprint = tip(after(NO_WIND, forward(0.281), 60), 2);
        float glide = tip(after(NO_WIND, forward(1.5), 60), 2);
        assertTrue(walk > 5 && walk < sprint && sprint < glide && glide < 16.1, walk + ", " + sprint + ", " + glide);
        assertTrue(tip(after(NO_WIND, forward(-0.2), 60), 2) < 2, "backwards it lies on the back");
        assertTrue(tip(after(NO_WIND, new CapeCloth.Move(0, -2, 0, 0, 0, false), 60), 1) < 4, "falling lifts it");
    }

    @Test
    void movesInTheWindAndSideways() {
        CapeCloth c = new CapeCloth();
        float least = 99;
        float most = -99;
        for (int i = 0; i < 400; i++) {
            c.tick(forward(0), FEEL);
            float out = tip(c.shape(1f), 2);
            if (i > 50) {
                least = Math.min(least, out);
                most = Math.max(most, out);
            }
        }
        assertTrue(most - least > 0.5 && most < 8, least + " to " + most);
        assertTrue(tip(after(NO_WIND, new CapeCloth.Move(0, 0, 0.2, 0, 0, false), 40), 0) < -2, "walking to the left leaves it on the right");
        assertTrue(tip(after(NO_WIND, new CapeCloth.Move(0, 0, 0, 12, 0, false), 10), 0) < -0.2, "turning to the right as well");
        assertEquals(0, tip(after(new CapeCloth.Feel(100, 100, 100, 20, false), new CapeCloth.Move(0, 0, 0.2, 9, 0, false), 40), 0), 0.02);
    }

    @Test
    void survivesAnything() {
        Random r = new Random(4);
        CapeCloth c = new CapeCloth();
        for (int i = 0; i < 4000; i++) {
            c.tick(new CapeCloth.Move(r.nextGaussian() * 2, r.nextGaussian() * 2, r.nextGaussian() * 2, r.nextGaussian() * 90, r.nextDouble() * 1.6, r.nextInt(5) == 0),
                    new CapeCloth.Feel(r.nextInt(301), r.nextInt(201), 30 + r.nextInt(271), r.nextInt(101), r.nextBoolean()));
            for (float f : c.shape(0.5f)) {
                assertTrue(Math.abs(f) < 17, "" + f);
            }
            whole(c.shape(1f));
        }
        c.tick(new CapeCloth.Move(500, 0, 0, 0, 0, false), FEEL);
        assertTrue(tip(c.shape(0f), 1) > 15, "a teleport starts anew");
    }

    @Test
    void theStiffOneIsTheOneOfTheGame() {
        float[] p = CapeCloth.still(0, 40, 0, 0, 0, 0);
        whole(p);
        assertEquals(16 * Math.sin(Math.toRadians(26)), tip(p, 2), 0.05);
        float[] bent = CapeCloth.still(0, 40, 0, 1, 1, 7);
        whole(bent);
        assertTrue(bent[3 * 3 + 2] < p[3 * 3 + 2], "bent, it is steeper at the top");
    }

    @AfterEach
    void reset() {
        Config.get().capeServices.clear();
    }

    @Test
    void servicesHaveAnOrder() {
        List<String> l = Config.get().capeServices;
        assertTrue(l.isEmpty(), "nobody is asked at first");
        CapeServices.place(Service.OPTIFINE, 1);
        CapeServices.place(Service.LABYMOD, 1);
        assertEquals(List.of("labymod", "optifine"), l);
        CapeServices.place(Service.LABYMOD, 2);
        assertEquals(List.of("optifine", "labymod"), l);
        CapeServices.place(Service.LABYMOD, 5); // further than the last is the last
        assertEquals(List.of("optifine", "labymod"), l);
        CapeServices.place(Service.LABYMOD, 0);
        assertEquals(List.of("optifine"), l);
        CapeServices.place(Service.SKINMC, 6);
        assertEquals(2, CapeServices.place(Service.SKINMC));
        CapeServices.place(Service.OPTIFINE, 0);
        assertEquals(List.of("skinmc"), l);
        assertEquals(CapeServices.PLACES.length, Service.values().length + 1);
    }

    @Test
    void addressesAndAnswers() throws IOException {
        UUID id = UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        assertEquals("https://a.b/Notch/069a79f4-44e9-4726-a5be-fca90e38aaf5/069a79f444e94726a5befca90e38aaf5",
                CapeServices.fill("https://a.b/$name/$id/$idNoHyphen", "Notch", id));
        assertNull(CapeServices.pictureIn(JsonParser.parseString("{\"animatedCape\":false,\"cape_url\":null}").getAsJsonObject()));
        assertEquals("x", CapeServices.pictureIn(JsonParser.parseString("{\"animatedCape\":false,\"cape_url\":\"x\",\"animated_cape_url\":\"y\"}").getAsJsonObject()));
        assertEquals("y", CapeServices.pictureIn(JsonParser.parseString("{\"animatedCape\":true,\"cape_url\":\"x\",\"animated_cape_url\":\"y\"}").getAsJsonObject()));
        assertEquals("z", CapeServices.pictureIn(JsonParser.parseString("{\"cloak\":{\"frames\":1,\"texture\":\"z\"}}").getAsJsonObject()));
        assertThrows(IOException.class, () -> CapeServices.checkPng(new byte[100]));
        byte[] huge = new byte[40];
        huge[0] = (byte) 0x89;
        huge[1] = 'P';
        huge[2] = 'N';
        huge[3] = 'G';
        huge[17] = huge[21] = 1; // 65536 x 65536
        assertThrows(IOException.class, () -> CapeServices.checkPng(huge));
    }

    @Test
    void elytraIsFound() {
        assertTrue(Capes.wings((x, y) -> x == 60 && y == 20 ? -1 : 0, 128));
        assertEquals(false, Capes.wings((x, y) -> x < 22 ? -1 : 0, 64));
    }
}
