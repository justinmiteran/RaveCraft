package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.List;
import java.util.Map;

/** Where the signals of the media players of a {@link CableGraph} go. The graph itself knows nothing of signals. */
public final class Signals {
	private final CableGraph graph;

	/**
	 * The signals of {@code graph}, read as it is now.
	 *
	 * @param graph the cables and devices
	 */
	public Signals(CableGraph graph) {
		this.graph = graph;
	}

	/**
	 * Where the signal of a media player goes.
	 *
	 * @param player the media player
	 * @return the speakers it feeds and those it leaves silent
	 */
	public Flow flow(DevicePos player) {
		return SignalFlow.from(graph, player);
	}

	/**
	 * Where the signals of every media player of a system go, as one flow.
	 *
	 * @param pos any device of the system
	 * @return the merged flow
	 */
	public Flow systemFlow(DevicePos pos) {
		return Flow.merge(graph.systems().players(pos).stream().map(this::flow).toList());
	}

	/**
	 * Every path the signal of a media player takes to each speaker, through the mixer tables.
	 *
	 * @param player the media player
	 * @return the paths of each speaker
	 */
	public Map<DevicePos, List<MixPath>> paths(DevicePos player) {
		return MixPaths.of(graph, player);
	}
}
