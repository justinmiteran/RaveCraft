package com.ravecraft.mod.core.cable;

import com.ravecraft.mod.core.speaker.OutputChannel;
import java.util.List;

/**
 * A {@link MixPath} as a client renders it: the channel of the stream it starts from, and the tables it crosses.
 *
 * @param start the channel
 * @param hops the crossings, in order
 */
public record RoutedPath(OutputChannel start, List<Hop> hops) {
	/** Copies the hops. */
	public RoutedPath {
		hops = List.copyOf(hops);
	}
}
