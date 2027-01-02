package isensehostility.windowsilldelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import isensehostility.windowsilldelight.WindowsillBlock;
import isensehostility.windowsilldelight.WindowsillBlockEntity;
import java.util.List;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Draws the pie on the shelf, and gifts in the gaps where slices were stolen. Or a flower pot. */
public class WindowsillRenderer implements BlockEntityRenderer<WindowsillBlockEntity> {
    /** Top of the cloth in the block model. */
    private static final float SHELF_HEIGHT = 2.1F / 16.0F;
    /** Middle of each slice, in the order a pie loses them, seen from someone standing in front of it. */
    private static final float[][] SLICE_CENTERS = {{11, 11}, {5, 11}, {5, 5}, {11, 5}};

    private final BlockRenderDispatcher blockRenderer;
    private final ItemRenderer itemRenderer;

    public WindowsillRenderer(BlockEntityRendererProvider.Context context) {
        blockRenderer = context.getBlockRenderDispatcher();
        itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(WindowsillBlockEntity sill, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.0F, SHELF_HEIGHT, 0.0F);

        BlockState pie = sill.pieState();
        if (pie != null) {
            blockRenderer.renderSingleBlock(pie, pose, buffers, light, overlay);
        }

        BlockState pot = sill.potState();
        if (pot != null && sill.getLevel() != null) {
            // Like a block that a piston moves. Then the plant has the same light and colours as in any other flower pot.
            BlockPos pos = sill.getBlockPos();
            blockRenderer.getModelRenderer().tesselateBlock(sill.getLevel(), blockRenderer.getBlockModel(pot), pot, pos, pose,
                    buffers.getBuffer(ItemBlockRenderTypes.getMovingBlockRenderType(pot)), false, RandomSource.create(), pot.getSeed(pos), overlay);
        }

        // From here on, south is always away from the window.
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-sill.getBlockState().getValue(WindowsillBlock.FACING).toYRot()));
        pose.translate(-0.5F, 0.0F, -0.5F);

        List<ItemStack> gifts = sill.gifts();
        for (int i = 0; i < gifts.size(); i++) {
            ItemStack gift = gifts.get(i);
            if (!gift.isEmpty()) {
                pose.pushPose();
                pose.translate(SLICE_CENTERS[i][0] / 16.0F, 0.012F, SLICE_CENTERS[i][1] / 16.0F);
                // Flat on the cloth, slightly askew, and the right way up for someone in front of the window.
                pose.mulPose(Axis.YP.rotationDegrees(i % 2 == 0 ? 205.0F : 155.0F));
                pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                pose.scale(0.36F, 0.36F, 0.36F);
                itemRenderer.renderStatic(gift, ItemDisplayContext.FIXED, light, overlay, pose, buffers, sill.getLevel(), i);
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
