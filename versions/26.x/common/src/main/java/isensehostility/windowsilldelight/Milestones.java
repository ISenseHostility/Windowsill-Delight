package isensehostility.windowsilldelight;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The advancements about windowsills. What they look like is in the data files. */
final class Milestones {
    static final String COOLED_SLICE = "cooled_slice";
    static final String GIFT = "gift";
    static final String EMERALD = "emerald";

    /** The game itself has no way to notice any of these, so this is the only criterion of each. */
    private static final String CRITERION = "done";

    private Milestones() {
    }

    static void reach(String name, Player anyone) {
        if (!(anyone instanceof ServerPlayer player)) {
            return;
        }
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(WindowsillDelight.id(name));
        // Data packs may have taken it out.
        if (advancement != null) {
            player.getAdvancements().award(advancement, CRITERION);
        }
    }
}
