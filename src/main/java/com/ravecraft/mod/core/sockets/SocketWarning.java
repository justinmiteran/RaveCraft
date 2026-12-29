package com.ravecraft.mod.core.sockets;

import java.util.Locale;

/** Why something plugged into a socket does not work; the declaration order is the display order. */
public enum SocketWarning {
	/** A cable on amp input B while the mode uses input A only. */
	IGNORED_INPUT,
	/** A cable on amp output B in bridged mode. */
	CUT_OUTPUT,
	/** A cable on an output of an amp that is off. */
	AMP_OFF,
	/** A cable on an amp output whose gain is off. */
	CHANNEL_OFF,
	/** A cable on a muted processor output, or a speaker behind one. */
	OUTPUT_MUTED,
	/** An active speaker behind an amp. */
	ACTIVE_ON_AMP,
	/** A passive speaker straight on the player. */
	PASSIVE_ON_PLAYER,
	/** A speaker that gets the sound through two paths. */
	FED_TWICE,
	/** A stereo player whose other side is plugged but not this one. */
	SIDE_MISSING,
	/** An amp output asked for more power than it can deliver: the sound clips. */
	OVERLOAD,
	/** An amp output whose protection tripped: it is silent. */
	PROTECTED,
	/** The signal comes back into a mixer table it already crossed, so the whole chain is silent. */
	LOOP;

	/**
	 * The name used in translation keys.
	 *
	 * @return the lowercase name
	 */
	public String id() {
		return name().toLowerCase(Locale.ROOT);
	}
}
