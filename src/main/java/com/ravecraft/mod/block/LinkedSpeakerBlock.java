package com.ravecraft.mod.block;

import com.ravecraft.mod.blockentity.LinkedSpeakerBlockEntity;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.StackRules;
import com.ravecraft.mod.registry.ModDataComponents;
import com.ravecraft.mod.registry.ModItems;
import com.ravecraft.mod.world.cable.CableGesture;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A top or a sub, played by the media player it is cabled to. Its grille comes off with a sneak-click and takes a
 * dye; its LED is lit while its player is on.
 */
public class LinkedSpeakerBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty LIT = BlockStateProperties.LIT;
	public static final BooleanProperty GRILLE = BooleanProperty.create("grille");
	public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

	/** Colour of an undyed grille (black), tinted over the light grey grille texture. */
	public static final int DEFAULT_COLOR = 0x57575B;

	private final SpeakerKind kind;
	private final Map<Direction, VoxelShape> shapes;

	/**
	 * A linked speaker with its grille, unlit and facing north by default.
	 *
	 * @param properties the block's properties
	 * @param kind the kind of speaker
	 * @param north its outline when it faces north
	 */
	public LinkedSpeakerBlock(BlockBehaviour.Properties properties, SpeakerKind kind, VoxelShape north) {
		super(properties);
		this.kind = kind;
		this.shapes = Shapes.rotateHorizontal(north);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false)
				.setValue(GRILLE, true).setValue(WATERLOGGED, false));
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
	 * What the block at {@code pos} offers to a speaker standing on it.
	 *
	 * @param level the level
	 * @param pos the block below the speaker
	 * @return the kind of support
	 */
	public static StackRules.Support support(LevelReader level, BlockPos pos) {
		BlockState below = level.getBlockState(pos);
		if (below.getBlock() instanceof LinkedSpeakerBlock speaker) {
			return StackRules.isSub(speaker.kind) ? StackRules.Support.SUB : StackRules.Support.TOP;
		}
		if (below.getBlock() instanceof TrussBlock || isPlate(below)) {
			return StackRules.Support.STAND;
		}
		return Block.canSupportCenter(level, pos, Direction.UP) ? StackRules.Support.GROUND : StackRules.Support.NONE;
	}

	private static boolean isPlate(BlockState state) {
		return state.getBlock() instanceof TripodBlock && TripodBlock.isPlate(state);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, LIT, GRILLE, WATERLOGGED);
	}

	@Override
	public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState()
				.setValue(FACING, context.getHorizontalDirection().getOpposite())
				.setValue(GRILLE, context.getItemInHand().getOrDefault(ModDataComponents.GRILLE, true))
				.setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).is(Fluids.WATER));
	}

	/** Middle-click keeps the grille, or its absence, and its colour. */
	@Override
	protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
		ItemStack stack = super.getCloneItemStack(level, pos, state, includeData);
		stack.set(ModDataComponents.GRILLE, state.getValue(GRILLE));
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && speaker.dyedColor() != null) {
			stack.set(DataComponents.DYED_COLOR, speaker.dyedColor());
		}
		return stack;
	}

	@Override
	protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return StackRules.accepts(kind, support(level, pos.below()));
	}

	@Override
	protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
			Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
		if (state.getValue(WATERLOGGED)) {
			ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
		}
		if (directionToNeighbour == Direction.DOWN && !state.canSurvive(level, pos)) {
			return Blocks.AIR.defaultBlockState();
		}
		return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
	}

	@Override
	protected FluidState getFluidState(BlockState state) {
		return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return shapes.get(state.getValue(FACING));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	/** An empty hand unplugs the cable it clicks; sneaking, it takes the grille off. */
	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		if (!player.isSecondaryUseActive()) {
			return unplug(player, pos, hitResult);
		}
		if (!player.getMainHandItem().isEmpty() || !state.getValue(GRILLE)) {
			return InteractionResult.PASS;
		}
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && !level.isClientSide()) {
			ItemStack grille = speaker.grille();
			speaker.setDyedColor(null);
			level.setBlock(pos, state.setValue(GRILLE, false), Block.UPDATE_ALL);
			if (!player.hasInfiniteMaterials() || !player.getInventory().contains(grille)) {
				player.getInventory().placeItemBackInInventory(grille, Prediction.SERVER_ONLY);
			}
		}
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult unplug(Player player, BlockPos pos, BlockHitResult hit) {
		if (!CableGesture.unplugs(player, pos, hit.getLocation())) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer server) {
			CableGesture.unplug(server, pos, hit.getLocation());
		}
		return InteractionResult.SUCCESS;
	}

	/** A cable in hand plugs in; a grille in hand goes back on a speaker that has none. */
	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hitResult) {
		if (stack.is(ModItems.AUDIO_CABLE)) {
			return CableGesture.use(player, stack, pos, hitResult.getLocation());
		}
		if (CableGesture.leftToOffHand(player, stack)) {
			return InteractionResult.PASS;
		}
		if (!stack.is(ModItems.SPEAKER_GRILLE) || state.getValue(GRILLE)) {
			return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
		}
		if (level.getBlockEntity(pos) instanceof LinkedSpeakerBlockEntity speaker && !level.isClientSide()) {
			DyedItemColor color = stack.get(DataComponents.DYED_COLOR);
			level.setBlock(pos, state.setValue(GRILLE, true), Block.UPDATE_ALL);
			speaker.setDyedColor(color);
			stack.consume(1, player);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new LinkedSpeakerBlockEntity(pos, state);
	}
}
