package isensehostility.windowsilldelight.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fox.Fox;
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
    boolean windowsilldelight$trusts(LivingEntity entity);
}
