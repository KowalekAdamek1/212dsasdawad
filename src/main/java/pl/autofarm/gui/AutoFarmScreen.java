package pl.autofarm.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.autofarm.AutoFarmClient;
import pl.autofarm.config.FarmConfig;
import pl.autofarm.farm.FarmModule;
import pl.autofarm.gui.Widgets.*;

import java.util.ArrayList;
import java.util.List;

/** Główne GUI moda (Prawy Shift). */
public class AutoFarmScreen extends Screen {
    private static int lastTab = 0;

    private static final String[] TAB_NAMES = {"AutoFarm", "Bloki", "Visuale", "Animacje", "Ustawienia"};
    private static final ItemStack[] TAB_ICONS = {
            new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.WHEAT), new ItemStack(Items.ENDER_EYE),
            new ItemStack(Items.GOLDEN_SWORD), new ItemStack(Items.COMPARATOR)};

    private static final int PW = 460, PH = 290, SIDE = 118;

    private int tab = lastTab;
    private final List<W> widgets = new ArrayList<>();
    private final long openTime = System.currentTimeMillis();
    private long lastFrame = System.nanoTime();
    private float tabPos = lastTab;
    private final float[] tabHover = new float[TAB_NAMES.length];
    private double scroll, scrollShown;
    private int contentHeight;
    private boolean rebuild;
    private float toggleAnim = FarmConfig.get().enabled ? 1f : 0f;

    public AutoFarmScreen() {
        super(Component.literal("AutoFarm"));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override protected void init() { build(); }

    private int px() { return (width - PW) / 2; }
    private int py() { return (height - PH) / 2; }

    // ======================================================================== zakładki
    private void build() {
        widgets.clear();
        FarmConfig c = FarmConfig.get();
        switch (tab) {
            case 0 -> {
                widgets.add(new Header("Tryb kopania"));
                widgets.add(new Segmented(null, new String[]{"Default", "Fast", "Fastest"},
                        () -> c.mode.ordinal(), i -> c.mode = FarmConfig.Mode.values()[i]));
                widgets.add(new Note(modeDescription()));
                widgets.add(new Header("Parametry"));
                widgets.add(new Slider("Range", 1.0, 6.0, 0.1, () -> c.range, v -> c.range = v, v -> String.format("%.1f", v)));
                widgets.add(new Slider("Delay", 0, 500, 5, () -> c.delayMs, v -> c.delayMs = (int) v, v -> (int) v + " ms"));
                widgets.add(new Slider("Limit bloków / tick (Fastest)", 1, 64, 1, () -> c.maxPerTick, v -> c.maxPerTick = (int) v, v -> String.valueOf((int) v)));
                widgets.add(new Header("Zachowanie"));
                widgets.add(new Toggle("Obracaj głowę", "Patrz na kopany blok (anty-cheat friendly)", () -> c.rotate, b -> c.rotate = b));
                widgets.add(new Toggle("Auto narzędzie", "Bierze najlepszy kilof/motykę z hotbara", () -> c.autoTool, b -> c.autoTool = b));
                widgets.add(new Toggle("Chroń narzędzie", "Stop gdy wytrzymałość < 10", () -> c.protectTool, b -> c.protectTool = b));
                widgets.add(new Toggle("Machaj ręką", null, () -> c.swingHand, b -> c.swingHand = b));
                widgets.add(new Toggle("Pauza w skrzyniach / EQ", null, () -> c.pauseInContainers, b -> c.pauseInContainers = b));
            }
            case 1 -> {
                widgets.add(new Header("Uprawy"));
                widgets.add(new Toggle("Pszenica", null, () -> c.wheat, b -> c.wheat = b));
                widgets.add(new Toggle("Marchewki", null, () -> c.carrots, b -> c.carrots = b));
                widgets.add(new Toggle("Ziemniaki", null, () -> c.potatoes, b -> c.potatoes = b));
                widgets.add(new Toggle("Buraki", null, () -> c.beetroots, b -> c.beetroots = b));
                widgets.add(new Toggle("Netherowa brodawka", null, () -> c.netherWart, b -> c.netherWart = b));
                widgets.add(new Toggle("Arbuzy / Dynie", null, () -> c.melonPumpkin, b -> c.melonPumpkin = b));
                widgets.add(new Toggle("Trzcina cukrowa", "Tnie tylko górę, korzeń zostaje", () -> c.sugarCane, b -> c.sugarCane = b));
                widgets.add(new Toggle("Tylko dojrzałe", null, () -> c.onlyMature, b -> c.onlyMature = b));
                widgets.add(new Toggle("Auto sadzenie", "Sadzi z hotbara po zebraniu", () -> c.replant, b -> c.replant = b));
                widgets.add(new Header("GenCash"));
                widgets.add(new Toggle("Genblocki", "Kamień, rudy, bloki rud, obsydian…", () -> c.genblocks, b -> c.genblocks = b));
                widgets.add(new Header("Własne bloki (" + c.customBlocks.size() + ")"));
                widgets.add(new Button("+ Dodaj blok z celownika", false, () -> { AutoFarmClient.addLookedBlock(); rebuild = true; }));
                for (String id : new ArrayList<>(c.customBlocks)) {
                    widgets.add(new BlockRow(id, () -> { c.customBlocks.remove(id); rebuild = true; }));
                }
                if (c.customBlocks.isEmpty()) widgets.add(new Note("Spójrz na blok (np. genblock) i kliknij przycisk wyżej."));
            }
            case 2 -> {
                widgets.add(new Header("Wizualizacje 3D"));
                widgets.add(new Toggle("Box celu", "Pulsujący box + pasek postępu kopania", () -> c.showTarget, b -> c.showTarget = b));
                widgets.add(new Toggle("Pierścień zasięgu", "Animowany okrąg range wokół gracza", () -> c.showRange, b -> c.showRange = b));
                widgets.add(new Toggle("Podgląd brusha", "Podświetla wszystkie bloki w zasięgu", () -> c.showBrush, b -> c.showBrush = b));
                widgets.add(new Toggle("Efekt Ghost", "Zniszczony blok kurczy się i znika", () -> c.ghostEffect, b -> c.ghostEffect = b));
                widgets.add(new Toggle("Przez ściany", null, () -> c.throughWalls, b -> c.throughWalls = b));
                widgets.add(new Header("Ekran"));
                widgets.add(new Toggle("HUD statusu", "Panel w rogu: tryb, bloki/min", () -> c.hud, b -> c.hud = b));
            }
            case 3 -> {
                widgets.add(new Header("Animacja machania"));
                widgets.add(new Segmented(null, new String[]{"Vanilla", "Smooth", "Spin"}, () -> c.swingMode < 3 ? c.swingMode : -1, i -> c.swingMode = i));
                widgets.add(new Segmented(null, new String[]{"Slide", "Punch", "Swirl"}, () -> c.swingMode >= 3 ? c.swingMode - 3 : -1, i -> c.swingMode = i + 3));
                widgets.add(new Slider("Szybkość machania", 2, 20, 1, () -> c.swingSpeed, v -> c.swingSpeed = (int) v,
                        v -> (int) v + (v == 6 ? " (vanilla)" : v < 6 ? " (szybko)" : " (wolno)")));
                widgets.add(new Header("Pozycja przedmiotu"));
                widgets.add(new Slider("Skala", 0.5, 1.5, 0.05, () -> c.itemScale, v -> c.itemScale = v, v -> String.format("%.2fx", v)));
                widgets.add(new Slider("Pozycja X", -0.5, 0.5, 0.01, () -> c.itemX, v -> c.itemX = v, v -> String.format("%.2f", v)));
                widgets.add(new Slider("Pozycja Y", -0.5, 0.5, 0.01, () -> c.itemY, v -> c.itemY = v, v -> String.format("%.2f", v)));
                widgets.add(new Slider("Pozycja Z", -0.5, 0.5, 0.01, () -> c.itemZ, v -> c.itemZ = v, v -> String.format("%.2f", v)));
                widgets.add(new Button("Reset animacji", true, () -> {
                    c.swingMode = 0; c.swingSpeed = 6; c.itemScale = 1; c.itemX = 0; c.itemY = 0; c.itemZ = 0;
                }));
            }
            case 4 -> {
                widgets.add(new Header("Wygląd"));
                widgets.add(new Swatches());
                widgets.add(new Slider("Krycie panelu", 0.5, 1.0, 0.01, () -> c.panelOpacity, v -> c.panelOpacity = v, v -> Math.round(v * 100) + "%"));
                widgets.add(new Toggle("Animacje GUI", null, () -> c.guiAnimations, b -> c.guiAnimations = b));
                widgets.add(new Header("Sterowanie"));
                widgets.add(new Note("Prawy Shift – GUI   •   R – włącz/wyłącz AutoFarm"));
                widgets.add(new Note("Klawisze zmienisz w Opcje > Sterowanie > AutoFarm"));
                widgets.add(new Button("Zapisz config", false, FarmConfig::save));
            }
        }
    }

    private String modeDescription() {
        return switch (FarmConfig.get().mode) {
            case DEFAULT -> "Jeden blok naraz, normalne tempo.";
            case FAST -> "Bez przerw między blokami, do 4 bloków/tick.";
            case FASTEST -> "Brush: wszystkie bloki w zasięgu NARAZ.";
        };
    }

    // ======================================================================== render
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float a = openAlpha();
        g.fillGradient(0, 0, width, height, Draw.alpha(0x90000000, a), Draw.alpha(0xB0000000, a));
    }

    private float openAlpha() {
        if (!FarmConfig.get().guiAnimations) return 1f;
        return Math.min(1f, (System.currentTimeMillis() - openTime) / 220f);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (rebuild) { rebuild = false; build(); }
        FarmConfig c = FarmConfig.get();

        float t = openAlpha();
        float scale = c.guiAnimations ? 0.85f + 0.15f * Draw.easeOutBack(t) : 1f;
        float a = Draw.easeOutCubic(t);

        int x = px(), y = py();
        int cx = x + PW / 2, cy = y + PH / 2;
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.pose().translate(-cx, -cy);
        // przelicz mysz na współrzędne panelu (dla animacji skali)
        int mx = (int) (cx + (mouseX - cx) / scale), my = (int) (cy + (mouseY - cy) / scale);

        // ---- panel
        Draw.shadow(g, x, y, x + PW, y + PH, 10, 8, a);
        Draw.round(g, x, y, x + PW, y + PH, 10, Draw.alpha(Theme.panel(), a));
        Draw.round(g, x, y, x + SIDE, y + PH, 10, Draw.alpha(Theme.sidebar(), a));
        g.fill(x + SIDE - 10, y, x + SIDE, y + PH, Draw.alpha(Theme.sidebar(), a));
        g.fill(x + SIDE, y + 8, x + SIDE + 1, y + PH - 8, Draw.alpha(0x20FFFFFF, a));

        // ---- logo
        float time = (System.currentTimeMillis() % 100000L) / 1000f;
        int lc = Draw.lerpColor(Theme.accent(), Theme.accent2(), (float) (0.5 + 0.5 * Math.sin(time * 2)));
        g.renderItem(new ItemStack(Items.NETHERITE_HOE), x + 10, y + 10);
        g.drawString(font, "AutoFarm", x + 30, y + 11, Draw.alpha(lc, a), true);
        g.drawString(font, "v1.0 • 1.21.11", x + 30, y + 21, Draw.alpha(Theme.TEXT_MUTED, a), false);

        // ---- zakładki
        tabPos = Draw.approach(tabPos, tab, 14f, dt);
        int ty0 = y + 44;
        int ind = (int) (ty0 + tabPos * 26);
        Draw.round(g, x + 6, ind, x + SIDE - 6, ind + 22, 6, Draw.alpha(Draw.withAlpha(Theme.accent(), 0x40), a));
        Draw.round(g, x + 6, ind + 5, x + 9, ind + 17, 1, Draw.alpha(Theme.accent(), a));
        for (int i = 0; i < TAB_NAMES.length; i++) {
            int ty = ty0 + i * 26;
            boolean hov = mx >= x + 6 && mx < x + SIDE - 6 && my >= ty && my < ty + 22;
            tabHover[i] = Draw.approach(tabHover[i], hov ? 1f : 0f, 14f, dt);
            if (i != tab && tabHover[i] > 0.01f)
                Draw.round(g, x + 6, ty, x + SIDE - 6, ty + 22, 6, Draw.alpha(Draw.withAlpha(0xFFFFFF, (int) (24 * tabHover[i])), a));
            int off = (int) (tabHover[i] * 2);
            g.renderItem(TAB_ICONS[i], x + 14 + off, ty + 3);
            g.drawString(font, TAB_NAMES[i], x + 34 + off, ty + 7, Draw.alpha(i == tab ? 0xFFFFFFFF : Theme.TEXT_DIM, a), false);
        }

        // ---- wielki przełącznik ON/OFF na dole sidebaru
        toggleAnim = Draw.approach(toggleAnim, c.enabled ? 1f : 0f, 12f, dt);
        int bx1 = x + 8, by1 = y + PH - 52, bx2 = x + SIDE - 8, by2 = y + PH - 26;
        int onCol = Draw.lerpColor(0xFF3F3F46, 0xFF16A34A, toggleAnim);
        boolean bh = mx >= bx1 && mx < bx2 && my >= by1 && my < by2;
        if (toggleAnim > 0.05f) {
            float glow = (float) (0.5 + 0.5 * Math.sin(time * 4)) * toggleAnim;
            Draw.round(g, bx1 - 2, by1 - 2, bx2 + 2, by2 + 2, 8, Draw.alpha(Draw.withAlpha(0x22C55E, (int) (70 * glow)), a));
        }
        Draw.round(g, bx1, by1, bx2, by2, 7, Draw.alpha(bh ? Draw.lerpColor(onCol, 0xFFFFFFFF, 0.12f) : onCol, a));
        g.drawCenteredString(font, c.enabled ? "● WŁĄCZONY" : "○ WYŁĄCZONY", (bx1 + bx2) / 2, by1 + 9, Draw.alpha(0xFFFFFFFF, a));
        String stat = FarmModule.INSTANCE.broken() + " bloków";
        g.drawCenteredString(font, stat, (bx1 + bx2) / 2, y + PH - 18, Draw.alpha(Theme.TEXT_MUTED, a));

        // ---- nagłówek zawartości
        int cxl = x + SIDE + 14, cxr = x + PW - 14;
        g.drawString(font, TAB_NAMES[tab], cxl, y + 12, Draw.alpha(Theme.TEXT, a), true);
        Draw.hGradient(g, cxl, y + 24, cxl + 60, y + 25, Draw.alpha(Theme.accent(), a), Draw.alpha(Theme.accent2(), a * 0.1f));

        // ---- zawartość (przewijana)
        int top = y + 32, bottom = y + PH - 10;
        scrollShown = Draw.approach((float) scrollShown, (float) scroll, 18f, dt);
        int cy0 = top - (int) scrollShown;
        int yy = cy0;
        for (W w : widgets) {
            w.layout(cxl, yy, cxr - cxl);
            yy += w.height() + 2;
        }
        contentHeight = yy - cy0;
        int maxScroll = Math.max(0, contentHeight - (bottom - top));
        if (scroll > maxScroll) scroll = maxScroll;

        // scissor w przestrzeni ekranu (uwzględnia skalę animacji)
        int sx1 = (int) (cx + (cxl - 4 - cx) * scale), sy1 = (int) (cy + (top - cy) * scale);
        int sx2 = (int) (cx + (cxr + 4 - cx) * scale), sy2 = (int) (cy + (bottom - cy) * scale);
        // scissor włączamy przy macierzy jednostkowej, żeby współrzędne były zawsze ekranowe
        g.pose().popMatrix();
        g.enableScissor(sx1, sy1, sx2, sy2);
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.pose().translate(-cx, -cy);
        boolean mouseInContent = mx >= cxl && mx < cxr && my >= top && my < bottom;
        for (W w : widgets) {
            if (w.y + w.height() < top || w.y > bottom) continue;
            w.render(g, mouseInContent ? mx : -1000, mouseInContent ? my : -1000, dt, a);
        }
        g.pose().popMatrix();
        g.disableScissor();
        g.pose().pushMatrix();
        g.pose().translate(cx, cy);
        g.pose().scale(scale, scale);
        g.pose().translate(-cx, -cy);

        // pasek przewijania
        if (maxScroll > 0) {
            int trackH = bottom - top;
            int barH = Math.max(20, trackH * trackH / contentHeight);
            int barY = top + (int) ((trackH - barH) * (scrollShown / maxScroll));
            Draw.round(g, x + PW - 7, barY, x + PW - 4, barY + barH, 1, Draw.alpha(0x50FFFFFF, a));
        }

        g.pose().popMatrix();
    }

    // ======================================================================== input
    private double[] toPanel(double mouseX, double mouseY) {
        float t = openAlpha();
        float scale = FarmConfig.get().guiAnimations ? 0.85f + 0.15f * Draw.easeOutBack(t) : 1f;
        int cx = px() + PW / 2, cy = py() + PH / 2;
        return new double[]{cx + (mouseX - cx) / scale, cy + (mouseY - cy) / scale};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double[] m = toPanel(event.x(), event.y());
        double mx = m[0], my = m[1];
        int x = px(), y = py();

        // zakładki
        for (int i = 0; i < TAB_NAMES.length; i++) {
            int ty = y + 44 + i * 26;
            if (mx >= x + 6 && mx < x + SIDE - 6 && my >= ty && my < ty + 22) {
                if (tab != i) { tab = i; lastTab = i; scroll = 0; scrollShown = 0; build(); }
                return true;
            }
        }
        // ON/OFF
        if (mx >= x + 8 && mx < x + SIDE - 8 && my >= y + PH - 52 && my < y + PH - 26) {
            FarmModule.INSTANCE.toggle();
            return true;
        }
        int top = y + 32, bottom = y + PH - 10;
        if (my >= top && my < bottom) {
            FarmConfig.Mode before = FarmConfig.get().mode;
            for (W w : widgets) {
                if (w.click(mx, my, event.button())) {
                    if (FarmConfig.get().mode != before) rebuild = true; // odśwież opis trybu
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double[] m = toPanel(event.x(), event.y());
        for (W w : widgets) w.drag(m[0], m[1]);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        for (W w : widgets) w.release();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - scrollY * 24);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        FarmConfig.save();
        super.onClose();
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new AutoFarmScreen());
    }
}
