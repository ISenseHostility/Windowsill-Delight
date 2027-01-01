package isensehostility.windowsilldelight.mixin;

import isensehostility.windowsilldelight.NapOnWindowsillGoal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Cat.class)
abstract class CatMixin extends TamableAnimal {
    private CatMixin(EntityType<? extends TamableAnimal> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void windowsilldelight$learnAboutWindowsills(CallbackInfo info) {
        // The same as for sitting on chests: below following its owner (6), above wandering (11).
        goalSelector.addGoal(7, new NapOnWindowsillGoal((Cat) (Object) this));
    }
}
