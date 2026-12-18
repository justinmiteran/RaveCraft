package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;

/** Fills a {@link CableGraph} by hand, past its rules, for the tests of other packages: its store stays hidden. */
public final class GraphFixture {
	private final CableStore store;

	/**
	 * A fixture over the store of {@code graph}.
	 *
	 * @param graph the graph to fill
	 */
	public GraphFixture(CableGraph graph) {
		store = graph.store();
	}

	/**
	 * Puts a device at a block.
	 *
	 * @param pos the block
	 * @param device the device
	 */
	public void putDevice(DevicePos pos, Device device) {
		store.putDevice(pos, device);
	}

	/**
	 * Plugs a cable, with no check.
	 *
	 * @param segment the cable
	 */
	public void plugSegment(Segment segment) {
		store.plugSegment(segment);
	}

	/**
	 * The device at a block.
	 *
	 * @param pos the block
	 * @return the device, or null
	 */
	public Device device(DevicePos pos) {
		return store.device(pos);
	}
}
