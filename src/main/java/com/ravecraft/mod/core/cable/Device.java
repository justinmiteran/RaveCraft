package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;

/**
 * A device a cable plugs into: a media player, an amplifier, a mixer or a speaker. The graph remembers it, so a chain still holds while
 * some of its chunks are unloaded. Each kind of device says how many sockets it has.
 */
public sealed interface Device permits Device.MediaPlayer, Device.Amplifier, Device.Mixer, Device.Speaker {
	/** The sockets of a media player (left and right outputs) and of a speaker (two linked sockets). */
	int TWO_SOCKETS = 2;
	/** The sockets of an amplifier: inputs A and B, then outputs A and B. */
	int FOUR_SOCKETS = 4;
	/** The most sockets any device has: those of a digital mixer block. */
	int MAX_SOCKETS = 9;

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
	 * An amplifier.
	 *
	 * @param model its model
	 * @param facing where its front looks
	 * @param settings what is set on it
	 * @return the device
	 */
	static Device amplifier(AmpModel model, Facing4 facing, AmpSettings settings) {
		return new Amplifier(model, facing, settings, AmpTrips.NONE);
	}

	/**
	 * An amplifier, with some channels tripped.
	 *
	 * @param model its model
	 * @param facing where its front looks
	 * @param settings what is set on it
	 * @param trips the channels that tripped their protection
	 * @return the device
	 */
	static Device amplifier(AmpModel model, Facing4 facing, AmpSettings settings, AmpTrips trips) {
		return new Amplifier(model, facing, settings, trips);
	}

	/**
	 * A mixer block.
	 *
	 * @param model its model
	 * @param facing where its front looks
	 * @return the device
	 */
	static Device mixer(MixerModel model, Facing4 facing) {
		return new Mixer(model, facing);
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
	 * @return it, empty for anything but a speaker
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
	 * @return true for a media player or an amplifier that is on, always true for a mixer, always false for a speaker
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
	 * Whether this device is an amplifier.
	 *
	 * @return true for an amplifier
	 */
	default boolean isAmplifier() {
		return this instanceof Amplifier;
	}

	/**
	 * Whether this device is a mixer block.
	 *
	 * @return true for a mixer
	 */
	default boolean isMixer() {
		return this instanceof Mixer;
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
	 * An amplifier: sockets 0 and 1 are its inputs A and B, sockets 2 and 3 its outputs A and B.
	 *
	 * @param model its model
	 * @param facing where its front looks
	 * @param settings what is set on it
	 * @param trips the channels that tripped their protection
	 */
	record Amplifier(AmpModel model, Facing4 facing, AmpSettings settings, AmpTrips trips) implements Device {
		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return settings.on();
		}

		@Override
		public int sockets() {
			return FOUR_SOCKETS;
		}

		@Override
		public Device withPowered(boolean on) {
			return new Amplifier(model, facing, settings.withOn(on), trips);
		}
	}

	/**
	 * A mixer block, one module of a table: its sockets are numbered by {@link MixerModel}. It has no switch and is always on.
	 *
	 * @param model its model
	 * @param facing where its front looks
	 */
	record Mixer(MixerModel model, Facing4 facing) implements Device {
		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return true;
		}

		@Override
		public int sockets() {
			return model.sockets();
		}

		@Override
		public Device withPowered(boolean on) {
			return this;
		}

		/**
		 * Whether a device beside this block fuses with it into one table: a mixer of the same model facing the same way.
		 *
		 * @param other the device, or null for none
		 * @return true when they fuse
		 */
		public boolean joins(Device other) {
			return other instanceof Mixer mixer && mixer.model == model && mixer.facing == facing;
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
