package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.AmplifierBlockEntity;
import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.ClientSide;
import com.ravecraft.mod.world.cable.CableGesture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * An amplifier, between the media player and passive speakers. Its LED shows it is on, its meters which outputs carry
 * a signal, the dots on its rear which sockets its mode uses. An empty hand opens its screen, or unplugs the cable it
 * clicks; a cable in hand plugs in.
 */
public class AmplifierBlock extends StandingSpeakerBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	public static final EnumProperty<AmpLed> LED_A = EnumProperty.create("led_a", AmpLed.class);
	public static final EnumProperty<AmpLed> LED_B = EnumProperty.create("led_b", AmpLed.class);
	public static final EnumProperty<AmpRear> MODE = EnumProperty.create("mode", AmpRear.class);

	private final AmpModel model;

	/**
	 * An amplifier, on, in stereo, without signal and facing north by default.
	 *
	 * @param properties the block's properties
	 * @param model which amplifier it is
	 */
	public AmplifierBlock(BlockBehaviour.Properties properties, AmpModel model) {
		super(properties, Block.box(0, 0, 2, 16, 8, 15));
		this.model = model;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, true)
				.setValue(LED_A, AmpLed.OFF).setValue(LED_B, AmpLed.OFF).setValue(MODE, AmpRear.STEREO)
				.setValue(WATERLOGGED, false));
	}

	/**
	 * Which amplifier this block is.
	 *
	 * @return its model
	 */
	public AmpModel model() {
		return model;
	}

	/**
	 * The state that shows {@code settings}: lit when on, the rear of its mode, dark LEDs when off. Once on, the cables
	 * light the LEDs.
	 *
	 * @param state the current state
	 * @param settings the settings
	 * @return the state to show
	 */
	public static BlockState showing(BlockState state, AmpSettings settings) {
		BlockState shown = state.setValue(POWERED, settings.on()).setValue(MODE, AmpRear.of(settings.mode()));
		return settings.on() ? shown : shown.setValue(LED_A, AmpLed.OFF).setValue(LED_B, AmpLed.OFF);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED, LED_A, LED_B, MODE, WATERLOGGED);
	}

	/** An amplifier placed from an item shows the settings the item keeps. */
	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		AmpSettings settings = context.getItemInHand().getOrDefault(ModDataComponents.AMP_SETTINGS, AmpSettings.DEFAULT);
		return showing(placed(context), settings);
	}

	/** An empty hand unplugs the cable it clicks; anywhere else it opens the screen. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (!player.isSecondaryUseActive() && CableGesture.unplugs(player, pos, hitResult.getLocation())) {
			if (player instanceof ServerPlayer server) {
				CableGesture.unplug(server, pos, hitResult.getLocation());
			}
			return InteractionResult.SUCCESS;
		}
		if (level.isClientSide()) {
			ClientSide.of(level).amplifierScreens().open(pos, getName());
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

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new AmplifierBlockEntity(pos, state);
	}
}
