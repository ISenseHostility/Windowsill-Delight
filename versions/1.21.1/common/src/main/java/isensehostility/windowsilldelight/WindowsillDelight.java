package isensehostility.windowsilldelight;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.storage.loot.LootTable;

/** Everything the mod adds. Each mod loader has its own class that calls {@link #init} when the game starts. */
public final class WindowsillDelight {
    public static final String ID = "windowsilldelight";

    private static final List<String> WOODS = List.of(
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped");

    /** Whole pies that fit on a windowsill. They must also be built on Farmer's Delight's PieBlock. */
    public static final TagKey<Item> PIES = TagKey.create(Registries.ITEM, id("pies"));
    public static final ResourceKey<LootTable> FOX_GIFT = ResourceKey.create(Registries.LOOT_TABLE, id("gameplay/fox_gift"));

    private static Platform platform;
    private static Map<String, Supplier<WindowsillBlock>> windowsills;
    private static Supplier<BlockEntityType<WindowsillBlockEntity>> windowsillEntity;
    private static Supplier<DataComponentType<Unit>> cooled;

    private WindowsillDelight() {
    }

    public static void init(Platform platform) {
        WindowsillDelight.platform = platform;

        Map<String, Supplier<WindowsillBlock>> blocks = new LinkedHashMap<>();
        for (String wood : WOODS) {
            String name = wood + "_windowsill";
            Supplier<WindowsillBlock> block = platform.register(Registries.BLOCK, name, () -> {
                // Sounds and map colour follow from the wood, and so does whether lava sets it on fire.
                Block planks = BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(wood + "_planks"));
                return new WindowsillBlock(BlockBehaviour.Properties.ofFullCopy(planks).strength(1.5F, 3.0F).noOcclusion());
            });
            platform.register(Registries.ITEM, name, () -> new BlockItem(block.get(), new Item.Properties()));
            blocks.put(wood, block);
        }
        windowsills = Collections.unmodifiableMap(blocks);
        windowsillEntity = platform.register(Registries.BLOCK_ENTITY_TYPE, "windowsill",
                () -> BlockEntityType.Builder.of(WindowsillBlockEntity::new, blocks.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));
        cooled = platform.register(Registries.DATA_COMPONENT_TYPE, "cooled",
                () -> DataComponentType.<Unit>builder().persistent(Unit.CODEC).networkSynchronized(StreamCodec.unit(Unit.INSTANCE)).build());
    }

    public static Platform platform() {
        return platform;
    }

    /** One windowsill per wood, by the name of the wood. */
    public static Map<String, Supplier<WindowsillBlock>> windowsills() {
        return windowsills;
    }

    public static BlockEntityType<WindowsillBlockEntity> windowsillEntity() {
        return windowsillEntity.get();
    }

    /** Marks a slice that came from a properly cooled pie. */
    public static DataComponentType<Unit> cooled() {
        return cooled.get();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
