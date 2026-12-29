package dev.raze.client.mc;

import java.time.LocalTime;
import net.minecraft.client.MinecraftClient;

/** Ícone e miniatura animada de cada mod. Desenhos próprios, feitos com formas simples. */
final class Previews {
    static String icon(String id) {
        return switch (id) {
            case "autoclicker", "cps" -> "cursor";
            case "hitparticles" -> "spark";
            case "hitsound" -> "sound";
            case "killeffect" -> "skull";
            case "fullbright" -> "sun";
            case "zoom" -> "zoom";
            case "lowfire" -> "fire";
            case "viewmodel" -> "hand";
            case "rescale" -> "frame";
            case "fps", "smartfps" -> "gauge";
            case "ping" -> "wifi";
            case "coords" -> "pin";
            case "clock" -> "clock";
            case "memory", "memoryalert" -> "memory";
            case "keystrokes" -> "keys";
            case "armor" -> "shield";
            case "potions" -> "flask";
            case "combo" -> "combo";
            case "target" -> "target";
            case "particlecontrol" -> "dots";
            case "entityculling" -> "cube";
            case "frametime" -> "graph";
            case "togglesprint" -> "run";
            case "serveraddress" -> "globe";
            case "watermark" -> "tag";
            case "saturation" -> "food";
            case "speed" -> "speed";
            case "itemcount" -> "box";
            case "totemcounter" -> "totem";
            case "reach" -> "ruler";
            case "clearweather" -> "cloud";
            default -> "chip";
        };
    }

    private static void center(ClickGui ui, String s, String font, int cx, int y, int color) {
        ui.text(s, font, cx - ui.textWidth(s, font) / 2, y, color);
    }
    /** Boneco simples de blocos. */
    private static void figure(ClickGui ui, int cx, int y, int color) {
        ui.rect(cx - 7, y, 14, 14, color);
        ui.rect(cx - 8, y + 16, 16, 22, color);
        ui.rect(cx - 14, y + 16, 5, 20, color);
        ui.rect(cx + 9, y + 16, 5, 20, color);
        ui.rect(cx - 8, y + 39, 7, 20, color);
        ui.rect(cx + 1, y + 39, 7, 20, color);
    }

