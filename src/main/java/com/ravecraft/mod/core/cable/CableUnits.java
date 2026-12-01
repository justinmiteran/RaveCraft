package com.ravecraft.mod.core.cable;

/** What a cable is worth in cable items: one per clip, plus one for the cable itself. */
public final class CableUnits {
	private CableUnits() {
	}

	/**
	 * The value of a cable between two sockets.
	 *
	 * @param segment the cable
	 * @return its clips plus one
	 */
	public static int of(Segment segment) {
		return segment.clips().size() + 1;
	}

	/**
	 * The value of a loose cable.
	 *
	 * @param cable the cable
	 * @return its clips plus one
	 */
	public static int of(LooseCable cable) {
		return cable.clips().size() + 1;
	}

	/**
	 * What to take from or give back to the player to bring what they held to what is needed.
	 *
	 * @param consume the items to take
	 * @param refund the items to give back
	 */
	public record Settle(int consume, int refund) {
	}

	/**
	 * Settles what a player holds against what a cable needs.
	 *
	 * @param held the items already paid
	 * @param needed the items the cable is worth
	 * @return the difference to take when {@code held} is short, else to give back
	 */
	public static Settle settle(int held, int needed) {
		return held < needed ? new Settle(needed - held, 0) : new Settle(0, held - needed);
	}
}
