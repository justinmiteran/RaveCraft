package com.ravecraft.mod.core.cable.device;

import java.util.Comparator;

/** The block a device stands on. Positions are ordered from the bottom up, then by z, then by x. */
public record DevicePos(int x, int y, int z) implements Comparable<DevicePos> {
	private static final Comparator<DevicePos> ORDER =
			Comparator.comparingInt(DevicePos::y).thenComparingInt(DevicePos::z).thenComparingInt(DevicePos::x);

	@Override
	public int compareTo(DevicePos other) {
		return ORDER.compare(this, other);
	}
}
