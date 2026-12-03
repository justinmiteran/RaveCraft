package com.ravecraft.mod.block;

import java.util.UUID;
import net.minecraft.network.chat.Component;

/** Opens the music screen of a speaker, on a client. */
@FunctionalInterface
public interface SpeakerScreens {
	/**
	 * Opens the screen of speaker {@code speakerId}, titled {@code title}.
	 *
	 * @param speakerId the speaker
	 * @param title the screen's title
	 */
	void open(UUID speakerId, Component title);
}
