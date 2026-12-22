package com.ravecraft.mod.core.cable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Where a signal entering a mixer block goes: out of its table's Master, and out of every Aux, left to right. */
final class MixerRoutes {
	private MixerRoutes() {
	}

	/**
	 * The table of a mixer block, read from the devices of the store.
	 *
	 * @param store the cables and devices
	 * @param pos the block
	 * @param mixer its device
	 * @return its table
	 */
	static MixerTables.Table tableOf(CableStore store, DevicePos pos, Device.Mixer mixer) {
		return MixerTables.tableOf(pos, mixer.facing(), at -> mixer.joins(store.device(at)));
	}

	/**
	 * Where a signal entering a mixer socket goes.
	 *
	 * @param store the cables and devices
	 * @param input the socket it enters by
	 * @return the route, or nothing when the socket is not an active voie input of a mixer
	 */
	static Optional<Route> of(CableStore store, SocketRef input) {
		if (!(store.device(input.pos()) instanceof Device.Mixer mixer)) {
			return Optional.empty();
		}
		MixerModel model = mixer.model();
		MixerTables.Table table = tableOf(store, input.pos(), mixer);
		boolean master = table.master().equals(input.pos());
		if (!model.isInput(input.socket()) || !model.active(input.socket(), master)) {
			return Optional.empty();
		}
		List<SocketRef> masterOuts = new ArrayList<>();
		for (int side : sides(store, input)) {
			masterOuts.add(new SocketRef(table.master(), model.masterLeft() + side));
		}
		List<SocketRef> auxes = new ArrayList<>();
		for (DevicePos block : table.blocks()) {
			for (int aux = 0; aux < model.auxes(); aux++) {
				auxes.add(new SocketRef(block, model.auxSocket(aux)));
			}
		}
		return Optional.of(new Route(table.master(), masterOuts, auxes));
	}

	/** The Master sides (0 = L, 1 = R) a voie input feeds: an L alone, with its R free, feeds both. */
	private static List<Integer> sides(CableStore store, SocketRef input) {
		if (input.socket() % 2 == 1) {
			return List.of(1);
		}
		boolean rightFree = store.segment(new SocketRef(input.pos(), input.socket() + 1)) == null;
		return rightFree ? List.of(0, 1) : List.of(0);
	}

	/**
	 * Where a signal crossing a table goes.
	 *
	 * @param master the table's Master block
	 * @param masterOuts the Master outputs it leaves by
	 * @param auxes the Aux outputs of the table, left to right
	 */
	record Route(DevicePos master, List<SocketRef> masterOuts, List<SocketRef> auxes) {
		/**
		 * Copies the lists.
		 *
		 * @param master the table's Master block
		 * @param masterOuts the Master outputs
		 * @param auxes the Aux outputs
		 */
		Route {
			masterOuts = List.copyOf(masterOuts);
			auxes = List.copyOf(auxes);
		}

		/**
		 * Every output the signal leaves by: the Master ones, then the Aux.
		 *
		 * @return the outputs
		 */
		List<SocketRef> outputs() {
			List<SocketRef> all = new ArrayList<>(masterOuts);
			all.addAll(auxes);
			return all;
		}
	}
}
