package isensehostility.windowsilldelight.fabric;

import isensehostility.windowsilldelight.FarmersDelight;
import isensehostility.windowsilldelight.Platform;
import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.nio.file.Path;
import java.util.function.Supplier;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.level.GameRules;

public class WindowsillDelightFabric implements ModInitializer {
    private static final Path SETTINGS_FILE = FabricLoader.getInstance().getConfigDir().resolve(WindowsillDelight.ID + ".json");

    /** The settings of the world that is open, or of the server this player is on. */
    private static volatile Settings settings;

    @Override
    public void onInitialize() {
        WindowsillDelight.init(new FabricPlatform());
        ItemGroupEvents.modifyEntriesEvent(FarmersDelight.CREATIVE_TAB).register(entries ->
                WindowsillDelight.windowsills().values().forEach(windowsill -> entries.accept(windowsill.get())));

        loadSettings();
        ServerLifecycleEvents.SERVER_STARTING.register(server -> loadSettings());
        // Players need to know the settings of the server for tooltips to be right.
        PayloadTypeRegistry.playS2C().register(SettingsPayload.TYPE, SettingsPayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (ServerPlayNetworking.canSend(handler, SettingsPayload.TYPE)) {
                sender.sendPacket(new SettingsPayload(settings));
            }
        });
    }

    static void loadSettings() {
        settings = SettingsFile.load(SETTINGS_FILE);
    }

    static void useSettings(Settings received) {
        settings = received;
    }

    private static final class FabricPlatform implements Platform {
        @Override
        @SuppressWarnings("unchecked")
        public <R, T extends R> Supplier<T> register(ResourceKey<? extends Registry<R>> registry, String name, Supplier<T> value) {
            T registered = Registry.register((Registry<R>) BuiltInRegistries.REGISTRY.get(registry.location()), WindowsillDelight.id(name), value.get());
            return () -> registered;
        }

        @Override
        public Settings settings() {
            return settings;
        }

        @Override
        public boolean canGrief(Fox fox) {
            return fox.level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
        }
    }
}
