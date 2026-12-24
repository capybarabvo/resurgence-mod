package com.resurgence.client.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** Turns the shape of a cape into triangles: ten sixteenths wide, one thick. */
final class CapeMesh {
    static final float HALF = 5f;
    private static final float THICK = 1f;

    /** Which parts of the picture are on which side: u0, v0, u1, v1. The outer side is seen from behind the player. */
    record Skin(float[] outer, float[] inner, float[] left, float[] right, float[] top, float[] bottom) {
        /** The layout of the textures of the game, 64 x 32. */
        static final Skin GAME = new Skin(px(1, 1, 11, 17), px(12, 1, 22, 17), px(0, 1, 1, 17), px(11, 1, 12, 17), px(1, 0, 11, 1), px(11, 0, 21, 1));
        private static final float[] ALL = {0, 0, 1, 1};
        /** One picture on every side. */
        static final Skin PLAIN = new Skin(ALL, ALL, new float[]{0, 0, 0.05f, 1}, new float[]{0.95f, 0, 1, 1}, new float[]{0, 0, 1, 0.03f}, new float[]{0, 0.97f, 1, 1});

        private static float[] px(float u0, float v0, float u1, float v1) {
            return new float[]{u0 / 64, v0 / 32, u1 / 64, v1 / 32};
        }
    }

    private final float[] shape;
    private final boolean blocks;
    /** down and out of the direction that points away from the back, for each row. */
    private final float[] normals = new float[2 * (CapeCloth.ROWS + 1)];
    private final int color;
    private final int light;
    private final int overlay;

    /** @param shape see {@link CapeCloth#shape}; blocks: sixteen boards that lie like steps instead of one cloth */
    CapeMesh(float[] shape, boolean blocks, int color, int light, int overlay) {
        this.shape = shape;
        this.blocks = blocks;
        this.color = color;
        this.light = light;
        this.overlay = overlay;
        for (int i = 0; i <= CapeCloth.ROWS; i++) {
            int a = Math.max(0, i - 1);
            int b = Math.min(CapeCloth.ROWS, i + 1);
            normal(a, b, normals, i * 2);
        }
    }

    private void normal(int a, int b, float[] to, int at) {
        float down = shape[b * 3 + 1] - shape[a * 3 + 1];
        float out = shape[b * 3 + 2] - shape[a * 3 + 2];
        float l = Math.max(1e-4f, (float) Math.hypot(down, out));
        to[at] = -out / l;
        to[at + 1] = down / l;
    }

    /** All six sides. */
    void whole(PoseStack.Pose pose, VertexConsumer v, Skin skin) {
        for (int i = 0; i < CapeCloth.ROWS; i++) {
            float[] n = ends(i);
            float t0 = (float) i / CapeCloth.ROWS;
            float t1 = (float) (i + 1) / CapeCloth.ROWS;
            face(pose, v, n, i, i + 1, -HALF, HALF, THICK, skin.outer, t0, t1, 1);
            face(pose, v, n, i, i + 1, HALF, -HALF, 0, skin.inner, t0, t1, -1);
            edge(pose, v, n, i, -HALF, skin.left, t0, t1, -1);
            edge(pose, v, n, i, HALF, skin.right, t0, t1, 1);
            if (i == 0 || blocks) {
                cap(pose, v, n, i, 0, skin.top, -1);
            }
            if (i == CapeCloth.ROWS - 1 || blocks) {
                cap(pose, v, n, i, 1, skin.bottom, 1);
            }
        }
    }

    /** A picture on the outer or the inner side; area is where: half of its size, from the middle of the cape. */
    void picture(PoseStack.Pose pose, VertexConsumer v, float halfW, float halfH, float[] uv, float gap, boolean inside) {
        float middle = CapeCloth.ROWS / 2f;
        float from = middle - halfH;
        float to = middle + halfH;
        for (int i = (int) Math.floor(from); i < to; i++) {
            float a = Math.max(from, i);
            float b = Math.min(to, i + 1);
            if (b - a < 1e-4f || i < 0 || i >= CapeCloth.ROWS) {
                continue;
            }
            float t0 = (a - from) / (to - from);
            float t1 = (b - from) / (to - from);
            if (inside) {
                face(pose, v, ends(i), a, b, halfW, -halfW, -gap, uv, t0, t1, -1);
            } else {
                face(pose, v, ends(i), a, b, -halfW, halfW, THICK + gap, uv, t0, t1, 1);
            }
        }
    }

