package isensehostility.windowsilldelight;

import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.Fox;
import org.jetbrains.annotations.Nullable;

/** What every mod loader does in its own way. */
public interface Platform {
    <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> value);

    /** The settings of the current world. Null when they are unknown, because no world is open. */
    @Nullable
    Settings settings();

    /** Whether this fox may take things that are not its own. */
    boolean canGrief(Fox fox);
}
