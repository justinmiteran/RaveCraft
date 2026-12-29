package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.ProcessorBlockEntity;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.cable.CableGesture;
import java.util.Optional;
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
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A system processor, between a source and the amplifiers: two inputs, four outputs, each with its own filters, gain and
 * limiter. An empty hand opens its screen, or unplugs the cable it clicks; a cable in hand plugs in.
 */
public class ProcessorBlock extends StandingDeviceBlock {
	/**
	 * A processor facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public ProcessorBlock(BlockBehaviour.Properties properties) {
		super(properties, Block.box(0, 0, 2, 16, 8, 15), Device.Processor.class::isInstance);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return placed(context);
	}

	/** An empty hand unplugs the cable it clicks; anywhere else it opens the screen. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		Optional<InteractionResult> unplugged = CableGesture.unplugByHand(player, pos, hitResult.getLocation());
		if (unplugged.isPresent()) {
			return unplugged.get();
		}
		if (level.isClientSide()) {
			ClientSide.of(level).processorScreens().open(pos, getName());
		}
		return InteractionResult.SUCCESS;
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
		return new ProcessorBlockEntity(pos, state);
	}
}
