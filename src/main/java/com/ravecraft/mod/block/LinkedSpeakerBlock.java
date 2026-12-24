package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.cable.device.SpeakerCells;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableDevice;
import com.ravecraft.mod.world.cable.CableGesture;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A top or a sub, played by the media player it is cabled to. Its grille comes off with a sneak-click and takes a
 * dye ({@link SpeakerGrille}), which also colours the inside of a rave speaker; its LED is lit while its player is
 * on. It stands where {@link SpeakerSupport} allows.
 */
public class LinkedSpeakerBlock extends StandingDeviceBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty GRILLE = BooleanProperty.create("grille");

	/** Colour of an undyed grille (black), tinted over the light grey grille texture. */
	public static final int DEFAULT_COLOR = 0x57575B;

	/** Colour of the undyed inside of a rave speaker without its grille: black paint, tinted over light grey boards. */
	public static final int BARE_RAVE_COLOR = 0x393735;

	private final SpeakerKind kind;
	private final int defaultColor;

	/**
	 * A linked speaker with its grille, unlit and facing north by default, whose grille is black unless dyed.
	 *
	 * @param properties the block's properties
	 * @param kind the kind of speaker
	 * @param north its outline when it faces north
	 */
	public LinkedSpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north) {
		this(properties, kind, north, DEFAULT_COLOR);
	}

	/**
	 * A linked speaker with its grille, unlit and facing north by default.
	 *
	 * @param properties the block's properties
	 * @param kind the kind of speaker
	 * @param north its outline when it faces north
	 * @param defaultColor the colour of its grille while undyed
	 */
	public LinkedSpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north,
			int defaultColor) {
		super(properties, north, device -> device.isSpeaker(kind));
		this.kind = kind;
		this.defaultColor = defaultColor;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
				.setValue(LIT, false).setValue(GRILLE, true).setValue(WATERLOGGED, false));
	}

	/**
	 * The kind of speaker, which picks its acoustic profile.
	 *
	 * @return the speaker kind
	 */
	public SpeakerKind kind() {
		return kind;
	}

	/**
	 * The colour of the speaker while it is undyed: its grille's, or its inside's on a rave speaker without one.
	 *
	 * @param state its state
	 * @return the RGB colour
	 */
	public int defaultColor(BlockState state) {
		return kind.isRave() && !state.getValue(GRILLE) ? BARE_RAVE_COLOR : defaultColor;
	}

	/**
	 * Where the speaker's sound comes from.
	 *
	 * @param pos the speaker's position, the main half's when it has two
	 * @param state its state
	 * @return the centre of its cabinet
	 */
	public Vec3 soundCentre(BlockPos pos, BlockState state) {
		return CableDevice.point(SpeakerCells.centre(kind, CableDevice.pos(pos), CableDevice.facing(state.getValue(FACING))));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, GRILLE, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return placed(context).setValue(GRILLE, context.getItemInHand().getOrDefault(ModDataComponents.GRILLE, true));
	}

	/**
	 * Where the speaker that a click on {@code pos} reaches stands: {@code pos} itself, unless the block is only part
	 * of a speaker that stands elsewhere.
	 *
	 * @param level the level
	 * @param pos the clicked block's position
	 * @return the position of the speaker's block entity
	 */
	protected BlockPos speakerPos(LevelReader level, BlockPos pos) {
		return pos;
	}

	/** Middle-click keeps the grille, or its absence, and its colour. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		BlockPos speakerPos = speakerPos(level, pos);
		if (!speakerPos.equals(pos)) {
			return level.getBlockState(speakerPos).getCloneItemStack(level, speakerPos, includeData);
		}
		ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
		stack.set(ModDataComponents.GRILLE, state.getValue(GRILLE));
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && speaker.dyedColor() != null) {
			stack.set(DataComponents.DYED_COLOR, speaker.dyedColor());
		}
		return stack;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return SpeakerSupport.holds(this, level, pos);
	}

	/** An empty hand unplugs the cable it clicks; sneaking, it takes the grille off. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		BlockPos speakerPos = speakerPos(level, pos);
		if (!speakerPos.equals(pos)) {
			return level.getBlockState(speakerPos).useWithoutItem(level, player, hitResult.withPosition(speakerPos));
		}
		return player.isSecondaryUseActive() ? SpeakerGrille.takeOff(state, level, pos, player)
				: CableGesture.unplugClick(player, pos, hitResult.getLocation());
	}

	/** A cable in hand plugs in; a grille in hand goes back on a speaker that has none. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		BlockPos speakerPos = speakerPos(level, pos);
		return speakerPos.equals(pos) ? useOwnItemOn(stack, state, level, player, hand, hitResult)
				: level.getBlockState(speakerPos).useItemOn(stack, level, player, hand, hitResult.withPosition(speakerPos));
	}

	/** A click with {@code stack} on this speaker's own block, the one {@code hitResult} names. */
	private InteractionResult useOwnItemOn(ItemStack stack, BlockState state, Level level, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		BlockPos pos = hitResult.getBlockPos();
		Optional<InteractionResult> cable = CableGesture.itemOn(player, stack, pos, hitResult.getLocation());
		if (cable.isPresent()) {
			return cable.get();
		}
		if (!stack.is(ModItems.SPEAKER_GRILLE) || state.getValue(GRILLE)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
		}
		return SpeakerGrille.putOn(stack, state, level, pos, player);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LinkedSpeakerBlockEntity(pos, state);
	}
}
