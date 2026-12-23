package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.speaker.ColumnAngles;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A hanging column of eight modules: straight it throws further, curved it covers the field more evenly. */
class ColumnCoverageTest {
	private static final int MODULES = 8;
	/** Height of the column's centre above the ground, in blocks. */
	private static final double HEIGHT = 10;
	private static final double EAR = 1.6;
	private static final double ROLLOFF = 1;
	private static final double[] DISTANCES = {10, 30, 60, 100, 150};
	/** Slider step of each module, top first: gaps of 0, 1, 2, 3, 5, 7, 10 and 10 degrees. */
	private static final List<Integer> CURVE = List.of(0, 1, 2, 3, 4, 5, 6, 6);
	private static final List<Integer> STRAIGHT = List.of(0, 0, 0, 0, 0, 0, 0, 0);

	@Test
	void straightThrowsFurther() {
		double[] straight = levels(STRAIGHT, true);
		double[] curved = levels(CURVE, true);
		String report = report(straight, curved);
		assertTrue(straight[DISTANCES.length - 1] > curved[DISTANCES.length - 1], report);
	}

	@Test
	void curvedIsLouderNearby() {
		double[] straight = levels(STRAIGHT, true);
		double[] curved = levels(CURVE, true);
		String report = report(straight, curved);
		assertTrue(curved[0] > straight[0], report);
		assertTrue(curved[1] > straight[1], report);
	}

	/** Without the distance law, which makes the nearest point the loudest whatever the curve. */
	@Test
	void curvedAimsMoreEvenly() {
		double[] straight = levels(STRAIGHT, false);
		double[] curved = levels(CURVE, false);
		assertTrue(spread(curved) < spread(straight), report(straight, curved));
	}

	private static String report(double[] straight, double[] curved) {
		return "straight " + Arrays.toString(straight) + " curved " + Arrays.toString(curved);
	}

	/** The mid-band level heard at ear height at each distance in front, in decibels, with or without the distance law. */
	private static double[] levels(List<Integer> steps, boolean distanceLaw) {
		List<Integer> tilts = ColumnAngles.cumulative(steps);
		List<Oriented> speakers = new ArrayList<>();
		for (int i = 0; i < MODULES; i++) {
			// the top module is the last one up; its tilt is the first of the curve
			speakers.add(new Oriented(new DevicePos(0, i, 0), 0, -1, tilts.get(MODULES - 1 - i)));
		}
		GroupShape shape = GroupShape.of(SpeakerKind.LINE_ARRAY, speakers);
		Cabinet single = Cabinets.of(SpeakerKind.LINE_ARRAY);
		RadiationPattern pattern = RadiationPattern.ofGroup(shape.cabinet(single), shape.members(single), single);
		double[] levels = new double[DISTANCES.length];
		for (int i = 0; i < DISTANCES.length; i++) {
			double drop = HEIGHT - EAR;
			double distance = Math.hypot(DISTANCES[i], drop);
			double elevationDeg = -Math.toDegrees(Math.atan2(drop, DISTANCES[i]));
			double law = distanceLaw ? Propagation.distanceGain(ROLLOFF, distance) : 1;
			double gain = law * pattern.at(0, elevationDeg).mid();
			levels[i] = Decibels.fromAmplitude(gain);
		}
		return levels;
	}

	private static double spread(double[] levels) {
		return Arrays.stream(levels).max().orElseThrow() - Arrays.stream(levels).min().orElseThrow();
	}
}
