package com.ravecraft.mod.core.cable.signal;

import com.ravecraft.mod.core.cable.device.Device;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.cable.device.MixerModel;
import com.ravecraft.mod.core.cable.device.MixerTables;
import com.ravecraft.mod.core.cable.device.Port;
import com.ravecraft.mod.core.cable.device.Side;
import com.ravecraft.mod.core.cable.device.SocketPlan;
import com.ravecraft.mod.core.cable.device.SocketRef;
import com.ravecraft.mod.core.cable.graph.CableGraph;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Where a signal entering a mixer block goes: out of its table's Master, then out of every Aux and
 * every Matrix, left to right. */
final class MixerRoutes {
	private MixerRoutes() {
	}

	/**
	 * Where a signal entering a mixer socket goes.
	 *
	 * @param graph the cables and devices
	 * @param input the socket it enters by
	 * @return the route, or nothing when the socket is not an active voie input of a mixer
	 */
	static Optional<Route> of(CableGraph graph, SocketRef input) {
		if (!(graph.device(input.pos()).orElse(null) instanceof Device.Mixer mixer)) {
			return Optional.empty();
		}
		MixerModel model = mixer.model();
		MixerTables.Table table = graph.systems().table(input.pos()).orElseThrow();
		boolean master = table.master().equals(input.pos());
		SocketPlan plan = model.plan();
		if (plan.role(input.socket()).port() != Port.VOIE_IN || !model.active(input.socket(), master)) {
			return Optional.empty();
		}
		List<SocketRef> masterOuts = new ArrayList<>();
		for (Side side : sides(graph, input, plan)) {
			masterOuts.add(new SocketRef(table.master(), plan.socket(Port.MASTER_OUT, 0, side)));
		}
		List<SocketRef> auxes = new ArrayList<>();
		List<SocketRef> matrices = new ArrayList<>();
		for (DevicePos block : table.blocks()) {
			plan.sockets(Port.AUX_OUT).forEach(socket -> auxes.add(new SocketRef(block, socket)));
			plan.sockets(Port.MATRIX_OUT).forEach(socket -> matrices.add(new SocketRef(block, socket)));
		}
		return Optional.of(new Route(model, table.master(), masterOuts, auxes, matrices, table.blocks()));
	}

	/** The Master sides (0 = L, 1 = R) a voie input feeds: an L alone, with its R free, feeds both. */
	private static List<Side> sides(CableGraph graph, SocketRef input, SocketPlan plan) {
		if (plan.role(input.socket()).side() == Side.RIGHT) {
			return List.of(Side.RIGHT);
		}
		boolean rightFree = graph.at(new SocketRef(input.pos(), plan.partner(input.socket()).orElseThrow())).isEmpty();
		return rightFree ? List.of(Side.LEFT, Side.RIGHT) : List.of(Side.LEFT);
	}

	/**
	 * Where a signal crossing a table goes.
	 *
	 * @param model the model of the table's blocks
	 * @param master the table's Master block
	 * @param masterOuts the Master outputs it leaves by
	 * @param auxes the Aux outputs of the table, left to right
	 * @param matrices the Matrix outputs of the table, left to right, both sides of each
	 * @param table the blocks of the table, left to right, the Master last
	 */
	record Route(MixerModel model, DevicePos master, List<SocketRef> masterOuts, List<SocketRef> auxes, List<SocketRef> matrices,
			List<DevicePos> table) {
		/**
		 * Copies the lists.
		 *
		 * @param model the model of the table's blocks
		 * @param master the table's Master block
		 * @param masterOuts the Master outputs
		 * @param auxes the Aux outputs
		 * @param matrices the Matrix outputs
		 * @param table the blocks of the table
		 */
		Route {
			masterOuts = List.copyOf(masterOuts);
			auxes = List.copyOf(auxes);
			matrices = List.copyOf(matrices);
			table = List.copyOf(table);
		}

		/**
		 * Every output the signal leaves by: the Master ones, the Aux, then the Matrix ones.
		 *
		 * @return the outputs
		 */
		List<SocketRef> outputs() {
			List<SocketRef> all = new ArrayList<>(masterOuts);
			all.addAll(auxes);
			all.addAll(matrices);
			return all;
		}
	}
}
