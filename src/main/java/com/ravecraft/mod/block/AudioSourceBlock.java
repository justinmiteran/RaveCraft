package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A block with its own queue: a standalone speaker or the media player. Facing, power and waterlogging, the dyed
 * fabric, the screen and the block entity are shared; each block gives its shapes. Waterproof, so it can sit in water.
 */
public abstract class AudioSourceBlock extends StandingSpeakerBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	/**
	 * Whether the source plays in stereo, for a block that shows its layout: it adds this property to its state and
	 * the layout keeps it up to date.
	 */
	public static final BooleanProperty STEREO = BooleanProperty.create("stereo");

	/**
	 * A source, unpowered and facing north by default, outlined by {@code north} when it faces north.
	 *
	 * @param properties the block's properties
	 * @param north its outline facing north
	 */
	protected AudioSourceBlock(BlockBehaviour.Properties properties, VoxelShape north) {
		super(properties, north);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(WATERLOGGED, false));
	}

	/**
	 * {@code state} showing {@code layout}, if its block shows the layout.
	 *
	 * @param state a block state
	 * @param layout the layout it plays in
	 * @return the state, stereo or not
	 */
	public static BlockState showingLayout(BlockState state, ChannelLayout layout) {
		return state.hasProperty(STEREO) ? state.setValue(STEREO, layout == ChannelLayout.STEREO) : state;
	}

	/**
	 * Whether {@code state} shows a stereo layout.
	 *
	 * @param state a block state
	 * @return true for a source showing stereo
	 */
	public static boolean showsStereo(BlockState state) {
		return state.hasProperty(STEREO) && state.getValue(STEREO);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		SpeakerData data = context.getItemInHand().get(ModDataComponents.SPEAKER);
		if (data == null) {
			return placed(context).setValue(POWERED, false);
		}
		return showingLayout(placed(context).setValue(POWERED, data.settings().powered()), data.settings().layout());
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
		super.setPlacedBy(level, pos, state, by, stack);
		SpeakerPlacement.placed(level, pos, by);
	}

	/** Middle-click keeps the fabric colour, like picking a coloured block; ctrl adds the full data on top. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
		if (level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker && speaker.dyedColor() != null) {
			stack.set(DataComponents.DYED_COLOR, speaker.dyedColor());
		}
		return stack;
	}

	/** Stands on a sturdy floor only, like a lantern: it cannot float and drops when its support is broken. */
	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return Block.canSupportCenter(level, pos.below(), Direction.UP);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		SpeakerPlacement.clicked(level, pos, player, getName());
		return InteractionResult.SUCCESS;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SpeakerBlockEntity(pos, state);
	}
}
