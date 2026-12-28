package dev.raze.client.core;

/** Reduz efeitos quando o FPS fica abaixo do alvo e devolve aos poucos quando estabiliza. */
public final class AdaptiveQuality {
    private double quality = 1;
    private int good;

    public double quality() { return quality; }
    public void reset() { quality = 1; good = 0; }

    /** Chamar uma vez por segundo. */
    public void update(double fps, double target) {
        if (fps < target * 0.95) {
            quality = Math.max(0.2, quality - 0.1);
            good = 0;
        } else if (fps > target * 1.1 && ++good >= 3) {
            quality = Math.min(1, quality + 0.05);
        }
    }
}
