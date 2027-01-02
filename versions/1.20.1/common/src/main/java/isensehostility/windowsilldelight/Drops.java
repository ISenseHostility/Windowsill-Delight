package isensehostility.windowsilldelight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Drops what was on a windowsill.
 * <p>
 * {@link net.minecraft.world.level.block.Block#popResource} is for blocks that break, so it drops nothing when a game rule
 * says that blocks should not. But food and gifts are no blocks, just like the things in a chest, and they would be gone.
 */
final class Drops {
    private Drops() {
    }

    static void fallOut(Level level, BlockPos pos, ItemStack stack) {
        Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
    }

    /** Pops out of the side that was clicked. */
    static void cutOff(Level level, BlockPos pos, Direction side, ItemStack stack) {
        RandomSource random = level.getRandom();
        double x = pos.getX() + 0.5 + side.getStepX() * 0.6 + (side.getStepX() == 0 ? random.nextDouble() * 0.5 - 0.25 : 0.0);
        double y = pos.getY() + 0.4 + side.getStepY() * 0.3;
        double z = pos.getZ() + 0.5 + side.getStepZ() * 0.6 + (side.getStepZ() == 0 ? random.nextDouble() * 0.5 - 0.25 : 0.0);
        ItemEntity item = new ItemEntity(level, x, y, z, stack,
                side.getStepX() * 0.1, side.getStepY() * 0.1 + 0.1, side.getStepZ() * 0.1);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }
}
