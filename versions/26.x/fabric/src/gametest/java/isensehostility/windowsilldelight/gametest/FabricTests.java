package isensehostility.windowsilldelight.gametest;

import isensehostility.windowsilldelight.WindowsillDelight;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class FabricTests implements ModInitializer {
    @Override
    public void onInitialize() {
        WindowsillTests.register((name, test) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, WindowsillDelight.id(name), test));
    }
}
