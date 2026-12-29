package isensehostility.windowsilldelight.fabric;

import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** Tells a player who joins about the settings of the server. */
final class SettingsPacket {
    static final ResourceLocation ID = WindowsillDelight.id("settings");

    private SettingsPacket() {
    }

    static FriendlyByteBuf write(Settings settings) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        buffer.writeVarInt(settings.coolingSeconds());
        buffer.writeDouble(settings.cooledEffectMultiplier());
        buffer.writeBoolean(settings.foxesStealPies());
        buffer.writeVarInt(settings.smellRadius());
        return buffer;
    }

    static Settings read(FriendlyByteBuf buffer) {
        return new Settings(buffer.readVarInt(), buffer.readDouble(), buffer.readBoolean(), buffer.readVarInt());
    }
}
