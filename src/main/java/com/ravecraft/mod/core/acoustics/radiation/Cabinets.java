package com.ravecraft.mod.core.acoustics.radiation;

import static com.ravecraft.mod.core.acoustics.radiation.Driver.tweeter;
import static com.ravecraft.mod.core.acoustics.radiation.Driver.woofer;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.List;

/**
 * The cabinet of every kind of speaker: {@code new Cabinet(width, height, depth, drivers)} in metres, then each
 * driver as {@code woofer(up, radius, crossoverHz)} or {@code tweeter(up, radius, crossoverHz)}.
 */
public final class Cabinets {
	private static final int PORTABLE_SIDES = 4;
	private static final double FULL_TURN_DEG = 360;
	private static final double PORTABLE_WOOFER_RADIUS = 0.04;
	private static final double PORTABLE_TWEETER_RADIUS = 0.0125;
	private static final double PORTABLE_CROSSOVER_HZ = 2500;
	/** The portable speaker: a small woofer and a tweeter on each of its four sides. */
	private static final Cabinet PORTABLE = new Cabinet(0.875, 0.5625, 0.5625, portableDrivers());
	/** The party speaker: a woofer under a tweeter, both to the front. */
	private static final Cabinet PARTY = new Cabinet(0.75, 1, 0.62, List.of(
			woofer(-0.25, 0.13, 1800),
			tweeter(0.25, 0.025, 1800)));
	/** The rubber top: a 30 cm woofer under a small horn. */
	private static final Cabinet RUBBER_TOP = new Cabinet(0.75, 1, 0.69, List.of(
			woofer(-0.15, 0.15, 1500),
			tweeter(0.3, 0.05, 1500)));
	/** The molded top: a 25 cm woofer under a large, narrower horn. */
	private static final Cabinet MOLDED_TOP = new Cabinet(0.875, 1, 0.75, List.of(
			woofer(-0.19, 0.125, 1300),
			tweeter(0.3, 0.09, 1300)));
	/** The rubber sub: one 46 cm woofer. */
	private static final Cabinet RUBBER_SUB = new Cabinet(1, 1, 1, List.of(woofer(0, 0.23, 120)));
	/** The molded sub: one 40 cm woofer above its port. */
	private static final Cabinet MOLDED_SUB = new Cabinet(1, 1, 0.94, List.of(woofer(0.12, 0.2, 100)));

	private Cabinets() {
	}

	/**
	 * The cabinet of {@code kind}.
	 *
	 * @param kind the kind of speaker
	 * @return its cabinet
	 */
	public static Cabinet of(SpeakerKind kind) {
		return switch (kind) {
			case PORTABLE -> PORTABLE;
			case PARTY -> PARTY;
			case RUBBER_TOP -> RUBBER_TOP;
			case RUBBER_SUB -> RUBBER_SUB;
			case MOLDED_TOP -> MOLDED_TOP;
			case MOLDED_SUB -> MOLDED_SUB;
		};
	}

	private static List<Driver> portableDrivers() {
		List<Driver> drivers = new ArrayList<>();
		for (int side = 0; side < PORTABLE_SIDES; side++) {
			double azimuth = side * FULL_TURN_DEG / PORTABLE_SIDES;
			drivers.add(new Driver(azimuth, 0, 0, 0, 0, PORTABLE_WOOFER_RADIUS, 0, PORTABLE_CROSSOVER_HZ));
			drivers.add(new Driver(azimuth, 0, 0, 0, 0, PORTABLE_TWEETER_RADIUS, PORTABLE_CROSSOVER_HZ, 0));
		}
		return drivers;
	}
}
