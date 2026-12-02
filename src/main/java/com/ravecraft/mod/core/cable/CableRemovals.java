package com.ravecraft.mod.core.cable;

import java.util.ArrayList;
import java.util.List;

/** Takes a device out of a cable graph, leaving its cables hanging where they can. */
final class CableRemovals {
	private CableRemovals() {
	}

	/**
	 * Removes a device. Each cable between two sockets that has clips becomes a loose cable on its other socket,
	 * hanging from the clip nearest the device; one without clips drops. A loose cable plugged into the device drops.
	 *
	 * @param graph the graph
	 * @param pos the device
	 * @return the loose cables left and the items that fall
	 */
	static Removal remove(CableGraph graph, DevicePos pos) {
		List<LooseCable> left = new ArrayList<>();
		List<CableDrop> drops = new ArrayList<>();
		for (Segment segment : graph.segments(pos)) {
			SocketRef near = segment.a().pos().equals(pos) ? segment.a() : segment.b();
			SocketRef far = segment.other(near);
			graph.store().unplugSegment(segment);
			if (segment.clips().isEmpty()) {
				drops.add(new CableDrop(segment.color(), CableUnits.of(segment)));
			} else {
				LooseCable cable = new LooseCable(far, segment.color(), segment.clipsFrom(far));
				graph.store().plugLoose(cable);
				left.add(cable);
			}
			graph.store().forgetAlone(far.pos());
		}
		for (int socket = 0; socket < 2; socket++) {
			graph.loose().at(new SocketRef(pos, socket)).ifPresent(cable -> {
				graph.store().unplugLoose(cable);
				drops.add(new CableDrop(cable.color(), CableUnits.of(cable)));
			});
		}
		graph.store().forgetAlone(pos);
		return new Removal(left, drops);
	}
}
