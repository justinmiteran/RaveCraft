package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.SpeakerBlockEntity;
import com.ravecraft.mod.component.SpeakerData;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModDataComponents;
import java.util.Optional;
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
 * A speaker block of any kind, or the media player: facing, power and waterlogging, the dyed fabric, the screen and the block entity are
 * shared; each kind gives its acoustic kind and its shapes. Waterproof, so it can sit in water.
 */
public abstract class SpeakerBlock extends StandingSpeakerBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

	/** Fabric colour of an undyed speaker (charcoal black), also the item model's default tint. */
	public static final int DEFAULT_COLOR = 0x3C3C44;

	private final @Nullable SpeakerKind kind;

	/**
	 * A speaker of {@code kind} (none: it only plays through others), unpowered and facing north by default, outlined
	 * by {@code north} when it faces north.
	 */
	protected SpeakerBlock(BlockBehaviour.Properties properties, Optional<SpeakerKind> kind, VoxelShape north) {
		super(properties, north);
		this.kind = kind.orElse(null);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWERED, false).setValue(WATERLOGGED, false));
	}

	/**
	 * The kind of speaker, which picks its acoustic profile.
	 *
	 * @return the speaker kind, empty for a media player
	 */
	public Optional<SpeakerKind> kind() {
		return Optional.ofNullable(kind);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWERED, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		SpeakerData data = context.getItemInHand().get(ModDataComponents.SPEAKER);
		boolean powered = data != null && data.settings().powered();
		return placed(context).setValue(POWERED, powered);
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
