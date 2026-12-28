package dev.raze.client.core;

/** Decide quais partículas criar. Totens nunca passam por aqui. */
public final class ParticleBudget {
    public enum Kind { NORMAL, EXPLOSION, EXPLOSION_EMITTER, SMOKE }
    private double credit;
    private int thisTick, explosions;

    public void tick() { thisTick = 0; }

    /** explosionMode: 0 = todas, 1 = reduzidas, 2 = nenhuma. density de 0 a 1. */
    public boolean allow(Kind kind, double density, int maxPerTick, int explosionMode, boolean hideSmoke) {
        if (kind == Kind.SMOKE && hideSmoke) return false;
        if (kind == Kind.EXPLOSION_EMITTER && explosionMode == 2) return false;
        if (kind == Kind.EXPLOSION) {
            if (explosionMode == 2) return false;
            if (explosionMode == 1 && explosions++ % 4 != 0) return false;
        }
        if (thisTick >= maxPerTick) return false;
        credit += Math.max(0, Math.min(1, density));
        if (credit < 0.999) return false;
        credit -= 1;
        thisTick++;
        return true;
    }
}
