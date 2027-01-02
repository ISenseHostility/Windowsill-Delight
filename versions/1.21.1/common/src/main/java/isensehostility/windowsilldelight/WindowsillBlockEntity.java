package isensehostility.windowsilldelight;

import isensehostility.windowsilldelight.mixin.FoxAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.block.PieBlock;

public class WindowsillBlockEntity extends BlockEntity {
    /** Gifts lie where the stolen slices were, and pies have four slices. */
    public static final int GIFT_SLOTS = 4;

    private static final int FIRST_SNIFF_DELAY = 200;
    private static final int SNIFF_INTERVAL = 100;
    private static final int THEFT_COOLDOWN = 600;
    private static final double DOG_GUARD_RADIUS = 8.0;

    /** The whole pie as it was put down. Empty when there is none. */
    private ItemStack pie = ItemStack.EMPTY;
    private int slicesTaken;
    private int coolingTicks;
    private boolean cooled;
    private NonNullList<ItemStack> gifts = NonNullList.withSize(GIFT_SLOTS, ItemStack.EMPTY);
    /** A flower pot, which needs the shelf for itself, and the plant in it. */
    private ItemStack pot = ItemStack.EMPTY;
    private ItemStack plant = ItemStack.EMPTY;

    /** The value of {@link #coolingTicks} at which the smell reaches the next fox. Not saved. */
    private int nextSniff = FIRST_SNIFF_DELAY;

    public WindowsillBlockEntity(BlockPos pos, BlockState state) {
        super(WindowsillDelight.windowsillEntity(), pos, state);
    }

    // ---- What is on the shelf ----

    @Nullable
    private PieBlock pieBlock() {
        return pie.isEmpty() ? null : PieSlices.pieOf(pie);
    }

    public boolean hasPie() {
        return pieBlock() != null;
    }

    public boolean hasGifts() {
        return gifts.stream().anyMatch(gift -> !gift.isEmpty());
    }

    public boolean isEmpty() {
        return !hasPie() && !hasGifts() && !hasPot();
    }

    public boolean hasPot() {
        return !pot.isEmpty();
    }

    public boolean hasPlant() {
        return !plant.isEmpty();
    }

    public boolean isSteaming() {
        return !cooled && hasPie();
    }

    public boolean isCooled() {
        return cooled && hasPie();
    }

    public int slicesLeft() {
        PieBlock block = pieBlock();
        return block == null ? 0 : block.getMaxBites() - slicesTaken;
    }

    public List<ItemStack> gifts() {
        return gifts;
    }

    /** The flower pot with its plant as a placed block. */
    @Nullable
    public BlockState potState() {
        return hasPot() ? FlowerPots.with(plant).defaultBlockState() : null;
    }

    /** The pie as a placed block, for rendering. Its first slices are the ones facing away from the window. */
    @Nullable
    public BlockState pieState() {
        PieBlock block = pieBlock();
        return block == null ? null : block.defaultBlockState()
                .setValue(PieBlock.FACING, getBlockState().getValue(WindowsillBlock.FACING).getOpposite())
                .setValue(PieBlock.BITES, Math.min(slicesTaken, 3));
    }

    public void setPie(ItemStack stack) {
        pie = stack;
        slicesTaken = 0;
        coolingTicks = 0;
        cooled = false;
        nextSniff = FIRST_SNIFF_DELAY;
        contentsChanged();
    }

    /** Removes one slice from the pie. Only call this when there is one. */
    public ItemStack takeSlice() {
        PieBlock block = pieBlock();
        if (block == null) {
            return ItemStack.EMPTY;
        }
        ItemStack slice = PieSlices.slice(block, cooled);
        if (++slicesTaken >= block.getMaxBites()) {
            clearPie();
        }
        contentsChanged();
        return slice;
    }

    /** Call before a player takes a slice. */
    void noticeCooledSlice(Player player) {
        if (isCooled()) {
            Milestones.reach(Milestones.COOLED_SLICE, player);
        }
    }

