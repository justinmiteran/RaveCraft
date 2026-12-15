package com.ravecraft.mod.core.cable;

import java.util.List;
import java.util.Set;

/**
 * Where the signal of a media player goes.
 *
 * @param fed the speakers it feeds, output 0 first, nearest first
 * @param fedTwice the speakers it reaches by both their sockets, which stay silent
 */
public record Flow(List<Fed> fed, Set<DevicePos> fedTwice) {
	/**
	 * Copies the inputs.
	 *
	 * @param fed the speakers it feeds
	 * @param fedTwice the speakers fed twice
	 */
	public Flow {
		fed = List.copyOf(fed);
		fedTwice = Set.copyOf(fedTwice);
	}

	/**
	 * The speakers of one output.
	 *
	 * @param socket the output
	 * @return its speakers, nearest first
	 */
	public List<DevicePos> output(int socket) {
		return fed.stream().filter(one -> one.output() == socket).map(Fed::pos).toList();
	}

	/**
	 * Every speaker fed.
	 *
	 * @return the speakers of output 0, then those of output 1
	 */
	public List<DevicePos> speakers() {
		return fed.stream().map(Fed::pos).toList();
	}
}
