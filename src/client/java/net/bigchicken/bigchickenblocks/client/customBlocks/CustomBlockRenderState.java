package net.bigchicken.bigchickenblocks.client.customBlocks;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

import java.util.Set;

public class CustomBlockRenderState extends BlockEntityRenderState {
    public BlockState renderBlockState;
    public Set<Direction> culledFaces = Set.of();
    public Direction facing = Direction.NORTH;
    public Half half = Half.BOTTOM;
    public StairsShape shape = StairsShape.STRAIGHT;
    public boolean doubleBlock = false;
}
