package isensehostility.windowsilldelight.fabric;

import isensehostility.windowsilldelight.WindowsillDelight;
import isensehostility.windowsilldelight.client.CooledTooltip;
import isensehostility.windowsilldelight.client.WindowsillRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;

public class WindowsillDelightFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(WindowsillDelight.windowsillEntity(), WindowsillRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> CooledTooltip.addTo(stack, lines, context.tickRate()));

        ClientPlayNetworking.registerGlobalReceiver(SettingsPayload.TYPE, (payload, context) -> WindowsillDelightFabric.useSettings(payload.settings()));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> WindowsillDelightFabric.loadSettings());
    }
}
