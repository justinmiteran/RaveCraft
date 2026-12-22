package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.device.SocketRole;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import com.ravecraft.mod.core.processor.ProcessorOutput;
import com.ravecraft.mod.core.processor.ProcessorSettings;
import java.util.ArrayList;
import java.util.List;

/** Where a line signal on a system processor input goes: the outputs whose source takes it, each with its level and band. */
final class ProcessorRoutes {
	private ProcessorRoutes() {
	}

	/**
	 * The outputs a line signal on a processor input feeds.
	 *
	 * @param graph the cables and devices
	 * @param input the socket the signal enters by
	 * @return the outputs, none for an output socket or a device that is not a processor
	 */
	static List<Output> of(CableGraph graph, SocketRef input) {
		if (!(graph.device(input.pos()).orElse(null) instanceof Device.Processor processor)) {
			return List.of();
		}
		SocketRole role = processor.plan().role(input.socket());
		if (role.port() != Port.PROCESSOR_IN) {
			return List.of();
		}
		List<Output> found = new ArrayList<>();
		for (int index = 0; index < ProcessorSettings.OUTPUTS; index++) {
			ProcessorOutput output = processor.settings().output(index);
			if (output.source().takes(role.side().index())) {
				SocketRef out = new SocketRef(input.pos(), processor.plan().socket(Port.PROCESSOR_OUT, index, Side.NONE));
				found.add(new Output(out, output.gainDb(), ProcessorBand.of(input.pos(), index, output),
						output.muted() ? Mute.PROCESSOR_MUTED : Mute.NONE));
			}
		}
		return found;
	}

	/**
	 * One output an input feeds.
	 *
	 * @param out its socket
	 * @param levelDb the level it adds: its gain, its limiter left to the client (see {@link ProcessorBand#overLimitDb})
	 * @param band what it lets through
	 * @param stops why it sends nothing, or {@link Mute#NONE}
	 */
	record Output(SocketRef out, double levelDb, ProcessorBand band, Mute stops) {
	}
}
