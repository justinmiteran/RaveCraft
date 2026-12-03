package com.ravecraft.mod.client;

import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

/**
 * The state of RaveCraft for one connection: what the server told this client and what plays during the game. Built
 * with the connection and dropped with it, so nothing is left for the next one.
 */
public final class SessionParts {
	/** Builds a connection's state; called once per connection, by the mixin on {@link ClientPacketListener}. */
	public SessionParts() {
		// The parts are added by the following tasks of the client state move.
	}

	/**
	 * The state of {@code connection}.
	 *
	 * @param connection the connection
	 * @return its state
	 */
	public static SessionParts of(ClientPacketListener connection) {
		return ((ModConnection) connection).ravecraft$session();
	}

	/**
	 * The state of the connection {@code minecraft} has, if any.
	 *
	 * @param minecraft the client
	 * @return the state, empty out of a game
	 */
	public static Optional<SessionParts> current(Minecraft minecraft) {
		ClientPacketListener connection = minecraft.getConnection();
		return connection == null ? Optional.empty() : Optional.of(of(connection));
	}

	/** Frees what this connection still holds (streams, sounds) as it ends. */
	public void close() {
		// The parts that hold resources are added by the following tasks of the client state move.
	}
}
