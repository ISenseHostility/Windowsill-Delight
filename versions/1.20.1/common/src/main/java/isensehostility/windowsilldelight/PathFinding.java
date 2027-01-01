package isensehostility.windowsilldelight;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import org.jetbrains.annotations.Nullable;

final class PathFinding {
    private PathFinding() {
    }

    /**
     * A path to the closest of these spots, or null if there is none that even gets near them.
     * <p>
     * An animal that is asked about the same spots twice answers with the path that it is on, even if that leads somewhere
     * else entirely. So then this stops it first.
     */
    @Nullable
    static Path toOneOf(Set<BlockPos> spots, PathNavigation navigation) {
        Path path = navigation.createPath(spots, 0);
        if (path != null && path == navigation.getPath()) {
            navigation.stop();
            path = navigation.createPath(spots, 0);
        }
        return path;
    }
}
