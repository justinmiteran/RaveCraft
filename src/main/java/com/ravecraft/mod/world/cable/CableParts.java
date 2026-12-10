package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.world.ServerParts;
import net.minecraft.server.MinecraftServer;

/**
 * The cables' state on one server: the cables players are laying, the systems they selected with the tester and the
 * amplifier channels counting down to a trip.
 */
public final class CableParts {
	private final PendingCables pending;
	private final NetworkSelections selections;
	private final AmpTripService trips;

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
