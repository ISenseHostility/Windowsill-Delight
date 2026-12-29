package isensehostility.windowsilldelight;

import com.mojang.datafixers.util.Pair;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.block.PieBlock;

/** Looks up pies from their items and handles what makes a cooled slice better than a warm one. */
public final class PieSlices {
    /** Marks a slice that came from a properly cooled pie. */
    private static final String COOLED_TAG = "Cooled";

    private PieSlices() {
    }

    /** Whether this is a whole pie that can be put on a windowsill. */
    public static boolean isPie(ItemStack stack) {
        return stack.is(WindowsillDelight.PIES) && pieOf(stack) != null;
    }

    /** The pie this item places, or null if it does not place one. */
    @Nullable
    public static PieBlock pieOf(ItemStack stack) {
        Block block = stack.is(Items.PUMPKIN_PIE) ? FarmersDelight.pumpkinPie() : Block.byItem(stack.getItem());
        return block instanceof PieBlock pie ? pie : null;
    }

    public static ItemStack slice(PieBlock pie, boolean cooled) {
        ItemStack slice = pie.getPieSliceItem();
        if (cooled) {
            slice.getOrCreateTagElement(WindowsillDelight.ID).putBoolean(COOLED_TAG, true);
        }
        return slice;
    }

    public static boolean isCooled(ItemStack slice) {
        CompoundTag tag = slice.getTagElement(WindowsillDelight.ID);
        return tag != null && tag.getBoolean(COOLED_TAG);
    }

    /** The effects of a warm slice. */
    public static List<MobEffectInstance> effects(ItemStack slice) {
        FoodProperties food = slice.getItem().getFoodProperties();
        return food == null ? List.of() : food.getEffects().stream().map(Pair::getFirst).toList();
    }

    /**
     * Call when a slice was just eaten. Lengthens the effects it gave if it was a cooled slice.
     * <p>
     * What a food does is part of the item in this version, so the slice itself cannot carry longer effects.
     */
    public static void extendEffects(LivingEntity eater, ItemStack slice) {
        Settings settings = WindowsillDelight.platform().settings();
        if (settings == null || !isCooled(slice)) {
            return;
        }
        for (MobEffectInstance effect : effects(slice)) {
            MobEffectInstance active = eater.getEffect(effect.getEffect());
            // Effects with a chance to apply may not have rolled.
            if (active != null && active.getAmplifier() == effect.getAmplifier()) {
                eater.addEffect(cooledEffect(effect, settings));
            }
        }
    }

    /** What an effect of a warm slice becomes when the slice is cooled. */
    public static MobEffectInstance cooledEffect(MobEffectInstance effect, Settings settings) {
        int duration = effect.mapDuration(ticks -> (int) (ticks * settings.cooledEffectMultiplier()));
        return new MobEffectInstance(effect.getEffect(), duration, effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon());
    }
}
