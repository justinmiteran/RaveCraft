package com.ravecraft.mod.core.cable;

import java.util.Comparator;

/**
 * One socket of a device.
 *
 * @param pos the device
 * @param socket 0 for the socket on the device's own left, 1 for the other
 */
public record SocketRef(DevicePos pos, int socket) implements Comparable<SocketRef> {
	private static final Comparator<SocketRef> ORDER =
			Comparator.comparing(SocketRef::pos).thenComparingInt(SocketRef::socket);

	/**
	 * The other socket of the same device.
	 *
	 * @return that socket
	 */
	public SocketRef opposite() {
		return new SocketRef(pos, 1 - socket);
	}

	@Override
	public int compareTo(SocketRef other) {
		return ORDER.compare(this, other);
	}
}