    /** The directions at the upper and the lower end of part i. */
    private float[] ends(int i) {
        float[] n = new float[4];
        if (blocks) { // all of them the same way, or there would be gaps between them
            normal(0, CapeCloth.ROWS, n, 0);
            n[2] = n[0];
            n[3] = n[1];
        } else {
            System.arraycopy(normals, i * 2, n, 0, 4);
        }
        return n;
    }

    /** x0 is where the picture begins. The left of the player is on the left when seen from behind. */
    private void face(PoseStack.Pose pose, VertexConsumer v, float[] n, float a, float b, float x0, float x1, float off,
                      float[] uv, float t0, float t1, int way) {
        float v0 = uv[1] + (uv[3] - uv[1]) * t0;
        float v1 = uv[1] + (uv[3] - uv[1]) * t1;
        int i = Math.min(CapeCloth.ROWS - 1, (int) Math.floor(a));
        point(pose, v, n, i, a - i, -x0, off, uv[0], v0, 0, way);
        point(pose, v, n, i, b - i, -x0, off, uv[0], v1, 0, way);
        point(pose, v, n, i, b - i, -x1, off, uv[2], v1, 0, way);
        point(pose, v, n, i, a - i, -x1, off, uv[2], v0, 0, way);
    }

    private void edge(PoseStack.Pose pose, VertexConsumer v, float[] n, int i, float x, float[] uv, float t0, float t1, int way) {
        float v0 = uv[1] + (uv[3] - uv[1]) * t0;
        float v1 = uv[1] + (uv[3] - uv[1]) * t1;
        point(pose, v, n, i, 0, -x, 0, uv[0], v0, -way, 0);
        point(pose, v, n, i, 1, -x, 0, uv[0], v1, -way, 0);
        point(pose, v, n, i, 1, -x, THICK, uv[2], v1, -way, 0);
        point(pose, v, n, i, 0, -x, THICK, uv[2], v0, -way, 0);
    }

    /** The upper (end 0) or lower (1) side of part i. */
    private void cap(PoseStack.Pose pose, VertexConsumer v, float[] n, int i, int end, float[] uv, int way) {
        float[] along = {0, n[end * 2 + 1] * way, -n[end * 2] * way};
        for (int k = 0; k < 4; k++) {
            boolean far = k == 1 || k == 2;
            boolean outer = k > 1;
            point(pose, v, n, i, end, far ? -HALF : HALF, outer ? THICK : 0, uv[far ? 2 : 0], uv[outer ? 3 : 1], 0, 0, along);
        }
    }

    /** A point of part i. along: 0 is its upper end, 1 the lower one. */
    private void point(PoseStack.Pose pose, VertexConsumer v, float[] n, int i, float along, float x, float off, float u, float w, int nx, int way) {
        point(pose, v, n, i, along, x, off, u, w, nx, way, null);
    }

    private void point(PoseStack.Pose pose, VertexConsumer v, float[] n, int i, float along, float x, float off, float u, float w, int nx, int way, float[] light) {
        float nd = n[0] + (n[2] - n[0]) * along;
        float no = n[1] + (n[3] - n[1]) * along;
        int k = i * 3;
        float side = shape[k] + (shape[k + 3] - shape[k]) * along;
        float down = shape[k + 1] + (shape[k + 4] - shape[k + 1]) * along;
        float out = shape[k + 2] + (shape[k + 5] - shape[k + 2]) * along;
        if (blocks) { // as far away as the middle of the board
            float away = (down - (shape[k + 1] + shape[k + 4]) / 2) * nd + (out - (shape[k + 2] + shape[k + 5]) / 2) * no;
            down -= away * nd;
            out -= away * no;
        }
        vertex(pose, v, side + x, down + nd * off, out + no * off, u, w, light == null ? nx : light[0], light == null ? nd * way : light[1],
                light == null ? no * way : light[2]);
    }

    private void vertex(PoseStack.Pose pose, VertexConsumer v, float side, float down, float out, float u, float w, float nx, float nd, float no) {
        v.addVertex(pose, side / 16, down / 16, (float) (out + CapeCloth.BACK) / 16).setColor(color).setUv(u, w)
                .setOverlay(overlay).setLight(light).setNormal(pose, nx, nd, no);
    }
}
