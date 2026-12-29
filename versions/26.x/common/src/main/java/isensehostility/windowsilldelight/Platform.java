package isensehostility.windowsilldelight;

import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** What every mod loader does in its own way. */
public interface Platform {
    <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Function<ResourceKey<R>, T> value);

    /** The settings of the current world. Null when they are unknown, because no world is open. */
    @Nullable
    Settings settings();

    /** Whether this fox may take things that are not its own. */
    boolean canGrief(Fox fox);

    <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Set<Block> blocks);
}
