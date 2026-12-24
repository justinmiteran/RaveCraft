package com.ravecraft.mod.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A block with a block entity, drawn by its model, that faces the player who placed it. */
public abstract class FacingEntityBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	/**
	 * A block facing the player who places it.
	 *
	 * @param properties the block's properties
	 */
	protected FacingEntityBlock(BlockBehaviour.Properties properties) {
		super(properties);
	}

	/**
	 * The default state, facing the player who places the block.
	 *
	 * @param context the placement
	 * @return the default state turned towards the player
	 */
	protected BlockState facingPlayer(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}
}
