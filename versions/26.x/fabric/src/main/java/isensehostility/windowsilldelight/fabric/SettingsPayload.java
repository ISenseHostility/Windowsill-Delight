package isensehostility.windowsilldelight.fabric;

import isensehostility.windowsilldelight.Settings;
import isensehostility.windowsilldelight.WindowsillDelight;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells a player who joins about the settings of the server. */
record SettingsPayload(Settings settings) implements CustomPacketPayload {
    static final Type<SettingsPayload> TYPE = new Type<>(WindowsillDelight.id("settings"));
    static final StreamCodec<FriendlyByteBuf, SettingsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, payload -> payload.settings.coolingSeconds(),
            ByteBufCodecs.DOUBLE, payload -> payload.settings.cooledEffectMultiplier(),
            ByteBufCodecs.BOOL, payload -> payload.settings.foxesStealPies(),
            ByteBufCodecs.VAR_INT, payload -> payload.settings.smellRadius(),
            (coolingSeconds, cooledEffectMultiplier, foxesStealPies, smellRadius) ->
                    new SettingsPayload(new Settings(coolingSeconds, cooledEffectMultiplier, foxesStealPies, smellRadius)));

    @Override
    public Type<SettingsPayload> type() {
        return TYPE;
    }
}
