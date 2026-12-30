package isensehostility.windowsilldelight.client;

import isensehostility.windowsilldelight.PieSlices;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.item.ItemStack;

/** Explains what is special about a cooled slice. */
public final class CooledTooltip {
    private CooledTooltip() {
    }

    public static void addTo(ItemStack stack, List<Component> tooltip, float tickRate) {
        // Some items hide their tooltip.
        if (!PieSlices.isCooled(stack) || tooltip.isEmpty()) {
            return;
        }
        List<Component> added = new ArrayList<>();
        added.add(Component.translatable("item.windowsilldelight.cooled").withStyle(ChatFormatting.GRAY));

        Settings settings = WindowsillDelight.platform().settings();
        if (settings != null) {
            List<Component> warmLines = List.copyOf(tooltip);
            for (MobEffectInstance effect : PieSlices.effects(stack)) {
                Component warm = MobEffectUtil.formatDuration(effect, 1.0F, tickRate);
                Component cooled = MobEffectUtil.formatDuration(PieSlices.cooledEffect(effect, settings), 1.0F, tickRate);
                // Many versions of Farmer's Delight list the effects of a warm slice. The others say nothing about them.
                boolean listed = false;
                for (int i = 0; i < warmLines.size(); i++) {
                    if (hasDuration(warmLines.get(i), warm)) {
                        tooltip.set(i, withDuration(warmLines.get(i), cooled));
                        listed = true;
                    }
                }
                if (!listed) {
                    added.add(describe(effect, cooled));
                }
            }
        }
        tooltip.addAll(1, added);
    }

    /** Whether this is a line like "Speed (0:30)" with the given duration. */
    private static boolean hasDuration(Component line, Component duration) {
        return line.getContents() instanceof TranslatableContents contents && contents.getKey().equals("potion.withDuration")
                && contents.getArgs().length == 2 && contents.getArgs()[1].equals(duration);
    }

    private static Component withDuration(Component line, Component duration) {
        return Component.translatable("potion.withDuration", ((TranslatableContents) line.getContents()).getArgs()[0], duration).withStyle(line.getStyle());
    }

    /** The same line as on a potion. */
    private static Component describe(MobEffectInstance effect, Component duration) {
        Component name = Component.translatable(effect.getDescriptionId());
        if (effect.getAmplifier() > 0) {
            name = Component.translatable("potion.withAmplifier", name, Component.translatable("potion.potency." + effect.getAmplifier()));
        }
        return Component.translatable("potion.withDuration", name, duration).withStyle(effect.getEffect().value().getCategory().getTooltipFormatting());
    }
}
