package isensehostility.windowsilldelight;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Lets a tame cat nap on an empty windowsill, like it does on a chest or a bed.
 * <p>
 * The goal of the game for that only works for blocks that stand on something, and most windowsills hang on a wall.
 * So this walks to the spot in front of it, and hops up from there.
 */
public class NapOnWindowsillGoal extends Goal {
    private static final double WALK_SPEED = 0.8;
    private static final double HOP_SPEED = 0.5;
    private static final double SMALL_HOP_SPEED = 0.3;
    private static final double LEAVE_SPEED = 0.25;
    private static final double GLIDE_SPEED = 0.15;
    /** Top of the shelf. */
    private static final double SHELF_HEIGHT = 2.0 / 16.0;
    /** How far somebody in front of a windowsill reaches over its edge. */
    private static final double LEANING = 0.15;
    private static final int SEARCH_RADIUS = 7;
    private static final int SEARCH_HEIGHT = 2;
    /** Same as for other blocks that cats like. */
    private static final int SEARCH_INTERVAL = 200;
    private static final int SHORTEST_NAP = 1200;
    private static final int GIVE_UP_AFTER = 400;

    private final Cat cat;
    @Nullable
    private BlockPos target;
    @Nullable
    private BlockPos spot;
    @Nullable
    private Path path;
    private int nextSearch;
    private int ticks;
    private int napLeft;
    private boolean napping;

    public NapOnWindowsillGoal(Cat cat) {
        this.cat = cat;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        // Without solid ground below it, there is no way to anywhere.
        if (!isAtLeisure() || nextSearch-- > 0 || !cat.onGround()) {
            return false;
        }
        nextSearch = reducedTickDelay(SEARCH_INTERVAL + cat.getRandom().nextInt(SEARCH_INTERVAL));
        return findWindowsill();
    }

    @Override
    public boolean canContinueToUse() {
        return isAtLeisure() && isFree(target) && (napping ? napLeft > 0 && isOnShelf() : ticks < GIVE_UP_AFTER);
    }

    @Override
    public void start() {
        ticks = 0;
        napLeft = SHORTEST_NAP + cat.getRandom().nextInt(SHORTEST_NAP);
        napping = false;
        cat.setInSittingPose(false);
        cat.getNavigation().moveTo(path, WALK_SPEED);
    }

    @Override
    public void stop() {
        cat.setLying(false);
        cat.getNavigation().stop();
        if (napping && isOnShelf() && !isFree(target)) {
            // Somebody needs the windowsill, so make room right away.
            cat.setDeltaMovement((spot.getX() - target.getX()) * LEAVE_SPEED, LEAVE_SPEED, (spot.getZ() - target.getZ()) * LEAVE_SPEED);
        }
        target = null;
        spot = null;
        path = null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (napping) {
            napLeft--;
            return;
        }
        ticks++;
        Vec3 shelf = Vec3.atBottomCenterOf(target).add(0.0, SHELF_HEIGHT, 0.0);
        if (!cat.onGround()) {
            // Only forward once it is high enough, or it would bump into the edge.
            if (cat.getNavigation().isDone() && cat.getY() >= shelf.y) {
                glideTo(shelf);
            }
        } else if (isOnShelf()) {
            lieDown();
        } else if (cat.getNavigation().isDone()) {
            if (Vec3.atBottomCenterOf(spot).distanceToSqr(cat.position()) < 1.0) {
                cat.getLookControl().setLookAt(shelf);
                cat.setDeltaMovement(0.0, shelf.y - cat.getY() > 0.5 ? HOP_SPEED : SMALL_HOP_SPEED, 0.0);
            } else if (!cat.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, WALK_SPEED)) {
                ticks = GIVE_UP_AFTER;
            }
        }
    }

    private void glideTo(Vec3 shelf) {
        Vec3 way = new Vec3(shelf.x - cat.getX(), 0.0, shelf.z - cat.getZ());
        Vec3 step = way.length() > GLIDE_SPEED ? way.normalize().scale(GLIDE_SPEED) : way;
        cat.setDeltaMovement(step.x, cat.getDeltaMovement().y, step.z);
    }

    /** Along the window, because a cat is longer than a windowsill is deep. */
    private void lieDown() {
        napping = true;
        float direction = cat.level().getBlockState(target).getValue(WindowsillBlock.FACING).getClockWise().toYRot();
        cat.setDeltaMovement(Vec3.ZERO);
        cat.setYRot(direction);
        cat.setYBodyRot(direction);
        cat.setYHeadRot(direction);
        cat.setLying(true);
    }

    private boolean isAtLeisure() {
        return cat.isTame() && !cat.isOrderedToSit();
    }

    private boolean isOnShelf() {
        return cat.blockPosition().equals(target);
    }

    /** Looks for an empty windowsill nearby that this cat can walk to. */
    private boolean findWindowsill() {
        BlockPos here = cat.blockPosition();
        Map<BlockPos, BlockPos> sills = new HashMap<>();
        for (BlockPos pos : BlockPos.betweenClosed(here.offset(-SEARCH_RADIUS, -SEARCH_HEIGHT, -SEARCH_RADIUS), here.offset(SEARCH_RADIUS, SEARCH_HEIGHT, SEARCH_RADIUS))) {
            if (isFree(pos)) {
                addSpots(sills, pos.immutable());
            }
        }
        if (sills.isEmpty()) {
            return false;
        }
        path = PathFinding.toOneOf(sills.keySet(), cat.getNavigation());
        if (path == null || !path.canReach()) {
            return false;
        }
        spot = path.getTarget();
        target = sills.get(spot);
        return target != null;
    }

    /** A cat can hop on a windowsill from the same height, or from one block below it. */
    private void addSpots(Map<BlockPos, BlockPos> sills, BlockPos sill) {
        BlockPos front = sill.relative(cat.level().getBlockState(sill).getValue(WindowsillBlock.FACING));
        if (isOpen(front) && isOpen(front.above())) {
            sills.put(front, sill);
            sills.put(front.below(), sill);
        }
    }

    private boolean isOpen(BlockPos pos) {
        return cat.level().getBlockState(pos).getCollisionShape(cat.level(), pos).isEmpty();
    }

    /** Whether this is a windowsill with nothing and nobody else on it. */
    private boolean isFree(BlockPos pos) {
        Level level = cat.level();
        // Never loads a chunk for this.
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof WindowsillBlock && !state.getValue(WindowsillBlock.OCCUPIED) && isOpen(pos.above())
                && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).deflate(LEANING), other -> other != cat).isEmpty();
    }
}
