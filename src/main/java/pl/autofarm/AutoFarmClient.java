package pl.autofarm;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import pl.autofarm.config.FarmConfig;
import pl.autofarm.farm.BlockFilter;
import pl.autofarm.farm.FarmModule;
import pl.autofarm.gui.AutoFarmScreen;
import pl.autofarm.render.Hud;
import pl.autofarm.render.WorldVisuals;

public class AutoFarmClient implements ClientModInitializer {
    public static final String MOD_ID = "autofarm";

    public static KeyMapping OPEN_GUI, TOGGLE, ADD_BLOCK;

    @Override
    public void onInitializeClient() {
        FarmConfig.load();
        WorldVisuals.get(); // rejestruje pipeline'y renderu

        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        OPEN_GUI = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autofarm.gui", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, cat));
        TOGGLE = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autofarm.toggle", InputConstants.Type.KEYSYM, InputConstants.KEY_R, cat));
        ADD_BLOCK = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.autofarm.addblock", InputConstants.Type.KEYSYM, InputConstants.UNKNOWN.getValue(), cat));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (OPEN_GUI.consumeClick()) {
                if (mc.screen == null) AutoFarmScreen.open();
            }
            while (TOGGLE.consumeClick()) FarmModule.INSTANCE.toggle();
            while (ADD_BLOCK.consumeClick()) addLookedBlock();
            FarmModule.INSTANCE.tick(mc);
        });

        WorldRenderEvents.BEFORE_TRANSLUCENT.register(ctx -> WorldVisuals.get().render(ctx));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), Hud::render);
    }

    /** Dodaje blok, na który patrzy gracz, do listy własnych bloków (np. custom genblock). */
    public static void addLookedBlock() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK) {
            mc.player.displayClientMessage(Component.literal("§c§lAutoFarm §7» §cNie patrzysz na żaden blok."), true);
            return;
        }
        BlockPos pos = bhr.getBlockPos();
        BlockState st = mc.level.getBlockState(pos);
        String id = BlockFilter.id(st.getBlock());
        FarmConfig c = FarmConfig.get();
        if (c.customBlocks.contains(id)) {
            mc.player.displayClientMessage(Component.literal("§e§lAutoFarm §7» §e" + id + " już jest na liście."), true);
            return;
        }
        c.customBlocks.add(id);
        FarmConfig.save();
        mc.player.displayClientMessage(Component.literal("§a§lAutoFarm §7» §aDodano §f" + id), true);
    }
}
