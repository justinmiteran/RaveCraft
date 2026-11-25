package com.ravecraft.mod.core.acoustics;

/**
 * The acoustic character of a sound device, from its data sheet: amplifier power, sensitivity (dB SPL at 1 W and
 * 1 m), its bass shelf, and the band it plays. How far it carries follows from these and the server's hearing
 * threshold.
 *
 * @param powerWatts the amplifier power, in watts
 * @param sensitivityDb the level 1 m in front of it for 1 W, in dB SPL
 * @param bassCutDb the gain of the bass shelf, in decibels
 * @param bassCutHz the corner of the bass shelf, in hertz
 * @param lowCutHz the frequency under which it plays nothing, in hertz, or 0
 * @param highCutHz the frequency above which it plays nothing, in hertz, or 0
 */
public record DeviceProfile(double powerWatts, double sensitivityDb, double bassCutDb, double bassCutHz, double lowCutHz,
		double highCutHz) {
	/** The portable speaker: 20 W at 85 dB (about 32 blocks), weak bass. */
	public static final DeviceProfile PORTABLE = new DeviceProfile(20, 85, -6, 150);
	/** The party speaker: 120 W at 87 dB (about 97 blocks on axis). */
	public static final DeviceProfile PARTY = new DeviceProfile(120, 87, -2, 80);

	/**
	 * A device that plays the whole spectrum.
	 *
	 * @param powerWatts the amplifier power, in watts
	 * @param sensitivityDb the level 1 m in front of it for 1 W, in dB SPL
	 * @param bassCutDb the gain of the bass shelf, in decibels
	 * @param bassCutHz the corner of the bass shelf, in hertz
	 */
	public DeviceProfile(double powerWatts, double sensitivityDb, double bassCutDb, double bassCutHz) {
		this(powerWatts, sensitivityDb, bassCutDb, bassCutHz, 0, 0);
	}
}
