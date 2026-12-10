package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.blockentity.CableDevice;
import com.ravecraft.mod.world.ServerParts;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * The cables' state on one server: the cables players are laying, the systems they selected with the tester and the
 * amplifier channels counting down to a trip.
 */
public final class CableParts {
	private final PendingCables pending;
	private final NetworkSelections selections;
	private final AmpTripService trips;
	private final MinecraftServer server;

	/**
	 * Builds the cables' state of {@code server}.
	 *
	 * @param server the server
	 * @param notices how the cables tell players what happens
	 */
	public CableParts(MinecraftServer server, CableNotices notices) {
		this.pending = new PendingCables(server, notices);
		this.selections = new NetworkSelections(server, notices);
		this.trips = new AmpTripService(server);
		this.server = server;
	}

	/**
	 * The cables' state of {@code server}.
	 *
	 * @param server the server
	 * @return its cables' state
	 */
	public static CableParts of(MinecraftServer server) {
		return ServerParts.of(server).cables();
	}

	/**
	 * The acoustic settings changed, and with them the power of the speakers: every loaded system computes the loads
	 * of its amplifiers again, at the end of the tick.
	 */
	public void acousticsChanged() {
		for (ServerLevel level : server.getAllLevels()) {
			CableNetwork network = CableNetwork.get(level);
			network.graph().devices().keySet().stream()
					.filter(pos -> CableChanges.loaded(level, CableDevice.blockPos(pos)))
					.forEach(network.changes()::mark);
		}
	}

	PendingCables pending() {
		return pending;
	}

	NetworkSelections selections() {
		return selections;
	}

	AmpTripService trips() {
		return trips;
	}
}
