package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.Locale;

/** What sits at the far end of a cable, as the sockets popup draws it. */
public enum PeerKind {
	PLAYER, AMP, MIXER, PROCESSOR, TOP, SUB, HOME, SPLITTER;

	/** The end of the name of every sub. */
	private static final String SUB_SUFFIX = "_SUB";

	/**
	 * The kind of a device.
	 *
	 * @param device the device
	 * @return its kind
	 */
	public static PeerKind of(Device device) {
		return switch (device) {
			case Device.MediaPlayer _ -> PLAYER;
			case Device.Amplifier _ -> AMP;
			case Device.Mixer _ -> MIXER;
			case Device.Processor _ -> PROCESSOR;
			case Device.Splitter _ -> SPLITTER;
			case Device.Speaker speaker -> of(speaker.model());
		};
	}

	/** Subs first, whatever their range; then passive tops; every other speaker is active. */
	private static PeerKind of(SpeakerKind kind) {
		if (kind.name().endsWith(SUB_SUFFIX)) {
			return SUB;
		}
		return kind.passive() ? TOP : HOME;
	}

	/**
	 * The name used in sprite and translation keys.
	 *
	 * @return the lowercase name
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
