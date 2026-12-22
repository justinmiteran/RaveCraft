package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.speaker.ChannelLayout;
import com.ravecraft.mod.core.speaker.OutputChannel;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.List;

/**
 * One way the signal of a media player reaches a speaker: the player's output it leaves by, and the mixer tables it
 * crosses on the way, in order.
 *
 * @param output the player's output socket
 * @param hops the crossings, empty when no table stands between them
 */
public record MixPath(int output, List<Hop> hops) {
	/** Copies the hops. */
	public MixPath {
		hops = List.copyOf(hops);
	}

	/**
	 * This path, starting from the channel the player plays on its output.
	 *
	 * @param layout how the player lays out its channels
	 * @param kind the speaker the path ends on
	 * @return the routed path
	 */
	public RoutedPath route(ChannelLayout layout, SpeakerKind kind) {
		return new RoutedPath(OutputChannel.of(layout, output, kind), hops);
	}
}
