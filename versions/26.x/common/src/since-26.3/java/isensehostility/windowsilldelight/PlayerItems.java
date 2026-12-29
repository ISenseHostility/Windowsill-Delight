package isensehostility.windowsilldelight;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

final class PlayerItems {
    private PlayerItems() {
    }

    /** Puts the items in the inventory, or drops them if there is no room. Only for the server. */
    static void give(Player player, ItemStack stack) {
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
    }
}
