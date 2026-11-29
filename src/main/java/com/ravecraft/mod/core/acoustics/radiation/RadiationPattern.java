package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.acoustics.Decibels;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntToDoubleFunction;

/**
 * How a speaker radiates in every direction, band by band, relative to its axis: a grid computed once from its cabinet
 * ({@link RadiationCalculator}), then interpolated. Immutable, so any thread may read it.
 */
public final class RadiationPattern {
	private static final int BANDS = 3;
	private static final int MIDS = 1;
	private static final int STEP_DEG = 10;
	private static final int FULL_TURN_DEG = 360;
	private static final int POLE_DEG = 90;
	private static final int AZIMUTHS = FULL_TURN_DEG / STEP_DEG;
	private static final int ELEVATIONS = 2 * POLE_DEG / STEP_DEG + 1;
	/** No direction loses more than this. */
	private static final double FLOOR_DB = -48;
	private static final double OMNI_LOSS_DB = 3;
	/** A band this far under the loudest one is not played: its own values would be meaningless. */
	private static final double UNPLAYED_DB = 20;

	/** The same in every direction. */
	public static final RadiationPattern FLAT = new RadiationPattern(flatPowers());

	/** Powers relative to the axis, by band, elevation from the bottom, and azimuth. */
	private final double[][][] powers;

	private RadiationPattern(double[][][] powers) {
		this.powers = powers;
	}

	/**
	 * Computes the pattern of a cabinet. Takes a noticeable time: do it once, away from the render thread.
	 *
	 * @param cabinet the cabinet
	 * @return its pattern
	 * @throws IllegalArgumentException if the cabinet makes no sound on its axis, or its field cannot be computed
	 */
	public static RadiationPattern of(Cabinet cabinet) {
		RadiationCalculator calculator = new RadiationCalculator(cabinet);
		return of(calculator, calculator::power, band -> calculator.power(band, 0, 0));
	}

	/**
	 * Computes the pattern of a group of speakers heard as one, relative to the axis of a single one: since the level of
	 * a group already adds up the power of its speakers, the pattern only keeps what they gain or lose over that. The
	 * members add in pressure in the bass only; in the mids and highs they add in power, because at these wavelengths
	 * real speakers side by side do not stay in phase for a listener who moves. Takes a noticeable time: do it once, away
	 * from the render thread.
	 *
	 * @param group the cabinet of the whole group, for the bass
	 * @param members the cabinet of each member, turned as it is, for the mids and highs; never empty
	 * @param single the cabinet of one speaker, unturned, whose axis is the reference
	 * @return its pattern
	 * @throws IllegalArgumentException if a speaker makes no sound on its axis, or the field cannot be computed
	 */
	public static RadiationPattern ofGroup(Cabinet group, List<Cabinet> members, Cabinet single) {
		RadiationCalculator whole = new RadiationCalculator(group);
		List<RadiationCalculator> each = members.stream().map(RadiationCalculator::new).toList();
		RadiationCalculator alone = new RadiationCalculator(single);
		Field field = (band, azimuthDeg, elevationDeg) -> band == 0
				? whole.power(band, azimuthDeg, elevationDeg)
				: each.stream().mapToDouble(member -> member.power(band, azimuthDeg, elevationDeg)).sum();
		return of(whole, field, band -> members.size() * alone.power(band, 0, 0));
	}

	/** The power a field sends in {@code band} toward a direction. */
	@FunctionalInterface
	private interface Field {
		double power(int band, double azimuthDeg, double elevationDeg);
	}

	/**
	 * The pattern of {@code field}, each band's powers divided by {@code divisor} of that band; the bands played are
	 * those {@code calculator} is fed.
	 */
	private static RadiationPattern of(RadiationCalculator calculator, Field field, IntToDoubleFunction divisor) {
		double[][][] powers = new double[BANDS][ELEVATIONS][];
		double[] fed = new double[BANDS];
		for (int band = 0; band < BANDS; band++) {
			fed[band] = calculator.fedPower(band);
		}
		for (int band = 0; band < BANDS; band++) {
			if (played(band, fed)) {
				powers[band] = rings(field, band, divisor.applyAsDouble(band));
			}
		}
		for (int band = 0; band < BANDS; band++) {
			if (!played(band, fed)) {
				powers[band] = powers[nearestPlayed(band, fed)];
			}
		}
		return new RadiationPattern(powers);
	}

