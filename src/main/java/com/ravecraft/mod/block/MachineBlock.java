package com.ravecraft.mod.block;

import com.ravecraft.mod.recipe.MachineKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * A processing machine, like a furnace: it faces the player who placed it and is lit while it works, showing its
 * particle at the front. Its contents and its work are those of {@link MachineEntityBlock}. Each machine gives its
 * kind.
 */
public abstract class MachineBlock extends MachineEntityBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	/**
	 * A machine facing north, unlit.
	 *
	 * @param properties the block properties
	 */
	protected MachineBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	/**
	 * The machine's kind, which gives its recipes.
	 *
	 * @return the machine kind
	 */
	public abstract MachineKind kind();

	/**
	 * What the machine plays and shows while it works.
	 *
	 * @return the machine's sound and particle
	 */
	public abstract MachineEffects effects();

	/** While it works, its particle at the front; its loop is played by {@link MachineSounds}. */
	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(LIT)) {
			return;
		}
		effects().showWorking(level, pos, state.getValue(FACING), random);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return facingPlayer(context);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}
}
