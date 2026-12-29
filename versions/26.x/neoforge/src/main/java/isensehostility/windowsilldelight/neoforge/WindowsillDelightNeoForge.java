package isensehostility.windowsilldelight.neoforge;

import isensehostility.windowsilldelight.FarmersDelight;
import isensehostility.windowsilldelight.Platform;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(WindowsillDelight.ID)
public class WindowsillDelightNeoForge {
    public WindowsillDelightNeoForge(IEventBus modBus, ModContainer container) {
        WindowsillDelight.init(new NeoForgePlatform(modBus));
        modBus.addListener(WindowsillDelightNeoForge::addToCreativeTab);
        // The name NeoForge would choose depends on the version.
        container.registerConfig(NeoForgeConfigType.OF_SERVER, NeoForgeConfig.SPEC, WindowsillDelight.ID + "-server.toml");

        // Version 1.0.0 had a single windowsill, made of what looked like spruce.
        renamed(Registries.BLOCK, modBus);
        renamed(Registries.ITEM, modBus);
    }

    private static <T> void renamed(ResourceKey<Registry<T>> registry, IEventBus modBus) {
        DeferredRegister<T> register = DeferredRegister.create(registry, WindowsillDelight.ID);
        register.addAlias(WindowsillDelight.id("windowsill"), WindowsillDelight.id("spruce_windowsill"));
        register.register(modBus);
    }

    private static void addToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(FarmersDelight.CREATIVE_TAB)) {
            WindowsillDelight.windowsills().values().forEach(windowsill -> event.accept(windowsill.get()));
        }
    }

    private record NeoForgePlatform(IEventBus modBus) implements Platform {
        @Override
        public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Function<ResourceKey<R>, T> value) {
            DeferredRegister<R> register = DeferredRegister.create(registry, WindowsillDelight.ID);
            register.register(modBus);
            return register.register(name, id -> value.apply(ResourceKey.create(registry, id)));
        }

        @Override
        public <T extends BlockEntity> BlockEntityType<T> blockEntityType(BiFunction<BlockPos, BlockState, T> factory, Set<Block> blocks) {
            return new BlockEntityType<>(factory::apply, blocks);
        }

        @Override
        public Settings settings() {
            return NeoForgeConfig.settings();
        }

        @Override
        public boolean canGrief(Fox fox) {
            return EventHooks.canEntityGrief((ServerLevel) fox.level(), fox);
        }
    }
}
