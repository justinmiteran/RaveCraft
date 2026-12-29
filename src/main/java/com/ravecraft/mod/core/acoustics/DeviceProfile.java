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
	/** The rubber top: 150 W at 90 dB (about 154 blocks), nothing under 70 Hz. */
	public static final DeviceProfile RUBBER_TOP = new DeviceProfile(150, 90, 0, 80, 70, 0);
	/** The rubber sub: 300 W at 88 dB (about 173 blocks), only from 40 to 120 Hz. */
	public static final DeviceProfile RUBBER_SUB = new DeviceProfile(300, 88, 0, 80, 40, 120);
	/** The molded top: 100 W at 93 dB (about 178 blocks), nothing under 90 Hz. */
	public static final DeviceProfile MOLDED_TOP = new DeviceProfile(100, 93, 0, 80, 90, 0);
	/** The molded sub: 350 W at 86 dB (about 149 blocks), only from 30 to 100 Hz. */
	public static final DeviceProfile MOLDED_SUB = new DeviceProfile(350, 86, 0, 80, 30, 100);

	/** The bookshelf speaker: 40 W at 86 dB (about 50 blocks), nothing under 70 Hz. */
	public static final DeviceProfile BOOKSHELF = new DeviceProfile(40, 86, 0, 80, 70, 0);
	/** The tower speaker: 100 W at 88 dB (about 100 blocks). */
	public static final DeviceProfile TOWER = new DeviceProfile(100, 88, -2, 60);
	/** The home sub: 150 W at 86 dB (about 97 blocks), only from 35 to 120 Hz. */
	public static final DeviceProfile HOME_SUB = new DeviceProfile(150, 86, 0, 80, 35, 120);

	/** The line array, one block of two modules: 2000 W at 83 dB (about 250 blocks), nothing under 70 Hz. */
	public static final DeviceProfile LINE_ARRAY = new DeviceProfile(2000, 83, 0, 80, 70, 0);
	/** The festival sub: 2500 W at 80.5 dB (about 210 blocks), only from 30 to 120 Hz. */
	public static final DeviceProfile FESTIVAL_SUB = new DeviceProfile(2500, 80.5, 0, 80, 30, 120);

	/** The rave sub: 2500 W at 85 dB (the longest range a server allows), only from 35 to 120 Hz. */
	public static final DeviceProfile RAVE_SUB = new DeviceProfile(2500, 85, 0, 80, 35, 120);
	/** The rave mid: 600 W at 83 dB (about 140 blocks), only from 120 to 2500 Hz. */
	public static final DeviceProfile RAVE_MID = new DeviceProfile(600, 83, 0, 80, 120, 2500);
	/** The rave high: 300 W at 89 dB (about 195 blocks), nothing under 2500 Hz. */
	public static final DeviceProfile RAVE_HIGH = new DeviceProfile(300, 89, 0, 80, 2500, 0);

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

	/**
	 * This device behind a filter that cuts the band: of each cut, the tighter one.
	 *
	 * @param lowCut what the filter cuts below, in hertz, or 0
	 * @param highCut what the filter cuts above, in hertz, or 0
	 * @return the profile with the higher low cut and the lower high cut, a 0 cutting nothing; equal to this one when
	 *     the filter cuts nothing tighter
	 */
	public DeviceProfile narrowed(int lowCut, int highCut) {
		double high = highCut == 0 || highCutHz != 0 && highCutHz <= highCut ? highCutHz : highCut;
		return new DeviceProfile(powerWatts, sensitivityDb, bassCutDb, bassCutHz, Math.max(lowCutHz, lowCut), high);
	}
}
