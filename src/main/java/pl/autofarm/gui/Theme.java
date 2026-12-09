package pl.autofarm.gui;

import pl.autofarm.config.FarmConfig;

public final class Theme {
    private Theme() {}

    public static final String[] NAMES = {"Fiolet", "Cyjan", "Szmaragd", "Róż", "Złoty", "Ocean"};
    public static final int[] ACCENTS = {0xFF8B5CF6, 0xFF22D3EE, 0xFF10B981, 0xFFF43F5E, 0xFFF59E0B, 0xFF3B82F6};
    public static final int[] ACCENTS_2 = {0xFFEC4899, 0xFF6366F1, 0xFF84CC16, 0xFFF97316, 0xFFEF4444, 0xFF06B6D4};

    public static int accent() { return ACCENTS[Math.floorMod(FarmConfig.get().theme, ACCENTS.length)]; }
    public static int accent2() { return ACCENTS_2[Math.floorMod(FarmConfig.get().theme, ACCENTS_2.length)]; }

    public static final int TEXT = 0xFFF4F4F5;
    public static final int TEXT_DIM = 0xFFA1A1AA;
    public static final int TEXT_MUTED = 0xFF71717A;

    public static int panel() { return Draw.alpha(0xFF101015, (float) FarmConfig.get().panelOpacity); }
    public static int sidebar() { return Draw.alpha(0xFF0A0A0E, (float) FarmConfig.get().panelOpacity); }
    public static final int CARD = 0x33FFFFFF & 0x1FFFFFFF;
    public static final int TRACK = 0xFF27272F;
}
