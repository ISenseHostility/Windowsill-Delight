package isensehostility.windowsilldelight.client;

import com.mojang.blaze3d.vertex.PoseStack;
import isensehostility.windowsilldelight.WindowsillBlock;
import isensehostility.windowsilldelight.WindowsillBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/** Draws the pie on the shelf, and gifts in the gaps where slices were stolen. Or a flower pot. */
public class WindowsillRenderer implements BlockEntityRenderer<WindowsillBlockEntity, WindowsillRenderer.State> {
    private static final BlockDisplayContext PIE_DISPLAY = BlockDisplayContext.create();
    /** Top of the cloth in the block model. */
    private static final float SHELF_HEIGHT = 2.1F / 16.0F;
    /** Middle of each slice, in the order a pie loses them, seen from someone standing in front of it. */
    private static final float[][] SLICE_CENTERS = {{11, 11}, {5, 11}, {5, 5}, {11, 5}};

    private final BlockModelResolver blockModels;
    private final ItemModelResolver itemModels;

    public WindowsillRenderer(BlockEntityRendererProvider.Context context) {
        blockModels = context.blockModelResolver();
        itemModels = context.itemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WindowsillBlockEntity sill, State state, float partialTick, Vec3 camera, ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(sill, state, partialTick, camera, breaking);
        state.facing = sill.getBlockState().getValue(WindowsillBlock.FACING);

        BlockState pie = sill.pieState();
        if (pie == null) {
            state.pie.clear();
        } else {
            blockModels.update(state.pie, pie, PIE_DISPLAY);
        }

        state.pot = null;
        BlockState pot = sill.potState();
        if (pot != null && sill.getLevel() instanceof ClientLevel level) {
            // Like a block that a piston moves. Then the plant has the same light and colours as in any other flower pot.
            state.pot = new MovingBlockRenderState();
            state.pot.randomSeedPos = sill.getBlockPos();
            state.pot.blockPos = sill.getBlockPos();
            state.pot.blockState = pot;
            state.pot.biome = level.getBiome(sill.getBlockPos());
            state.pot.cardinalLighting = level.cardinalLighting();
            state.pot.lightEngine = level.getLightEngine();
        }

        state.gifts.clear();
        for (ItemStack gift : sill.gifts()) {
            ItemStackRenderState item = new ItemStackRenderState();
            itemModels.updateForTopItem(item, gift, ItemDisplayContext.FIXED, sill.getLevel(), null, state.gifts.size());
            state.gifts.add(item);
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0.0F, SHELF_HEIGHT, 0.0F);
        if (!state.pie.isEmpty()) {
            state.pie.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        }

        if (state.pot != null) {
            MovingBlocks.submit(state.pot, pose, collector);
        }

        // From here on, south is always away from the window.
        pose.translate(0.5F, 0.0F, 0.5F);
        pose.mulPose(new Matrix4f().rotateY(-state.facing.toYRot() * Mth.DEG_TO_RAD));
        pose.translate(-0.5F, 0.0F, -0.5F);

        for (int i = 0; i < state.gifts.size(); i++) {
            ItemStackRenderState gift = state.gifts.get(i);
            if (!gift.isEmpty()) {
                pose.pushPose();
                pose.translate(SLICE_CENTERS[i][0] / 16.0F, 0.012F, SLICE_CENTERS[i][1] / 16.0F);
                // Flat on the cloth, slightly askew, and the right way up for someone in front of the window.
                pose.mulPose(new Matrix4f().rotateY((i % 2 == 0 ? 205.0F : 155.0F) * Mth.DEG_TO_RAD).rotateX(90.0F * Mth.DEG_TO_RAD));
                pose.scale(0.36F, 0.36F, 0.36F);
                gift.submit(pose, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    public static class State extends BlockEntityRenderState {
        private final BlockModelRenderState pie = new BlockModelRenderState();
        @Nullable
        private MovingBlockRenderState pot;
        private final List<ItemStackRenderState> gifts = new ArrayList<>();
        private Direction facing = Direction.NORTH;
    }
}
