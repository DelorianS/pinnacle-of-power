package vale;

import java.util.Arrays;

/** X contiguous, then Z, then Y. The closed outer shell is a guard for the six neighbours. */
final class LightGrid {
    static final int W = 48, H = 32, SLICE = W * W, SIZE = SLICE * H;
    private static final int[] STEPS = {1, -1, W, -W, SLICE, -SLICE};
    private final int[] queue = new int[SIZE];
    private final boolean[] queued = new boolean[SIZE];
    private int head, tail;
    final int[] rgb = new int[SIZE];

    void clear() {
        head = tail = 0;
        Arrays.fill(rgb, -1);
    }

    // -1 blocks light, 0 is transparent. Each channel has 15 levels.
    void put(int index, int color) {
        rgb[index] = color;
        if (color > 0) enqueue(index);
    }

    void resetQueue() {
        while (head < tail) queued[queue[head++ % SIZE]] = false;
    }

    private void enqueue(int index) {
        if (!queued[index]) {
            queue[tail++ % SIZE] = index;
            queued[index] = true;
        }
    }

    void spread() {
        while (head < tail) {
            int i = queue[head++ % SIZE];
            queued[i] = false;
            int c = rgb[i];
            int r = Math.max(0, (c & 0xf00) - 0x200);
            int g = Math.max(0, (c & 0xf0) - 0x20);
            int b = Math.max(0, (c & 15) - 2);
            if ((r | g | b) == 0) continue;
            for (int step : STEPS) {
                int j = i + step, old = rgb[j];
                if (old < 0) continue;
                int next = Math.max(r, old & 0xf00) | Math.max(g, old & 0xf0) | Math.max(b, old & 15);
                if (next != old) {
                    rgb[j] = next;
                    enqueue(j);
                }
            }
        }
    }
}
