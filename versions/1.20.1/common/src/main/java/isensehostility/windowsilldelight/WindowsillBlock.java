package isensehostility.windowsilldelight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import vectorwing.farmersdelight.common.utility.ItemUtils;

/** A shelf that sits in front of a window. Holds one pie, and whatever foxes leave behind for it, or a flower pot. */
public class WindowsillBlock extends BaseEntityBlock {
    /** Points away from the window. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Whether there is a pie, a gift or a flower pot on the shelf. */
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");

    private static final VoxelShape PIE = Block.box(2, 2, 2, 14, 6, 14);
    private static final VoxelShape POT = Block.box(5, 2, 5, 11, 8, 11);
    private static final VoxelShape[] SHELVES = {
            Block.box(0, 0, 0, 16, 2, 15), // south
            Block.box(1, 0, 0, 16, 2, 16), // west
            Block.box(0, 0, 1, 16, 2, 16), // north
            Block.box(0, 0, 0, 15, 2, 16), // east
    };

    public WindowsillBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OCCUPIED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shelf = SHELVES[state.getValue(FACING).get2DDataValue()];
        if (!state.getValue(OCCUPIED)) {
            return shelf;
        }
        return Shapes.or(shelf, level.getBlockEntity(pos) instanceof WindowsillBlockEntity sill && sill.hasPot() ? POT : PIE);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        InteractionResult result = useItemOn(player.getItemInHand(hand), level, pos, player, hit);
        return result == InteractionResult.PASS && hand == InteractionHand.MAIN_HAND ? useWithoutItem(level, pos, player) : result;
    }

    private static InteractionResult useItemOn(ItemStack stack, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof WindowsillBlockEntity sill) {
            if (sill.hasPie() && ItemUtils.isKnife(stack)) {
                if (!level.isClientSide()) {
                    sill.noticeCooledSlice(player);
                    Drops.cutOff(level, pos, hit.getDirection() == Direction.DOWN ? Direction.UP : hit.getDirection(), sill.takeSlice());
                    level.playSound(null, pos, FarmersDelight.sliceSound(), SoundSource.PLAYERS, 0.8F, 0.8F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
            if (sill.isEmpty() && PieSlices.isPie(stack)) {
                if (!level.isClientSide()) {
                    sill.setPie(player.getAbilities().instabuild ? stack.copyWithCount(1) : stack.split(1));
                    level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
            if (sill.isEmpty() && FlowerPots.isPot(stack)) {
                if (!level.isClientSide()) {
                    sill.setPot(player.getAbilities().instabuild ? stack.copyWithCount(1) : stack.split(1));
                    level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
            if (sill.hasPot() && FlowerPots.isPlant(stack)) {
                if (sill.hasPlant()) {
                    return InteractionResult.CONSUME;
                }
                if (!level.isClientSide()) {
                    sill.setPlant(player.getAbilities().instabuild ? stack.copyWithCount(1) : stack.split(1));
                    player.awardStat(Stats.POT_FLOWER);
                }
                return InteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        return InteractionResult.PASS;
    }

    private static InteractionResult useWithoutItem(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof WindowsillBlockEntity sill) || sill.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (sill.hasPot()) {
            // Like a flower pot that stands somewhere else, except that an empty one can be picked up.
            if (!sill.hasPlant() && !player.getMainHandItem().isEmpty()) {
                return InteractionResult.CONSUME;
            }
            if (!level.isClientSide()) {
                player.getInventory().placeItemBackInInventory(sill.takePlantOrPot());
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (sill.hasGifts()) {
            if (!level.isClientSide()) {
                Milestones.reach(Milestones.GIFT, player);
                for (ItemStack gift : sill.takeGifts()) {
                    if (gift.is(Items.EMERALD)) {
                        Milestones.reach(Milestones.EMERALD, player);
                    }
                    player.getInventory().placeItemBackInInventory(gift);
                }
                level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.4F, 1.4F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (player.isSecondaryUseActive() && sill.canTakeBackPie()) {
            if (!level.isClientSide()) {
                player.getInventory().placeItemBackInInventory(sill.takeBackPie());
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        if (player.canEat(false)) {
            if (!level.isClientSide()) {
                sill.eatSlice(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.PASS;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof WindowsillBlockEntity sill) {
            sill.removeContents().forEach(stack -> Drops.fallOut(level, pos, stack));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** Like Farmer's Delight pies: one level per remaining slice. */
    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WindowsillBlockEntity sill ? sill.slicesLeft() : 0;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WindowsillBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, WindowsillDelight.windowsillEntity(),
                level.isClientSide() ? WindowsillBlockEntity::clientTick : WindowsillBlockEntity::serverTick);
    }
}
