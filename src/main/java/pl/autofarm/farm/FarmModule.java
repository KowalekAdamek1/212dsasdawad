package pl.autofarm.farm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import pl.autofarm.config.FarmConfig;
import pl.autofarm.mixin.MultiPlayerGameModeAccessor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;

/**
 * Logika AutoFarm.
 *  DEFAULT – jeden blok naraz, normalne tempo (z vanillowym 5-tickowym odstępem między blokami).
 *  FAST    – bez odstępu między blokami + do 4 natychmiastowych bloków na tick.
 *  FASTEST – "brush": wszystkie natychmiastowe bloki w zasięgu NARAZ (limit maxPerTick).
 * Wszystko idzie przez MultiPlayerGameMode (z sekwencjami), więc serwer przyjmuje to jak normalne kopanie.
 */
public final class FarmModule {
    public static final FarmModule INSTANCE = new FarmModule();

    public record Ghost(BlockPos pos, long time) {}
    private record Replant(BlockPos soil, Item seed, long time) {}

    private BlockPos target;
    private BlockState targetState;
    private long lastActionMs;
    private int broken;
    private long sessionStart;
    private final List<BlockPos> candidates = new ArrayList<>();
    private final Deque<Replant> replants = new ArrayDeque<>();
    public final List<Ghost> ghosts = new ArrayList<>();

    private FarmModule() {}

    // ------------------------------------------------ API dla GUI / renderu
    public BlockPos target() { return target; }
    public List<BlockPos> candidates() { return candidates; }
    public int broken() { return broken; }

    public double perMinute() {
        long ms = System.currentTimeMillis() - sessionStart;
        if (ms < 3000) return 0;
        return broken / (ms / 60000.0);
    }

