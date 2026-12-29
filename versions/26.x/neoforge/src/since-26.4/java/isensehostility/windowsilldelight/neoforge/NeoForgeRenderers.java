package isensehostility.windowsilldelight.neoforge;

import isensehostility.windowsilldelight.WindowsillBlockEntity;
import isensehostility.windowsilldelight.WindowsillDelight;
import isensehostility.windowsilldelight.client.WindowsillRenderer;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;

final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        // A renderer has to have the same name as what it draws.
        BlockEntityRendererProvider<WindowsillBlockEntity, WindowsillRenderer.State> renderer = WindowsillRenderer::new;
        modBus.addListener((RegisterEvent event) -> event.register(
                ClientRegistries.BLOCK_ENTITY_RENDERER, WindowsillDelight.id("windowsill"), () -> renderer));
    }
}
