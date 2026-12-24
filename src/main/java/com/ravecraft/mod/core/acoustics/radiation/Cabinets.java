package com.ravecraft.mod.core.acoustics.radiation;

import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** The cabinet of every kind of speaker. */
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
			new Driver(0, 0, 0, -0.25, 0, 0.13, 0, 1800),
			new Driver(0, 0, 0, 0.25, 0, 0.025, 1800, 0)));
	/** The rubber top: a 30 cm woofer under a small horn. */
	private static final Cabinet RUBBER_TOP = new Cabinet(0.75, 1, 0.69, List.of(
			new Driver(0, 0, 0, -0.15, 0, 0.15, 0, 1500),
			new Driver(0, 0, 0, 0.3, 0, 0.05, 1500, 0)));
	/** The molded top: a 25 cm woofer under a large, narrower horn. */
	private static final Cabinet MOLDED_TOP = new Cabinet(0.875, 1, 0.75, List.of(
			new Driver(0, 0, 0, -0.19, 0, 0.125, 0, 1300),
			new Driver(0, 0, 0, 0.3, 0, 0.09, 1300, 0)));
	/** The rubber sub: one 46 cm woofer. */
	private static final Cabinet RUBBER_SUB = new Cabinet(1, 1, 1, List.of(new Driver(0, 0, 0, 0, 0, 0.23, 0, 120)));
	/** The molded sub: one 40 cm woofer above its port. */
	private static final Cabinet MOLDED_SUB = new Cabinet(1, 1, 0.94,
			List.of(new Driver(0, 0, 0, 0.12, 0, 0.2, 0, 100)));

	/** The bookshelf: a woofer under a tweeter. */
	private static final Cabinet BOOKSHELF = new Cabinet(0.5, 0.8125, 0.5625, List.of(
			new Driver(0, 0, 0, -0.12, 0, 0.065, 0, 2500),
			new Driver(0, 0, 0, 0.25, 0, 0.0125, 2500, 0)));
	/** The tower: two woofers under a tweeter. */
	private static final Cabinet TOWER = new Cabinet(0.5, 1.5, 0.5, List.of(
			new Driver(0, 0, 0, -0.35, 0, 0.065, 0, 2500),
			new Driver(0, 0, 0, -0.05, 0, 0.065, 0, 2500),
			new Driver(0, 0, 0, 0.35, 0, 0.0125, 2500, 0)));
	/** The home sub: one 25 cm woofer. */
	private static final Cabinet HOME_SUB = new Cabinet(0.75, 0.6875, 0.75,
			List.of(new Driver(0, 0, 0, 0, 0, 0.125, 0, 120)));

	private static final double LINE_WOOFER_RIGHT = 0.2;
	private static final double LINE_WOOFER_RADIUS = 0.13;
	private static final double LINE_CROSSOVER_HZ = 500;
	private static final int LINE_SLOTS = 7;
	private static final double HALF = 0.5;
	private static final double LINE_SLOT_SPAN = 0.42;
	private static final double LINE_SLOT_RADIUS = 0.015;
	/**
	 * The arc a slot follows, as a half angle: from its middle to either end, in degrees. Like a real waveguide it sends
	 * out a slightly curved wavefront; a flat one would beam the highs within some 2 degrees, narrower than the steps of
	 * {@link RadiationPattern}, and a tilted speaker would lose them where it points.
	 */
	private static final double LINE_ARC_HALF_DEG = 13;
	/** How far below and above the centre of the block its two modules sit. */
	private static final double LINE_MODULE_OFFSET = 0.25;
	/**
	 * The line array block: two modules one above the other, each with two 25 cm woofers on each side of a waveguide, a
	 * tall slot drawn as a shallow arc of small pistons, so it is wide across and narrow up and down.
	 */
	private static final Cabinet LINE_ARRAY = new Cabinet(1, 1, 0.625, lineArrayDrivers());
	/** The festival sub: two 46 cm woofers, one above the other. */
	private static final Cabinet FESTIVAL_SUB = new Cabinet(1, 1, 1, List.of(
			new Driver(0, 0, 0, -0.25, 0, 0.23, 0, 120),
			new Driver(0, 0, 0, 0.25, 0, 0.23, 0, 120)));

	private static final double RAVE_SUB_CUT_HZ = 120;
	private static final double RAVE_MOUTH_RIGHT = 0.72;
	private static final double RAVE_MOUTH_RADIUS = 0.15;
	/** The rave sub: a 46 cm woofer between two horn mouths. */
	private static final Cabinet RAVE_SUB = new Cabinet(2, 1, 1, List.of(
			new Driver(0, 0, 0, 0, 0, 0.23, 0, RAVE_SUB_CUT_HZ),
			new Driver(0, 0, -RAVE_MOUTH_RIGHT, 0, 0, RAVE_MOUTH_RADIUS, 0, RAVE_SUB_CUT_HZ),
			new Driver(0, 0, RAVE_MOUTH_RIGHT, 0, 0, RAVE_MOUTH_RADIUS, 0, RAVE_SUB_CUT_HZ)));
	private static final double RAVE_CROSSOVER_HZ = 2500;
	private static final double RAVE_MID_UP = 0.23;
	private static final double RAVE_MID_RADIUS = 0.12;
	/** The rave mid: two pistons, one above the other. */
	private static final Cabinet RAVE_MID = new Cabinet(1, 1, 0.875, List.of(
			new Driver(0, 0, 0, -RAVE_MID_UP, 0, RAVE_MID_RADIUS, 0, RAVE_CROSSOVER_HZ),
			new Driver(0, 0, 0, RAVE_MID_UP, 0, RAVE_MID_RADIUS, 0, RAVE_CROSSOVER_HZ)));
	// Drawn at 0.58 and 0.81: there, the highs at 60 degrees would come out louder than the mid's sound.
	private static final double RAVE_TWEETER_INNER = 0.62;
	private static final double RAVE_TWEETER_OUTER = 0.86;
	private static final double RAVE_TWEETER_RADIUS = 0.0125;
	/** The rave high: a horn between two pairs of tweeters. */
	private static final Cabinet RAVE_HIGH = new Cabinet(2, 0.5, 0.6875, List.of(
			new Driver(0, 0, 0, 0, 0, 0.09, RAVE_CROSSOVER_HZ, 0),
			new Driver(0, 0, -RAVE_TWEETER_OUTER, 0, 0, RAVE_TWEETER_RADIUS, RAVE_CROSSOVER_HZ, 0),
			new Driver(0, 0, -RAVE_TWEETER_INNER, 0, 0, RAVE_TWEETER_RADIUS, RAVE_CROSSOVER_HZ, 0),
			new Driver(0, 0, RAVE_TWEETER_INNER, 0, 0, RAVE_TWEETER_RADIUS, RAVE_CROSSOVER_HZ, 0),
			new Driver(0, 0, RAVE_TWEETER_OUTER, 0, 0, RAVE_TWEETER_RADIUS, RAVE_CROSSOVER_HZ, 0)));

	private static final Map<SpeakerKind, Cabinet> BY_KIND = byKind();

	private Cabinets() {
	}

	/**
	 * The cabinet of {@code kind}.
	 *
	 * @param kind the kind of speaker
	 * @return its cabinet
	 */
	public static Cabinet of(SpeakerKind kind) {
		return BY_KIND.get(kind);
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

	private static List<Driver> lineArrayDrivers() {
		List<Driver> drivers = new ArrayList<>();
		addLineModule(drivers, -LINE_MODULE_OFFSET);
		addLineModule(drivers, LINE_MODULE_OFFSET);
		return drivers;
	}

	/** Adds the drivers of one module, {@code centre} metres above the centre of the block. */
	private static void addLineModule(List<Driver> drivers, double centre) {
		drivers.add(new Driver(0, 0, -LINE_WOOFER_RIGHT, centre, 0, LINE_WOOFER_RADIUS, 0, LINE_CROSSOVER_HZ));
		drivers.add(new Driver(0, 0, LINE_WOOFER_RIGHT, centre, 0, LINE_WOOFER_RADIUS, 0, LINE_CROSSOVER_HZ));
		double arcRadius = LINE_SLOT_SPAN * HALF / Math.sin(Math.toRadians(LINE_ARC_HALF_DEG));
		for (int i = 0; i < LINE_SLOTS; i++) {
			double up = LINE_SLOT_SPAN * (i / (LINE_SLOTS - 1.0) - HALF);
			double setBack = arcRadius - Math.sqrt(arcRadius * arcRadius - up * up);
			drivers.add(new Driver(0, 0, 0, centre + up, -setBack, LINE_SLOT_RADIUS, LINE_CROSSOVER_HZ, 0));
		}
	}

	/** The cabinet of every kind. */
	private static Map<SpeakerKind, Cabinet> byKind() {
		Map<SpeakerKind, Cabinet> byKind = new EnumMap<>(SpeakerKind.class);
		byKind.put(SpeakerKind.PORTABLE, PORTABLE);
		byKind.put(SpeakerKind.PARTY, PARTY);
		byKind.put(SpeakerKind.RUBBER_TOP, RUBBER_TOP);
		byKind.put(SpeakerKind.RUBBER_SUB, RUBBER_SUB);
		byKind.put(SpeakerKind.MOLDED_TOP, MOLDED_TOP);
		byKind.put(SpeakerKind.MOLDED_SUB, MOLDED_SUB);
		byKind.put(SpeakerKind.BOOKSHELF, BOOKSHELF);
		byKind.put(SpeakerKind.TOWER, TOWER);
		byKind.put(SpeakerKind.HOME_SUB, HOME_SUB);
		byKind.put(SpeakerKind.LINE_ARRAY, LINE_ARRAY);
		byKind.put(SpeakerKind.FESTIVAL_SUB, FESTIVAL_SUB);
		byKind.put(SpeakerKind.RAVE_SUB, RAVE_SUB);
		byKind.put(SpeakerKind.RAVE_MID, RAVE_MID);
		byKind.put(SpeakerKind.RAVE_HIGH, RAVE_HIGH);
		return Collections.unmodifiableMap(byKind);
	}
}
