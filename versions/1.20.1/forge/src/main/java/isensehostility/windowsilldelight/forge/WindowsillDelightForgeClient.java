package isensehostility.windowsilldelight.forge;

import isensehostility.windowsilldelight.WindowsillDelight;
import isensehostility.windowsilldelight.client.CooledTooltip;
import isensehostility.windowsilldelight.client.WindowsillRenderer;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.IEventBus;

final class WindowsillDelightForgeClient {
    private WindowsillDelightForgeClient() {
    }

    static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(WindowsillDelight.windowsillEntity(), WindowsillRenderer::new));
        MinecraftForge.EVENT_BUS.addListener((ItemTooltipEvent event) -> CooledTooltip.addTo(event.getItemStack(), event.getToolTip()));
    }
}
