package com.resurgence.client.cosmetics;

import com.resurgence.client.Config;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CosmeticModelTest {
    private static CosmeticModel bundled(String id) throws IOException {
        try (InputStream in = CosmeticModel.class.getResourceAsStream("/resurgence-cosmetics/" + id + ".bbmodel")) {
            assertNotNull(in, id);
            return CosmeticModel.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @Test
    void everyReadyMadeModelCanBeRead() throws IOException {
        for (Cosmetics.Entry e : Cosmetics.READY_MADE) {
            CosmeticModel m = bundled(e.id());
            assertTrue(m.quads.size() >= 80, e.id() + " has " + m.quads.size() + " sides");
            assertEquals(1, m.pictures.size(), e.id());
            for (CosmeticModel.Quad q : m.quads) {
                assertEquals(1f, Math.sqrt(q.nx() * q.nx() + q.ny() * q.ny() + q.nz() * q.nz()), 1e-4, e.id());
                for (int i = 0; i < 4; i++) {
                    assertTrue(q.corners()[i * 5 + 3] >= -1e-4 && q.corners()[i * 5 + 3] <= 1.0001f, e.id() + " u");
                    assertTrue(q.corners()[i * 5 + 4] >= -1e-4 && q.corners()[i * 5 + 4] <= 1.0001f, e.id() + " v");
                }
            }
            // as tall as something a player could carry, and behind the body (its back is at z = 2)
            float tall = Math.max(m.box[4] - m.box[1], m.box[3] - m.box[0]) * e.scale();
            assertTrue(tall > 20 && tall < 60, e.id() + " is " + tall);
        }
    }

    /** The normal has to point the way the corners go round, or the light and the previews are wrong. */
    @Test
    void cornersGoRoundTheirNormal() throws IOException {
        for (Cosmetics.Entry e : Cosmetics.READY_MADE) {
            for (CosmeticModel.Quad q : bundled(e.id()).quads) {
                float[] p = q.corners();
                float ax = p[5] - p[0], ay = p[6] - p[1], az = p[7] - p[2], bx = p[15] - p[0], by = p[16] - p[1], bz = p[17] - p[2];
                float dot = (ay * bz - az * by) * q.nx() + (az * bx - ax * bz) * q.ny() + (ax * by - ay * bx) * q.nz();
                assertTrue(dot < 0, e.id()); // clockwise from outside
            }
        }
    }

    private static final String PNG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

    private static String model(String group, String cube) {
        return "{\"resolution\":{\"width\":16,\"height\":16},\"textures\":[{\"source\":\"" + PNG + "\"}],\"elements\":[{\"uuid\":\"a\",\"type\":\"cube\","
                + "\"from\":[0,0,0],\"to\":[2,4,6]," + cube + "\"faces\":{\"north\":{\"uv\":[0,0,8,16],\"texture\":0},\"up\":{\"uv\":[0,0,1,1],\"texture\":null}}}],"
                + "\"outliner\":[{" + group + "\"children\":[\"a\",\"a\"]}]}";
    }

    @Test
    void groupsTurnAroundTheirOrigin() {
        CosmeticModel m = CosmeticModel.parse(model("\"origin\":[0,0,0],\"rotation\":[0,0,90],", ""));
        assertEquals(1, m.quads.size(), "a side without a picture and a cube that is named twice");
        assertArrayEquals(new float[] {-4, 0, 0, 0, 2, 0}, m.box, 1e-4f); // x becomes y, y becomes -x
        assertEquals(0.5f, m.quads.getFirst().corners()[8], 1e-6f);
    }

    @Test
    void inflateAndLight() {
        CosmeticModel m = CosmeticModel.parse(model("", "\"inflate\":0.5,\"light_emission\":15,"));
        assertArrayEquals(new float[] {-0.5f, -0.5f, -0.5f, 2.5f, 4.5f, -0.5f}, m.box, 1e-4f);
        assertEquals(15, m.quads.getFirst().glow());
    }

    @Test
    void refusesWhatIsNoModel() {
        assertThrows(RuntimeException.class, () -> CosmeticModel.parse("[]"));
        assertThrows(RuntimeException.class, () -> CosmeticModel.parse("{}"));
        assertThrows(RuntimeException.class, () -> CosmeticModel.parse(model("", "").replace(PNG, "C:/somewhere.png")));
        assertThrows(RuntimeException.class, () -> CosmeticModel.parse(model("\"visibility\":false,", "")));
    }

    /** The same numbers as the script of the avatar. */
    @Test
    void swingsLikeTheAvatar() {
        Config c = new Config();
        Sway s = new Sway();
        double angle = 0, speed = 0;
        for (int i = 0; i < 40; i++) {
            double forward = i < 20 ? 0.1 : 0;
            s.tick(forward, 0, c);
            double to = Math.max(-35, Math.min(8, -forward * 220));
            speed = (speed + (to - angle) * 0.2) * 0.6;
            angle += speed;
            if (angle > 8 || angle < -35) {
                angle = Math.max(-35, Math.min(8, angle));
                speed = 0;
            }
            assertEquals(angle, s.at(0, 1f), 1e-3, "tick " + i);
        }
        for (int i = 0; i < 200; i++) {
            s.tick(-9, 9, c);
            assertTrue(s.at(0, 1f) <= 8 && s.at(1, 1f) <= 15);
        }
    }
}
