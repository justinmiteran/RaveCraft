package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.LineModuleBlockEntity;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.world.cable.CableGesture;
import com.ravecraft.mod.world.speaker.LineColumns;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A line array module, placed where {@link ModulePlacement} allows. It has no {@code canSurvive}: a
 * column cut in the middle keeps its lower part, silent. Only the head of its column ({@link #HEAD}) has sockets.
 */
public class LineModuleBlock extends StandingDeviceBlock {
	/** Whether the module is the head of its column, the one with the sockets. */
	public static final BooleanProperty HEAD = BooleanProperty.create("head");
	// shortcut: 10 tilted models, until Task 8 sets the final range.
	/** Which tilted model shows the module's cumulative angle, 0 being level. */
	public static final IntegerProperty AIM = IntegerProperty.create("aim", 0, 9);

	/** A module is 16 pixels wide and 8 tall, centred in its block. */
	private static final int LOW = 4;
	private static final int HIGH = 12;

	/**
	 * A level module facing north, not a head, by default.
	 *
	 * @param properties the block's properties
	 */
	public LineModuleBlock(BlockBehaviour.Properties properties) {
		super(properties, Block.box(0, LOW, 0, 16, HIGH, 16), device -> device.isSpeaker(SpeakerKind.LINE_ARRAY));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HEAD, false)
				.setValue(AIM, 0).setValue(WATERLOGGED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, HEAD, AIM, WATERLOGGED);
	}

	/** Facing the block that holds it, or refused (null) where no column takes it. */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		if (ModulePlacement.refusal(context.getLevel(), context.getClickedPos()).isPresent()) {
			return null;
		}
		return placed(context).setValue(FACING,
				ModulePlacement.facing(context.getLevel(), context.getClickedPos()).orElseThrow());
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!oldState.is(this)) {
			LineColumns.refresh(level, pos);
		}
	}

	/** A bumper, a festival sub or a module came or went next to it: its column shows its new head and aims. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
			@Nullable Orientation orientation, boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		LineColumns.refresh(level, pos);
	}

	/** An empty hand unplugs the cable it clicks. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		return CableGesture.unplugClick(player, pos, hitResult.getLocation());
	}

	/** A cable in hand plugs into the head. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		return CableGesture.itemOn(player, stack, pos, hitResult.getLocation())
				.orElseGet(() -> super.useItemOn(stack, state, level, pos, player, hand, hitResult));
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LineModuleBlockEntity(pos, state);
	}
}
