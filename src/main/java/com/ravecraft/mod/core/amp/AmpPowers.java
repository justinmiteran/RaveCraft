package com.ravecraft.mod.core.amp;

import java.util.EnumMap;
import java.util.Map;

/**
 * The power of one channel of each amplifier model, as the server sets it. A missing model takes the watts of the
 * model, a value outside the bounds is brought into them, and NaN to the lowest.
 *
 * @param channelWatts the watts of one channel, per model
 */
public record AmpPowers(Map<AmpModel, Double> channelWatts) {
	/** The least a channel gives, the lower bound of a speaker's power. */
	public static final double MIN_WATTS = 0.1;
	/** The most a channel gives, the upper bound of a speaker's power. */
	public static final double MAX_WATTS = 100_000;
	/** Each model with its own watts. */
	public static final AmpPowers DEFAULT = new AmpPowers(Map.of());

	/** Fills and bounds the watts, and keeps an unmodifiable copy. */
	public AmpPowers {
		Map<AmpModel, Double> all = new EnumMap<>(AmpModel.class);
		for (AmpModel model : AmpModel.values()) {
			double watts = channelWatts.getOrDefault(model, (double) model.watts());
			all.put(model, Double.isNaN(watts) ? MIN_WATTS : Math.clamp(watts, MIN_WATTS, MAX_WATTS));
		}
		channelWatts = Map.copyOf(all);
	}

	/**
	 * The power of one channel of a model.
	 *
	 * @param model the amplifier model
	 * @return the watts
	 */
	public double watts(AmpModel model) {
		return channelWatts.get(model);
	}

	/**
	 * The power of a bridged pair of a model, both its channels added.
	 *
	 * @param model the amplifier model
	 * @return the watts
	 */
	public double bridgedWatts(AmpModel model) {
		return 2 * watts(model);
	}
}
