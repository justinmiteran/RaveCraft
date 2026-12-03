package com.ravecraft.mod.client;

/** What the RaveCraft mixin adds to {@link net.minecraft.client.Minecraft}: the state of the game on this client. */
public interface ModClient {
	/**
	 * The state of the game on this client.
	 *
	 * @return the state, never null once the client is built
	 */
	ClientParts ravecraft$parts();
}
