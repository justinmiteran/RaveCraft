package com.ravecraft.mod.core.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessorCurveTest {
	private static final ProcessorOutput FLAT = ProcessorOutput.fresh(ProcessorSource.A);

	@Test
	void aFlatOutputPassesEverything() {
		assertEquals(0, ProcessorCurve.db(FLAT, 50), 1e-9);
		assertEquals(0, ProcessorCurve.db(FLAT, 15000), 1e-9);
	}

	@Test
	void cutsAreThreeDbDownAtTheirFrequencyAndFallAt24DbPerOctave() {
		ProcessorOutput tops = FLAT.with(ProcessorPreset.TOPS);
		assertEquals(-3, ProcessorCurve.db(tops, 100), 0.1);
		assertEquals(-24, ProcessorCurve.db(tops, 50), 0.5);
		ProcessorOutput subs = FLAT.with(ProcessorPreset.SUBS);
		assertEquals(-3, ProcessorCurve.db(subs, 100), 0.1);
		assertEquals(-24, ProcessorCurve.db(subs, 200), 0.5);
		assertTrue(ProcessorCurve.db(subs, 40) > -0.1);
	}

	@Test
	void outputsWithTheSameBandShareACurveAndMutedOnesHaveNone() {
		ProcessorSettings settings = ProcessorSettings.DEFAULT
				.with(0, FLAT.with(ProcessorPreset.TOPS))
				.with(1, FLAT.with(ProcessorPreset.TOPS))
				.with(2, FLAT.with(ProcessorPreset.SUBS))
				.with(3, FLAT.with(ProcessorPreset.SUBS).withMuted(true));
		assertEquals(List.of(new ProcessorCurve.Group(List.of(0, 1), 100, 0),
				new ProcessorCurve.Group(List.of(2), 0, 100)), ProcessorCurve.groups(settings));
	}

	@Test
	void aGroupNamesThePresetItMatches() {
		assertEquals(ProcessorPreset.TOPS, new ProcessorCurve.Group(List.of(0), 100, 0).preset().orElseThrow());
		assertEquals(ProcessorPreset.SUBS, new ProcessorCurve.Group(List.of(0), 0, 100).preset().orElseThrow());
		assertTrue(new ProcessorCurve.Group(List.of(0), 0, 0).preset().isEmpty());
	}
}
