package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A speaker two blocks wide, built like a bed: the main half is the speaker, with its block entity and its whole model;
 * the filler, on its right seen from the front, only fills space and hands every click to the main half.
 */
public class WideSpeakerBlock extends SplitSpeakerBlock {
	/** Whether a block is the filler half. */
	public static final BooleanProperty FILLER = BooleanProperty.create("filler");

	/**
	 * A speaker whose halves are both outlined by {@code north} when it faces north.
	 *
	 * @param properties the block's properties
	 * @param kind the kind of speaker
	 * @param north the outline of each half facing north
	 */
	public WideSpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north) {
		super(properties, kind, north, DEFAULT_COLOR);
		registerDefaultState(defaultBlockState().setValue(FILLER, false));
	}

	/**
	 * Where the other half of a wide speaker stands.
	 *
	 * @param state the state of one half
	 * @param pos its position
	 * @return the position of the other half, whether it is there or not
	 */
	public static BlockPos otherHalf(BlockState state, BlockPos pos) {
		return pos.relative(toOther(state));
	}

	private static Direction toOther(BlockState state) {
		Direction facing = state.getValue(FACING);
		return state.getValue(FILLER) ? facing.getClockWise() : facing.getCounterClockWise();
	}

	/** Whether {@code other} is the half that goes with {@code state}. */
	private boolean isOther(BlockState other, BlockState state) {
		return other.is(this) && other.getValue(FACING) == state.getValue(FACING)
				&& other.getValue(FILLER) != state.getValue(FILLER);
	}

	@Override
	public boolean isFiller(BlockState state) {
		return state.getValue(FILLER);
	}

	@Override
	public BlockPos mainPos(BlockState filler, BlockPos pos) {
		return otherHalf(filler, pos);
	}

	@Override
	public List<BlockPos> cells(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		return List.of(pos, pos.relative(context.getHorizontalDirection().getClockWise()));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FILLER);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		BlockPos filler = otherHalf(state, pos);
		level.setBlockAndUpdate(filler, state.setValue(FILLER, true)
				.setValue(WATERLOGGED, level.getFluidState(filler).is(Fluids.WATER)));
	}

	/** Each half goes with the other one; the filler also goes when the main half loses the support under either. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (directionToNeighbour == toOther(state) && !isOther(neighbourState, state)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	/**
	 * The main half needs a support under both halves; the filler stands as long as its main half does. A filler alone
	 * stays: a structure places it before its main half, and {@link #updateShape} removes one that has lost it.
	 */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		BlockPos other = otherHalf(state, pos);
		if (!isFiller(state)) {
			return super.canSurvive(state, level, pos) && super.canSurvive(state, level, other);
		}
		if (!level.hasChunkAt(other)) {
			return true;
		}
		BlockState main = level.getBlockState(other);
		return !isOther(main, state) || main.canSurvive(level, other);
	}

	/** No ambient occlusion: the filler would darken one side of the cabinet, which the main half draws whole. */
	@Override
	protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1;
	}
}
