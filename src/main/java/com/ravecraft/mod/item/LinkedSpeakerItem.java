package com.ravecraft.mod.item;

import com.ravecraft.mod.block.ColumnPlacement;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.SpeakerSupport;
import com.ravecraft.mod.block.WideSpeakerBlock;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.StackRules;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

/** A linked speaker as an item; says why when it cannot stand where it is placed. */
public class LinkedSpeakerItem extends BlockItem {
	/**
	 * The item that places {@code block}.
	 *
	 * @param block the block placed
	 * @param properties the item's properties
	 */
	public LinkedSpeakerItem(Block block, Properties properties) {
		super(block, properties);
	}

	/**
	 * The kind of speaker this item places, read from its block.
	 *
	 * @return the speaker kind
	 */
	public SpeakerKind kind() {
		return getBlock() instanceof LinkedSpeakerBlock block ? block.kind() : SpeakerKind.RUBBER_TOP;
	}

	/**
	 * Where the main half of a wide speaker goes: where it is aimed when its filler has room on the player's right, one
	 * block to the left when only the left is free. This runs more than once a click, so it changes nothing.
	 */
	@Override
	public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
		BlockPos aimed = context.getClickedPos();
		Direction right = context.getHorizontalDirection().getClockWise();
		if (!kind().isWide() || isFree(context, aimed) && isFree(context, aimed.relative(right))) {
			return context;
		}
		BlockPos left = aimed.relative(right.getOpposite());
		return isFree(context, aimed) && isFree(context, left)
				? BlockPlaceContext.at(context, left, context.getClickedFace()) : null;
	}

	private static boolean isFree(BlockPlaceContext context, BlockPos cell) {
		Level level = context.getLevel();
		return level.isInsideBuildHeight(cell) && level.getWorldBorder().isWithinBounds(cell)
				&& level.mayInteract(context.getPlayer(), cell) && level.getBlockState(cell).canBeReplaced(context);
	}

	/** Refused too when someone stands where the filler of a wide speaker goes; the game only checks the main half. */
	@Override
	protected boolean canPlace(BlockPlaceContext context, BlockState state) {
		return super.canPlace(context, state) && (!kind().isWide() || context.getLevel().isUnobstructed(state,
				WideSpeakerBlock.otherHalf(state, context.getClickedPos()),
				CollisionContext.placementContext(context.getPlayer())));
	}

	@Override
	public InteractionResult place(BlockPlaceContext context) {
		InteractionResult result = super.place(context);
		if (result == InteractionResult.FAIL && context.getPlayer() instanceof ServerPlayer player) {
			refusal(context).ifPresent(key -> player.sendOverlayMessage(Component.translatable(key)));
		}
		return result;
	}

	/** Why this speaker may not go where {@code context} places it, as a message key. */
	private Optional<String> refusal(BlockPlaceContext context) {
		if (kind().isRave()) {
			return fits(context) ? Optional.empty() : Optional.of("message.ravecraft.rave_place");
		}
		if (kind() == SpeakerKind.LINE_ARRAY) {
			return ColumnPlacement.refusal(context.getLevel(), context.getClickedPos());
		}
		if (!refused(SpeakerSupport.at(context.getLevel(), context.getClickedPos().below()))) {
			return Optional.empty();
		}
		return Optional.of(StackRules.groundOnly(kind()) ? "message.ravecraft.ground_only" : "message.ravecraft.sub_place");
	}

	/** Whether this speaker could go where {@code context} aims, were it not for a cable clip, which has its own message. */
	private boolean fits(BlockPlaceContext context) {
		BlockPlaceContext placed = context.canPlace() ? updatePlacementContext(context) : null;
		return placed != null && getPlacementState(placed) != null;
	}

	/** Whether this speaker has a floor there, but one it may not stand on. */
	private boolean refused(StackRules.Support support) {
		return support != StackRules.Support.NONE && !StackRules.accepts(kind(), support);
	}
}
