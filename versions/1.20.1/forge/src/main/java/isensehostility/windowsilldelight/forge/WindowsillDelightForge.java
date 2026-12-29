package isensehostility.windowsilldelight.forge;

import isensehostility.windowsilldelight.FarmersDelight;
import isensehostility.windowsilldelight.Platform;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.function.Supplier;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.Fox;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

@Mod(WindowsillDelight.ID)
public class WindowsillDelightForge {
    public WindowsillDelightForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        WindowsillDelight.init(new ForgePlatform(modBus));
        modBus.addListener(WindowsillDelightForge::addToCreativeTab);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ForgeConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WindowsillDelightForgeClient.init(modBus));
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(FarmersDelight.CREATIVE_TAB)) {
            WindowsillDelight.windowsills().values().forEach(windowsill -> event.accept(windowsill.get()));
        }
    }

    private record ForgePlatform(IEventBus modBus) implements Platform {
        @Override
        public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> value) {
            DeferredRegister<R> register = DeferredRegister.create(registry, WindowsillDelight.ID);
            register.register(modBus);
            return register.register(name, value);
        }

        @Override
        public Settings settings() {
            return ForgeConfig.settings();
        }

        @Override
        public boolean canGrief(Fox fox) {
            return ForgeEventFactory.getMobGriefingEvent(fox.level(), fox);
        }
    }
}
