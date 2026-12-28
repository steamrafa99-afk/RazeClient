package dev.raze.client.core;

public final class Themes {
    public record Theme(String name, int background, int panel, int accent, int text) {}
    public static final Theme[] ALL = {
        new Theme("Raze Default", 0x0B0B10, 0x14141C, 0xE5304A, 0xECECF2),
        new Theme("Midnight", 0x070B18, 0x0F1730, 0x4D7CFE, 0xE6ECFF),
        new Theme("Dark Red", 0x100707, 0x1D0C0C, 0xB3202A, 0xF2E6E6),
        new Theme("Blood", 0x12070A, 0x210D12, 0xD0021B, 0xFFE9EC),
        new Theme("Crimson", 0x14060C, 0x26101A, 0xDC143C, 0xFFEAF0),
        new Theme("Purple Night", 0x0F0A18, 0x1B1230, 0x9D5CFF, 0xF0E9FF),
        new Theme("Cyberpunk", 0x0D0221, 0x1F0A3D, 0xF9F002, 0x00F0FF),
        new Theme("Ocean", 0x04141C, 0x0A2533, 0x18B6C9, 0xE2FBFF),
        new Theme("Minimal", 0x101010, 0x171717, 0xBBBBBB, 0xEEEEEE),
        new Theme("AMOLED", 0x000000, 0x050505, 0xFFFFFF, 0xFFFFFF),
    };
    public static final String[] STYLES = { "Modern", "Classic", "Compact", "Glass", "Minimal" };

    /** Aparência da ClickGUI e do HUD; faz parte de cada perfil. */
    public static final class Look {
        public int theme = 0, style = 0, accent = -1; // accent -1 = o do tema
        public double opacity = 0.9, scale = 1;
        public boolean shadows = true;
        public int blur = 5, spacing = 4, animationSpeed = 1, font = 0;

        public void sanitize() {
            blur = Math.max(0, Math.min(10, blur));
            spacing = Math.max(2, Math.min(16, spacing));
            animationSpeed = Math.max(0, Math.min(3, animationSpeed));
            font = Math.floorMod(font, 2);
            theme = Math.floorMod(theme, ALL.length);
            style = Math.floorMod(style, STYLES.length);
            accent = accent < 0 ? -1 : accent & 0xFFFFFF;
            opacity = Double.isFinite(opacity) ? Math.max(0.3, Math.min(1, opacity)) : 0.9;
            scale = Double.isFinite(scale) ? Math.max(0.6, Math.min(1.5, scale)) : 1;
        }
        public Theme current() { return ALL[theme]; }
        public int accentColor() { return accent < 0 ? current().accent() : accent; }
    }
}
