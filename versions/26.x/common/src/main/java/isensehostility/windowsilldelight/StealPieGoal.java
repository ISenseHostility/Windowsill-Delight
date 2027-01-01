package isensehostility.windowsilldelight;

import isensehostility.windowsilldelight.mixin.FoxAccessor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Sneaks up to a windowsill, swaps a slice of pie for a gift, and runs off with it.
 * <p>
 * Foxes never look for pies themselves. A steaming pie calls {@link #tempt}, so foxes cost nothing extra while there is none.
 */
public class StealPieGoal extends Goal {
    private static final double SNEAK_SPEED = 1.0;
    private static final double RUN_SPEED = 1.5;
    private static final double SNEAK_DISTANCE = 6.0;
    private static final double REACH = 1.7;
    private static final double LONGEST_REACH = 2.5;
    /** A fox with a slice does not feel safe any closer to the pie than this. */
    private static final double SAFE_DISTANCE = 4.0;
    private static final int GIVE_UP_AFTER = 600;
    /** The same distance at which foxes start to run from players. */
    private static final double PLAYER_FEAR_RADIUS = 16.0;

    private final Fox fox;
    private final TargetingConditions scaryPlayers;
    @Nullable
    private BlockPos target;
    private int ticks;
    private boolean gotSlice;

    public StealPieGoal(Fox fox) {
        this.fox = fox;
        scaryPlayers = TargetingConditions.forNonCombat().range(PLAYER_FEAR_RADIUS).selector((player, level) -> !player.isDiscrete()
                && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player) && !((FoxAccessor) fox).windowsilldelight$trusts(player));
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
    }

    @Nullable
    public static StealPieGoal of(Fox fox) {
        return ((PieThief) fox).windowsilldelight$stealPieGoal();
    }

    /** Points this fox at a pie. Returns false if it is not interested or cannot get there. */
    public boolean tempt(WindowsillBlockEntity sill) {
        if (target != null || WindowsillBlockEntity.isCarryingFood(fox) || fox.isPassenger() || fox.isLeashed() || isScared()
                || !WindowsillDelight.platform().canGrief(fox)) {
            return false;
        }
        Path path = findPath(sill.getBlockPos(), sill.getBlockState().getValue(WindowsillBlock.FACING));
        if (path == null || !path.canReach()) {
            return false;
        }
        target = sill.getBlockPos();
        return true;
    }

    public boolean isAfter(BlockPos pos) {
        return pos.equals(target);
    }

    @Override
    public boolean canUse() {
        if (target != null && (!isWorthStealingFrom(sillWithPie()) || isScared())) {
            target = null;
        }
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        return gotSlice ? !fox.getNavigation().isDone() : ticks < GIVE_UP_AFTER && isWorthStealingFrom(sillWithPie()) && !isScared();
    }

    @Override
    public void start() {
        ticks = 0;
        gotSlice = false;
        ((FoxAccessor) fox).windowsilldelight$clearStates();
        // Whatever it was doing may have left it with somewhere else to be.
        fox.getNavigation().stop();
        fox.playSound(SoundEvents.FOX_SNIFF, 1.0F, 1.0F);
    }

    @Override
    public void stop() {
        target = null;
        fox.setIsCrouching(false);
        fox.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ticks++;
        WindowsillBlockEntity sill = sillWithPie();
        if (gotSlice || sill == null) {
            return;
        }
        Vec3 pie = Vec3.atCenterOf(target);
        fox.getLookControl().setLookAt(pie);
        // Foxes stand up again every tick unless they are hunting, so keep reminding this one.
        fox.setIsCrouching(fox.distanceToSqr(pie) < SNEAK_DISTANCE * SNEAK_DISTANCE);

        // Walking ends anywhere in or next to the block it was going to, so after that it may have to stretch some more.
        if (canReach(pie, fox.getNavigation().isDone() ? LONGEST_REACH : REACH)) {
            steal(sill, pie);
        } else if (fox.getNavigation().isDone()) {
            Path path = findPath(target, sill.getBlockState().getValue(WindowsillBlock.FACING));
            if (path == null || !path.canReach() || !fox.getNavigation().moveTo(path, SNEAK_SPEED)) {
                // Give up, or the next tick would only try the same thing again.
                ticks = GIVE_UP_AFTER;
            }
        }
    }

    private void steal(WindowsillBlockEntity sill, Vec3 pie) {
        ServerLevel level = (ServerLevel) fox.level();
        sill.tradeWithFox(level, fox);
        gotSlice = true;

        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, fox.getItemBySlot(EquipmentSlot.MAINHAND).getItem()),
                pie.x, pie.y - 0.2, pie.z, 8, 0.15, 0.05, 0.15, 0.03);
        fox.playSound(SoundEvents.FOX_EAT, 1.0F, 1.0F);
        fox.setIsCrouching(false);

        runAwayFrom(pie);
    }

    private void runAwayFrom(Vec3 pie) {
        fox.getNavigation().stop();
        Path path = findWayOut(pie, 16, 7, SAFE_DISTANCE);
        // Between walls, most of those spots are out of reach, so look closer by.
        for (int i = 0; i < 5 && path == null; i++) {
            path = findWayOut(pie, 8, 2, SAFE_DISTANCE);
        }
        if (path == null) {
            // Any step away from the pie is better than none.
            path = findWayOut(pie, 8, 2, fox.position().distanceTo(pie));
        }
        if (path != null) {
            fox.getNavigation().moveTo(path, RUN_SPEED);
        }
    }

    /** The path that ends the farthest from the pie, or null if none of them gets far enough away from it. */
    @Nullable
    private Path findWayOut(Vec3 pie, int radius, int height, double atLeast) {
        // Each try picks one random spot, which may well be close by or unreachable.
        List<Vec3> spots = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Vec3 spot = DefaultRandomPos.getPosAway(fox, radius, height, pie);
            if (spot != null) {
                spots.add(spot);
            }
        }
        spots.sort(Comparator.comparingDouble((Vec3 spot) -> spot.distanceToSqr(pie)).reversed());
        Path farthest = null;
        double distance = atLeast * atLeast;
        for (Vec3 spot : spots) {
            if (spot.distanceToSqr(pie) <= distance) {
                break;
            }
            // A path to a spot that it cannot reach ends somewhere on the way.
            Path path = fox.getNavigation().createPath(spot.x, spot.y, spot.z, 0);
            if (path != null && path.getEndNode() != null) {
                double end = Vec3.atBottomCenterOf(path.getEndNode().asBlockPos()).distanceToSqr(pie);
                if (end > distance) {
                    farthest = path;
                    distance = end;
                }
            }
        }
        return farthest;
    }

    /**
     * Whether there is a player nearby that foxes run from. Usually they are already running then, but not when they are
     * cornered, or in a peaceful world.
     */
    private boolean isScared() {
        AABB range = fox.getBoundingBox().inflate(PLAYER_FEAR_RADIUS, 3.0, PLAYER_FEAR_RADIUS);
        return ((ServerLevel) fox.level()).getNearestEntity(Player.class, scaryPlayers, fox, fox.getX(), fox.getY(), fox.getZ(), range) != null;
    }

    private static boolean isWorthStealingFrom(@Nullable WindowsillBlockEntity sill) {
        return sill != null && !sill.isGuardedByDog();
    }

    /** The windowsill this fox is after, if there still is a steaming pie on it. */
    @Nullable
    private WindowsillBlockEntity sillWithPie() {
        if (target != null && fox.level().isLoaded(target) && fox.level().getBlockEntity(target) instanceof WindowsillBlockEntity sill
                && sill.isSteaming()) {
            return sill;
        }
        return null;
    }

    /** Close enough to stretch for it, with nothing but air in between. */
    private boolean canReach(Vec3 pie, double reach) {
        double dx = fox.getX() - pie.x;
        double dz = fox.getZ() - pie.z;
        double height = target.getY() - fox.getY();
        if (dx * dx + dz * dz > reach * reach || height > 2.2 || height < -1.0) {
            return false;
        }
        BlockHitResult hit = fox.level().clip(new ClipContext(fox.getEyePosition(), pie, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, fox));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    /** Looks for a way to stand under or in front of the windowsill, up to two blocks below it. */
    @Nullable
    private Path findPath(BlockPos sill, Direction facing) {
        BlockPos front = sill.relative(facing);
        Set<BlockPos> spots = new HashSet<>();
        addSpotsBelow(spots, sill.below(), 2);
        addSpotsBelow(spots, front, 3);
        addSpotsBelow(spots, front.relative(facing.getClockWise()), 3);
        addSpotsBelow(spots, front.relative(facing.getCounterClockWise()), 3);
        return PathFinding.toOneOf(spots, fox.getNavigation());
    }

    /** Stops at the ground, so that a pie does not tempt foxes in a cave underneath. */
    private void addSpotsBelow(Set<BlockPos> spots, BlockPos top, int count) {
        for (int i = 0; i < count; i++) {
            BlockPos spot = top.below(i);
            spots.add(spot);
            if (!fox.level().getBlockState(spot).getCollisionShape(fox.level(), spot).isEmpty()) {
                return;
            }
        }
    }
}
