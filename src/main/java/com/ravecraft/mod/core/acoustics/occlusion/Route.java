package com.ravecraft.mod.core.acoustics.occlusion;

import com.ravecraft.mod.core.acoustics.Decibels;

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * One way the sound gets through: broadband loss and extra treble loss, both infinite when it is mute, and for a
 * detour the unit direction of its last leg (waypoint → listener) and, when recorded, its points.
 *
 * @param lossDb the broadband loss
 * @param highLossDb the treble loss on top of it
 * @param lastLeg the direction of a detour's last leg, null for the direct path
 * @param points a detour's points from source to listener, null when not recorded
 */
record Route(double lossDb, double highLossDb, double @Nullable [] lastLeg, double @Nullable [][] points) {
	/** A detour that is not taken. */
	static final Route SKIPPED = new Route(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, null, null);

	/**
	 * The straight path, as a route.
	 *
	 * @param direct its trace
	 * @return the route
	 */
	static Route direct(PathLoss direct) {
		return new Route(direct.lossDb(), direct.highLossDb(), null, null);
	}

	/**
	 * Sums the routes in energy, broadband and treble apart; {@link Occlusion#MUTE} when none gets through.
	 *
	 * @param routes the routes
	 * @param maxLossDb the cap on both losses
	 * @return the occlusion they add up to
	 */
	static Occlusion sum(List<Route> routes, double maxLossDb) {
		double energy = 0;
		double highEnergy = 0;
		for (Route route : routes) {
			energy += Decibels.toPower(-route.lossDb());
			highEnergy += Decibels.toPower(-(route.lossDb() + route.highLossDb()));
		}
		if (energy <= 0) {
			return Occlusion.MUTE;
		}
		// Math.max also turns the -0.0 of a lossless path into 0.0.
		double loss = Math.max(0, -Decibels.fromPower(energy));
		double total = highEnergy > 0 ? -Decibels.fromPower(highEnergy) : Double.POSITIVE_INFINITY;
		return new Occlusion(Math.min(loss, maxLossDb), Math.clamp(total - loss, 0, maxLossDb));
	}
}
