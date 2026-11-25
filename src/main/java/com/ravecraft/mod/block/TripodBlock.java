package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.Tripod;
import com.ravecraft.mod.world.cable.TripodLift;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A tripod one to three blocks high, which carries one top on its plate. An empty hand raises it with its top, and
 * lowers it when sneaking. One block per part, all with the same height.
 */
public class TripodBlock extends Block implements SimpleWaterloggedBlock {
	/** How many blocks high the tripod is. */
	public static final IntegerProperty HEIGHT = IntegerProperty.create("height", Tripod.MIN_HEIGHT, Tripod.MAX_HEIGHT);
	/** Which part this block is: 0 is the base. */
	public static final IntegerProperty PART = IntegerProperty.create("part", 0, Tripod.MAX_HEIGHT - 1);
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	private static final VoxelShape LEGS = Block.box(3, 0, 3, 13, 5, 13);
	private static final VoxelShape POLE = Block.box(6, 0, 6, 10, 16, 10);
	private static final VoxelShape PLATE = Shapes.or(Block.box(6, 0, 6, 10, 15, 10), Block.box(4, 15, 4, 12, 16, 12));

	/**
	 * A tripod at its lowest height by default.
	 *
	 * @param properties the block's properties
	 */
	public TripodBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HEIGHT, Tripod.MIN_HEIGHT).setValue(PART, 0)
				.setValue(WATERLOGGED, false));
	}

	/**
	 * Whether this part has the plate.
	 *
	 * @param state the state of a tripod
	 * @return true for the highest part
	 */
	public static boolean isPlate(BlockState state) {
		return state.getValue(PART) == state.getValue(HEIGHT) - 1;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HEIGHT, PART, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(WATERLOGGED,
				context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		int part = state.getValue(PART);
		return part == 0 ? Block.canSupportCenter(level, pos.below(), Direction.UP)
				: isPart(level.getBlockState(pos.below()), state, part - 1);
	}

	private boolean isPart(BlockState other, BlockState state, int part) {
		return other.is(this) && other.getValue(PART) == part && other.getValue(HEIGHT).equals(state.getValue(HEIGHT));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		boolean whole = switch (directionToNeighbour) {
			case DOWN -> state.canSurvive(level, pos);
			case UP -> isPlate(state) || isPart(neighbourState, state, state.getValue(PART) + 1);
			default -> true;
		};
		return whole ? super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState,
				random) : Blocks.AIR.defaultBlockState();
	}

	/** Only the base drops the tripod: in creative it goes first, without drops. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		BlockPos base = pos.below(state.getValue(PART));
		BlockState bottom = level.getBlockState(base);
		if (!level.isClientSide() && player.preventsBlockDrops() && !base.equals(pos) && bottom.is(this)) {
			level.setBlock(base, bottom.getFluidState().createLegacyBlock(),
					Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	/** An empty hand raises the tripod; sneaking, it lowers it. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		BlockPos base = pos.below(state.getValue(PART));
		if (!player.getMainHandItem().isEmpty() || !player.mayBuild() || !level.getBlockState(base).is(this)) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server) {
			Tripod.Move move = player.isSecondaryUseActive() ? TripodLift.lower(server, base)
					: TripodLift.raise(server, base);
			if (move != Tripod.Move.OK) {
				player.sendOverlayMessage(Component.translatable("message.ravecraft.tripod." + key(move)));
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static String key(Tripod.Move move) {
		return move == Tripod.Move.CABLE_TOO_SHORT ? "cable" : move.name().toLowerCase(Locale.ROOT);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		VoxelShape pole = isPlate(state) ? PLATE : POLE;
		return state.getValue(PART) == 0 ? Shapes.or(pole, LEGS) : pole;
	}

	/** Nothing stands on it, except a top, which asks for the plate. */
	@Override
	protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
		return Shapes.empty();
	}
}
