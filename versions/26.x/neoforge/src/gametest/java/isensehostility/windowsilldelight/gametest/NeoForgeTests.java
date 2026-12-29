package isensehostility.windowsilldelight.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import isensehostility.windowsilldelight.WindowsillBlock;
import isensehostility.windowsilldelight.WindowsillDelight;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = WindowsillDelight.ID)
public final class NeoForgeTests {
    private NeoForgeTests() {
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            WindowsillTests.register((name, test) -> registry.register(WindowsillDelight.id(name), test));
            registry.register(WindowsillDelight.id("old_windowsill_becomes_spruce"), NeoForgeTests::oldWindowsillBecomesSpruce);
        });
    }

    /** Version 1.0.0 only existed for NeoForge. */
    private static void oldWindowsillBecomesSpruce(GameTestHelper helper) {
        Block spruce = WindowsillDelight.windowsills().get("spruce").get();
        ItemStack item = new ItemStack(spruce, 3);
        ItemStack oldItem = withOldName(ItemStack.CODEC, item, helper);
        helper.assertTrue(ItemStack.matches(oldItem, item), "Old item became " + oldItem);

        BlockState block = spruce.defaultBlockState().setValue(WindowsillBlock.FACING, Direction.WEST).setValue(WindowsillBlock.OCCUPIED, true);
        BlockState oldBlock = withOldName(BlockState.CODEC, block, helper);
        helper.assertTrue(oldBlock == block, "Old block became " + oldBlock);
        helper.succeed();
    }

    /** Saves something, gives it the name it had in version 1.0.0, and loads it again. */
    private static <T> T withOldName(Codec<T> codec, T value, GameTestHelper helper) {
        DynamicOps<Tag> ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        String saved = codec.encodeStart(ops, value).getOrThrow().toString();
        String old = saved.replace("windowsilldelight:spruce_windowsill", "windowsilldelight:windowsill");
        helper.assertTrue(!old.equals(saved), "Should have a name to replace: " + saved);
        try {
            return codec.parse(ops, TagParser.parseCompoundFully(old)).getOrThrow();
        } catch (CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
    }
}
