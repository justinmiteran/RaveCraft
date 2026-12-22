package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.blockentity.CableView;
import com.ravecraft.mod.core.acoustics.Vec;
import com.ravecraft.mod.core.cable.clip.LooseCable;
import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketSpots;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

/** The cables of a device as clients see them: where each one runs, its colour, its clips and who draws it. */
public final class CableViews {
	private CableViews() {
	}

	/**
	 * The cables of a device, as clients see them.
	 *
	 * @param graph the cables of its level
	 * @param pos the device
	 * @return its cables, socket 0 first
	 */
	public static List<CableView> at(CableGraph graph, BlockPos pos) {
		DevicePos device = CableDevice.pos(pos);
		List<CableView> views = new ArrayList<>();
		int sockets = graph.device(device).map(found -> found.plan().size()).orElse(0);
		for (int socket = 0; socket < sockets; socket++) {
			SocketRef near = new SocketRef(device, socket);
			graph.at(near).map(segment -> view(graph, near, segment)).ifPresent(views::add);
			graph.loose().at(near).map(cable -> view(graph, cable)).ifPresent(views::add);
		}
		return views;
	}

	/** A loose cable seen from its device: it runs through all its clips to the spot of the last one. */
	private static CableView view(CableGraph graph, LooseCable cable) {
		SocketRef near = cable.socket();
		return new CableView(near.socket(), near.pos(), spot(graph, near), cable.end().spot(), cable.color(), true,
				cable.clips(), true);
	}

	/** {@code segment} seen from its end {@code near}. The lowest device draws it. */
	private static CableView view(CableGraph graph, SocketRef near, Segment segment) {
		SocketRef far = segment.other(near);
		return new CableView(near.socket(), far.pos(), spot(graph, near), spot(graph, far), segment.color(),
				near.pos().compareTo(far.pos()) < 0, segment.clipsFrom(near), false);
	}

	private static Vec spot(CableGraph graph, SocketRef socket) {
		Device device = graph.device(socket.pos()).orElseThrow();
		return SocketSpots.of(device, socket.pos(), socket.socket());
	}
}
