package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;

/**
 * A device a cable plugs into: a media player or a speaker. The graph remembers it, so a chain still holds while
 * some of its chunks are unloaded. Each kind of device says how many sockets it has.
 */
public sealed interface Device permits Device.MediaPlayer, Device.Speaker {
	/** The sockets of a media player (left and right outputs) and of a speaker (two linked sockets). */
	int TWO_SOCKETS = 2;

	/**
	 * A media player.
	 *
	 * @param facing where its front looks
	 * @param powered whether it is on
	 * @return the device
	 */
	static Device player(Facing4 facing, boolean powered) {
		return new MediaPlayer(facing, powered);
	}

	/**
	 * A speaker.
	 *
	 * @param model its kind
	 * @param facing where its front looks
	 * @return the device
	 */
	static Device speaker(SpeakerKind model, Facing4 facing) {
		return new Speaker(model, facing);
	}

	/**
	 * The kind of speaker.
	 *
	 * @return it, empty for a media player
	 */
	Optional<SpeakerKind> kind();

	/**
	 * Where the front of this device looks.
	 *
	 * @return the facing
	 */
	Facing4 facing();

	/**
	 * Whether this device is on.
	 *
	 * @return true for a media player that is on; always false for a speaker
	 */
	boolean powered();

	/**
	 * How many sockets this device has, numbered from 0.
	 *
	 * @return the count
	 */
	int sockets();

	/**
	 * This device, switched on or off.
	 *
	 * @param on whether it is on
	 * @return the same device in that state; a speaker is returned as is
	 */
	Device withPowered(boolean on);

	/**
	 * Whether this device is a media player.
	 *
	 * @return true for a media player
	 */
	default boolean isPlayer() {
		return this instanceof MediaPlayer;
	}

	/**
	 * A media player: socket 0 is its left output, socket 1 its right output.
	 *
	 * @param facing where its front looks
	 * @param powered whether it is on
	 */
	record MediaPlayer(Facing4 facing, boolean powered) implements Device {
		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public int sockets() {
			return TWO_SOCKETS;
		}

		@Override
		public Device withPowered(boolean on) {
			return new MediaPlayer(facing, on);
		}
	}

	/**
	 * A speaker: what comes in through one socket goes out through the other.
	 *
	 * @param model its kind
	 * @param facing where its front looks
	 */
	record Speaker(SpeakerKind model, Facing4 facing) implements Device {
		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.of(model);
		}

		@Override
		public boolean powered() {
			return false;
		}

		@Override
		public int sockets() {
			return TWO_SOCKETS;
		}

		@Override
		public Device withPowered(boolean on) {
			return this;
		}
	}
}