    static void draw(ClickGui ui, String id, int x, int y, int w, int h, boolean hovered) {
        MinecraftClient mc = MinecraftClient.getInstance();
        int cx = x + w / 2, cy = y + h / 2;
        double time = (System.currentTimeMillis() % 100000) / 1000.0;
        int white = ui.col(0xFFFFFF, 0.92), soft = ui.col(0xFFFFFF, 0.4), faint = ui.col(0xFFFFFF, 0.14);
        int accent = ui.col(dev.raze.client.RazeClient.CONFIG.look.accentColor(), 1);
        int green = ui.col(0x4ADE80, 1), aqua = ui.col(0x45E0D0, 1), gold = ui.col(0xFFC44D, 1);
        switch (id) {
            case "fps" -> center(ui, mc.getCurrentFps() + " FPS", "r16", cx, cy - 6, white);
            case "cps" -> center(ui, Features.LEFT.get(System.currentTimeMillis()) + " | " + Features.RIGHT.get(System.currentTimeMillis()) + " CPS", "r16", cx, cy - 6, white);
            case "ping" -> center(ui, "42 ms", "r16", cx, cy - 6, green);
            case "clock" -> center(ui, String.format("%tR", LocalTime.now()), "r16", cx, cy - 6, white);
            case "memory" -> {
                Runtime r = Runtime.getRuntime();
                long used = (r.totalMemory() - r.freeMemory()) * 100 / r.maxMemory();
                center(ui, "Memória: " + used + "%", "r13", cx, cy - 12, white);
                ui.round(cx - 50, cy + 6, 100, 6, 3, faint);
                ui.round(cx - 50, cy + 6, (int) used, 6, 3, accent);
            }
            case "coords" -> {
                String[][] rows = { { "X", "128" }, { "Y", "64" }, { "Z", "-312" }, { "Dir", "Norte (-Z)" } };
                for (int i = 0; i < 4; i++) {
                    ui.text(rows[i][0], "r13", cx - 46, y + 18 + i * 17, soft);
                    ui.text(rows[i][1], "r13", cx - 18, y + 18 + i * 17, white);
                }
            }
            case "keystrokes" -> {
                int step = (int) (time * 2) % 4;
                String[] keys = { "W", "A", "S", "D" };
                int[][] at = { { -11, 14 }, { -35, 38 }, { -11, 38 }, { 13, 38 } };
                for (int i = 0; i < 4; i++) {
                    ui.round(cx + at[i][0], y + at[i][1], 22, 22, 5, i == step ? accent : faint);
                    center(ui, keys[i], "m11", cx + at[i][0] + 11, y + at[i][1] + 7, white);
                }
                ui.round(cx - 35, y + 63, 34, 18, 5, faint);
                ui.round(cx + 1, y + 63, 34, 18, 5, faint);
                center(ui, "LMB", "m11", cx - 18, y + 68, white);
                center(ui, "RMB", "m11", cx + 18, y + 68, white);
            }
            case "armor" -> {
                String[] values = { "363", "528", "495", "429" };
                for (int i = 0; i < 4; i++) {
                    int ax = cx - 68 + i * 36;
                    ui.icon("shield", ax + 4, y + 25, 20, i == 3 ? gold : aqua);
                    center(ui, values[i], "m11", ax + 14, y + 58, i == 3 ? gold : white);
                }
            }
            case "potions" -> {
                ui.icon("flask", cx - 48, cy - 14, 28, accent);
                ui.text("Velocidade II", "m13", cx - 12, cy - 11, white);
                ui.text("1:30", "r13", cx - 12, cy + 6, soft);
            }
            case "combo" -> center(ui, (2 + (int) time % 6) + " combo", "r16", cx, cy - 6, white);
            case "target" -> {
                double life = 0.35 + 0.6 * Math.abs(Math.sin(time * 0.8));
                ui.text("Oponente", "m13", cx - 56, cy - 22, white);
                ui.text(String.format("%.1f HP", 20 * life), "r13", cx - 56, cy - 3, green);
                ui.round(cx - 56, cy + 17, 112, 6, 3, faint);
                ui.round(cx - 56, cy + 17, (int) (112 * life), 6, 3, green);
            }
            case "frametime" -> {
                for (int i = 0; i < 18; i++) {
                    int bar = 10 + (int) (28 * Math.abs(Math.sin(i * 0.9 + time * 2) * Math.cos(i * 0.31 + time)));
                    ui.rect(cx - 72 + i * 8, y + 72 - bar, 5, bar, bar > 30 ? gold : green);
                }
            }
            case "serveraddress" -> center(ui, "play.exemplo.net", "r13", cx, cy - 5, white);
            case "watermark" -> {
                ui.round(cx - 66, cy - 13, 132, 26, 8, faint);
                ui.icon("logo", cx - 56, cy - 7, 14, accent);
                ui.text("RazeClient  " + mc.getCurrentFps() + " FPS", "m11", cx - 36, cy - 4, white);
            }
            case "saturation" -> center(ui, "Saturação: 5.0", "r13", cx, cy - 5, white);
            case "speed" -> center(ui, String.format("%.1f blocos/s", 5.6 + Math.sin(time * 3) * 0.3), "r13", cx, cy - 5, white);
            case "itemcount" -> {
                ui.icon("box", cx - 34, cy - 13, 26, gold);
                ui.text("x128", "r16", cx, cy - 6, white);
            }
            case "totemcounter" -> {
                ui.icon("totem", cx - 26, cy - 17, 34, gold);
                ui.text("3", "r16", cx + 16, cy - 6, white);
            }
            case "reach" -> center(ui, "3.00 blocos", "r16", cx, cy - 6, white);
            case "autoclicker" -> {
                double p = (time * 2.5) % 1;
                int r = (int) (6 + p * 24);
                ui.round(cx - r, cy - r, r * 2, r * 2, r, ui.col(0xFFFFFF, 0.2 * (1 - p)));
                ui.icon("cursor", cx - 8, cy - 8 + (p < 0.15 ? 2 : 0), 28, white);
            }
            case "hitparticles" -> {
                figure(ui, cx, y + 18, soft);
                for (int i = 0; i < 9; i++) {
                    double p = (time * 0.9 + i / 9.0) % 1, a = i * 2.4;
                    ui.round(cx + (int) (Math.cos(a) * p * 52), cy + (int) (Math.sin(a) * p * 36), 4, 4, 2, ui.col(0xFFD45A, 1 - p));
                }
            }
            case "hitsound" -> {
                for (int i = 0; i < 15; i++) {
                    int bar = 6 + (int) (40 * Math.abs(Math.sin(time * 5 + i * 0.8)) * (1 - Math.abs(i - 7) / 9.0));
                    ui.round(cx - 59 + i * 8, cy - bar / 2, 4, bar, 2, i % 2 == 0 ? accent : soft);
                }
            }
            case "killeffect" -> {
                double p = time % 1.6;
                figure(ui, cx, y + 20, p < 1 ? soft : faint);
                if (p > 0.9 && p < 1.3) { ui.rect(cx - 2, y + 4, 4, h - 8, white); ui.rect(cx - 10, y + 4, 20, h - 8, faint); }
            }
            case "fullbright" -> {
                double p = 0.5 + 0.5 * Math.sin(time * 2);
                ui.round(cx - 34, cy - 34, 68, 68, 34, ui.col(0xFFE9A8, 0.08 + 0.14 * p));
                ui.icon("sun", cx - 20, cy - 20, 40, ui.col(0xFFE9A8, 1));
            }
            case "zoom" -> {
                double s = 1 + 0.7 * Math.max(0, Math.sin(time * 1.6));
                for (int i = -1; i <= 1; i++) {
                    int size = (int) (12 * s);
                    ui.round(cx + (int) (i * 30 * s) - size / 2, cy - size / 2 - 4, size, size, size / 2, soft);
                    ui.rect(cx + (int) (i * 30 * s) - 2, cy + size / 2 - 4, 4, 16, faint);
                }
            }
            case "lowfire" -> {
                ui.rect(x + 12, y + h - 8, w - 24, 2, faint);
                for (int i = 0; i < 13; i++) {
                    int bar = 8 + (int) (20 * Math.abs(Math.sin(time * 6 + i * 1.7)));
                    ui.round(x + 16 + i * (w - 40) / 12, y + h - 8 - bar, 8, bar, 4, ui.col(i % 2 == 0 ? 0xFF7A29 : 0xFFB02E, 0.9));
                }
            }
            case "viewmodel" -> ui.icon("hand", cx - 4 + (int) (Math.sin(time * 2) * 16), cy - 14 + (int) (Math.cos(time * 2) * 6), 46, white);
            case "rescale" -> {
                int half = 34 + (int) (16 * (0.5 + 0.5 * Math.sin(time * 1.5)));
                ui.round(cx - half, cy - 24, half * 2, 48, 6, faint);
                ui.icon("frame", cx - 16, cy - 16, 32, white);
            }
            case "particlecontrol" -> {
                for (int i = 0; i < 26; i++) {
                    double p = (time * 0.4 + i * 0.137) % 1;
                    ui.round(x + 14 + (i * 53) % (w - 30), y + 8 + (int) (p * (h - 20)), 3, 3, 1, ui.col(0xFFFFFF, i % 3 == 0 ? 0.8 : 0.16));
                }
            }
            case "entityculling" -> {
                figure(ui, cx - 34, y + 18, soft);
                for (int i = 0; i < 3; i++) ui.round(cx + 4 + i * 22, cy - 4 - i * 6, 14 - i * 3, 14 - i * 3, 3,
                    ui.col(0xFFFFFF, Math.sin(time * 2 - i) > 0 ? 0.35 : 0.07));
            }
            case "smartfps" -> {
                center(ui, "alvo 120 FPS", "m11", cx, cy - 16, soft);
                ui.round(cx - 56, cy + 4, 112, 8, 4, faint);
                ui.round(cx - 56, cy + 4, 60 + (int) (48 * Math.abs(Math.sin(time))), 8, 4, green);
            }
            case "memoryalert" -> {
                boolean alert = Math.sin(time * 3) > 0;
                center(ui, "Memória em 91%", "m13", cx, cy - 6, alert ? accent : soft);
            }
            case "togglesprint" -> {
                for (int i = 0; i < 4; i++) {
                    int lx = x + 14 + (int) (((time * 90 + i * 41) % Math.max(1, w - 60)));
                    ui.rect(w - (lx - x) + x - 30, y + 20 + i * 18, 18, 2, faint);
                }
                ui.icon("run", cx - 20, cy - 20, 40, white);
            }
            case "clearweather" -> {
                ui.icon("sun", cx + 2, cy - 30, 32, gold);
                ui.icon("cloud", cx - 34 - (int) (8 * Math.sin(time)), cy - 12, 40, soft);
            }
            case "appearance" -> {
                int[] colors = { 0xE5304A, 0x4D7CFE, 0x3DDC84, 0xFFB020, 0x9D5CFF };
                for (int i = 0; i < 5; i++) ui.round(cx - 62 + i * 27, cy - 9 + (int) (Math.sin(time * 2 + i) * 4), 18, 18, 9, ui.col(colors[i], 1));
            }
            case "hudeditor" -> {
                int bx = cx - 50 + (int) (Math.sin(time) * 20);
                ui.round(bx, cy - 24, 52, 18, 5, faint);
                ui.round(cx + 6, cy + 8, 46, 18, 5, faint);
                ui.icon("move", bx + 40, cy - 14, 22, white);
            }
            case "perfcenter" -> draw(ui, "frametime", x, y, w, h, hovered);
            case "profiles" -> {
                String[] names = { "Default", "BoxPvP" };
                for (int i = 0; i < 2; i++) {
                    ui.round(cx - 54, cy - 26 + i * 30, 108, 24, 8, faint);
                    center(ui, names[i], "m11", cx, cy - 18 + i * 30, white);
                }
            }
            default -> { }
        }
    }
}
