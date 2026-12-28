package dev.raze.client.core;

import java.util.ArrayDeque;

public final class CpsCounter {
    private final ArrayDeque<Long> clicks = new ArrayDeque<>();
    public void click(long nowMs) { clicks.addLast(nowMs); }
    public int get(long nowMs) {
        while (!clicks.isEmpty() && nowMs - clicks.peekFirst() >= 1000) clicks.removeFirst();
        return clicks.size();
    }
}
