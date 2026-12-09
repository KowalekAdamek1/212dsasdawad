package pl.autofarm.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** Własne, animowane widgety GUI. */
public final class Widgets {
    private Widgets() {}

    static Font font() { return Minecraft.getInstance().font; }

    public abstract static class W {
        public int x, y, w, h;
        protected float hover;

        public void layout(int x, int y, int w) { this.x = x; this.y = y; this.w = w; }
        public int height() { return h; }
        public boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }

        public void render(GuiGraphics g, int mx, int my, float dt, float a) {
            hover = Draw.approach(hover, in(mx, my) ? 1f : 0f, 14f, dt);
            draw(g, mx, my, dt, a);
        }

        protected abstract void draw(GuiGraphics g, int mx, int my, float dt, float a);
        public boolean click(double mx, double my, int button) { return false; }
        public void drag(double mx, double my) {}
        public void release() {}
    }

    // ------------------------------------------------------------------ nagłówek sekcji
    public static class Header extends W {
        private final String text;
        public Header(String text) { this.text = text; this.h = 18; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            Draw.round(g, x, y + 6, x + 3, y + 14, 1, Draw.alpha(Theme.accent(), a));
            g.drawString(font(), text.toUpperCase(), x + 7, y + 6, Draw.alpha(Theme.TEXT_DIM, a), false);
        }
    }

    // ------------------------------------------------------------------ opis / tekst
    public static class Note extends W {
        private final String text;
        public Note(String text) { this.text = text; this.h = 12; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            g.drawString(font(), text, x + 2, y + 2, Draw.alpha(Theme.TEXT_MUTED, a), false);
        }
    }

    // ------------------------------------------------------------------ przełącznik
    public static class Toggle extends W {
        private final String label, desc;
        private final BooleanSupplier get;
        private final Consumer<Boolean> set;
        private float knob;

        public Toggle(String label, String desc, BooleanSupplier get, Consumer<Boolean> set) {
            this.label = label; this.desc = desc; this.get = get; this.set = set;
            this.h = desc == null ? 22 : 30;
            this.knob = get.getAsBoolean() ? 1f : 0f;
        }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            boolean on = get.getAsBoolean();
            knob = Draw.approach(knob, on ? 1f : 0f, 16f, dt);
            Draw.round(g, x, y, x + w, y + h - 3, 5, Draw.alpha(Draw.lerpColor(0x14FFFFFF, 0x22FFFFFF, hover), a));
            g.drawString(font(), label, x + 8, y + 6, Draw.alpha(Theme.TEXT, a), false);
            if (desc != null) g.drawString(font(), desc, x + 8, y + 16, Draw.alpha(Theme.TEXT_MUTED, a), false);

            int sw = 26, sh = 14;
            int sx = x + w - sw - 8, sy = y + (h - 3 - sh) / 2;
            int track = Draw.lerpColor(Theme.TRACK, Theme.accent(), knob);
            Draw.round(g, sx, sy, sx + sw, sy + sh, 7, Draw.alpha(track, a));
            int kx = (int) (sx + 2 + (sw - 14) * knob);
            Draw.circle(g, kx + 5, sy + 7, 5, Draw.alpha(0xFFFFFFFF, a));
        }

        @Override public boolean click(double mx, double my, int b) {
            if (!in(mx, my)) return false;
            set.accept(!get.getAsBoolean());
            return true;
        }
    }

    // ------------------------------------------------------------------ suwak
    public static class Slider extends W {
        private final String label;
        private final double min, max, step;
        private final DoubleSupplier get;
        private final DoubleConsumer set;
        private final DoubleFunction<String> fmt;
        private boolean dragging;
        private float shown = -1;

        public Slider(String label, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, DoubleFunction<String> fmt) {
            this.label = label; this.min = min; this.max = max; this.step = step; this.get = get; this.set = set; this.fmt = fmt;
            this.h = 34;
        }

        private int tx1() { return x + 8; }
        private int tx2() { return x + w - 8; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            double v = get.getAsDouble();
            float target = (float) ((v - min) / (max - min));
            shown = shown < 0 ? target : Draw.approach(shown, target, dragging ? 30f : 14f, dt);

            Draw.round(g, x, y, x + w, y + h - 3, 5, Draw.alpha(Draw.lerpColor(0x14FFFFFF, 0x22FFFFFF, hover), a));
            g.drawString(font(), label, x + 8, y + 5, Draw.alpha(Theme.TEXT, a), false);
            String val = fmt.apply(v);
            int vw = font().width(val);
            Draw.round(g, x + w - vw - 14, y + 3, x + w - 6, y + 14, 3, Draw.alpha(0x30FFFFFF, a));
            g.drawString(font(), val, x + w - vw - 10, y + 5, Draw.alpha(Theme.accent(), a), false);

            int ty = y + 21;
            Draw.round(g, tx1(), ty, tx2(), ty + 4, 2, Draw.alpha(Theme.TRACK, a));
            int fx = (int) (tx1() + (tx2() - tx1()) * shown);
            if (fx > tx1() + 1) Draw.hGradient(g, tx1(), ty, fx, ty + 4, Draw.alpha(Theme.accent(), a), Draw.alpha(Theme.accent2(), a));
            int kr = dragging ? 5 : (int) (4 + hover);
            Draw.circle(g, fx, ty + 2, kr + 1, Draw.alpha(Theme.accent(), a * 0.5f));
            Draw.circle(g, fx, ty + 2, kr, Draw.alpha(0xFFFFFFFF, a));
        }

        private void apply(double mx) {
            double t = Math.max(0, Math.min(1, (mx - tx1()) / (double) (tx2() - tx1())));
            double v = min + (max - min) * t;
            v = Math.round(v / step) * step;
            set.accept(Math.max(min, Math.min(max, v)));
        }

        @Override public boolean click(double mx, double my, int b) {
            if (!in(mx, my)) return false;
            dragging = true;
            apply(mx);
            return true;
        }

        @Override public void drag(double mx, double my) { if (dragging) apply(mx); }
        @Override public void release() { dragging = false; }
    }

    // ------------------------------------------------------------------ wybór trybu (segmenty)
    public static class Segmented extends W {
        private final String label;
        private final String[] opts;
        private final IntSupplier get;
        private final IntConsumer set;
        private float pos = -1;

        public Segmented(String label, String[] opts, IntSupplier get, IntConsumer set) {
            this.label = label; this.opts = opts; this.get = get; this.set = set;
            this.h = label == null ? 24 : 36;
        }

        private int top() { return label == null ? y : y + 12; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            int sel = get.getAsInt();
            if (sel >= 0) pos = pos < 0 ? sel : Draw.approach(pos, sel, 16f, dt);
            else pos = -1;
            if (label != null) g.drawString(font(), label, x + 2, y + 1, Draw.alpha(Theme.TEXT_DIM, a), false);
            int ty = top();
            Draw.round(g, x, ty, x + w, ty + 21, 6, Draw.alpha(0x22FFFFFF, a));
            float sw = (w - 4) / (float) opts.length;
            if (pos >= 0) {
                int px = (int) (x + 2 + sw * pos);
                Draw.round(g, px, ty + 2, (int) (px + sw), ty + 19, 5, Draw.alpha(Theme.accent(), a));
            }
            for (int i = 0; i < opts.length; i++) {
                int cx = (int) (x + 2 + sw * i + sw / 2);
                boolean hov = mx >= x + 2 + sw * i && mx < x + 2 + sw * (i + 1) && my >= ty && my < ty + 21;
                int col = i == sel ? 0xFFFFFFFF : (hov ? Theme.TEXT : Theme.TEXT_DIM);
                g.drawCenteredString(font(), opts[i], cx, ty + 7, Draw.alpha(col, a));
            }
        }

        @Override public boolean click(double mx, double my, int b) {
            int ty = top();
            if (mx < x || mx >= x + w || my < ty || my >= ty + 21) return false;
            float sw = (w - 4) / (float) opts.length;
            int i = (int) ((mx - x - 2) / sw);
            set.accept(Math.max(0, Math.min(opts.length - 1, i)));
            return true;
        }
    }

    // ------------------------------------------------------------------ przycisk
    public static class Button extends W {
        private final String text;
        private final Runnable action;
        private final boolean danger;
        private float press;

        public Button(String text, boolean danger, Runnable action) {
            this.text = text; this.action = action; this.danger = danger; this.h = 24;
        }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            press = Draw.approach(press, 0f, 10f, dt);
            int base = danger ? 0xFFEF4444 : Theme.accent();
            int col = Draw.lerpColor(Draw.alpha(base, 0.55f), base, hover);
            int inset = (int) (press * 2);
            Draw.round(g, x + inset, y + inset, x + w - inset, y + 21 - inset, 5, Draw.alpha(col, a));
            g.drawCenteredString(font(), text, x + w / 2, y + 7, Draw.alpha(0xFFFFFFFF, a));
        }

        @Override public boolean click(double mx, double my, int b) {
            if (!in(mx, my)) return false;
            press = 1f;
            action.run();
            return true;
        }
    }

    // ------------------------------------------------------------------ wybór koloru motywu
    public static class Swatches extends W {
        public Swatches() { this.h = 40; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            int sel = Math.floorMod(pl.autofarm.config.FarmConfig.get().theme, Theme.ACCENTS.length);
            g.drawString(font(), "Motyw: " + Theme.NAMES[sel], x + 2, y + 1, Draw.alpha(Theme.TEXT_DIM, a), false);
            for (int i = 0; i < Theme.ACCENTS.length; i++) {
                int cx = x + 12 + i * 26, cy = y + 24;
                boolean hov = Math.abs(mx - cx) <= 9 && Math.abs(my - cy) <= 9;
                if (i == sel) Draw.circle(g, cx, cy, 11, Draw.alpha(0xFFFFFFFF, a));
                Draw.circle(g, cx, cy, hov ? 10 : 9, Draw.alpha(Theme.ACCENTS[i], a));
                Draw.circle(g, cx + 3, cy + 3, 4, Draw.alpha(Theme.ACCENTS_2[i], a));
            }
        }

        @Override public boolean click(double mx, double my, int b) {
            for (int i = 0; i < Theme.ACCENTS.length; i++) {
                int cx = x + 12 + i * 26, cy = y + 24;
                if (Math.abs(mx - cx) <= 10 && Math.abs(my - cy) <= 10) {
                    pl.autofarm.config.FarmConfig.get().theme = i;
                    return true;
                }
            }
            return false;
        }
    }

    // ------------------------------------------------------------------ wiersz własnego bloku z usuwaniem
    public static class BlockRow extends W {
        private final String id;
        private final Runnable remove;

        public BlockRow(String id, Runnable remove) { this.id = id; this.remove = remove; this.h = 20; }

        @Override protected void draw(GuiGraphics g, int mx, int my, float dt, float a) {
            Draw.round(g, x, y, x + w, y + 17, 4, Draw.alpha(Draw.lerpColor(0x14FFFFFF, 0x22FFFFFF, hover), a));
            g.drawString(font(), id, x + 8, y + 5, Draw.alpha(Theme.TEXT, a), false);
            boolean hx = mx >= x + w - 20 && mx < x + w && my >= y && my < y + 17;
            Draw.round(g, x + w - 18, y + 2, x + w - 3, y + 15, 3, Draw.alpha(hx ? 0xFFEF4444 : 0x40EF4444, a));
            g.drawCenteredString(font(), "x", x + w - 10, y + 5, Draw.alpha(0xFFFFFFFF, a));
        }

        @Override public boolean click(double mx, double my, int b) {
            if (mx >= x + w - 20 && mx < x + w && my >= y && my < y + 17) { remove.run(); return true; }
            return false;
        }
    }
}
