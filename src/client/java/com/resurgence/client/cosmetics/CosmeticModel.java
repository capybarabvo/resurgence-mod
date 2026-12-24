package com.resurgence.client.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A model made with Blockbench (.bbmodel): cubes in groups, with the pictures inside the file. Everything is worked
 * out once; what is left are squares in the space of Blockbench: 16 units a block, feet at 0, the back at +z.
 */
public final class CosmeticModel {
    public static final int MAX_CUBES = 3000;
    private static final int MAX_DEPTH = 64;

    /** Four corners of x, y, z, u, v (top left, top right, bottom right, bottom left), a normal, and the light it gives: 0..15. */
    public record Quad(float[] corners, float nx, float ny, float nz, int glow, int texture) {}

    public final String name;
    public final List<Quad> quads = new ArrayList<>();
    /** The pictures as PNG files. */
    public final List<byte[]> pictures = new ArrayList<>();
    /** The box around all of it: least x, y, z, then greatest. */
    public final float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

    private final Map<String, JsonObject> cubes = new HashMap<>();
    private final Map<String, JsonObject> groups = new HashMap<>();
    private final List<float[]> sizes = new ArrayList<>();

    /** @throws RuntimeException when it is not a model with cubes and a picture */
    public static CosmeticModel parse(String json) {
        return new CosmeticModel(JsonParser.parseString(json).getAsJsonObject());
    }

    private CosmeticModel(JsonObject root) {
        name = root.has("name") ? root.get("name").getAsString() : "";
        float w = 16;
        float h = 16;
        if (root.has("resolution")) {
            w = number(root.getAsJsonObject("resolution"), "width", 16);
            h = number(root.getAsJsonObject("resolution"), "height", 16);
        }
        for (JsonElement e : list(root, "textures")) {
            JsonObject t = e.getAsJsonObject();
            String source = t.has("source") ? t.get("source").getAsString() : "";
            if (!source.startsWith("data:image/png;base64,")) {
                throw new IllegalArgumentException("a picture is not inside the file");
            }
            pictures.add(Base64.getDecoder().decode(source.substring(source.indexOf(',') + 1)));
            sizes.add(new float[] {Math.max(1, number(t, "uv_width", w)), Math.max(1, number(t, "uv_height", h))});
        }
        if (list(root, "elements").size() > MAX_CUBES) {
            throw new IllegalArgumentException("more than " + MAX_CUBES + " cubes");
        }
        for (JsonElement e : list(root, "elements")) {
            JsonObject c = e.getAsJsonObject();
            if ((!c.has("type") || c.get("type").getAsString().equals("cube")) && visible(c)) {
                cubes.put(c.get("uuid").getAsString(), c);
            }
        }
        for (JsonElement e : list(root, "groups")) { // Blockbench 5 keeps them apart from the tree
            groups.put(e.getAsJsonObject().get("uuid").getAsString(), e.getAsJsonObject());
        }
        for (JsonElement e : list(root, "outliner")) {
            node(e, new Matrix4f(), 0);
        }
        cubes.clear();
        groups.clear();
        if (quads.isEmpty() || pictures.isEmpty()) {
            throw new IllegalArgumentException("no cubes with a picture");
        }
    }

