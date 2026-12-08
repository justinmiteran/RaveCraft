package com.ravecraft.mod.core.speaker;

import java.util.Optional;

/** How many audio channels a stream carries. */
public enum ChannelLayout {
	/** One channel. The bitrate must equal {@code StreamFormat.BITRATE}. */
	MONO("mono", 1, 64_000),
	/** Left and right channels. */
	STEREO("stereo", 2, 96_000);

	private final String id;
	private final int channels;
	private final int bitrate;

	ChannelLayout(String id, int channels, int bitrate) {
		this.id = id;
		this.channels = channels;
		this.bitrate = bitrate;
	}

	/**
	 * The channels per frame.
	 *
	 * @return the channel count
	 */
	public int channels() {
		return channels;
	}

	/**
	 * The Opus bitrate for this layout.
	 *
	 * @return bits per second
	 */
	public int bitrate() {
		return bitrate;
	}

	/**
	 * The short name used in the settings file and in translation keys.
	 *
	 * @return the short name
	 */
	public String id() {
		return id;
	}

	/**
	 * The layout a click on the layout button switches to.
	 *
	 * @return the next layout, wrapping round
	 */
	public ChannelLayout next() {
		return values()[(ordinal() + 1) % values().length];
	}

	/**
	 * Finds a layout by its short name.
	 *
	 * @param id the short name
	 * @return the layout, or {@link #MONO} when the name is unknown
	 */
	public static ChannelLayout byId(String id) {
		for (ChannelLayout layout : values()) {
			if (layout.id.equals(id)) {
				return layout;
			}
		}
		return MONO;
	}

	/**
	 * Finds the layout with a given channel count.
	 *
	 * @param n the channel count
	 * @return the layout, or empty when none has that many channels
	 */
	public static Optional<ChannelLayout> byChannels(int n) {
		for (ChannelLayout layout : values()) {
			if (layout.channels == n) {
				return Optional.of(layout);
			}
		}
		return Optional.empty();
	}
}
