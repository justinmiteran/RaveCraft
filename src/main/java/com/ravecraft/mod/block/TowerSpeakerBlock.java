package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.SplitSpeaker;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The tower speaker, a block and a half tall, built like a door: the lower half is the speaker, with its block entity
 * and its model; the upper half only fills the space above and hands every click to the lower one.
 */
public class TowerSpeakerBlock extends LinkedSpeakerBlock implements SplitSpeaker {
	/** Which half a block is. */
	public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

	private final Map<Direction, VoxelShape> upperShapes;

	/**
	 * A tower whose halves are outlined by {@code lower} and {@code upper} when it faces north.
	 *
	 * @param properties the block's properties
	 * @param lower the lower half's outline facing north
	 * @param upper the upper half's outline facing north
	 * @param defaultColor the colour of its grille while undyed
	 */
	public TowerSpeakerBlock(BlockBehaviour.Properties properties, VoxelShape lower, VoxelShape upper,
			int defaultColor) {
		super(properties, SpeakerKind.TOWER, lower, defaultColor);
		this.upperShapes = Shapes.rotateHorizontal(upper);
		registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
	}

	@Override
	public boolean isFiller(BlockState state) {
		return state.getValue(HALF) == DoubleBlockHalf.UPPER;
	}

	@Override
	public BlockPos mainPos(BlockState filler, BlockPos pos) {
		return pos.below();
	}

	@Override
	public List<BlockPos> cells(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		return List.of(pos, pos.above());
	}

	private boolean isLower(BlockState state) {
		return state.is(this) && state.getValue(HALF) == DoubleBlockHalf.LOWER;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(HALF);
	}

	/** Refused when the block above cannot make room for the upper half. */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockPos pos = context.getClickedPos();
		Level level = context.getLevel();
		boolean room = pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context);
		return room ? super.getStateForPlacement(context) : null;
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		BlockPos above = pos.above();
		level.setBlockAndUpdate(above, state.setValue(HALF, DoubleBlockHalf.UPPER)
				.setValue(WATERLOGGED, level.getFluidState(above).is(Fluids.WATER)));
	}

	/** A lower half whose upper half is gone goes too; the upper half follows its lower half through canSurvive. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (directionToNeighbour == Direction.UP && !SplitSpeaker.filler(state) && !SplitSpeaker.filler(neighbourState)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return SplitSpeaker.filler(state) ? isLower(level.getBlockState(pos.below())) : super.canSurvive(state, level, pos);
	}

	/** Only the lower half drops the tower: a player who breaks the upper half in creative removes the lower first. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockState lower = level.getBlockState(pos.below());
		if (!level.isClientSide() && player.preventsBlockDrops() && SplitSpeaker.filler(state) && isLower(lower)) {
			level.setBlock(pos.below(), lower.getFluidState().createLegacyBlock(),
					Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	protected VoxelShape outline(BlockState state) {
		return SplitSpeaker.filler(state) ? upperShapes.get(state.getValue(FACING)) : super.outline(state);
	}

	/** A click on the upper half reaches the lower half. */
	@Override
	protected BlockPos speakerPos(LevelReader level, BlockPos pos) {
		return SplitSpeaker.base(level, pos);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return SplitSpeaker.filler(state) ? null : super.newBlockEntity(pos, state);
	}
}
