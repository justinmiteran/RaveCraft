package com.ravecraft.mod.block;

import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableGesture;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** The media player: a speaker's queue and screen, without a speaker. Cables carry its sound to the linked speakers. */
public class MediaPlayerBlock extends SpeakerBlock {
	/** Whether the player plays in stereo: its outputs are colour-marked left and right only then. */
	public static final BooleanProperty STEREO = BooleanProperty.create("stereo");
	/** Whether the player plays a track: its screen's level bars move only then. Memory only, reset when it stops. */
	public static final BooleanProperty PLAYING = BooleanProperty.create("playing");

	/**
	 * A media player, off and facing north by default.
	 *
	 * @param properties the block's properties
	 */
	public MediaPlayerBlock(BlockBehaviour.Properties properties) {
		super(properties, Optional.empty(), Block.box(0, 0, 1.5, 16, 6, 15));
		registerDefaultState(defaultBlockState().setValue(STEREO, false).setValue(PLAYING, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STEREO, PLAYING);
	}

	/** A player placed from an item keeps its layout. */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		SpeakerData data = context.getItemInHand().get(ModDataComponents.SPEAKER);
		BlockState state = super.getStateForPlacement(context);
		return state == null ? null
				: state.setValue(STEREO, data != null && data.settings().layout() == ChannelLayout.STEREO);
	}

	/** An empty hand unplugs the cable it clicks, instead of opening the screen. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (player.isSecondaryUseActive() || !CableGesture.unplugs(player, pos, hitResult.getLocation())) {
			return super.useWithoutItem(state, level, pos, player, hitResult);
		}
		if (player instanceof ServerPlayer server) {
			CableGesture.unplug(server, pos, hitResult.getLocation());
		}
		return InteractionResult.SUCCESS;
	}

	/** A cable in hand plugs in, instead of opening the screen. */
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
}
