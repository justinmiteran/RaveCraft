package com.ravecraft.mod.core.cable.clip;

/**
 * What to take from or give back to a player to bring the cable items they paid to what a cable is worth.
 *
 * @param consume the items to take
 * @param refund the items to give back
 */
public record CableSettle(int consume, int refund) {
	/**
	 * Settles what a player paid against what a cable needs.
	 *
	 * @param held the items already paid
	 * @param needed the items the cable is worth
	 * @return the difference to take when {@code held} is short, else to give back
	 */
	public static CableSettle of(int held, int needed) {
		return held < needed ? new CableSettle(needed - held, 0) : new CableSettle(0, held - needed);
	}
}