    public float breakProgress() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameMode == null || target == null) return 0f;
        MultiPlayerGameModeAccessor acc = (MultiPlayerGameModeAccessor) mc.gameMode;
        if (!mc.gameMode.isDestroying() || !target.equals(acc.autofarm$getDestroyBlockPos())) return 0f;
        return Mth.clamp(acc.autofarm$getDestroyProgress(), 0f, 1f);
    }

    public void setEnabled(boolean on) {
        FarmConfig c = FarmConfig.get();
        if (c.enabled == on) return;
        c.enabled = on;
        Minecraft mc = Minecraft.getInstance();
        if (on) {
            broken = 0;
            sessionStart = System.currentTimeMillis();
        } else {
            reset(mc);
        }
        if (mc.player != null) {
            mc.player.displayClientMessage(Component.literal(on ? "§a§lAutoFarm §7» §aWŁĄCZONY §8(" + modeName(c.mode) + ")"
                    : "§c§lAutoFarm §7» §cWYŁĄCZONY"), true);
        }
    }

    public void toggle() { setEnabled(!FarmConfig.get().enabled); }

    public static String modeName(FarmConfig.Mode m) {
        return switch (m) { case DEFAULT -> "Default"; case FAST -> "Fast"; case FASTEST -> "Fastest"; };
    }

    private void reset(Minecraft mc) {
        if (mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
        target = null;
        targetState = null;
        candidates.clear();
        replants.clear();
    }

    // ------------------------------------------------ tick
    public void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        ghosts.removeIf(g -> now - g.time() > 500);

        FarmConfig c = FarmConfig.get();
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gm = mc.gameMode;
        if (!c.enabled || p == null || level == null || gm == null) {
            if (target != null || !candidates.isEmpty()) reset(mc);
            return;
        }
        if (p.isDeadOrDying() || p.isSpectator()) return;
        if (c.pauseInContainers && mc.screen instanceof AbstractContainerScreen<?>) {
            if (gm.isDestroying()) gm.stopDestroyBlock();
            target = null;
            return;
        }

        processReplants(mc, now);
        scan(mc, c);

        if (c.protectTool && toolAlmostBroken(p.getMainHandItem())) {
            setEnabled(false);
            p.displayClientMessage(Component.literal("§c§lAutoFarm §7» §cNarzędzie prawie zniszczone – zatrzymano!"), false);
            return;
        }

        // FAST / FASTEST: wyłącz vanillowy odstęp 5 ticków między blokami
        if (c.mode != FarmConfig.Mode.DEFAULT) ((MultiPlayerGameModeAccessor) gm).autofarm$setDestroyDelay(0);

        switch (c.mode) {
            case DEFAULT -> tickSingle(mc, c, now, 1);
            case FAST -> {
                int n = c.delayMs == 0 ? 4 : Mth.clamp(50 / Math.max(1, c.delayMs), 1, 4);
                if (!breakInstantBatch(mc, c, now, n)) tickSingle(mc, c, now, 1);
            }
            case FASTEST -> {
                if (!breakInstantBatch(mc, c, now, c.maxPerTick)) tickSingle(mc, c, now, 1);
            }
        }
    }

    /** Kopanie jednego bloku (obsługuje też bloki, które kopie się dłużej). */
    private void tickSingle(Minecraft mc, FarmConfig c, long now, int unused) {
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gm = mc.gameMode;

        if (target != null && !isValid(mc, c, target)) {
            if (gm.isDestroying()) gm.stopDestroyBlock();
            target = null;
        }
        if (target == null) {
            if (now - lastActionMs < c.delayMs || candidates.isEmpty()) return;
            target = candidates.get(0);
            targetState = level.getBlockState(target);
        }

        BlockState before = level.getBlockState(target);
        targetState = before;
        if (c.autoTool) selectBestTool(p, before);
        if (c.rotate) lookAt(p, target);

        Direction face = faceFor(p, target);
        gm.continueDestroyBlock(target, face);
        if (c.swingHand) p.swing(InteractionHand.MAIN_HAND);

        if (level.getBlockState(target).isAir() || level.getBlockState(target).getBlock() != before.getBlock()) {
            onBroken(c, target, before, now);
            target = null;
        }
    }

    /** Natychmiastowe bloki (uprawy, genblocki z Efficiency/Haste) – wiele naraz. Zwraca true jeśli coś zbito. */
    private boolean breakInstantBatch(Minecraft mc, FarmConfig c, long now, int max) {
        if (now - lastActionMs < c.delayMs) return true; // czekamy na delay, nie zaczynaj powolnego kopania
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        MultiPlayerGameMode gm = mc.gameMode;

        List<BlockPos> batch = new ArrayList<>();
        for (BlockPos pos : candidates) {
            BlockState st = level.getBlockState(pos);
            if (st.getDestroyProgress(p, level, pos) >= 1.0f) {
                batch.add(pos);
                if (batch.size() >= max) break;
            }
        }
        if (batch.isEmpty()) {
            // może narzędzie z hotbara da instamine?
            if (c.autoTool && !candidates.isEmpty()) {
                BlockPos first = candidates.get(0);
                selectBestTool(p, level.getBlockState(first));
                if (level.getBlockState(first).getDestroyProgress(p, level, first) >= 1.0f) return true;
            }
            return false;
        }
        if (gm.isDestroying()) gm.stopDestroyBlock();
        target = null;

        if (c.autoTool) selectBestTool(p, level.getBlockState(batch.get(0)));
        if (c.rotate) lookAt(p, batch.get(0));

        for (BlockPos pos : batch) {
            BlockState before = level.getBlockState(pos);
            gm.startDestroyBlock(pos, faceFor(p, pos));
            if (level.getBlockState(pos).getBlock() != before.getBlock() || level.getBlockState(pos).isAir()) {
                onBroken(c, pos, before, now);
            }
        }
        if (c.swingHand) p.swing(InteractionHand.MAIN_HAND);
        lastActionMs = now;
        return true;
    }

    private void onBroken(FarmConfig c, BlockPos pos, BlockState before, long now) {
        broken++;
        lastActionMs = now;
        if (c.ghostEffect) ghosts.add(new Ghost(pos.immutable(), now));
        if (c.replant) {
            Item seed = BlockFilter.seedFor(before);
            if (seed != null) replants.add(new Replant(pos.below().immutable(), seed, now));
        }
    }

    // ------------------------------------------------ sadzenie
    private void processReplants(Minecraft mc, long now) {
        if (replants.isEmpty()) return;
        LocalPlayer p = mc.player;
        int done = 0;
        Iterator<Replant> it = replants.iterator();
        while (it.hasNext() && done < 8) {
            Replant r = it.next();
            if (now - r.time() > 3000) { it.remove(); continue; }
            if (!mc.level.getBlockState(r.soil().above()).isAir()) {
                // jeszcze nie zniknęło (czekamy na serwer) – albo już ktoś posadził
                if (now - r.time() > 1000) it.remove();
                continue;
            }
            int slot = findHotbar(p, r.seed());
            if (slot < 0) { it.remove(); continue; }
            int prev = p.getInventory().getSelectedSlot();
            p.getInventory().setSelectedSlot(slot);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(r.soil()).add(0, 0.5, 0), Direction.UP, r.soil(), false);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
            p.getInventory().setSelectedSlot(prev);
            it.remove();
            done++;
        }
    }

    private static int findHotbar(LocalPlayer p, Item item) {
        for (int i = 0; i < 9; i++) if (p.getInventory().getItem(i).is(item)) return i;
        return -1;
    }

    // ------------------------------------------------ skan
    private void scan(Minecraft mc, FarmConfig c) {
        candidates.clear();
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        Vec3 eye = p.getEyePosition();
        int r = (int) Math.ceil(c.range);
        BlockPos center = BlockPos.containing(eye);
        double r2 = c.range * c.range;
        for (BlockPos m : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            if (Vec3.atCenterOf(m).distanceToSqr(eye) > r2) continue;
            BlockState st = level.getBlockState(m);
            if (st.isAir() || st.getDestroySpeed(level, m) < 0) continue;
            if (BlockFilter.matches(level, m, st, c)) candidates.add(m.immutable());
        }
        candidates.sort(Comparator.comparingDouble(b -> Vec3.atCenterOf(b).distanceToSqr(eye)));
    }

    private boolean isValid(Minecraft mc, FarmConfig c, BlockPos pos) {
        BlockState st = mc.level.getBlockState(pos);
        if (st.isAir()) return false;
        if (Vec3.atCenterOf(pos).distanceToSqr(mc.player.getEyePosition()) > c.range * c.range) return false;
        return BlockFilter.matches(mc.level, pos, st, c);
    }

    // ------------------------------------------------ narzędzia / obrót
    private static boolean toolAlmostBroken(ItemStack s) {
        return s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() < 10;
    }

    private static void selectBestTool(LocalPlayer p, BlockState st) {
        FarmConfig c = FarmConfig.get();
        int best = -1;
        float bestSpeed = 1.0f;
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            if (c.protectTool && toolAlmostBroken(s)) continue;
            float sp = s.getDestroySpeed(st);
            if (sp > bestSpeed) { bestSpeed = sp; best = i; }
        }
        if (best >= 0 && best != p.getInventory().getSelectedSlot()) p.getInventory().setSelectedSlot(best);
    }

    private static void lookAt(LocalPlayer p, BlockPos pos) {
        Vec3 eye = p.getEyePosition();
        Vec3 t = Vec3.atCenterOf(pos);
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180 / Math.PI)) - 90f;
        float pitch = (float) -(Mth.atan2(dy, h) * (180 / Math.PI));
        p.setYRot(p.getYRot() + Mth.wrapDegrees(yaw - p.getYRot()));
        p.setXRot(Mth.clamp(pitch, -90f, 90f));
    }

    private static Direction faceFor(LocalPlayer p, BlockPos pos) {
        Vec3 d = p.getEyePosition().subtract(Vec3.atCenterOf(pos));
        double ax = Math.abs(d.x), ay = Math.abs(d.y), az = Math.abs(d.z);
        if (ay >= ax && ay >= az) return d.y > 0 ? Direction.UP : Direction.DOWN;
        if (ax >= az) return d.x > 0 ? Direction.EAST : Direction.WEST;
        return d.z > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
