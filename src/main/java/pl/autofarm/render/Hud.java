package pl.autofarm.render;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import pl.autofarm.config.FarmConfig;
import pl.autofarm.farm.FarmModule;
import pl.autofarm.gui.Draw;
import pl.autofarm.gui.Theme;

/** Mały panel w rogu ekranu ze statusem AutoFarm. */
public final class Hud {
    private static float show = 0f;
    private static long last = System.nanoTime();

    private Hud() {}

    public static void render(GuiGraphics g, DeltaTracker tracker) {
        Minecraft mc = Minecraft.getInstance();
        FarmConfig c = FarmConfig.get();
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        show = Draw.approach(show, c.hud && c.enabled ? 1f : 0f, 10f, dt);
        if (show < 0.02f || mc.player == null || mc.options.hideGui) return;

        Font f = mc.font;
        FarmModule farm = FarmModule.INSTANCE;
        String l1 = "AutoFarm";
        String mode = FarmModule.modeName(c.mode);
        String l2 = "Zniszczone: " + farm.broken() + "  •  " + String.format("%.0f", farm.perMinute()) + "/min";
        String l3 = "Zasięg " + String.format("%.1f", c.range) + "  •  Delay " + c.delayMs + "ms  •  W zasięgu: " + farm.candidates().size();

        int w = Math.max(f.width(l1) + f.width(mode) + 24, Math.max(f.width(l2), f.width(l3))) + 16;
        int x = (int) (6 - (1f - Draw.easeOutCubic(show)) * (w + 10));
        int y = 6;
        int h = 44;

        Draw.shadow(g, x, y, x + w, y + h, 6, 4, show);
        Draw.round(g, x, y, x + w, y + h, 6, Draw.alpha(0xE6101015, show));
        Draw.hGradient(g, x + 6, y, x + w - 6, y + 2, Draw.alpha(Theme.accent(), show), Draw.alpha(Theme.accent2(), show));

        float pulse = (float) (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0));
        Draw.circle(g, x + 10, y + 10, 3, Draw.alpha(Draw.lerpColor(0xFF22C55E, 0xFF86EFAC, pulse), show));
        g.drawString(f, l1, x + 17, y + 6, Draw.alpha(Theme.TEXT, show), true);
        int mx = x + 17 + f.width(l1) + 6;
        Draw.round(g, mx - 3, y + 4, mx + f.width(mode) + 3, y + 16, 3, Draw.alpha(Theme.accent(), show * 0.85f));
        g.drawString(f, mode, mx, y + 6, Draw.alpha(0xFFFFFFFF, show), false);
        g.drawString(f, l2, x + 8, y + 20, Draw.alpha(Theme.TEXT_DIM, show), false);
        g.drawString(f, l3, x + 8, y + 32, Draw.alpha(Theme.TEXT_MUTED, show), false);
    }
}
