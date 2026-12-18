package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import java.util.List;
import java.util.Map;

/** Rebuilds a saved {@link CableGraph}, leaving out what the rules now refuse. */
public final class SavedCables {
	private static final CableLimits NO_LIMITS = new CableLimits(Double.POSITIVE_INFINITY, Integer.MAX_VALUE, Segment.MAX_CLIPS);

	private SavedCables() {
	}

	/**
	 * Rebuilds a saved graph. A segment the rules refuse, or whose device is missing, is left out.
	 *
	 * @param devices the saved devices
	 * @param segments the saved cables
	 * @return the graph of the valid ones
	 */
	public static CableGraph restore(Map<DevicePos, Device> devices, List<Segment> segments) {
		return restore(devices, segments, List.of());
	}

	/**
	 * Rebuilds a saved graph with its loose cables. Anything the rules refuse, or whose device is missing, is left out.
	 *
	 * @param devices the saved devices
	 * @param segments the saved cables
	 * @param loose the saved loose cables
	 * @return the graph of the valid ones
	 */
	public static CableGraph restore(Map<DevicePos, Device> devices, List<Segment> segments, List<LooseCable> loose) {
		CableGraph graph = new CableGraph();
		for (Segment segment : segments) {
			Device a = devices.get(segment.a().pos());
			Device b = devices.get(segment.b().pos());
			if (a != null && b != null) {
				graph.connect(new CableEnd(segment.a(), a), new CableEnd(segment.b(), b), segment.color(), segment.clips(),
						NO_LIMITS);
			}
		}
		for (LooseCable cable : loose) {
			Device device = devices.get(cable.socket().pos());
			if (device != null) {
				graph.loose().leave(new CableEnd(cable.socket(), device), cable.color(), cable.clips(), NO_LIMITS);
			}
		}
		devices.forEach((pos, device) -> {
			if (device.isMixer()) {
				graph.place(pos, device);
			}
		});
		return graph;
	}
}
