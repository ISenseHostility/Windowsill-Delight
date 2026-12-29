package isensehostility.windowsilldelight.mixin;

import java.util.UUID;
import net.minecraft.world.entity.animal.Fox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Fox.class)
public interface FoxAccessor {
    /** Foxes eat what they carry a while after this was reset. */
    @Accessor("ticksSinceEaten")
    void windowsilldelight$setTicksSinceEaten(int ticks);

    /** Wakes the fox up, among other things. */
    @Invoker("clearStates")
    void windowsilldelight$clearStates();

    @Invoker("trusts")
    boolean windowsilldelight$trusts(UUID player);
}
