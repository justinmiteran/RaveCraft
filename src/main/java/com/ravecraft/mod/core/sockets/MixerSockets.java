package com.ravecraft.mod.core.sockets;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/** The voies, the Aux, the Matrix and, on the Master block, the Master outputs of a mixer block. */
final class MixerSockets {
	private final SocketContext context;
	private final MixerModel model;
	private final DevicePos master;

	private MixerSockets(SocketContext context, MixerModel model, DevicePos master) {
		this.context = context;
		this.model = model;
		this.master = master;
	}

	/**
	 * The report of a mixer block: only the sockets its role gives it.
	 *
	 * @param context the block and its signal
	 * @param mixer the block
	 * @return its sockets
	 */
	static SocketReport of(SocketContext context, Device.Mixer mixer) {
		DevicePos master = context.graph().systems().table(context.pos()).orElseThrow().master();
		MixerSockets sockets = new MixerSockets(context, mixer.model(), master);
		boolean isMaster = master.equals(context.pos());
		List<SocketLine> lines = IntStream.range(0, mixer.sockets()).filter(socket -> mixer.model().active(socket, isMaster))
				.mapToObj(sockets::line).toList();
		return new SocketReport(Setting.STEREO, lines);
	}

	private SocketLine line(int socket) {
		Set<SocketWarning> warnings = EnumSet.noneOf(SocketWarning.class);
		boolean loop = context.flow().loop();
		if (loop) {
			warnings.add(SocketWarning.LOOP);
		}
		return context.chain(socket).map(chain -> {
			warnings.addAll(context.muteWarnings(chain));
			boolean lit = !loop && lit(socket);
			return context.line(socket, chain, lit, context.channel(side(socket), chain), warnings);
		}).orElseGet(() -> SocketContext.free(socket, warnings));
	}

	/** 0 for a left socket, 1 for a right one. */
	private int side(int socket) {
		return model.isInput(socket) ? socket % 2 : Math.max(0, socket - model.masterLeft()) % 2;
	}

	// shortcut: a cabled voie shows lit when its table sounds, even if its own source is silent; record the voie
	// inputs a signal crosses in Flow if that misleads players.
	private boolean lit(int socket) {
		if (model.isMaster(socket)) {
			return carries(new SocketRef(context.pos(), socket), new HashSet<>());
		}
		return model.isInput(socket) && sounds(master, new HashSet<>());
	}

	/** Whether a table's Master outputs carry sound, following the tables they feed. */
	private boolean sounds(DevicePos tableMaster, Set<DevicePos> seen) {
		return seen.add(tableMaster) && IntStream.of(model.masterLeft(), model.masterLeft() + 1)
				.anyMatch(out -> carries(new SocketRef(tableMaster, out), seen));
	}

	/** Whether an output feeds a speaker that sounds, an amp input with a signal, or a table that sounds. */
	private boolean carries(SocketRef out, Set<DevicePos> seen) {
		if (context.flow().fed().stream().anyMatch(one -> one.source().equals(out))) {
			return true;
		}
		CableGraph graph = context.graph();
		return graph.at(out).map(segment -> segment.other(out)).filter(far -> context.flow().ampInputs().containsKey(far)
				|| graph.systems().table(far.pos()).filter(table -> sounds(table.master(), seen)).isPresent()).isPresent();
	}
}
