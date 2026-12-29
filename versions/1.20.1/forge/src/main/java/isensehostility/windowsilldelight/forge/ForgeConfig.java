package isensehostility.windowsilldelight.forge;

import isensehostility.windowsilldelight.Settings;
import net.minecraftforge.common.ForgeConfigSpec;
import org.jetbrains.annotations.Nullable;

/** Settings that are stored per world. The server sends them to everyone who joins. */
final class ForgeConfig {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    private static final ForgeConfigSpec.IntValue COOLING_SECONDS = BUILDER
            .comment("How long a pie steams on the windowsill before it is cooled, in seconds.")
            .defineInRange("coolingSeconds", Settings.DEFAULT.coolingSeconds(), Settings.MIN_COOLING_SECONDS, Settings.MAX_COOLING_SECONDS);
    private static final ForgeConfigSpec.DoubleValue COOLED_EFFECT_MULTIPLIER = BUILDER
            .comment("How much longer the effects of a cooled slice last compared to a normal one.")
            .defineInRange("cooledEffectMultiplier", Settings.DEFAULT.cooledEffectMultiplier(), Settings.MIN_EFFECT_MULTIPLIER, Settings.MAX_EFFECT_MULTIPLIER);
    private static final ForgeConfigSpec.BooleanValue FOXES_STEAL_PIES = BUILDER
            .comment("Whether foxes are drawn to steaming pies. They also leave pies alone when the mobGriefing game rule is off.")
            .define("foxesStealPies", Settings.DEFAULT.foxesStealPies());
    private static final ForgeConfigSpec.IntValue SMELL_RADIUS = BUILDER
            .comment("How far away a fox can smell a steaming pie, in blocks.")
            .defineInRange("smellRadius", Settings.DEFAULT.smellRadius(), Settings.MIN_SMELL_RADIUS, Settings.MAX_SMELL_RADIUS);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private ForgeConfig() {
    }

    @Nullable
    static Settings settings() {
        return SPEC.isLoaded() ? new Settings(COOLING_SECONDS.get(), COOLED_EFFECT_MULTIPLIER.get(), FOXES_STEAL_PIES.get(), SMELL_RADIUS.get()) : null;
    }
}
