package com.ravecraft.mod.core.speaker;

/**
 * Immutable settings of a speaker: power state, output volume and channel layout.
 * The volume is always clamped into [{@link #MIN_VOLUME}, {@link #MAX_VOLUME}].
 *
 * @param powered whether it is switched on
 * @param volume the output volume
 * @param layout the channels of its stream
 */
public record SpeakerSettings(boolean powered, int volume, ChannelLayout layout) {
	public static final int MIN_VOLUME = 0;
	public static final int MAX_VOLUME = 100;
	public static final int DEFAULT_VOLUME = 70;
	public static final SpeakerSettings DEFAULT = new SpeakerSettings(false, DEFAULT_VOLUME);

	/** Clamps the volume to its range. */
	public SpeakerSettings {
		volume = Math.clamp(volume, MIN_VOLUME, MAX_VOLUME);
	}

	/**
	 * Settings with the mono layout.
	 *
	 * @param powered whether it is switched on
	 * @param volume the output volume
	 */
	public SpeakerSettings(boolean powered, int volume) {
		this(powered, volume, ChannelLayout.MONO);
	}

	/** Returns the same settings with the power state flipped and the volume unchanged. */
	public SpeakerSettings togglePower() {
		return new SpeakerSettings(!powered, volume, layout);
	}

	/** Returns the same settings with the volume replaced (clamped) and the power state unchanged. */
	public SpeakerSettings withVolume(int volume) {
		return new SpeakerSettings(powered, volume, layout);
	}

	/** Returns the same settings with the layout replaced. */
	public SpeakerSettings withLayout(ChannelLayout layout) {
		return new SpeakerSettings(powered, volume, layout);
	}
}
