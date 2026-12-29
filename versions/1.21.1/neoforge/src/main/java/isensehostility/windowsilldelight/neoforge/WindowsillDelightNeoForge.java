package isensehostility.windowsilldelight.neoforge;

import isensehostility.windowsilldelight.FarmersDelight;
import isensehostility.windowsilldelight.Platform;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.Fox;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(WindowsillDelight.ID)
public class WindowsillDelightNeoForge {
    public WindowsillDelightNeoForge(IEventBus modBus, ModContainer container) {
        WindowsillDelight.init(new NeoForgePlatform(modBus));
        modBus.addListener(WindowsillDelightNeoForge::addToCreativeTab);
        container.registerConfig(ModConfig.Type.SERVER, NeoForgeConfig.SPEC);

        // Version 1.0.0 had a single windowsill, made of what looked like spruce.
        BuiltInRegistries.BLOCK.addAlias(WindowsillDelight.id("windowsill"), WindowsillDelight.id("spruce_windowsill"));
        BuiltInRegistries.ITEM.addAlias(WindowsillDelight.id("windowsill"), WindowsillDelight.id("spruce_windowsill"));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(FarmersDelight.CREATIVE_TAB)) {
            WindowsillDelight.windowsills().values().forEach(windowsill -> event.accept(windowsill.get()));
        }
    }

    private record NeoForgePlatform(IEventBus modBus) implements Platform {
        @Override
        public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> value) {
            DeferredRegister<R> register = DeferredRegister.create(registry, WindowsillDelight.ID);
            register.register(modBus);
            return register.register(name, value);
        }

        @Override
        public Settings settings() {
            return NeoForgeConfig.settings();
        }

        @Override
        public boolean canGrief(Fox fox) {
            return EventHooks.canEntityGrief(fox.level(), fox);
        }
    }
}
