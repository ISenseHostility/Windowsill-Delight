package isensehostility.windowsilldelight.mixin;

import isensehostility.windowsilldelight.PieSlices;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Consumable.class)
abstract class ConsumableMixin {
    /** The normal effects are applied by now, and the slice is about to be used up. */
    @Inject(method = "onConsume", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;consume(ILnet/minecraft/world/entity/LivingEntity;)V"))
    private void windowsilldelight$eatCooledSlice(Level level, LivingEntity eater, ItemStack stack, CallbackInfoReturnable<ItemStack> info) {
        if (!level.isClientSide()) {
            PieSlices.extendEffects(eater, stack);
        }
    }
}
