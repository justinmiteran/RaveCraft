package com.ravecraft.mod.network;

/** A server that carries the network's state; the server mixin implements it. */
public interface NetworkServer {
	/**
	 * The packet limits of this server.
	 *
	 * @return its limits
	 */
	PacketLimits ravecraft$limits();
}
