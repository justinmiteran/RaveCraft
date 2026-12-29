package com.ravecraft.mod.world;

import net.minecraft.server.level.ServerPlayer;

/** How tripods and chain hoists tell players what moved. The network package, which implements this, sends it. */
public interface LiftNotices {
	/**
	 * Shows a movement to a player who sees its blocks.
	 *
	 * @param to the player
	 * @param notice what moved
	 */
	void lifted(ServerPlayer to, LiftNotice notice);
}
