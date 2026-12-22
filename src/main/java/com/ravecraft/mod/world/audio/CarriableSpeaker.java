package com.ravecraft.mod.world.audio;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import net.minecraft.world.item.ItemStack;

/** The item of a speaker that plays while carried or dropped. */
public interface CarriableSpeaker {
	/**
	 * The kind of speaker this item places, read from its block.
	 *
	 * @return the speaker kind
	 */
	SpeakerKind kind();

	/**
	 * The kind of the speaker in {@code stack}; a portable one if the stack is somehow not a speaker.
	 *
	 * @param stack the speaker item
	 * @return the speaker kind
	 */
	static SpeakerKind kindOf(ItemStack stack) {
		return stack.getItem() instanceof CarriableSpeaker item ? item.kind() : SpeakerKind.PORTABLE;
	}
}
