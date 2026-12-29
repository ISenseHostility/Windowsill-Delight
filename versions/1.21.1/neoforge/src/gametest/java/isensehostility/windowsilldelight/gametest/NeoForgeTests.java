package isensehostility.windowsilldelight.gametest;

import isensehostility.windowsilldelight.WindowsillBlock;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@EventBusSubscriber(modid = WindowsillDelight.ID)
public final class NeoForgeTests {
    private NeoForgeTests() {
    }

    @SubscribeEvent
    static void register(RegisterGameTestsEvent event) {
        event.register(WindowsillTests.class);
        event.register(NeoForgeTests.class);
    }

    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        return List.of(new TestFunction("defaultBatch", "oldWindowsillsBecomeSpruce", WindowsillTests.YARD, 100, 0L, true,
                NeoForgeTests::oldWindowsillsBecomeSpruce));
    }

    /** Version 1.0.0 only existed for NeoForge. */
    private static void oldWindowsillsBecomeSpruce(GameTestHelper helper) {
        CompoundTag item = new CompoundTag();
        item.putString("id", "windowsilldelight:windowsill");
        item.putInt("count", 3);
        ItemStack stack = ItemStack.parseOptional(helper.getLevel().registryAccess(), item);
        helper.assertTrue(stack.is(WindowsillDelight.windowsills().get("spruce").get().asItem()) && stack.getCount() == 3, "Old item became " + stack);

        CompoundTag block = new CompoundTag();
        block.putString("Name", "windowsilldelight:windowsill");
        CompoundTag properties = new CompoundTag();
        properties.putString("facing", "west");
        properties.putString("occupied", "true");
        block.put("Properties", properties);
        BlockState state = NbtUtils.readBlockState(helper.getLevel().holderLookup(Registries.BLOCK), block);
        helper.assertTrue(state.equals(WindowsillDelight.windowsills().get("spruce").get().defaultBlockState()
                .setValue(WindowsillBlock.FACING, Direction.WEST).setValue(WindowsillBlock.OCCUPIED, true)), "Old block became " + state);
        helper.succeed();
    }
}
