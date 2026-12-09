package pl.autofarm.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Pomocnicze rysowanie: zaokrąglone prostokąty, cienie, kolory. */
public final class Draw {
    private Draw() {}

    public static int alpha(int argb, float mul) {
        int a = (argb >>> 24) & 0xFF;
        a = Math.max(0, Math.min(255, Math.round(a * mul)));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    public static int withAlpha(int rgb, int a) {
        return (Math.max(0, Math.min(255, a)) << 24) | (rgb & 0x00FFFFFF);
    }

    public static int lerpColor(int c1, int c2, float t) {
        t = Math.max(0, Math.min(1, t));
        int a = (int) (((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
        int r = (int) (((c1 >> 16) & 0xFF) + (((c2 >> 16) & 0xFF) - ((c1 >> 16) & 0xFF)) * t);
        int g = (int) (((c1 >> 8) & 0xFF) + (((c2 >> 8) & 0xFF) - ((c1 >> 8) & 0xFF)) * t);
        int b = (int) ((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static float approach(float cur, float target, float speed, float dt) {
        float k = 1f - (float) Math.exp(-speed * dt);
        return cur + (target - cur) * k;
    }

    public static float easeOutBack(float t) {
        float c1 = 1.70158f, c3 = c1 + 1;
        return 1 + c3 * (float) Math.pow(t - 1, 3) + c1 * (float) Math.pow(t - 1, 2);
    }

    public static float easeOutCubic(float t) { return 1 - (float) Math.pow(1 - t, 3); }

    /** Zaokrąglony prostokąt (wypełniony). */
    public static void round(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int color) {
        if ((color >>> 24) == 0) return;
        r = Math.min(r, Math.min((x2 - x1) / 2, (y2 - y1) / 2));
        if (r <= 0) { g.fill(x1, y1, x2, y2, color); return; }
        g.fill(x1, y1 + r, x2, y2 - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(r * r - dy * dy));
            g.fill(x1 + inset, y1 + i, x2 - inset, y1 + i + 1, color);
            g.fill(x1 + inset, y2 - i - 1, x2 - inset, y2 - i, color);
        }
    }

    /** Zaokrąglony prostokąt z obramowaniem. */
    public static void roundBorder(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int border, int fill) {
        round(g, x1, y1, x2, y2, r, border);
        round(g, x1 + 1, y1 + 1, x2 - 1, y2 - 1, Math.max(0, r - 1), fill);
    }

    /** Miękki cień pod panelem. */
    public static void shadow(GuiGraphics g, int x1, int y1, int x2, int y2, int r, int size, float alpha) {
        for (int i = size; i > 0; i--) {
            int a = (int) (alpha * 40 * (1f - (float) i / (size + 1)));
            round(g, x1 - i, y1 - i + 2, x2 + i, y2 + i + 2, r + i, withAlpha(0x000000, a / 2));
        }
    }

    /** Poziomy gradient (rysowany pionowymi paskami). */
    public static void hGradient(GuiGraphics g, int x1, int y1, int x2, int y2, int c1, int c2) {
        int w = Math.max(1, x2 - x1);
        int step = Math.max(1, w / 48);
        for (int x = x1; x < x2; x += step) {
            float t = (float) (x - x1) / w;
            g.fill(x, y1, Math.min(x2, x + step), y2, lerpColor(c1, c2, t));
        }
    }

    public static void circle(GuiGraphics g, int cx, int cy, int r, int color) {
        round(g, cx - r, cy - r, cx + r, cy + r, r, color);
    }
}
