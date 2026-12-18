package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.MixerBlockEntity;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.cable.CableGesture;
import com.ravecraft.mod.world.cable.MixerRows;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A mixer block. Blocks of the same model side by side, facing the same way, fuse into one table, whose rightmost block
 * seen from the front is the Master: it takes the Master outputs in place of its right voie.
 */
public class MixerBlock extends StandingSpeakerBlock {
	public static final BooleanProperty MASTER = BooleanProperty.create("master");

	private final MixerModel model;

	/**
	 * A mixer block, alone hence Master, facing north by default.
	 *
	 * @param properties the block's properties
	 * @param model which mixer it is
	 */
	public MixerBlock(BlockBehaviour.Properties properties, MixerModel model) {
		super(properties, Block.box(0, 0, 0, 16, model.height(), 16));
		this.model = model;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MASTER, true)
				.setValue(WATERLOGGED, false));
	}

	/**
	 * Which mixer this block is.
	 *
	 * @return its model
	 */
	public MixerModel model() {
		return model;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, MASTER, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return placed(context);
	}

	/** An empty hand unplugs the cable it clicks; anywhere else it opens the table's screen. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (!player.isSecondaryUseActive() && CableGesture.unplugs(player, pos, hitResult.getLocation())) {
			return CableGesture.unplugClick(player, pos, hitResult.getLocation());
		}
		if (level.isClientSide()) {
			ClientSide.of(level).mixerScreens().open(pos, getName());
		}
		return InteractionResult.SUCCESS;
	}

	/** A cable in hand plugs in. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		if (stack.is(ModItems.AUDIO_CABLE)) {
			return CableGesture.use(player, stack, pos, hitResult.getLocation());
		}
		if (CableGesture.leftToOffHand(player, stack)) {
			return InteractionResult.PASS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
	}

	/** The cable graph keeps every mixer block, even without cables, so that it sees whole tables. */
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (level instanceof ServerLevel server && !oldState.is(this)) {
			MixerRows.placed(server, pos, model);
		}
	}

	/** A block placed or broken beside this one may join or cut its table. */
	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
			@Nullable Orientation orientation, boolean movedByPiston) {
		super.neighborChanged(state, level, pos, block, orientation, movedByPiston);
		if (level instanceof ServerLevel server) {
			MixerRows.refresh(server, pos);
		}
	}

	/** In creative, a block that holds scenes still drops its item, as a filled shulker box does: they exist nowhere else. */
	@Override
	public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
		if (!level.isClientSide() && player.preventsBlockDrops()
				&& level.getBlockEntity(pos) instanceof MixerBlockEntity mixer && !mixer.scenes().none()) {
			ItemStack kept = new ItemStack(this);
			kept.applyComponents(mixer.collectComponents());
			popResource(level, pos, kept);
		}
		return super.playerWillDestroy(level, pos, state, player);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MixerBlockEntity(pos, state);
	}
}
