package com.ravecraft.mod.core.cable.signal;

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

	/**
	 * This path with its hops {@linkplain Hop#bare() bare}: two equal ones sound the same.
	 *
	 * @return the path, without the tables it does not need
	 */
	public RoutedPath bare() {
		return new RoutedPath(start, hops.stream().map(Hop::bare).toList());
	}
}
