package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;

/**
 * A device a cable plugs into: a speaker, or a media player. The graph remembers it, so a chain still holds
 * while some of its chunks are unloaded.
 *
 * @param kind the kind of speaker, empty for a media player
 * @param facing where its front looks
 * @param powered whether a media player is on; always false for a speaker
 */
public record Device(Optional<SpeakerKind> kind, Facing4 facing, boolean powered) {
	/**
	 * Whether this device is a media player.
	 *
	 * @return true for a media player, false for a speaker
	 */
	public boolean isPlayer() {
		return kind.isEmpty();
	}

	/**
	 * This device, switched on or off.
	 *
	 * @param on whether it is on
	 * @return the same device in that state
	 */
	public Device withPowered(boolean on) {
		return new Device(kind, facing, on);
	}
}
