package com.ravecraft.mod.block;

import com.ravecraft.mod.core.speaker.HoistRules;
import com.ravecraft.mod.registry.ModItems;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** The motor that carries a line array column. It stays under the ceiling; its chain and the bumper hang below it. */
public class ChainHoistBlock extends HangingSupport {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	/** The motor with its chain bag on the side, up to the ceiling. */
	private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Block.box(5, 5, 5, 14, 16, 11));

	/**
	 * A chain hoist facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public ChainHoistBlock(BlockBehaviour.Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	/** Turned with the column it holds. */
	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return ceiling(level, pos);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
	}

	/**
	 * An empty hand raises the column; sneaking, it lowers it, and a refusal is shown above the hotbar. A remote in the
	 * off hand links the motor instead.
	 */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (!player.getMainHandItem().isEmpty() || player.getOffhandItem().is(ModItems.HOIST_REMOTE) || !player.mayBuild()) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel server && !LiftGlide.waits(server, pos, this)) {
			HoistRules.Move move = HoistLift.step(server, List.of(pos), player.isSecondaryUseActive());
			if (move == HoistRules.Move.OK) {
				LiftGlide.rest(server, pos, this);
			} else {
				HoistLift.tell(player, move);
			}
		}
		return InteractionResult.SUCCESS;
	}
}
