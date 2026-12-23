package com.ravecraft.mod.core.cable.device;

import com.ravecraft.mod.core.amp.AmpModel;
import com.ravecraft.mod.core.amp.AmpSettings;
import com.ravecraft.mod.core.amp.AmpTrips;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import com.ravecraft.mod.core.speaker.ColumnRules;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Optional;

/**
 * A device a cable plugs into: a media player, an amplifier, a mixer, a system processor, a line splitter or a speaker. The graph remembers it, so a chain still holds while
 * some of its chunks are unloaded. Each kind of device gives its {@link SocketPlan}.
 */
public sealed interface Device permits Device.MediaPlayer, Device.Amplifier, Device.Mixer, Device.Speaker,
		Device.Processor, Device.Splitter {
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
	 * A system processor.
	 *
	 * @param facing where its front looks
	 * @param settings what is set on it
	 * @return the device
	 */
	static Device processor(Facing4 facing, ProcessorSettings settings) {
		return new Processor(facing, settings);
	}

	/**
	 * A line splitter.
	 *
	 * @param facing where its front looks
	 * @return the device
	 */
	static Device splitter(Facing4 facing) {
		return new Splitter(facing);
	}

	/**
	 * A speaker.
	 *
	 * @param model its kind
	 * @param facing where its front looks
	 * @return the device
	 */
	static Device speaker(SpeakerKind model, Facing4 facing) {
		return speaker(model, facing, ColumnRules.GROUND);
	}

	/**
	 * A speaker at a place in its column.
	 *
	 * @param model its kind
	 * @param facing where its front looks
	 * @param place 0 on the ground, 1 to {@link ColumnRules#MAX_BLOCKS} hanging; clamped to that range
	 * @return the device
	 */
	static Device speaker(SpeakerKind model, Facing4 facing, int place) {
		return new Speaker(model, facing, place);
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
	 * @return true for a media player or an amplifier that is on, always true for a mixer, a processor or a splitter, always false for a speaker
	 */
	boolean powered();

	/**
	 * What each socket of this device does.
	 *
	 * @return its socket plan
	 */
	SocketPlan plan();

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
	 * Whether this device is a mixer block.
	 *
	 * @return true for a mixer
	 */
	default boolean isMixer() {
		return this instanceof Mixer;
	}

	/**
	 * Whether this device is a mixer block of a model.
	 *
	 * @param model the model
	 * @return true for a mixer of that model
	 */
	default boolean isMixer(MixerModel model) {
		return this instanceof Mixer mixer && mixer.model() == model;
	}

	/**
	 * Whether this device is an amplifier of a model.
	 *
	 * @param model the model
	 * @return true for an amplifier of that model
	 */
	default boolean isAmplifier(AmpModel model) {
		return this instanceof Amplifier amp && amp.model() == model;
	}

	/**
	 * Whether this device is a speaker of a kind.
	 *
	 * @param model the kind of speaker
	 * @return true for a speaker of that kind
	 */
	default boolean isSpeaker(SpeakerKind model) {
		return kind().equals(Optional.of(model));
	}

	/**
	 * A media player: socket 0 is its left output, socket 1 its right output.
	 *
	 * @param facing where its front looks
	 * @param powered whether it is on
	 */
	record MediaPlayer(Facing4 facing, boolean powered) implements Device {
		@Override
		public SocketPlan plan() {
			return SocketPlan.PLAYER;
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public Device withPowered(boolean on) {
			return new MediaPlayer(facing, on);
		}
	}

	/**
	 * An amplifier with {@code n} channels: sockets 0 to {@code n - 1} are its inputs A, B…, the next {@code n} its outputs
	 * in the same order (0-1 in, 2-3 out with two channels; 0-3 in, 4-7 out on the festival amplifier).
	 *
	 * @param model its model
	 * @param facing where its front looks
	 * @param settings what is set on it
	 * @param trips the channels that tripped their protection
	 */
	record Amplifier(AmpModel model, Facing4 facing, AmpSettings settings, AmpTrips trips) implements Device {
		@Override
		public SocketPlan plan() {
			return SocketPlan.amplifier(model.channels());
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return settings.on();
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
		public SocketPlan plan() {
			return model.plan();
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return true;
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
	 * A system processor: sockets 0 and 1 are its inputs A and B, sockets 2 to 5 its outputs 1 to 4. It has no switch and
	 * is always on.
	 *
	 * @param facing where its front looks
	 * @param settings what is set on it
	 */
	record Processor(Facing4 facing, ProcessorSettings settings) implements Device {
		@Override
		public SocketPlan plan() {
			return SocketPlan.PROCESSOR;
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return true;
		}

		@Override
		public Device withPowered(boolean on) {
			return this;
		}
	}

	/**
	 * A passive line splitter: socket 0 is its input, sockets 1 to 4 copies of it. It has no switch and is always on.
	 *
	 * @param facing where its front looks
	 */
	record Splitter(Facing4 facing) implements Device {
		@Override
		public SocketPlan plan() {
			return SocketPlan.SPLITTER;
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.empty();
		}

		@Override
		public boolean powered() {
			return true;
		}

		@Override
		public Device withPowered(boolean on) {
			return this;
		}
	}

	/**
	 * A speaker: what comes in through one socket goes out through the other.
	 *
	 * @param model its kind
	 * @param facing where its front looks
	 * @param place its place in a line array column, 0 for any other speaker
	 */
	record Speaker(SpeakerKind model, Facing4 facing, int place) implements Device {
		/**
		 * Keeps the place within the column.
		 *
		 * @param model its kind
		 * @param facing where its front looks
		 * @param place its place in the column
		 */
		public Speaker {
			place = Math.clamp(place, ColumnRules.GROUND, ColumnRules.MAX_BLOCKS);
		}

		@Override
		public SocketPlan plan() {
			return SocketPlan.SPEAKER;
		}

		@Override
		public Optional<SpeakerKind> kind() {
			return Optional.of(model);
		}

		@Override
		public boolean powered() {
			return false;
		}

		@Override
		public Device withPowered(boolean on) {
			return this;
		}
	}
}
