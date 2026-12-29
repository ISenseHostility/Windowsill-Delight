package isensehostility.windowsilldelight;

/**
 * What server owners can change.
 *
 * @param coolingSeconds         how long a pie steams on the windowsill before it is cooled
 * @param cooledEffectMultiplier how much longer the effects of a cooled slice last compared to a warm one
 * @param foxesStealPies         whether foxes are drawn to steaming pies
 * @param smellRadius            how far away a fox can smell a steaming pie, in blocks
 */
public record Settings(int coolingSeconds, double cooledEffectMultiplier, boolean foxesStealPies, int smellRadius) {
    public static final int MIN_COOLING_SECONDS = 5;
    public static final int MAX_COOLING_SECONDS = 3600;
    public static final double MIN_EFFECT_MULTIPLIER = 1.0;
    public static final double MAX_EFFECT_MULTIPLIER = 10.0;
    public static final int MIN_SMELL_RADIUS = 4;
    public static final int MAX_SMELL_RADIUS = 32;

    public static final Settings DEFAULT = new Settings(180, 2.0, true, 16);

    /** The closest settings that are within the allowed ranges. */
    public Settings clamped() {
        return new Settings(
                Math.min(Math.max(coolingSeconds, MIN_COOLING_SECONDS), MAX_COOLING_SECONDS),
                Math.min(Math.max(cooledEffectMultiplier, MIN_EFFECT_MULTIPLIER), MAX_EFFECT_MULTIPLIER),
                foxesStealPies,
                Math.min(Math.max(smellRadius, MIN_SMELL_RADIUS), MAX_SMELL_RADIUS));
    }
}
