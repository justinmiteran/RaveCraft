package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The line array speaker, two modules in one block. It hangs under a bumper or another one, or stands on a festival sub
 * or another one, where {@link ColumnPlacement} allows. Its place in the column, set for good when it is placed, bends
 * its shape along {@link ColumnCurve}.
 */
public class LineArrayBlock extends LinkedSpeakerBlock {
	/** The place in the column: {@link ColumnRules#GROUND} when it stands, 1 to {@link ColumnRules#MAX_BLOCKS} from the bumper down. */
	public static final IntegerProperty PLACE = IntegerProperty.create("place", ColumnRules.GROUND, ColumnRules.MAX_BLOCKS);

	private static final List<Map<Direction, VoxelShape>> OUTLINES = shapes(ColumnCurve::outline);
	private static final List<Map<Direction, VoxelShape>> COLLISIONS = shapes(ColumnCurve::box);

	/**
	 * A line array speaker standing on the ground, with its grille, by default.
	 *
	 * @param properties the block's properties
	 */
	public LineArrayBlock(BlockBehaviour.Properties properties) {
		super(properties, SpeakerKind.LINE_ARRAY, OUTLINES.get(ColumnRules.GROUND).get(Direction.NORTH));
		registerDefaultState(defaultBlockState().setValue(PLACE, ColumnRules.GROUND));
	}

	/** The two boxes of each place, turned to each facing. */
	private static List<Map<Direction, VoxelShape>> shapes(BiFunction<Integer, Boolean, ColumnCurve.Box> box) {
		return IntStream.rangeClosed(ColumnRules.GROUND, ColumnRules.MAX_BLOCKS)
				.mapToObj(place -> Shapes.rotateHorizontal(Shapes.or(shape(box.apply(place, true)), shape(box.apply(place, false)))))
				.toList();
	}

	private static VoxelShape shape(ColumnCurve.Box box) {
		return Block.box(0, box.minY(), box.minZ(), 16, box.maxY(), box.maxZ());
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(PLACE);
	}

	/** At the next place of the column, facing the way of the block that holds it, or refused (null). */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		BlockState state = super.getStateForPlacement(context);
		LevelReader level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (state == null || !(ColumnPlacement.spot(level, pos) instanceof ColumnRules.At(int place))) {
			return null;
		}
		BlockPos holder = place == ColumnRules.GROUND ? pos.below() : pos.above();
		return state.setValue(PLACE, place).setValue(FACING, level.getBlockState(holder).getValue(FACING));
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		int place = state.getValue(PLACE);
		return place == ColumnRules.GROUND ? super.canSurvive(state, level, pos)
				: ColumnPlacement.held(level.getBlockState(pos.above())) == place - 1;
	}

	/** A hanging speaker goes with what holds it; its own removal then reaches the one below. */
	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (directionToNeighbour == Direction.UP && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	protected VoxelShape outline(BlockState state) {
		return OUTLINES.get(state.getValue(PLACE)).get(state.getValue(FACING));
	}

	/** The whole modules, even where the outline stops short of them. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return COLLISIONS.get(state.getValue(PLACE)).get(state.getValue(FACING));
	}
}
