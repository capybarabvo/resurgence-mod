package com.resurgence.client.ui;

public class PrimitiveBench {
    static class Counter implements Raster.Sink {
        long fills = 0;

        public void fill(int x0, int y0, int x1, int y1, int argb) {
            fills++;
        }
    }

    public static void main(String[] args) {
        Counter c = new Counter();
        int iterations = 1000;

        for (int q = 0; q < 3; q++) {
            c.fills = 0;
            long start = System.nanoTime();

            for (int i = 0; i < iterations; i++) {
                Raster.shadow(c, 0, 0, 400, 250, 18, 24, 0.35f,
                        0x000000, q == 1);
            }

            System.out.printf(
                    "Shadow q%d: %d fills/call | %.2f us/call%n",
                    q,
                    c.fills / iterations,
                    (System.nanoTime() - start) / 1000.0 / iterations
            );
        }

        for (int q = 0; q < 2; q++) {
            c.fills = 0;
            long start = System.nanoTime();

            for (int i = 0; i < iterations; i++) {
                Raster.ring(c, 0, 0, 400, 250, 18, 2.5f,
                        0xFFFFFFFF, null, q == 0 ? 0 : Raster.HARD_INNER);
            }

            System.out.printf(
                    "Ring mode%d: %d fills/call | %.2f us/call%n",
                    q,
                    c.fills / iterations,
                    (System.nanoTime() - start) / 1000.0 / iterations
            );
        }

        c.fills = 0;
        long start = System.nanoTime();

        for (int i = 0; i < iterations; i++) {
            Raster.fillRound(c, 0, 0, 400, 250, 18, 0xFFFFFFFF);
        }

        System.out.printf(
                "RoundRect: %d fills/call | %.2f us/call%n",
                c.fills / iterations,
                (System.nanoTime() - start) / 1000.0 / iterations
        );
    }
}