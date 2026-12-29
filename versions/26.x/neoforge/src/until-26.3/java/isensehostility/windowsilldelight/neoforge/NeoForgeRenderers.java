package isensehostility.windowsilldelight.neoforge;

import isensehostility.windowsilldelight.WindowsillDelight;
import isensehostility.windowsilldelight.client.WindowsillRenderer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

final class NeoForgeRenderers {
    private NeoForgeRenderers() {
    }

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(WindowsillDelight.windowsillEntity(), WindowsillRenderer::new));
    }
}
