package dev.raze.client.core;

import java.util.Arrays;

/** Tempos de quadro em buffers fixos: não aloca nada durante o jogo. */
public final class FrameStats {
    private static final int SIZE = 2048;
    private final float[] ms = new float[SIZE], sorted = new float[SIZE];
    private int next, count;
    private long last, computedAt;
    public float frameMs, averageFps, low1, low01;
    public int stutters;

    public void frame(long nanos) {
        long previous = last;
        last = nanos;
        if (previous == 0) return;
        float value = (nanos - previous) / 1_000_000f;
        if (value <= 0 || value > 1000) return; // pausa ou carregamento
        frameMs = value;
        ms[next] = value;
        next = (next + 1) % SIZE;
        if (count < SIZE) count++;
        if (nanos - computedAt > 500_000_000L) { computedAt = nanos; compute(); }
    }

    public void compute() {
        if (count == 0) return;
        System.arraycopy(ms, 0, sorted, 0, count);
        Arrays.sort(sorted, 0, count);
        double total = 0;
        for (int i = 0; i < count; i++) total += sorted[i];
        float average = (float) (total / count);
        averageFps = 1000 / average;
        low1 = lowest(Math.max(1, count / 100));
        low01 = lowest(Math.max(1, count / 1000));
        int n = 0;
        for (int i = count - 1; i >= 0 && sorted[i] > Math.max(average * 2.5f, 8); i--) n++;
        stutters = n;
    }

    /** FPS médio dos n quadros mais lentos. */
    private float lowest(int n) {
        double total = 0;
        for (int i = count - n; i < count; i++) total += sorted[i];
        return (float) (1000 * n / total);
    }
}
