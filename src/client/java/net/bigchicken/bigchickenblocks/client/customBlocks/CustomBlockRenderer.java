package net.bigchicken.bigchickenblocks.client.customBlocks;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.Vec3;
import net.bigchicken.bigchickenblocks.customBlocks.CustomBlock;
import net.bigchicken.bigchickenblocks.customBlocks.CustomBlockEntity;
import net.bigchicken.bigchickenblocks.customBlocks.CustomBlocks;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class CustomBlockRenderer implements BlockEntityRenderer<CustomBlockEntity, CustomBlockRenderState> {

    public CustomBlockRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public CustomBlockRenderState createRenderState() {
        return new CustomBlockRenderState();
    }

    @Override
    public void extractRenderState(CustomBlockEntity blockEntity, CustomBlockRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderState.extractBase(blockEntity, state, breakProgress);
        state.renderBlockState = blockEntity.getRenderBlockState();
        state.culledFaces = getOccludedFaces(blockEntity);
        if (state.blockState != null) {
            state.facing = state.blockState.getValue(CustomBlock.FACING);
            state.half = state.blockState.getValue(CustomBlock.HALF);
            state.shape = state.blockState.getValue(CustomBlock.SHAPE);
            state.doubleBlock = state.blockState.getValue(CustomBlock.DOUBLE);
        }
    }

    @Override
    public void submit(CustomBlockRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraRenderState) {
        BlockState visual = state.renderBlockState;
        if (visual == null) return;

        // No definition (or no valid model): show the placeholder cube so the block is still visible.
        if (visual.is(CustomBlocks.CUSTOM_BLOCK)) {
            var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(visual);
            collector.submitBlockModel(poseStack, ItemBlockRenderTypes.getMovingBlockRenderType(visual), model, 1.0F, 1.0F, 1.0F,
                    state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            return;
        }

        // Let the vanilla model handle its own rotation instead of rotating the pose, so texture
        // and hitbox always line up.
        if (visual.hasProperty(CustomBlock.FACING)) {
            visual = visual.setValue(CustomBlock.FACING, state.facing);
        }

        if (visual.hasProperty(BlockStateProperties.STAIRS_SHAPE)) {
            visual = visual.setValue(BlockStateProperties.STAIRS_SHAPE, state.shape);
        }

        if (visual.hasProperty(BlockStateProperties.SLAB_TYPE)) {
            SlabType type = state.doubleBlock
                    ? SlabType.DOUBLE
                    : (state.half == Half.TOP ? SlabType.TOP : SlabType.BOTTOM);
            submitBlock(poseStack, collector, state, visual.setValue(BlockStateProperties.SLAB_TYPE, type));
        } else if (visual.hasProperty(CustomBlock.HALF)) {
            if (state.doubleBlock) {
                submitBlock(poseStack, collector, state, visual.setValue(CustomBlock.HALF, Half.BOTTOM));
                submitBlock(poseStack, collector, state, visual.setValue(CustomBlock.HALF, Half.TOP));
            } else {
                submitBlock(poseStack, collector, state, visual.setValue(CustomBlock.HALF, state.half));
            }
        } else {
            submitBlock(poseStack, collector, state, visual);
        }
    }

    private static void submitBlock(PoseStack poseStack, SubmitNodeCollector collector, CustomBlockRenderState state, BlockState visual) {
        var model = Minecraft.getInstance().getBlockRenderer().getBlockModel(visual);
        BlockStateModel renderModel = state.culledFaces.isEmpty()
                ? model
                : new OcclusionFilteredModel(model, state.culledFaces);
        collector.submitBlockModel(poseStack, ItemBlockRenderTypes.getMovingBlockRenderType(visual), renderModel, 1.0F, 1.0F, 1.0F,
                state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
    }

    private static Set<Direction> getOccludedFaces(CustomBlockEntity blockEntity) {
        var level = blockEntity.getLevel();
        if (level == null) return Set.of();

        BlockPos pos = blockEntity.getBlockPos();
        EnumSet<Direction> culledFaces = EnumSet.noneOf(Direction.class);
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = pos.relative(direction);
            BlockState neighbor = level.getBlockState(neighborPos);
            if (neighbor.getBlock() instanceof CustomBlock
                    && level.getBlockEntity(neighborPos) instanceof CustomBlockEntity neighborEntity) {
                neighbor = getVisualState(neighborEntity.getRenderBlockState(), neighborEntity.getBlockState());
            }

            if (neighbor.canOcclude()
                    && Block.isFaceFull(neighbor.getOcclusionShape(level, neighborPos), direction.getOpposite())) {
                culledFaces.add(direction);
            }
        }
        return culledFaces.isEmpty() ? Set.of() : Set.copyOf(culledFaces);
    }

    private static BlockState getVisualState(BlockState visual, BlockState customState) {
        if (visual.hasProperty(CustomBlock.FACING) && customState.hasProperty(CustomBlock.FACING)) {
            visual = visual.setValue(CustomBlock.FACING, customState.getValue(CustomBlock.FACING));
        }
        if (visual.hasProperty(BlockStateProperties.STAIRS_SHAPE)) {
            visual = visual.setValue(BlockStateProperties.STAIRS_SHAPE, customState.getValue(CustomBlock.SHAPE));
        }
        if (visual.hasProperty(BlockStateProperties.SLAB_TYPE)) {
            SlabType type = customState.getValue(CustomBlock.DOUBLE)
                    ? SlabType.DOUBLE
                    : (customState.getValue(CustomBlock.HALF) == Half.TOP ? SlabType.TOP : SlabType.BOTTOM);
            visual = visual.setValue(BlockStateProperties.SLAB_TYPE, type);
        } else if (visual.hasProperty(CustomBlock.HALF)) {
            visual = visual.setValue(CustomBlock.HALF, customState.getValue(CustomBlock.HALF));
        }
        return visual;
    }

    private record OcclusionFilteredModel(BlockStateModel delegate, Set<Direction> culledFaces) implements BlockStateModel {
        @Override
        public void collectParts(RandomSource random, List<BlockModelPart> output) {
            List<BlockModelPart> parts = new ArrayList<>();
            delegate.collectParts(random, parts);
            for (BlockModelPart part : parts) {
                output.add(new OcclusionFilteredPart(part, culledFaces));
            }
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return delegate.particleIcon();
        }
    }

    private record OcclusionFilteredPart(BlockModelPart delegate, Set<Direction> culledFaces) implements BlockModelPart {
        @Override
        public List<BakedQuad> getQuads(Direction direction) {
            return direction != null && culledFaces.contains(direction)
                    ? List.of()
                    : delegate.getQuads(direction);
        }

        @Override
        public boolean useAmbientOcclusion() {
            return delegate.useAmbientOcclusion();
        }

        @Override
        public TextureAtlasSprite particleIcon() {
            return delegate.particleIcon();
        }
    }
}
