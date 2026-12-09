package pl.autofarm.farm;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;
import pl.autofarm.config.FarmConfig;

import java.util.Set;

/** Decyduje, które bloki AutoFarm ma kopać. */
public final class BlockFilter {
    private BlockFilter() {}

    /** Typowe bloki z generatorów na serwerach GenCash / gen. */
    public static final Set<String> GENBLOCKS = Set.of(
            "minecraft:stone", "minecraft:cobblestone", "minecraft:mossy_cobblestone",
            "minecraft:deepslate", "minecraft:cobbled_deepslate", "minecraft:andesite", "minecraft:diorite",
            "minecraft:granite", "minecraft:tuff", "minecraft:calcite", "minecraft:netherrack",
            "minecraft:end_stone", "minecraft:obsidian", "minecraft:basalt", "minecraft:blackstone",
            "minecraft:sandstone", "minecraft:terracotta", "minecraft:prismarine",
            "minecraft:coal_ore", "minecraft:iron_ore", "minecraft:copper_ore", "minecraft:gold_ore",
            "minecraft:redstone_ore", "minecraft:lapis_ore", "minecraft:diamond_ore", "minecraft:emerald_ore",
            "minecraft:deepslate_coal_ore", "minecraft:deepslate_iron_ore", "minecraft:deepslate_copper_ore",
            "minecraft:deepslate_gold_ore", "minecraft:deepslate_redstone_ore", "minecraft:deepslate_lapis_ore",
            "minecraft:deepslate_diamond_ore", "minecraft:deepslate_emerald_ore",
            "minecraft:nether_quartz_ore", "minecraft:nether_gold_ore", "minecraft:ancient_debris",
            "minecraft:coal_block", "minecraft:iron_block", "minecraft:copper_block", "minecraft:gold_block",
            "minecraft:redstone_block", "minecraft:lapis_block", "minecraft:diamond_block",
            "minecraft:emerald_block", "minecraft:netherite_block", "minecraft:quartz_block",
            "minecraft:raw_iron_block", "minecraft:raw_gold_block", "minecraft:raw_copper_block",
            "minecraft:amethyst_block", "minecraft:sponge", "minecraft:wet_sponge", "minecraft:sea_lantern",
            "minecraft:glowstone", "minecraft:ice", "minecraft:packed_ice", "minecraft:blue_ice"
    );

    public static String id(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).toString();
    }

    public static boolean matches(Level level, BlockPos pos, BlockState state, FarmConfig c) {
        if (state.isAir()) return false;
        Block block = state.getBlock();
        String id = id(block);

        if (c.customBlocks.contains(id)) return true;

        if (block instanceof CropBlock crop) {
            boolean on = switch (id) {
                case "minecraft:wheat" -> c.wheat;
                case "minecraft:carrots" -> c.carrots;
                case "minecraft:potatoes" -> c.potatoes;
                case "minecraft:beetroots" -> c.beetroots;
                default -> false;
            };
            return on && (!c.onlyMature || crop.isMaxAge(state));
        }
        if (block instanceof NetherWartBlock) {
            return c.netherWart && (!c.onlyMature || state.getValue(NetherWartBlock.AGE) >= 3);
        }
        if (c.melonPumpkin && (id.equals("minecraft:melon") || id.equals("minecraft:pumpkin"))) return true;
        if (c.sugarCane && id.equals("minecraft:sugar_cane")) {
            // tniemy tylko górne części, korzeń zostaje i odrasta
            return id(level.getBlockState(pos.below()).getBlock()).equals("minecraft:sugar_cane");
        }
        return c.genblocks && GENBLOCKS.contains(id);
    }

    /** Nasiono do ponownego posadzenia albo null. */
    public static Item seedFor(BlockState state) {
        return switch (id(state.getBlock())) {
            case "minecraft:wheat" -> Items.WHEAT_SEEDS;
            case "minecraft:carrots" -> Items.CARROT;
            case "minecraft:potatoes" -> Items.POTATO;
            case "minecraft:beetroots" -> Items.BEETROOT_SEEDS;
            case "minecraft:nether_wart" -> Items.NETHER_WART;
            default -> null;
        };
    }
}
