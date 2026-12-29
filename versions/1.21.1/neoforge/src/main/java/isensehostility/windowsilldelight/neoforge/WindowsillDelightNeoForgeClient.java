package isensehostility.windowsilldelight.neoforge;

import isensehostility.windowsilldelight.WindowsillDelight;
import isensehostility.windowsilldelight.client.CooledTooltip;
import isensehostility.windowsilldelight.client.WindowsillRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@Mod(value = WindowsillDelight.ID, dist = Dist.CLIENT)
public class WindowsillDelightNeoForgeClient {
    public WindowsillDelightNeoForgeClient(IEventBus modBus, ModContainer container) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(WindowsillDelight.windowsillEntity(), WindowsillRenderer::new));
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent event) ->
                CooledTooltip.addTo(event.getItemStack(), event.getToolTip(), event.getContext().tickRate()));
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
