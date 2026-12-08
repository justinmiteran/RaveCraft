package com.ravecraft.mod.client;

/**
 * What the RaveCraft mixin adds to {@link net.minecraft.client.multiplayer.ClientPacketListener}: the state of this
 * connection.
 */
public interface ModConnection {
	/**
	 * The state of this connection.
	 *
	 * @return the state, never null once the connection is built
	 */
	SessionParts ravecraft$session();
}
