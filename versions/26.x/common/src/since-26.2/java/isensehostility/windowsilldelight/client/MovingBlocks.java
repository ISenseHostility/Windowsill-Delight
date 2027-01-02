package isensehostility.windowsilldelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;

final class MovingBlocks {
    private MovingBlocks() {
    }

    /** Draws a block the way the game draws one that a piston moves. The last number is the colour of its outline, which it does not have. */
    static void submit(MovingBlockRenderState block, PoseStack pose, SubmitNodeCollector collector) {
        collector.submitMovingBlock(pose, block, 0);
    }
}