    private void node(JsonElement e, Matrix4f parent, int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalArgumentException("groups too deep");
        }
        if (e.isJsonPrimitive()) {
            JsonObject cube = cubes.remove(e.getAsString()); // once: a broken file must not repeat it for ever
            if (cube != null) {
                cube(cube, parent);
            }
            return;
        }
        JsonObject g = e.getAsJsonObject();
        JsonObject apart = g.has("uuid") ? groups.get(g.get("uuid").getAsString()) : null;
        JsonObject look = g.has("origin") || apart == null ? g : apart;
        if (!visible(look)) {
            return;
        }
        Matrix4f m = turned(parent, look);
        for (JsonElement c : list(g, "children")) {
            node(c, m, depth + 1);
        }
    }

    private static boolean visible(JsonObject o) {
        return (!o.has("visibility") || o.get("visibility").getAsBoolean()) && (!o.has("export") || o.get("export").getAsBoolean());
    }

    /** Turned around its origin, x first, like Blockbench does. */
    private static Matrix4f turned(Matrix4f parent, JsonObject o) {
        float[] at = vector(o, "origin");
        float[] r = vector(o, "rotation");
        return new Matrix4f(parent).translate(at[0], at[1], at[2])
                .rotateZYX((float) Math.toRadians(r[2]), (float) Math.toRadians(r[1]), (float) Math.toRadians(r[0]))
                .translate(-at[0], -at[1], -at[2]);
    }

    private void cube(JsonObject c, Matrix4f parent) {
        float[] a = vector(c, "from");
        float[] b = vector(c, "to");
        float fat = number(c, "inflate", 0);
        Matrix4f m = turned(parent, c);
        int glow = Math.max(0, Math.min(15, (int) number(c, "light_emission", 0)));
        float x0 = a[0] - fat, y0 = a[1] - fat, z0 = a[2] - fat, x1 = b[0] + fat, y1 = b[1] + fat, z1 = b[2] + fat;
        JsonObject faces = c.getAsJsonObject("faces");
        face(faces, "north", m, glow, 0, 0, -1, x1, y1, z0, x0, y1, z0, x0, y0, z0, x1, y0, z0);
        face(faces, "south", m, glow, 0, 0, 1, x0, y1, z1, x1, y1, z1, x1, y0, z1, x0, y0, z1);
        face(faces, "east", m, glow, 1, 0, 0, x1, y1, z1, x1, y1, z0, x1, y0, z0, x1, y0, z1);
        face(faces, "west", m, glow, -1, 0, 0, x0, y1, z0, x0, y1, z1, x0, y0, z1, x0, y0, z0);
        face(faces, "up", m, glow, 0, 1, 0, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
        face(faces, "down", m, glow, 0, -1, 0, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0);
    }

    private void face(JsonObject faces, String side, Matrix4f m, int glow, float nx, float ny, float nz, float... p) {
        JsonObject f = faces.getAsJsonObject(side);
        if (f == null || !f.has("texture") || !f.get("texture").isJsonPrimitive() || !f.has("uv")) {
            return; // Blockbench writes null for a side without a picture
        }
        int texture = f.get("texture").getAsInt();
        if (texture < 0 || texture >= pictures.size()) {
            return;
        }
        float[] size = sizes.get(texture);
        JsonArray uv = f.getAsJsonArray("uv");
        float u0 = uv.get(0).getAsFloat() / size[0], v0 = uv.get(1).getAsFloat() / size[1];
        float u1 = uv.get(2).getAsFloat() / size[0], v1 = uv.get(3).getAsFloat() / size[1];
        float[] us = {u0, u1, u1, u0};
        float[] vs = {v0, v0, v1, v1};
        int turn = Math.floorMod(Math.round(number(f, "rotation", 0) / 90f), 4);
        float[] out = new float[20];
        Vector3f v = new Vector3f();
        for (int i = 0; i < 4; i++) {
            m.transformPosition(p[i * 3], p[i * 3 + 1], p[i * 3 + 2], v);
            int from = Math.floorMod(i - turn, 4);
            out[i * 5] = v.x;
            out[i * 5 + 1] = v.y;
            out[i * 5 + 2] = v.z;
            out[i * 5 + 3] = us[from];
            out[i * 5 + 4] = vs[from];
            for (int k = 0; k < 3; k++) {
                box[k] = Math.min(box[k], out[i * 5 + k]);
                box[k + 3] = Math.max(box[k + 3], out[i * 5 + k]);
            }
        }
        m.transformDirection(nx, ny, nz, v).normalize();
        quads.add(new Quad(out, v.x, v.y, v.z, glow, texture));
    }

    private static JsonArray list(JsonObject o, String key) {
        return o.has(key) && o.get(key).isJsonArray() ? o.getAsJsonArray(key) : new JsonArray();
    }

    private static float number(JsonObject o, String key, float otherwise) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsFloat() : otherwise;
    }

    private static float[] vector(JsonObject o, String key) {
        JsonArray a = list(o, key);
        return a.size() == 3 ? new float[] {a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()} : new float[3];
    }
}
