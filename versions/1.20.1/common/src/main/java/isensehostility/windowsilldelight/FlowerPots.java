package isensehostility.windowsilldelight;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import org.jetbrains.annotations.Nullable;

/** Looks up which plants fit in a flower pot. The game knows too, but every mod loader keeps that somewhere else. */
final class FlowerPots {
    /** The block of every plant, and that of a flower pot with it. Filled at first use, when all mods have added theirs. */
    @Nullable
    private static Map<Block, Block> potted;

    private FlowerPots() {
    }

    static boolean isPot(ItemStack stack) {
        return stack.is(Items.FLOWER_POT);
    }

    static boolean isPlant(ItemStack stack) {
        return !stack.isEmpty() && potted().containsKey(Block.byItem(stack.getItem()));
    }

    /** A flower pot with this plant in it, or an empty one if it is no plant. */
    static Block with(ItemStack plant) {
        return potted().getOrDefault(Block.byItem(plant.getItem()), Blocks.FLOWER_POT);
    }

    private static Map<Block, Block> potted() {
        if (potted == null) {
            Map<Block, Block> found = new HashMap<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (block instanceof FlowerPotBlock pot && pot.getContent() != Blocks.AIR) {
                    // Other mods may have pots of their own for the same plants, but those of the game come first.
                    found.putIfAbsent(pot.getContent(), block);
                }
            }
            potted = found;
        }
        return potted;
    }
}