    public void eatSlice(Player player) {
        noticeCooledSlice(player);
        ItemStack leftover = takeSlice().finishUsingItem(player.level(), player);
        // Pies of other mods may come on a plate. In creative mode, the slice itself is what is left.
        if (!leftover.isEmpty() && !player.hasInfiniteMaterials()) {
            player.getInventory().placeItemBackInInventory(leftover);
        }
    }

    /** A pie can be picked up again as long as it is whole and still warm. */
    public boolean canTakeBackPie() {
        return isSteaming() && slicesTaken == 0;
    }

    public ItemStack takeBackPie() {
        ItemStack stack = pie;
        clearPie();
        contentsChanged();
        return stack;
    }

    public void setPot(ItemStack stack) {
        pot = stack;
        contentsChanged();
    }

    public void setPlant(ItemStack stack) {
        plant = stack;
        contentsChanged();
    }

    /** The plant goes first, and then the flower pot. */
    public ItemStack takePlantOrPot() {
        ItemStack taken;
        if (hasPlant()) {
            taken = plant;
            plant = ItemStack.EMPTY;
        } else {
            taken = pot;
            pot = ItemStack.EMPTY;
        }
        contentsChanged();
        return taken;
    }

    public List<ItemStack> takeGifts() {
        List<ItemStack> taken = gifts.stream().filter(gift -> !gift.isEmpty()).toList();
        gifts = NonNullList.withSize(GIFT_SLOTS, ItemStack.EMPTY);
        contentsChanged();
        return taken;
    }

    /** Everything that should drop when the windowsill is broken. */
    List<ItemStack> removeContents() {
        List<ItemStack> contents = new ArrayList<>(gifts.stream().filter(gift -> !gift.isEmpty()).toList());
        PieBlock block = pieBlock();
        if (canTakeBackPie()) {
            contents.add(pie);
        } else if (block != null) {
            contents.add(PieSlices.slice(block, cooled).copyWithCount(slicesLeft()));
        }
        if (hasPot()) {
            contents.add(pot);
        }
        if (hasPlant()) {
            contents.add(plant);
        }
        gifts.clear();
        clearPie();
        pot = ItemStack.EMPTY;
        plant = ItemStack.EMPTY;
        return contents;
    }

    private void clearPie() {
        pie = ItemStack.EMPTY;
        slicesTaken = 0;
        coolingTicks = 0;
        cooled = false;
    }

