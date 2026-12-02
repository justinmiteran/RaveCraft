package com.ravecraft.mod.world.cable;

import com.ravecraft.mod.world.Entrypoints;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

/**
 * What the cables tell players. The game says what happened; the network package, which implements this, turns it
 * into packets. A player whose client cannot receive it is skipped.
 */
public interface CableNotices {
	/** The implementation the mod declares as its {@code ravecraft:notices} entrypoint. */
	CableNotices SENT = Entrypoints.single(Entrypoints.NOTICES, CableNotices.class);

	/**
	 * Shows the system a player selected with the network tester.
	 *
	 * @param to the player
	 * @param view what to show
	 */
	void networkView(ServerPlayer to, NetworkView view);

	/**
	 * Hides the system a player had selected.
	 *
	 * @param to the player
	 */
	void clearNetworkView(ServerPlayer to);

	/**
	 * Tells whether a player is laying a cable, and from where.
	 *
	 * @param to the player told
	 * @param layerId the entity id of the player laying it
	 * @param start where it starts and its clips, or null when that player lays none
	 */
	void cablePending(ServerPlayer to, int layerId, @Nullable PendingStart start);
}
