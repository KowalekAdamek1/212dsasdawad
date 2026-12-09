package pl.autofarm.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Wszystkie ustawienia moda – zapisywane do config/autofarm.json */
public class FarmConfig {
    public enum Mode { DEFAULT, FAST, FASTEST }

    // ---- AutoFarm ----
    public boolean enabled = false;
    public Mode mode = Mode.DEFAULT;
    public double range = 4.5;          // 1.0 - 6.0
    public int delayMs = 50;            // 0 - 500
    public int maxPerTick = 16;         // limit bloków na tick w trybie Fastest (anty-kick)
    public boolean rotate = true;       // obracaj głowę w stronę bloku
    public boolean autoTool = true;     // wybieraj najlepsze narzędzie z hotbara
    public boolean protectTool = true;  // nie niszcz narzędzia (< 10 wytrzymałości)
    public boolean pauseInContainers = true;
    public boolean swingHand = true;

    // ---- Bloki ----
    public boolean wheat = true;
    public boolean carrots = true;
    public boolean potatoes = true;
    public boolean beetroots = true;
    public boolean netherWart = true;
    public boolean melonPumpkin = false;
    public boolean sugarCane = false;
    public boolean onlyMature = true;
    public boolean replant = true;
    public boolean genblocks = true;    // kamień, rudy, bloki rud itd. (GenCash)
    public List<String> customBlocks = new ArrayList<>();

    // ---- Visuale 3D ----
    public boolean showTarget = true;
    public boolean showRange = true;
    public boolean showBrush = true;
    public boolean ghostEffect = true;
    public boolean throughWalls = false;
    public boolean hud = true;

    // ---- Animacje ----
    public int swingMode = 1;           // 0 Vanilla, 1 Smooth, 2 Spin, 3 Slide, 4 Punch, 5 Swirl
    public int swingSpeed = 6;          // 2-20 ticków (vanilla = 6)
    public double itemScale = 1.0;      // 0.5 - 1.5
    public double itemX = 0.0;          // -0.5 - 0.5
    public double itemY = 0.0;
    public double itemZ = 0.0;

    // ---- GUI ----
    public int theme = 0;
    public double panelOpacity = 0.92;
    public boolean guiAnimations = true;

    // =====================================================
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static FarmConfig INSTANCE = new FarmConfig();

    public static FarmConfig get() { return INSTANCE; }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("autofarm.json");
    }

    public static void load() {
        try {
            Path f = file();
            if (Files.exists(f)) {
                try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                    FarmConfig c = GSON.fromJson(r, FarmConfig.class);
                    if (c != null) INSTANCE = c;
                }
            }
        } catch (Exception e) {
            System.err.println("[AutoFarm] Nie udało się wczytać configu: " + e);
        }
        INSTANCE.sanitize();
        INSTANCE.enabled = false; // zawsze startuj wyłączony
    }

    public static void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            try (Writer w = Files.newBufferedWriter(f, StandardCharsets.UTF_8)) {
                GSON.toJson(INSTANCE, w);
            }
        } catch (Exception e) {
            System.err.println("[AutoFarm] Nie udało się zapisać configu: " + e);
        }
    }

    private void sanitize() {
        if (mode == null) mode = Mode.DEFAULT;
        if (customBlocks == null) customBlocks = new ArrayList<>();
        range = clamp(range, 1.0, 6.0);
        delayMs = (int) clamp(delayMs, 0, 500);
        maxPerTick = (int) clamp(maxPerTick, 1, 64);
        swingSpeed = (int) clamp(swingSpeed, 2, 20);
        itemScale = clamp(itemScale, 0.5, 1.5);
        panelOpacity = clamp(panelOpacity, 0.5, 1.0);
    }

    private static double clamp(double v, double a, double b) { return Math.max(a, Math.min(b, v)); }
}
