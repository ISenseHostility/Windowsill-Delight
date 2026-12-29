package isensehostility.windowsilldelight.gametest;

import isensehostility.windowsilldelight.WindowsillDelight;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WindowsillDelight.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForgeTests {
    private ForgeTests() {
    }

    @SubscribeEvent
    static void register(RegisterGameTestsEvent event) {
        event.register(WindowsillTests.class);
    }
}
