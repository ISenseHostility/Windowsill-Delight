package isensehostility.windowsilldelight.mixin;

import isensehostility.windowsilldelight.PieThief;
import isensehostility.windowsilldelight.StealPieGoal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Fox.class)
abstract class FoxMixin extends Animal implements PieThief {
    @Unique
    private StealPieGoal windowsilldelight$stealPieGoal;

    private FoxMixin(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void windowsilldelight$learnAboutPie(CallbackInfo info) {
        // Below fleeing from players and wild wolves (4), above sleeping and wandering (7+).
        windowsilldelight$stealPieGoal = new StealPieGoal((Fox) (Object) this);
        goalSelector.addGoal(5, windowsilldelight$stealPieGoal);
    }

    @Override
    public StealPieGoal windowsilldelight$stealPieGoal() {
        return windowsilldelight$stealPieGoal;
    }
}
