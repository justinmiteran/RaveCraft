package com.ravecraft.mod.core.acoustics.radiation;

import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ravecraft.mod.core.acoustics.radiation.GroupShape.Oriented;
import com.ravecraft.mod.core.cable.device.DevicePos;
import com.ravecraft.mod.core.dsp.Decibels;
import com.ravecraft.mod.core.speaker.ColumnCurve;
import com.ravecraft.mod.core.speaker.SpeakerKind;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A hanging column of eight line array speakers: straight it throws further, curved it covers the field more evenly. */
class ColumnCoverageTest {
	private static final int BLOCKS = 8;
	/** Height of the column's centre above the ground, in blocks. */
	private static final double HEIGHT = 10;
	private static final double EAR = 1.6;
	private static final double ROLLOFF = 1;
	private static final double[] DISTANCES = {10, 30, 60, 100, 150};
	@Test
	void straightThrowsFurther() {
		double[] straight = levels(false, true);
		double[] curved = levels(true, true);
		String report = report(straight, curved);
		assertTrue(straight[DISTANCES.length - 1] > curved[DISTANCES.length - 1], report);
	}

	@Test
	void curvedIsLouderNearby() {
		double[] straight = levels(false, true);
		double[] curved = levels(true, true);
		String report = report(straight, curved);
		assertTrue(curved[0] > straight[0], report);
		assertTrue(curved[1] > straight[1], report);
	}

	/** Without the distance law, which makes the nearest point the loudest whatever the curve. */
	@Test
	void curvedAimsMoreEvenly() {
		double[] straight = levels(false, false);
		double[] curved = levels(true, false);
		assertTrue(spread(curved) < spread(straight), report(straight, curved));
	}

	@Test
	void fullColumnIsQuick() {
		RadiationPattern pattern = assertTimeoutPreemptively(Duration.ofSeconds(2), () -> column(true));
		assertTrue(Double.isFinite(pattern.at(0, 0).high()));
	}

	/** The pattern of the column, curved or straight; the highest block is place 1. */
	private static RadiationPattern column(boolean curved) {
		List<Oriented> speakers = new ArrayList<>();
		for (int i = 0; i < BLOCKS; i++) {
			speakers.add(new Oriented(new DevicePos(0, i, 0), 0, -1, curved ? ColumnCurve.aimDeg(BLOCKS - i) : 0));
		}
		GroupShape shape = GroupShape.of(SpeakerKind.LINE_ARRAY, speakers);
		Cabinet single = Cabinets.of(SpeakerKind.LINE_ARRAY);
		return RadiationPattern.ofGroup(shape.cabinet(single), shape.members(single), single);
	}

	private static String report(double[] straight, double[] curved) {
		return "straight " + Arrays.toString(straight) + " curved " + Arrays.toString(curved);
	}

	/** The mid-band level heard at ear height at each distance in front, in decibels, with or without the distance law. */
	private static double[] levels(boolean curved, boolean distanceLaw) {
		RadiationPattern pattern = column(curved);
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
