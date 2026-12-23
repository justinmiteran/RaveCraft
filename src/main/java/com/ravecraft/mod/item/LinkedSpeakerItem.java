package com.ravecraft.mod.item;

import com.ravecraft.mod.block.LineModuleBlock;
import com.ravecraft.mod.block.LinkedSpeakerBlock;
import com.ravecraft.mod.block.ModulePlacement;
import com.ravecraft.mod.block.SpeakerSupport;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import com.ravecraft.mod.core.speaker.StackRules;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

/** A linked speaker or a line array module as an item; says why when it cannot stand where it is placed. */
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
		if (getBlock() instanceof LineModuleBlock) {
			return SpeakerKind.LINE_ARRAY;
		}
		return getBlock() instanceof LinkedSpeakerBlock block ? block.kind() : SpeakerKind.RUBBER_TOP;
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
		if (kind() == SpeakerKind.LINE_ARRAY) {
			return ModulePlacement.refusal(context.getLevel(), context.getClickedPos());
		}
		if (!refused(SpeakerSupport.at(context.getLevel(), context.getClickedPos().below()))) {
			return Optional.empty();
		}
		return Optional.of(StackRules.groundOnly(kind()) ? "message.ravecraft.ground_only" : "message.ravecraft.sub_place");
	}

	/** Whether this speaker has a floor there, but one it may not stand on. */
	private boolean refused(StackRules.Support support) {
		return support != StackRules.Support.NONE && !StackRules.accepts(kind(), support);
	}
}
