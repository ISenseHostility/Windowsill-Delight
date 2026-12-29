package isensehostility.windowsilldelight;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;

/**
 * The parts of Farmer's Delight this mod uses, looked up by name.
 * <p>
 * Every version and port of it declares its constants a bit differently, but the names are always the same.
 */
public final class FarmersDelight {
    public static final ResourceKey<CreativeModeTab> CREATIVE_TAB = ResourceKey.create(Registries.CREATIVE_MODE_TAB, id("farmersdelight"));

    private FarmersDelight() {
    }

    static ParticleOptions steam() {
        return (ParticleOptions) BuiltInRegistries.PARTICLE_TYPE.get(id("steam"));
    }

    static SoundEvent sliceSound() {
        return BuiltInRegistries.SOUND_EVENT.get(id("block.food.slice"));
    }

    /** Farmer's Delight places the vanilla pumpkin pie as a block of its own. */
    static Block pumpkinPie() {
        return BuiltInRegistries.BLOCK.get(id("pumpkin_pie"));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("farmersdelight", path);
    }
}