	/** Whether the drivers are fed {@code band}, or only what their crossovers let through. */
	private static boolean played(int band, double[] fed) {
		return fed[band] >= Arrays.stream(fed).max().orElse(0) * Decibels.toPower(-UNPLAYED_DB);
	}

	/** The played band nearest to {@code band}, the lower one when two are as near. */
	private static int nearestPlayed(int band, double[] fed) {
		int nearest = band;
		for (int distance = 1; nearest == band; distance++) {
			if (band >= distance && played(band - distance, fed)) {
				nearest = band - distance;
			} else if (band + distance < BANDS && played(band + distance, fed)) {
				nearest = band + distance;
			}
		}
		return nearest;
	}

	/** The powers of one band in every direction, divided by {@code onAxis}. */
	private static double[][] rings(Field field, int band, double onAxis) {
		double[][] rings = new double[ELEVATIONS][];
		for (int i = 0; i < ELEVATIONS; i++) {
			rings[i] = ring(field, band, i * STEP_DEG - POLE_DEG, onAxis);
		}
		return rings;
	}

	/** The powers of one elevation; a pole is the same direction whatever the azimuth. */
	private static double[] ring(Field field, int band, int elevationDeg, double onAxis) {
		boolean pole = Math.abs(elevationDeg) == POLE_DEG;
		double[] ring = new double[AZIMUTHS];
		for (int i = 0; i < AZIMUTHS; i++) {
			double power = pole && i > 0 ? ring[0] : field.power(band, i * STEP_DEG, elevationDeg) / onAxis;
			if (!Double.isFinite(power)) {
				throw new IllegalArgumentException("No sound on the axis of the cabinet");
			}
			ring[i] = Math.max(Decibels.toPower(FLOOR_DB), power);
		}
		return ring;
	}

	/**
	 * The gains heard from a direction.
	 *
	 * @param azimuthDeg the azimuth, in degrees to the right of the speaker's axis
	 * @param elevationDeg the elevation, in degrees above the speaker's axis
	 * @return the gain of each band
	 */
	public BandGains at(double azimuthDeg, double elevationDeg) {
		double azimuth = (azimuthDeg % FULL_TURN_DEG + FULL_TURN_DEG) % FULL_TURN_DEG / STEP_DEG;
		double elevation = (Math.clamp(elevationDeg, -POLE_DEG, POLE_DEG) + POLE_DEG) / STEP_DEG;
		return new BandGains(gain(0, azimuth, elevation), gain(MIDS, azimuth, elevation), gain(2, azimuth, elevation));
	}

	/**
	 * The mean gains all around at the speaker's height, for a speaker that points nowhere.
	 *
	 * @return the gain of each band
	 */
	public BandGains around() {
		return new BandGains(meanGain(0), meanGain(MIDS), meanGain(2));
	}

	/**
	 * Whether the speaker is heard alike all around, at its height.
	 *
	 * @return {@code true} when its mids lose less than 3 dB in every direction
	 */
	public boolean omni() {
		return Arrays.stream(powers[MIDS][ELEVATIONS / 2]).allMatch(power -> power > Decibels.toPower(-OMNI_LOSS_DB));
	}

	private double meanGain(int band) {
		return Math.sqrt(Arrays.stream(powers[band][ELEVATIONS / 2]).average().orElse(1));
	}

	/** Interpolates the powers of the four grid points around a direction given in grid steps. */
	private double gain(int band, double azimuth, double elevation) {
		int low = Math.min((int) elevation, ELEVATIONS - 2);
		double t = elevation - low;
		return Math.sqrt(onRing(powers[band][low], azimuth) * (1 - t) + onRing(powers[band][low + 1], azimuth) * t);
	}

	private static double onRing(double[] ring, double azimuth) {
		int left = (int) azimuth;
		double t = azimuth - left;
		return ring[left % AZIMUTHS] * (1 - t) + ring[(left + 1) % AZIMUTHS] * t;
	}

	private static double[][][] flatPowers() {
		double[][][] powers = new double[BANDS][ELEVATIONS][AZIMUTHS];
		for (double[][] band : powers) {
			for (double[] ring : band) {
				Arrays.fill(ring, 1);
			}
		}
		return powers;
	}
}
