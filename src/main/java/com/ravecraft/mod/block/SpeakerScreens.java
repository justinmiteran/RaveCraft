package com.ravecraft.mod.block;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/** Opens the music screen of a speaker, on a client. */
@FunctionalInterface
public interface SpeakerScreens {
	/**
	 * Opens the screen of speaker {@code speakerId}, titled {@code title}.
	 *
	 * @param speakerId the speaker
	 * @param title the screen's title
	 * @param placed the placed media player it was opened from, which gets a sockets button; null otherwise
	 */
	void open(UUID speakerId, Component title, @Nullable BlockPos placed);
}
