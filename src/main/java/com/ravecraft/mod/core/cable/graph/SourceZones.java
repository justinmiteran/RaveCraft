package com.ravecraft.mod.core.cable.graph;

import com.ravecraft.mod.core.cable.clip.Segment;
import com.ravecraft.mod.core.cable.device.CableEnd;
import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * The zones of a system's signal sources: what each media player and each mixer table's outputs reach along cables,
 * without crossing a mixer. Two sources may share a system only when their zones do not meet, so two signals reach a
 * speaker only through a mixer.
 */
final class SourceZones {
	private final CableStore store;
	private final CableSystems systems;
	private final Map<DevicePos, Device> devices;
	private final CableEnd a;
	private final CableEnd b;

	/**
	 * The zones of a system about to gain the cable {@code a}–{@code b}.
	 *
	 * @param store the cables already laid
	 * @param systems the systems of {@code store}
	 * @param devices every device of the joined system
	 * @param a one end of the new cable
	 * @param b its other end
	 */
	SourceZones(CableStore store, CableSystems systems, Map<DevicePos, Device> devices, CableEnd a, CableEnd b) {
		this.store = store;
		this.systems = systems;
		this.devices = devices;
		this.a = a;
		this.b = b;
	}

	/**
	 * Whether two sources reach a same device without a mixer between them.
	 *
	 * @return true when the joined system would mix two signals outside a mixer
	 */
	boolean meet() {
		Map<DevicePos, Integer> owners = new HashMap<>();
		List<Set<DevicePos>> starts = sources();
		for (int source = 0; source < starts.size(); source++) {
			for (DevicePos reached : zone(starts.get(source))) {
				Integer owner = owners.putIfAbsent(reached, source);
				if (owner != null && owner != source) {
					return true;
				}
			}
		}
		return false;
	}

	/** Where each source starts: a player itself, or the devices on a mixer table's outputs. */
	private List<Set<DevicePos>> sources() {
		List<Set<DevicePos>> sources = new ArrayList<>();
		Set<DevicePos> tablesSeen = new HashSet<>();
		devices.forEach((pos, device) -> {
			if (device.isPlayer()) {
				sources.add(Set.of(pos));
			} else if (device instanceof Device.Mixer && tablesSeen.add(masterOf(pos))) {
				sources.add(tableOutputs(pos));
			}
		});
		return sources;
	}

	private DevicePos masterOf(DevicePos pos) {
		return systems.table(pos).map(MixerTables.Table::master).orElse(pos);
	}

	/** The devices on the Aux and Master outputs of the table of {@code pos}, mixers left out. */
	private Set<DevicePos> tableOutputs(DevicePos pos) {
		List<DevicePos> blocks = systems.table(pos).map(MixerTables.Table::blocks).orElse(List.of(pos));
		Set<DevicePos> outputs = new HashSet<>();
		for (DevicePos block : blocks) {
			if (devices.get(block) instanceof Device.Mixer mixer) {
				ends(block).forEach((socket, far) -> {
					if (mixer.plan().role(socket).port() != Port.VOIE_IN && !isMixer(far)) {
						outputs.add(far);
					}
				});
			}
		}
		return outputs;
	}

	/** The devices reached from {@code starts} along cables, stopping at mixers. */
	private Set<DevicePos> zone(Set<DevicePos> starts) {
		Set<DevicePos> found = new HashSet<>(starts);
		Queue<DevicePos> pending = new ArrayDeque<>(starts);
		while (!pending.isEmpty()) {
			for (DevicePos next : ends(pending.remove()).values()) {
				if (!isMixer(next) && found.add(next)) {
					pending.add(next);
				}
			}
		}
		return found;
	}

	/** The far device of each cabled socket of {@code pos}, the new cable included. */
	private Map<Integer, DevicePos> ends(DevicePos pos) {
		Map<Integer, DevicePos> far = new HashMap<>();
		Device device = devices.get(pos);
		int sockets = (device == null ? SocketPlan.SPEAKER : device.plan()).size();
		for (int socket = 0; socket < sockets; socket++) {
			SocketRef here = new SocketRef(pos, socket);
			Segment segment = store.segment(here);
			if (segment != null) {
				far.put(socket, segment.other(here).pos());
			}
		}
		addNewCable(pos, a, b, far);
		addNewCable(pos, b, a, far);
		return far;
	}

	private static void addNewCable(DevicePos pos, CableEnd here, CableEnd there, Map<Integer, DevicePos> far) {
		if (here.socket().pos().equals(pos)) {
			far.put(here.socket().socket(), there.socket().pos());
		}
	}

	private boolean isMixer(DevicePos pos) {
		return devices.get(pos) instanceof Device.Mixer;
	}
}
