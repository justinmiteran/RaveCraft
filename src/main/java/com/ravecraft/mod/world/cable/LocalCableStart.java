package com.ravecraft.mod.world.cable;

import java.util.function.BiPredicate;
import net.minecraft.world.entity.player.Player;

/**
 * Lets common code ask the client whether its own player started a cable, without importing client classes. The
 * client installs the check at startup from what the server told it; on a dedicated server it always says no.
 */
public final class LocalCableStart {
	private static final BiPredicate<Player, Integer> NONE = (player, color) -> false;
	private static volatile BiPredicate<Player, Integer> check = NONE;

	private LocalCableStart() {
	}

	/**
	 * Sets how the client knows the cable its player started; the client calls it at startup.
	 *
	 * @param started whether a player started a cable of a colour
	 */
	public static void set(BiPredicate<Player, Integer> started) {
		check = started;
	}

	/** Forgets the check set, as on a dedicated server. */
	public static void reset() {
		check = NONE;
	}

	/**
	 * Whether the client's player started a cable of {@code color}.
	 *
	 * @param player the client's player
	 * @param color the colour of the cable in hand, or {@link com.ravecraft.mod.core.cable.Segment#NO_COLOR}
	 * @return true when the server told this client that the player started such a cable
	 */
	public static boolean started(Player player, int color) {
		return check.test(player, color);
	}
}