    private void contentsChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            BlockState updated = state.setValue(WindowsillBlock.OCCUPIED, !isEmpty());
            if (updated != state) {
                level.setBlock(worldPosition, updated, Block.UPDATE_ALL);
            }
            level.sendBlockUpdated(worldPosition, state, updated, Block.UPDATE_CLIENTS);
        }
    }

    // ---- Cooling ----

    static void serverTick(Level level, BlockPos pos, BlockState state, WindowsillBlockEntity sill) {
        Settings settings = WindowsillDelight.platform().settings();
        if (settings == null || !sill.isSteaming()) {
            return;
        }
        sill.coolingTicks++;
        if (sill.coolingTicks >= settings.coolingSeconds() * 20) {
            sill.cooled = true;
            sill.contentsChanged();
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.6F, 1.6F);
            return;
        }
        if (sill.coolingTicks % 20 == 0) {
            level.blockEntityChanged(pos);
        }
        if (sill.coolingTicks >= sill.nextSniff) {
            sill.nextSniff = sill.coolingTicks + SNIFF_INTERVAL;
            if (settings.foxesStealPies()) {
                sill.temptFox((ServerLevel) level, settings.smellRadius());
            }
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, WindowsillBlockEntity sill) {
        RandomSource random = level.getRandom();
        if (sill.isSteaming() && random.nextFloat() < 0.15F) {
            level.addParticle(FarmersDelight.steam(),
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
                    pos.getY() + 0.4,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.5,
                    0.0, random.nextBoolean() ? 0.015 : 0.005, 0.0);
        }
    }

    // ---- Foxes ----

    /** Lures the closest fox that can get here, unless one is already on its way. */
    private void temptFox(ServerLevel level, int smellRadius) {
        if (isGuardedByDog()) {
            return;
        }
        List<Fox> foxes = level.getEntitiesOfClass(Fox.class, new AABB(worldPosition).inflate(smellRadius));
        for (Fox fox : foxes) {
            StealPieGoal goal = StealPieGoal.of(fox);
            if (goal != null && goal.isAfter(worldPosition)) {
                return;
            }
        }
        foxes.sort(Comparator.comparingDouble(fox -> fox.distanceToSqr(worldPosition.getCenter())));
        for (Fox fox : foxes) {
            StealPieGoal goal = StealPieGoal.of(fox);
            if (goal != null && goal.tempt(this)) {
                return;
            }
        }
    }

    /** Vanilla foxes only fear wild wolves, but nobody steals pie from under a good dog's nose. */
    public boolean isGuardedByDog() {
        return level != null && !level.getEntitiesOfClass(Wolf.class, new AABB(worldPosition).inflate(DOG_GUARD_RADIUS), Wolf::isTame).isEmpty();
    }

    /** The fox takes a slice and leaves something in its place: what it was carrying, or else a gift. */
    void tradeWithFox(ServerLevel level, Fox fox) {
        ItemStack carried = fox.getItemBySlot(EquipmentSlot.MAINHAND);
        if (carried.isEmpty()) {
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.ORIGIN, fox.position())
                    .withParameter(LootContextParams.THIS_ENTITY, fox)
                    .create(LootContextParamSets.GIFT);
            level.getServer().reloadableRegistries().getLootTable(WindowsillDelight.FOX_GIFT).getRandomItems(params)
                    .forEach(this::addGift);
        } else {
            addGift(carried);
        }
        fox.setItemSlot(EquipmentSlot.MAINHAND, takeSlice());
        fox.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        ((FoxAccessor) fox).windowsilldelight$setTicksSinceEaten(0);

        nextSniff = coolingTicks + THEFT_COOLDOWN;
    }

    /** Puts a gift where the next slice is about to go missing, or in the nearest free spot. */
    private void addGift(ItemStack gift) {
        for (int i = 0; i < GIFT_SLOTS; i++) {
            int slot = (slicesTaken + i) % GIFT_SLOTS;
            if (gifts.get(slot).isEmpty()) {
                gifts.set(slot, gift);
                return;
            }
        }
        Drops.fallOut(level, worldPosition, gift);
    }

    static boolean isCarryingFood(Fox fox) {
        return fox.getItemBySlot(EquipmentSlot.MAINHAND).has(DataComponents.FOOD);
    }

    // ---- Saving and syncing ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!pie.isEmpty()) {
            tag.put("Pie", pie.save(registries));
            tag.putInt("SlicesTaken", slicesTaken);
            tag.putInt("CoolingTicks", coolingTicks);
            tag.putBoolean("Cooled", cooled);
        }
        ContainerHelper.saveAllItems(tag, gifts, false, registries);
        if (hasPot()) {
            tag.put("Pot", pot.save(registries));
        }
        if (hasPlant()) {
            tag.put("Plant", plant.save(registries));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pie = ItemStack.parseOptional(registries, tag.getCompound("Pie"));
        slicesTaken = tag.getInt("SlicesTaken");
        coolingTicks = tag.getInt("CoolingTicks");
        cooled = tag.getBoolean("Cooled");
        gifts = NonNullList.withSize(GIFT_SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, gifts, registries);
        pot = ItemStack.parseOptional(registries, tag.getCompound("Pot"));
        plant = ItemStack.parseOptional(registries, tag.getCompound("Plant"));
        // A gift may have been left just before this was saved, and the next fox has to wait.
        nextSniff = Math.max(FIRST_SNIFF_DELAY, coolingTicks + (hasGifts() ? THEFT_COOLDOWN : SNIFF_INTERVAL));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        // The game ignores an empty tag, and would go on showing what was on the shelf before.
        tag.putBoolean("Cooled", cooled);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
