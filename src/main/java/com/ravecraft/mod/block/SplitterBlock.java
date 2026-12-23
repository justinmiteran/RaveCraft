package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.SplitterBlockEntity;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.signal.SplitterLeds;
import com.ravecraft.mod.world.cable.CableGesture;
import java.util.List;
import java.util.stream.IntStream;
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
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A passive line splitter, in the compact amplifier's 1U case: one input copied to four outputs. Its green LED shows a
 * signal at the input, each white one an output that passes it on to a cable. No screen: an empty hand unplugs the
 * cable it clicks, a cable in hand plugs in.
 */
public class SplitterBlock extends StandingDeviceBlock {
	public static final BooleanProperty INPUT = BooleanProperty.create("input");
	/** The LEDs of outputs 1 to 4. */
	public static final List<BooleanProperty> OUTPUTS = IntStream.rangeClosed(1, SplitterLeds.OUTPUTS)
			.mapToObj(output -> BooleanProperty.create("output_" + output)).toList();

	/**
	 * A dark splitter facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public SplitterBlock(BlockBehaviour.Properties properties) {
		super(properties, Block.box(0, 0, 2, 16, 8, 15), Device.Splitter.class::isInstance);
		registerDefaultState(showing(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false),
				new SplitterLeds(false, List.of(false, false, false, false))));
	}

	/**
	 * {@code state} with the LEDs that show {@code leds}.
	 *
	 * @param state the current state
	 * @param leds what the input and the outputs carry
	 * @return the state to show
	 */
	public static BlockState showing(BlockState state, SplitterLeds leds) {
		BlockState shown = state.setValue(INPUT, leds.input());
		for (int output = 0; output < OUTPUTS.size(); output++) {
			shown = shown.setValue(OUTPUTS.get(output), leds.outputs().get(output));
		}
		return shown;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, INPUT, WATERLOGGED);
		OUTPUTS.forEach(builder::add);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return placed(context);
	}

	/** An empty hand unplugs the cable it clicks. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		return CableGesture.unplugByHand(player, pos, hitResult.getLocation()).orElse(InteractionResult.PASS);
	}

	/** A cable in hand plugs in. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		return CableGesture.itemOn(player, stack, pos, hitResult.getLocation())
				.orElseGet(() -> super.useItemOn(stack, state, level, pos, player, hand, hitResult));
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SplitterBlockEntity(pos, state);
	}
}
