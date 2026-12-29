package isensehostility.windowsilldelight.client;

import isensehostility.windowsilldelight.PieSlices;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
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
        if (!PieSlices.isCooled(stack)) {
            return;
        }
        tooltip.add(1, Component.translatable("item.windowsilldelight.cooled").withStyle(ChatFormatting.GRAY));

        // Farmer's Delight lists the effects of a warm slice, so correct the durations.
        Settings settings = WindowsillDelight.platform().settings();
        if (settings != null) {
            for (MobEffectInstance effect : PieSlices.effects(stack)) {
                Component warm = MobEffectUtil.formatDuration(effect, 1.0F, tickRate);
                Component cooled = MobEffectUtil.formatDuration(PieSlices.cooledEffect(effect, settings), 1.0F, tickRate);
                tooltip.replaceAll(line -> withDuration(line, warm, cooled));
            }
        }
    }

    /** Changes a line like "Speed (0:30)" if it has the given duration. */
    private static Component withDuration(Component line, Component warm, Component cooled) {
        if (line.getContents() instanceof TranslatableContents contents && contents.getKey().equals("potion.withDuration")
                && contents.getArgs().length == 2 && contents.getArgs()[1].equals(warm)) {
            return Component.translatable("potion.withDuration", contents.getArgs()[0], cooled).withStyle(line.getStyle());
        }
        return line;
    }
}
