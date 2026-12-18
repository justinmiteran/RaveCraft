package com.ravecraft.mod.core.cable.device;

import java.util.Comparator;

/**
 * One socket of a device.
 *
 * @param pos the device
 * @param socket the socket number: 0 and 1 on a speaker; 0 = left and 1 = right output on a media player
 */
public record SocketRef(DevicePos pos, int socket) implements Comparable<SocketRef> {
	private static final Comparator<SocketRef> ORDER =
			Comparator.comparing(SocketRef::pos).thenComparingInt(SocketRef::socket);

	@Override
	public int compareTo(SocketRef other) {
		return ORDER.compare(this, other);
	}
}
